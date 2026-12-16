package com.yingge.frame.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.yingge.frame.cloud.CloudAigc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * 当前作品状态与节点执行。所有节点/边/素材都落本地，云端只做推理。
 */
class ProjectRepository(
    private val context: Context,
    private val store: ProjectStore,
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope,
    private val assets: AssetRepository
) {

    private val _projects = MutableStateFlow<List<Project>>(emptyList())
    val projects: StateFlow<List<Project>> = _projects.asStateFlow()

    private val _current = MutableStateFlow<Project?>(null)
    val current: StateFlow<Project?> = _current.asStateFlow()

    private val jobs = mutableMapOf<String, Job>()
    private val pendingSaves = mutableMapOf<String, Project>()
    private var saveJob: Job? = null

    init {
        scope.launch {
            val list = store.listProjects()
            _projects.value = list
            val lastId = store.lastOpenedProjectId()
            val restored = lastId?.let { id -> list.firstOrNull { it.id == id } ?: store.load(id) }
                ?: list.firstOrNull()
            if (restored != null) {
                _current.value = sanitizeInterrupted(restored)
                store.setLastOpenedProjectId(restored.id)
            } else if (lastId != null) {
                store.setLastOpenedProjectId(null)
            }
        }
    }

    private fun sanitizeInterrupted(p: Project): Project = p.copy(nodes = p.nodes.map {
        if (it.status == NodeStatus.RUNNING) it.copy(status = NodeStatus.IDLE, statusText = "已中断") else it
    })

    fun mediaFile(projectId: String, name: String?): File? = store.mediaFile(projectId, name)

    // ---------------- 作品 ----------------

    suspend fun refreshProjects() {
        saveJob?.cancel()
        flushPendingSaves()
        val cur = _current.value
        val list = store.listProjects().map { loaded ->
            // 内存里可能还有比磁盘更新的状态（例如刚复位运行中节点），不要用旧磁盘数据覆盖
            if (cur != null && cur.id == loaded.id && cur.updatedAt >= loaded.updatedAt) cur else loaded
        }
        _projects.value = list
        if (cur != null) {
            list.firstOrNull { it.id == cur.id }?.let { _current.value = it }
        }
    }

    suspend fun createProject(name: String, template: String = "blank"): Project {
        val t = buildTemplate(name, template)
        store.save(t)
        _projects.value = (listOf(t) + _projects.value).sortedByDescending { it.updatedAt }
        _current.value = t
        store.setLastOpenedProjectId(t.id)
        return t
    }

    suspend fun openProject(id: String) {
        saveJob?.cancel()
        flushPendingSaves()
        val p = store.load(id) ?: _projects.value.firstOrNull { it.id == id } ?: return
        // 上次进程被杀时残留的「运行中」状态没有任务在跑，打开时复位
        _current.value = sanitizeInterrupted(p)
        store.setLastOpenedProjectId(id)
    }

    fun closeProject() {
        _current.value = null
        store.setLastOpenedProjectId(null)
    }

    suspend fun renameProject(id: String, name: String) {
        edit(id) { it.copy(name = name.ifBlank { it.name }) }
        saveNow()
    }

    suspend fun deleteProject(id: String) {
        jobs.keys.filter { it.startsWith("$id:") }.forEach { jobs.remove(it)?.cancel() }
        pendingSaves.remove(id)
        store.delete(id)
        assets.removeProjectAssets(id)
        _projects.value = _projects.value.filterNot { it.id == id }
        if (_current.value?.id == id) {
            _current.value = null
            store.setLastOpenedProjectId(null)
        } else if (store.lastOpenedProjectId() == id) {
            store.setLastOpenedProjectId(null)
        }
    }

    suspend fun duplicateProject(id: String) {
        val src = _projects.value.firstOrNull { it.id == id } ?: return
        val newId = UUID.randomUUID().toString()
        val srcDir = store.mediaDir(src.id)
        val dstDir = store.mediaDir(newId)
        val nodes = src.nodes.map { n ->
            val copiedNames = mutableMapOf<String, String?>()
            fun copyMedia(name: String?): String? {
                if (name == null) return null
                return copiedNames.getOrPut(name) {
                    val f = File(srcDir, name)
                    if (f.exists()) {
                        f.copyTo(File(dstDir, name), overwrite = true)
                        name
                    } else null
                }
            }
            n.copy(
                mediaName = copyMedia(n.mediaName),
                versions = n.versions.map { v -> v.copy(mediaName = copyMedia(v.mediaName)) },
                status = if (n.status == NodeStatus.RUNNING) NodeStatus.DONE else n.status
            )
        }
        val conversations = src.conversations.map { c ->
            c.copy(messages = c.messages.map { m ->
                m.copy(attachments = m.attachments.map { att ->
                    listOf(att.mediaName, att.rawName).filter { it.isNotBlank() }.forEach { name ->
                        val f = File(srcDir, name)
                        if (f.exists()) f.copyTo(File(dstDir, name), overwrite = true)
                    }
                    att
                })
            })
        }
        val p = src.copy(
            id = newId,
            name = src.name + " 副本",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            nodes = nodes,
            conversations = conversations,
            activeConversationId = null
        )
        store.save(p)
        _projects.value = (listOf(p) + _projects.value).sortedByDescending { it.updatedAt }
    }

    // ---------------- 编辑 ----------------

    private fun edit(projectId: String, transform: (Project) -> Project) {
        val now = System.currentTimeMillis()
        val cur = _current.value
        if (cur?.id == projectId) {
            val updated = transform(cur).copy(updatedAt = now)
            _current.value = updated
            replaceInList(updated)
            scheduleSave(updated)
            return
        }
        val p = _projects.value.firstOrNull { it.id == projectId } ?: return
        val updated = transform(p).copy(updatedAt = now)
        replaceInList(updated)
        scheduleSave(updated)
    }

    private fun replaceInList(p: Project) {
        val list = _projects.value.toMutableList()
        val idx = list.indexOfFirst { it.id == p.id }
        if (idx >= 0) list[idx] = p else list.add(0, p)
        _projects.value = list.sortedByDescending { it.updatedAt }
    }

    private fun scheduleSave(p: Project) {
        pendingSaves[p.id] = p
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(350)
            flushPendingSaves()
        }
    }

    private suspend fun flushPendingSaves() {
        if (pendingSaves.isEmpty()) return
        val batch = pendingSaves.toMap()
        pendingSaves.clear()
        batch.values.forEach { store.save(it) }
    }

    suspend fun saveNow() {
        saveJob?.cancel()
        saveJob = null
        _current.value?.let { pendingSaves[it.id] = it }
        flushPendingSaves()
    }

    fun addNode(node: CanvasNode) {
        val p = _current.value ?: return
        edit(p.id) { it.copy(nodes = it.nodes + node) }
    }

    fun updateNode(node: CanvasNode) {
        val p = _current.value ?: return
        edit(p.id) { proj ->
            proj.copy(nodes = proj.nodes.map { if (it.id == node.id) node else it })
        }
    }

    fun removeNode(nodeId: String) {
        val p = _current.value ?: return
        edit(p.id) {
            it.copy(
                nodes = it.nodes.filterNot { n -> n.id == nodeId },
                edges = it.edges.filterNot { e -> e.from == nodeId || e.to == nodeId }
            )
        }
    }

    fun connect(fromId: String, toId: String): Boolean {
        if (fromId == toId) return false
        val p = _current.value ?: return false
        if (p.nodes.none { it.id == fromId } || p.nodes.none { it.id == toId }) return false
        if (p.edges.any { it.from == fromId && it.to == toId }) return true
        edit(p.id) { it.copy(edges = it.edges + CanvasEdge(from = fromId, to = toId)) }
        return true
    }

    fun removeEdge(edgeId: String) {
        val p = _current.value ?: return
        edit(p.id) { it.copy(edges = it.edges.filterNot { e -> e.id == edgeId }) }
    }

    // ---------------- 会话 ----------------

    private fun projectById(projectId: String): Project? =
        _current.value?.takeIf { it.id == projectId }
            ?: _projects.value.firstOrNull { it.id == projectId }

    private fun conversationTitle(userMessage: ChatMessage): String {
        val text = userMessage.content.trim().replace("\n", " ").take(18)
        if (text.isNotBlank()) return text
        return when {
            userMessage.attachments.any { it.isDocument } -> "文档对话"
            userMessage.attachments.isNotEmpty() -> "图片对话"
            else -> "新对话"
        }
    }

    /** 用户消息发出即落盘；编辑上一条时先移除原问答，再写入新的用户消息。返回会话 id。 */
    fun persistUserMessage(projectId: String, userMessage: ChatMessage, replaceLast: Boolean): String? {
        val p = projectById(projectId) ?: return null
        val now = System.currentTimeMillis()
        val active = p.activeConversation
        if (active == null) {
            if (replaceLast) return null
            val conv = Conversation(
                title = conversationTitle(userMessage),
                createdAt = now,
                updatedAt = now,
                messages = listOf(userMessage)
            )
            edit(projectId) {
                it.copy(
                    conversations = it.conversations + conv,
                    activeConversationId = conv.id
                )
            }
            return conv.id
        }
        val base = if (replaceLast) {
            val lastUserIndex = active.messages.indexOfLast { it.role == "user" }
            if (lastUserIndex < 0) active.messages else active.messages.take(lastUserIndex)
        } else {
            active.messages
        }
        val newMessages = base + userMessage
        val (summary, through) = if (replaceLast) {
            validateCompaction(newMessages, active.compactionSummary, active.compactedThroughId)
        } else {
            active.compactionSummary to active.compactedThroughId
        }
        edit(projectId) { proj ->
            proj.copy(
                conversations = proj.conversations.map { c ->
                    if (c.id == active.id) c.copy(
                        messages = newMessages,
                        updatedAt = now,
                        compactionSummary = summary,
                        compactedThroughId = through
                    ) else c
                }
            )
        }
        return active.id
    }

    /** 本轮执行完成后，把技能、工具展示行与最终回复追加到当前会话（用户消息已提前落盘）。 */
    fun appendTurnTail(
        projectId: String,
        tailMessages: List<ChatMessage>,
        compactionSummary: String,
        compactedThroughId: String?
    ) {
        if (tailMessages.isEmpty()) return
        val p = projectById(projectId) ?: return
        val active = p.activeConversation ?: return
        val now = System.currentTimeMillis()
        val newMessages = active.messages + tailMessages
        val (summary, through) = validateCompaction(newMessages, compactionSummary, compactedThroughId)
        edit(projectId) { proj ->
            proj.copy(
                conversations = proj.conversations.map { c ->
                    if (c.id == active.id) c.copy(
                        messages = newMessages,
                        updatedAt = now,
                        compactionSummary = summary,
                        compactedThroughId = through
                    ) else c
                }
            )
        }
    }

    /** 编辑上一条或重新生成成功后，用新的一轮替换最后一条用户消息及其后续内容。 */
    fun replaceLastExchange(
        projectId: String,
        turnMessages: List<ChatMessage>,
        compactionSummary: String,
        compactedThroughId: String?
    ) {
        val p = projectById(projectId) ?: return
        val active = p.activeConversation ?: return
        val idx = active.messages.indexOfLast { it.role == "user" }
        if (idx < 0) return
        val now = System.currentTimeMillis()
        val newMessages = active.messages.take(idx) + turnMessages
        val (summary, through) = validateCompaction(newMessages, compactionSummary, compactedThroughId)
        edit(projectId) { proj ->
            proj.copy(conversations = proj.conversations.map { c ->
                if (c.id == active.id) c.copy(
                    messages = newMessages,
                    updatedAt = now,
                    compactionSummary = summary,
                    compactedThroughId = through
                ) else c
            })
        }
    }

    fun findMessage(projectId: String, messageId: String): ChatMessage? {
        val p = projectById(projectId) ?: return null
        p.conversations.forEach { c ->
            c.messages.firstOrNull { it.id == messageId }?.let { return it }
        }
        return null
    }

    /** 文档在执行链路解析完成后，更新已落盘用户消息里的附件元数据。 */
    fun updateMessageAttachments(projectId: String, messageId: String, attachments: List<ChatAttachment>) {
        val p = projectById(projectId) ?: return
        if (p.conversations.none { c -> c.messages.any { it.id == messageId } }) return
        val now = System.currentTimeMillis()
        edit(projectId) { proj ->
            proj.copy(conversations = proj.conversations.map { c ->
                if (c.messages.none { it.id == messageId }) c else c.copy(
                    messages = c.messages.map { m ->
                        if (m.id == messageId) m.copy(attachments = attachments) else m
                    },
                    updatedAt = now
                )
            })
        }
    }

    /** Agent 新建并切换到新画布后，把源画布上提前落盘的用户消息撤回（会话为本次新建则整体删除）。 */
    fun revertPersistedUser(projectId: String, messageId: String, dropConversation: Boolean) {
        val p = projectById(projectId) ?: return
        val conv = p.conversations.firstOrNull { c -> c.messages.any { it.id == messageId } } ?: return
        if (dropConversation) {
            edit(projectId) { proj ->
                proj.copy(
                    conversations = proj.conversations.filterNot { it.id == conv.id },
                    activeConversationId = if (proj.activeConversationId == conv.id) null else proj.activeConversationId
                )
            }
        } else {
            edit(projectId) { proj ->
                proj.copy(conversations = proj.conversations.map { c ->
                    if (c.id == conv.id) c.copy(messages = c.messages.filterNot { it.id == messageId }) else c
                })
            }
        }
    }

    private fun validateCompaction(
        messages: List<ChatMessage>,
        summary: String,
        through: String?
    ): Pair<String, String?> {
        if (summary.isBlank() || through.isNullOrBlank()) return "" to null
        return if (messages.any { it.id == through }) summary to through else "" to null
    }

    /** 把源作品的对话（含聊天图片附件）复制到目标作品并设为当前对话，用于 Agent 新建画布后保持对话连续。 */
    suspend fun copyConversationToProject(srcProjectId: String, targetProjectId: String, conversation: Conversation) {
        if (srcProjectId == targetProjectId) return
        val copied = withContext(Dispatchers.IO) {
            val srcDir = store.mediaDir(srcProjectId)
            val dstDir = store.mediaDir(targetProjectId)
            conversation.copy(messages = conversation.messages.map { m ->
                m.copy(attachments = m.attachments.map { att ->
                    listOf(att.mediaName, att.rawName).filter { it.isNotBlank() }.forEach { name ->
                        val src = File(srcDir, name)
                        if (src.exists()) runCatching { src.copyTo(File(dstDir, name), overwrite = true) }
                    }
                    att
                })
            })
        }
        edit(targetProjectId) { p ->
            p.copy(
                conversations = p.conversations.filterNot { it.id == copied.id } + copied,
                activeConversationId = copied.id
            )
        }
    }

    /** 把待发送用户消息的附件复制到新画布，避免切换后聊天图片丢失。 */
    suspend fun copyAttachmentsToProject(srcProjectId: String, targetProjectId: String, attachments: List<ChatAttachment>) {
        if (srcProjectId == targetProjectId || attachments.isEmpty()) return
        withContext(Dispatchers.IO) {
            val srcDir = store.mediaDir(srcProjectId)
            val dstDir = store.mediaDir(targetProjectId)
            attachments.forEach { att ->
                listOf(att.mediaName, att.rawName).filter { it.isNotBlank() }.forEach { name ->
                    val src = File(srcDir, name)
                    if (src.exists()) runCatching { src.copyTo(File(dstDir, name), overwrite = true) }
                }
            }
        }
    }

    /** 切换节点的当前素材版本。 */
    fun selectVersion(nodeId: String, versionId: String) {
        val p = _current.value ?: return
        updateNodeById(p.id, nodeId) { n ->
            val v = n.versions.firstOrNull { it.id == versionId } ?: return@updateNodeById n
            n.copy(
                mediaName = v.mediaName,
                mediaUrl = v.mediaUrl,
                activeVersionId = v.id,
                status = NodeStatus.DONE,
                statusText = "已完成",
                error = null
            )
        }
    }

    fun appendMessage(projectId: String, message: ChatMessage) {
        val p = projectById(projectId) ?: return
        val active = p.activeConversation ?: return
        val now = System.currentTimeMillis()
        edit(projectId) { proj ->
            proj.copy(conversations = proj.conversations.map { c ->
                if (c.id == active.id) c.copy(
                    messages = c.messages + message,
                    updatedAt = now
                ) else c
            })
        }
    }

    fun setActiveConversation(id: String?) {
        val p = _current.value ?: return
        edit(p.id) { it.copy(activeConversationId = id) }
    }

    fun deleteConversation(id: String) {
        val p = _current.value ?: return
        edit(p.id) {
            it.copy(
                conversations = it.conversations.filterNot { c -> c.id == id },
                activeConversationId = if (it.activeConversationId == id) null else it.activeConversationId
            )
        }
    }

    fun clearConversations() {
        val p = _current.value ?: return
        edit(p.id) { it.copy(conversations = emptyList(), activeConversationId = null) }
    }

    /** 聊天图片落到项目媒体目录，会话里只存文件名。 */
    suspend fun importChatAttachment(uri: Uri): ChatAttachment? {
        val p = _current.value ?: return null
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        val ext = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("gif") -> "gif"
            else -> "jpg"
        }
        val file = store.copyMediaFromUri(p.id, uri, context, ext)
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        return ChatAttachment(file.name, mime, opts.outWidth, opts.outHeight)
    }

    /** 读取文档文件名用于输入区占位展示。 */
    fun documentDisplayName(uri: Uri): String = DocumentParser.inspect(context, uri).displayName

    /** 选中文档时只复制原文件并登记为待解析，真正的解析放在 Agent 执行链路里。 */
    suspend fun importDocumentDraft(uri: Uri): ChatAttachment? {
        val p = _current.value ?: return null
        val meta = DocumentParser.inspect(context, uri)
        DocumentParser.ensureSupported(meta)
        val rawName = "raw-${UUID.randomUUID().toString().take(8)}.${meta.ext}"
        val target = File(store.mediaDir(p.id), rawName)
        withContext(Dispatchers.IO) {
            DocumentParser.copyToFile(context, uri, target)
        }
        return ChatAttachment(
            mediaName = "",
            mime = meta.mime,
            kind = "document",
            fileName = meta.displayName,
            state = ChatAttachment.STATE_PENDING,
            rawName = rawName
        )
    }

    /** Agent 执行链路中解析待处理文档（PDF / DOCX / MD / TXT），保存解析后的 Markdown 文本并清理原文件。 */
    suspend fun parseDocumentAttachment(projectId: String, att: ChatAttachment): ChatAttachment {
        if (!att.isDocument || att.state == ChatAttachment.STATE_READY) return att
        val rawName = att.rawName
        val rawFile = store.mediaFile(projectId, rawName)?.takeIf { it.exists() }
            ?: throw IllegalStateException("原始文件不存在，请重新上传")
        val ext = rawName.substringAfterLast('.', "").lowercase()
            .ifBlank { att.fileName.substringAfterLast('.', "").lowercase() }
        val meta = DocumentParser.FileMeta(
            displayName = att.fileName.ifBlank { "未命名文档" },
            mime = att.mime,
            ext = ext
        )
        val parsed = DocumentParser.parse(context, Uri.fromFile(rawFile), settingsStore.value, meta)
        val mediaName = "${UUID.randomUUID().toString().take(8)}.md"
        store.saveMedia(projectId, mediaName, parsed.text.toByteArray(Charsets.UTF_8))
        runCatching { rawFile.delete() }
        return att.copy(
            mediaName = mediaName,
            mime = parsed.mime,
            fileName = parsed.displayName.ifBlank { att.fileName },
            chars = parsed.text.length,
            truncated = parsed.truncated,
            state = ChatAttachment.STATE_READY,
            rawName = ""
        )
    }

    fun nodeById(id: String): CanvasNode? = _current.value?.nodes?.firstOrNull { it.id == id }

    fun addLibraryAsset(type: NodeType, file: File): CanvasNode? {
        val p = _current.value ?: return null
        val name = "${UUID.randomUUID().toString().take(8)}-${file.name}"
        val target = File(store.mediaDir(p.id), name)
        runCatching { file.copyTo(target, overwrite = true) }
        val (x, y) = nextNodePosition(p.nodes)
        val node = CanvasNode(
            type = type,
            x = x,
            y = y,
            title = file.nameWithoutExtension,
            mediaName = if (target.exists()) name else null
        )
        addNode(node)
        return node
    }

    /** 从全局资产库插入素材到当前画布；跨作品素材会复制一份到当前作品。 */
    suspend fun addAssetToCurrentCanvas(item: AssetItem): CanvasNode? {
        val p = _current.value ?: return null
        val type = item.kind.nodeType
        var mediaName: String? = null
        var mediaUrl: String? = item.mediaUrl?.takeIf { it.isNotBlank() }

        if (item.storage == "project" && item.projectId == p.id && item.fileName != null) {
            if (store.mediaFile(p.id, item.fileName)?.exists() == true) mediaName = item.fileName
        }
        if (mediaName == null && !item.fileName.isNullOrBlank()) {
            val src = item.resolveFile(store)
            if (src != null) {
                val targetName = withContext(Dispatchers.IO) {
                    val name = "${UUID.randomUUID().toString().take(8)}-${src.name}"
                    runCatching {
                        src.copyTo(File(store.mediaDir(p.id), name), overwrite = true)
                        name
                    }.getOrNull()
                }
                if (targetName != null) {
                    mediaName = targetName
                    mediaUrl = null
                }
            }
        }
        if (mediaName == null && mediaUrl.isNullOrBlank() && item.text.isBlank()) return null

        val hasMedia = mediaName != null || !mediaUrl.isNullOrBlank()
        val version = NodeAssetVersion(
            mediaName = mediaName,
            mediaUrl = mediaUrl,
            model = item.model,
            prompt = item.prompt,
            size = item.size,
            resolution = item.resolution,
            duration = item.duration,
            voice = item.voice,
            text = item.text
        )
        val (x, y) = nextNodePosition(p.nodes)
        val node = CanvasNode(
            type = type,
            x = x,
            y = y,
            title = item.name,
            prompt = if (type == NodeType.TEXT) "" else item.prompt,
            text = item.text,
            mediaName = mediaName,
            mediaUrl = mediaUrl,
            status = if (hasMedia) NodeStatus.DONE else NodeStatus.IDLE,
            statusText = if (hasMedia) "来自资产库" else "",
            model = item.model,
            size = item.size.ifBlank { "1024*1024" },
            resolution = item.resolution.ifBlank { "720P" },
            duration = item.duration.takeIf { it > 0 } ?: 5,
            voice = item.voice.ifBlank { "longanlingxin" },
            versions = if (hasMedia) listOf(version) else emptyList(),
            activeVersionId = if (hasMedia) version.id else null
        )
        addNode(node)
        if (!item.builtin) assets.touch(item.id)
        return node
    }

    /** 把当前节点的当前版本手动保存到资产库；媒体会复制一份，不依赖来源作品。 */
    fun saveNodeToLibrary(nodeId: String): Boolean {
        val p = _current.value ?: return false
        val node = p.nodes.firstOrNull { it.id == nodeId } ?: return false
        val kind = AssetKind.fromNodeType(node.type)
        if (kind == AssetKind.TEXT) {
            val text = if (node.type == NodeType.TEXT) {
                node.prompt.ifBlank { node.text }
            } else {
                node.text.ifBlank { node.activeVersion?.text.orEmpty() }
            }
            if (text.isBlank()) return false
            assets.recordCanvasText(
                p.id, p.name, node.id, node.title, text, node.model, copyToLibrary = true
            )
            return true
        }
        val version = node.activeVersion ?: node.versions.lastOrNull() ?: run {
            if (node.mediaName == null && node.mediaUrl.isNullOrBlank()) return false
            NodeAssetVersion(
                mediaName = node.mediaName,
                mediaUrl = node.mediaUrl,
                model = node.model,
                prompt = node.prompt,
                size = node.size,
                resolution = node.resolution,
                duration = node.duration,
                voice = node.voice,
                text = node.text
            )
        }
        assets.recordCanvasVersion(
            p.id, p.name, node.id, node.type, node.title, version, copyToLibrary = true
        )
        return true
    }

    suspend fun addAssetFromUri(type: NodeType, uri: Uri, ext: String): CanvasNode? {
        val p = _current.value ?: return null
        val file = store.copyMediaFromUri(p.id, uri, context, ext)
        val (x, y) = nextNodePosition(p.nodes)
        val node = CanvasNode(
            type = type,
            x = x,
            y = y,
            title = "导入素材",
            mediaName = file.name
        )
        addNode(node)
        AssetKind.fromNodeType(type)?.let { kind ->
            assets.recordProjectFile(p.id, p.name, kind, node.id, node.title, file.name)
        }
        return node
    }

    /** 把用户选择的音频/图片挂到已有节点上（例如给「转写」节点选音频）。 */
    suspend fun attachMediaToNode(nodeId: String, uri: Uri, ext: String) {
        val p = _current.value ?: return
        val file = store.copyMediaFromUri(p.id, uri, context, ext)
        updateNodeById(p.id, nodeId) {
            it.copy(mediaName = file.name, status = NodeStatus.IDLE, statusText = "", error = null)
        }
        AssetKind.fromFileName(file.name)?.let { kind ->
            assets.recordProjectFile(p.id, p.name, kind, nodeId, "导入素材", file.name)
        }
    }

    // ---------------- 节点执行 ----------------

    fun isRunning(nodeId: String): Boolean {
        val id = _current.value?.id ?: return false
        return jobs["$id:$nodeId"]?.isActive == true
    }

    fun cancelNode(nodeId: String) {
        val p = _current.value ?: return
        val key = "${p.id}:$nodeId"
        jobs.remove(key)?.cancel()
        updateNodeById(p.id, nodeId) {
            it.copy(status = NodeStatus.IDLE, statusText = "已取消")
        }
    }

    fun runNode(nodeId: String) {
        val p = _current.value ?: return
        val node = p.nodes.firstOrNull { it.id == nodeId } ?: return
        if (!node.type.isGenerator) return
        val key = "${p.id}:$nodeId"
        jobs.remove(key)?.cancel()
        updateNodeById(p.id, nodeId) {
            it.copy(status = NodeStatus.RUNNING, statusText = "准备中…", error = null)
        }
        val job = scope.launch {
            try {
                execute(p.id, nodeId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateNodeById(p.id, nodeId) { n ->
                    n.copy(
                        status = NodeStatus.ERROR,
                        statusText = "失败",
                        error = e.message ?: "执行失败"
                    )
                }
            } finally {
                jobs.remove(key)
            }
        }
        jobs[key] = job
    }

    private suspend fun execute(projectId: String, nodeId: String) {
        val project = _current.value?.takeIf { it.id == projectId }
            ?: store.load(projectId) ?: return
        val node = project.nodes.firstOrNull { it.id == nodeId } ?: return
        val settings = settingsStore.value
        val progress: (String) -> Unit = { msg ->
            updateNodeById(projectId, nodeId) { it.copy(status = NodeStatus.RUNNING, statusText = msg) }
        }
        when (node.type) {
            NodeType.IMAGE_GEN -> {
                val prompt = buildPrompt(project, node)
                if (prompt.isBlank()) throw IllegalArgumentException("请填写画面描述，或连接一个文本节点")
                val usedModel = node.model.ifBlank { settings.imageModel }
                val usedSize = node.size.ifBlank { "1024*1024" }
                val bytes = CloudAigc.generateImage(
                    settings, prompt, usedModel, usedSize, progress
                )
                val name = "img-${node.id.take(6)}-${System.currentTimeMillis()}.png"
                store.saveMedia(projectId, name, bytes)
                val version = NodeAssetVersion(
                    mediaName = name,
                    model = usedModel,
                    prompt = prompt,
                    size = usedSize
                )
                updateNodeById(projectId, nodeId) {
                    it.copy(
                        status = NodeStatus.DONE, statusText = "已完成",
                        mediaName = name, error = null,
                        versions = it.versions + version,
                        activeVersionId = version.id
                    )
                }
                assets.recordCanvasVersion(
                    projectId, project.name, nodeId, node.type, node.title, version
                )
                markCoverIfNeeded(projectId, name)
            }

            NodeType.VIDEO_GEN -> {
                val rawPrompt = buildPrompt(project, node)
                if (rawPrompt.isBlank()) throw IllegalArgumentException("请填写视频描述，或连接文本节点")
                progress("解析参考素材…")
                val prepared = prepareVideoInput(project, node, rawPrompt)
                val videoModel = node.model.ifBlank { settings.videoModel }
                val usedResolution = node.resolution.ifBlank { "720P" }
                val usedDuration = node.duration.coerceIn(2, videoMaxDuration(videoModel))
                val taskId = CloudAigc.startVideo(
                    settings,
                    videoModel,
                    prepared.first,
                    usedResolution,
                    usedDuration,
                    prepared.second,
                    progress
                )
                val deadline = System.currentTimeMillis() + 15 * 60_000
                var videoUrl: String? = null
                while (System.currentTimeMillis() < deadline) {
                    delay(3000)
                    val status = CloudAigc.queryVideo(settings, taskId)
                    if (status.state == 2) throw IllegalStateException(status.error ?: "视频任务失败")
                    if (status.state == 1) {
                        videoUrl = status.videoUrl
                        break
                    }
                    progress("${status.statusText}…")
                }
                val url = videoUrl ?: throw IllegalStateException("视频生成超时，请稍后在任务中重试")
                progress("正在下载视频…")
                val bytes = CloudAigc.download(url, 300_000)
                val name = "vid-${node.id.take(6)}-${System.currentTimeMillis()}.mp4"
                store.saveMedia(projectId, name, bytes)
                val version = NodeAssetVersion(
                    mediaName = name,
                    model = videoModel,
                    prompt = prepared.first,
                    resolution = usedResolution,
                    duration = usedDuration
                )
                updateNodeById(projectId, nodeId) {
                    it.copy(
                        status = NodeStatus.DONE, statusText = "已完成",
                        mediaName = name, error = null,
                        versions = it.versions + version,
                        activeVersionId = version.id
                    )
                }
                assets.recordCanvasVersion(
                    projectId, project.name, nodeId, node.type, node.title, version
                )
            }

            NodeType.TTS -> {
                val text = buildPrompt(project, node)
                if (text.isBlank()) throw IllegalArgumentException("请填写配音文本，或连接文本节点")
                val usedVoice = node.voice.ifBlank { "longanlingxin" }
                val usedModel = node.model.ifBlank { settings.ttsModel }
                val (bytes, ext) = CloudAigc.tts(
                    settings, text, usedVoice, usedModel, progress
                )
                val name = "tts-${node.id.take(6)}-${System.currentTimeMillis()}.$ext"
                store.saveMedia(projectId, name, bytes)
                val version = NodeAssetVersion(
                    mediaName = name,
                    model = usedModel,
                    prompt = text,
                    voice = usedVoice,
                    text = text
                )
                updateNodeById(projectId, nodeId) {
                    it.copy(
                        status = NodeStatus.DONE, statusText = "已完成",
                        mediaName = name, text = text, error = null,
                        versions = it.versions + version,
                        activeVersionId = version.id
                    )
                }
                assets.recordCanvasVersion(
                    projectId, project.name, nodeId, node.type, node.title, version
                )
            }

            NodeType.STT -> {
                progress("查找输入音频…")
                val file = findUpstreamMedia(project, node.id) { f -> isAudio(f) }
                    ?: store.mediaFile(projectId, node.mediaName)
                    ?: throw IllegalArgumentException("请连接一个音频节点，或先在节点里选择音频")
                val bytes = file.readBytes()
                val mime = mimeOf(file.name)
                val text = CloudAigc.transcribe(
                    settings, bytes, mime, file.extension,
                    node.model.ifBlank { settings.asrModel }, progress
                )
                updateNodeById(projectId, nodeId) {
                    it.copy(status = NodeStatus.DONE, statusText = "已完成", text = text, error = null)
                }
                assets.recordCanvasText(
                    projectId, project.name, nodeId, node.title, text,
                    model = node.model.ifBlank { settings.asrModel }
                )
            }

            else -> Unit
        }
    }

    private fun updateNodeById(projectId: String, nodeId: String, transform: (CanvasNode) -> CanvasNode) {
        edit(projectId) { p ->
            p.copy(nodes = p.nodes.map { if (it.id == nodeId) transform(it) else it })
        }
    }

    private fun markCoverIfNeeded(projectId: String, name: String) {
        edit(projectId) {
            if (it.coverName == null) it.copy(coverName = name) else it
        }
    }

    private fun upstream(project: Project, nodeId: String): List<CanvasNode> {
        val result = mutableListOf<CanvasNode>()
        val visited = mutableSetOf(nodeId)
        fun walk(id: String) {
            project.edges.filter { it.to == id }.forEach { e ->
                if (visited.add(e.from)) {
                    project.nodes.firstOrNull { it.id == e.from }?.let {
                        result.add(it)
                        walk(it.id)
                    }
                }
            }
        }
        walk(nodeId)
        return result
    }

    private fun buildPrompt(project: Project, node: CanvasNode): String {
        val parts = mutableListOf<String>()
        if (node.prompt.isNotBlank()) parts.add(node.prompt.trim())
        if (node.text.isNotBlank() && node.text != node.prompt) parts.add(node.text.trim())
        upstream(project, node.id).reversed().forEach { u ->
            if (u.text.isNotBlank()) parts.add(u.text.trim())
            else if (u.prompt.isNotBlank() && (u.type == NodeType.TEXT || u.type == NodeType.IMAGE_GEN || u.type == NodeType.VIDEO_GEN)) {
                parts.add(u.prompt.trim())
            }
        }
        return parts.distinct().joinToString("\n")
    }

    // ---------------- @ 参考素材 ----------------

    private data class RefAsset(
        val node: CanvasNode,
        val kind: String,   // image / video / audio
        val index: Int,
        val file: File?
    ) {
        val label: String
            get() = when (kind) {
                "image" -> "图$index"
                "video" -> "视频$index"
                else -> "音频$index"
            }
    }

    private fun mediaRefs(project: Project, nodeId: String): List<RefAsset> {
        var images = 0
        var videos = 0
        var audios = 0
        val result = mutableListOf<RefAsset>()
        upstream(project, nodeId).distinctBy { it.id }.forEach { n ->
            val file = store.mediaFile(project.id, n.mediaName)?.takeIf { it.exists() }
            val hasUrl = !n.mediaUrl.isNullOrBlank()
            if (file == null && !hasUrl) return@forEach
            when {
                n.type == NodeType.IMAGE || n.type == NodeType.IMAGE_GEN -> {
                    if (file != null && isImage(file)) {
                        images++
                        result.add(RefAsset(n, "image", images, file))
                    }
                }
                n.type == NodeType.VIDEO || n.type == NodeType.VIDEO_GEN -> {
                    videos++
                    result.add(RefAsset(n, "video", videos, file))
                }
                n.type == NodeType.AUDIO || n.type == NodeType.TTS -> {
                    if (hasUrl || (file != null && isAudio(file))) {
                        audios++
                        result.add(RefAsset(n, "audio", audios, file))
                    }
                }
            }
        }
        return result
    }

    /** 供节点编辑面板展示可插入的 @ 引用。 */
    fun referenceHints(nodeId: String): List<Pair<String, String>> {
        val p = _current.value ?: return emptyList()
        return mediaRefs(p, nodeId).map { ref ->
            "@${ref.label}" to (ref.node.title.ifBlank { ref.label })
        }
    }

    private fun prepareVideoInput(
        project: Project,
        node: CanvasNode,
        prompt: String
    ): Pair<String, List<CloudAigc.VideoMedia>> {
        val refs = mediaRefs(project, node.id)
        val tokenRegex = Regex("@([^@\\s，。；、,:;!?！？()（）\\[\\]【】]+)")
        val tokens = tokenRegex.findAll(prompt).toList()
        if (tokens.isEmpty()) {
            val firstFrame = findUpstreamMedia(project, node.id) { f -> isImage(f) }
                ?.let { file -> runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() }
                ?.let { bmp -> runCatching { CloudAigc.firstFrameDataUri(bmp) }.getOrNull() }
            return prompt to (firstFrame
                ?.let { listOf(CloudAigc.VideoMedia("first_frame", it)) }
                ?: emptyList())
        }

        val usedKinds = mutableSetOf<String>()
        val resolved = StringBuilder()
        var cursor = 0
        tokens.forEach { match ->
            resolved.append(prompt, cursor, match.range.first)
            val token = match.groupValues[1]
            val ref = resolveReference(refs, token)
                ?: throw IllegalArgumentException(
                    "找不到 @$token 对应的已连线素材。可引用：@图1 / @视频1 / @音频1，或 @节点标题"
                )
            usedKinds.add(ref.kind)
            resolved.append(ref.label)
            cursor = match.range.last + 1
        }
        resolved.append(prompt, cursor, prompt.length)

        val media = refs.filter { it.kind in usedKinds }.mapNotNull { ref ->
            when (ref.kind) {
                "image" -> {
                    val file = ref.file ?: return@mapNotNull null
                    val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return@mapNotNull null
                    val uri = CloudAigc.firstFrameDataUri(bmp)
                    CloudAigc.VideoMedia("reference_image", uri)
                }
                "video" -> {
                    val url = ref.node.mediaUrl?.takeIf { it.startsWith("http") }
                        ?: throw IllegalArgumentException(
                            "@${ref.label} 是本地视频。参考视频需要公网 URL，请给节点填一个可访问的视频链接，或改用首帧图片。"
                        )
                    CloudAigc.VideoMedia("reference_video", url)
                }
                else -> {
                    val url = ref.node.mediaUrl?.takeIf { it.startsWith("http") }
                    if (url != null) {
                        CloudAigc.VideoMedia("reference_audio", url)
                    } else {
                        val file = ref.file ?: return@mapNotNull null
                        CloudAigc.VideoMedia(
                            "reference_audio",
                            CloudAigc.audioDataUri(file.readBytes(), mimeOf(file.name))
                        )
                    }
                }
            }
        }
        return resolved.toString() to media
    }

    private fun resolveReference(refs: List<RefAsset>, raw: String): RefAsset? {
        val token = raw.trim()
        val m = Regex("^(图片|图|视频|音频|image|video|audio)\\s*(\\d+)$", RegexOption.IGNORE_CASE)
            .find(token)
        if (m != null) {
            val kind = when (m.groupValues[1].lowercase()) {
                "视频", "video" -> "video"
                "音频", "audio" -> "audio"
                else -> "image"
            }
            val idx = m.groupValues[2].toIntOrNull() ?: return null
            return refs.firstOrNull { it.kind == kind && it.index == idx }
        }
        return refs.firstOrNull {
            it.node.title.equals(token, ignoreCase = true) ||
                it.node.title.startsWith(token) ||
                it.label == token
        }
    }

    private fun findUpstreamMedia(project: Project, nodeId: String, filter: (File) -> Boolean): File? {
        return upstream(project, nodeId).firstNotNullOfOrNull { u ->
            val f = store.mediaFile(project.id, u.mediaName) ?: return@firstNotNullOfOrNull null
            if (f.exists() && filter(f)) f else null
        }
    }

    private fun isImage(f: File): Boolean =
        f.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp")

    private fun isAudio(f: File): Boolean =
        f.extension.lowercase() in setOf("wav", "mp3", "m4a", "aac", "ogg", "flac", "amr")

    /** 新节点优先落在左侧两列的空位，摆满后再往下排，保证插入后容易在画布里看到。 */
    private fun nextNodePosition(nodes: List<CanvasNode>): Pair<Float, Float> {
        for (row in 0 until 12) {
            for (col in 0 until 2) {
                val x = 80f + col * 260f
                val y = 120f + row * 320f
                val occupied = nodes.any {
                    kotlin.math.abs(it.x - x) < 180f && kotlin.math.abs(it.y - y) < 260f
                }
                if (!occupied) return x to y
            }
        }
        val maxY = nodes.maxOfOrNull { it.y } ?: 0f
        return 80f to maxY + 340f
    }

    private fun mimeOf(name: String): String = when (name.substringAfterLast('.').lowercase()) {
        "wav" -> "audio/wav"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "ogg" -> "audio/ogg"
        "flac" -> "audio/flac"
        "amr" -> "audio/amr"
        "mp4" -> "video/mp4"
        else -> "audio/mpeg"
    }

    // ---------------- 模板 ----------------

    private fun buildTemplate(name: String, template: String): Project {
        val nodes = mutableListOf<CanvasNode>()
        val edges = mutableListOf<CanvasEdge>()
        fun add(text: CanvasNode): String {
            nodes.add(text)
            return text.id
        }
        when (template) {
            "storyboard" -> {
                val script = add(
                    CanvasNode(
                        type = NodeType.TEXT,
                        x = 60f, y = 120f, title = "一句话梗概",
                        prompt = "雨夜，天台，女孩捡到一部还在响的旧手机。",
                        text = ""
                    )
                )
                val img = add(
                    CanvasNode(
                        type = NodeType.IMAGE_GEN,
                        x = 340f, y = 120f, title = "镜头一 · 电影感画面",
                        prompt = "电影感竖屏画面，雨夜天台，霓虹反光，女孩握着亮起的旧手机，浅景深，35mm 胶片质感"
                    )
                )
                val vid = add(
                    CanvasNode(
                        type = NodeType.VIDEO_GEN,
                        x = 620f, y = 120f, title = "镜头一 · 动起来",
                        prompt = "镜头缓慢推进，雨滴下落，手机屏幕闪烁，女孩抬头"
                    )
                )
                edges.add(CanvasEdge(from = script, to = img))
                edges.add(CanvasEdge(from = img, to = vid))
            }
            "character" -> {
                val brief = add(
                    CanvasNode(
                        type = NodeType.TEXT,
                        x = 60f, y = 120f, title = "角色设定",
                        prompt = "地下乐团主唱，20 岁，短发，银色耳骨夹，黑色皮衣"
                    )
                )
                val img = add(
                    CanvasNode(
                        type = NodeType.IMAGE_GEN,
                        x = 340f, y = 120f, title = "角色三视图",
                        prompt = "角色三视图：正面、侧面、背面，全身，统一纯灰背景，电影感打光，高度一致的角色设计，竖版"
                    )
                )
                edges.add(CanvasEdge(from = brief, to = img))
            }
            "talking" -> {
                val script = add(
                    CanvasNode(
                        type = NodeType.TEXT,
                        x = 60f, y = 120f, title = "口播文案",
                        prompt = "大家好，今天用三十秒讲清楚，为什么手机画布会成为 AI 短剧的新入口。"
                    )
                )
                val tts = add(
                    CanvasNode(
                        type = NodeType.TTS,
                        x = 340f, y = 120f, title = "配音",
                        prompt = "",
                        voice = "Cherry"
                    )
                )
                edges.add(CanvasEdge(from = script, to = tts))
            }
            else -> Unit
        }
        return Project(name = name, nodes = nodes, edges = edges)
    }
}
