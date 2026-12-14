package com.yingge.frame.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.yingge.frame.cloud.CloudAigc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * 当前作品状态与节点执行。所有节点/边/素材都落本地，云端只做推理。
 */
class ProjectRepository(
    private val context: Context,
    private val store: ProjectStore,
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope
) {

    private val _projects = MutableStateFlow<List<Project>>(emptyList())
    val projects: StateFlow<List<Project>> = _projects.asStateFlow()

    private val _current = MutableStateFlow<Project?>(null)
    val current: StateFlow<Project?> = _current.asStateFlow()

    private val jobs = mutableMapOf<String, Job>()
    private var saveJob: Job? = null

    init {
        scope.launch { _projects.value = store.listProjects() }
    }

    fun mediaFile(projectId: String, name: String?): File? = store.mediaFile(projectId, name)

    // ---------------- 作品 ----------------

    suspend fun refreshProjects() {
        val list = store.listProjects()
        _projects.value = list
        val cur = _current.value
        if (cur != null) {
            list.firstOrNull { it.id == cur.id }?.let { _current.value = it }
        }
    }

    suspend fun createProject(name: String, template: String = "blank"): Project {
        val t = buildTemplate(name, template)
        store.save(t)
        _projects.value = (listOf(t) + _projects.value).sortedByDescending { it.updatedAt }
        _current.value = t
        return t
    }

    suspend fun openProject(id: String) {
        val p = store.load(id) ?: _projects.value.firstOrNull { it.id == id } ?: return
        // 上次进程被杀时残留的「运行中」状态没有任务在跑，打开时复位
        val clean = p.copy(nodes = p.nodes.map {
            if (it.status == NodeStatus.RUNNING) it.copy(status = NodeStatus.IDLE, statusText = "已中断") else it
        })
        _current.value = clean
    }

    fun closeProject() {
        _current.value = null
    }

    suspend fun renameProject(id: String, name: String) {
        edit(id) { it.copy(name = name.ifBlank { it.name }) }
        saveNow()
    }

    suspend fun deleteProject(id: String) {
        jobs.keys.filter { it.startsWith("$id:") }.forEach { jobs.remove(it)?.cancel() }
        store.delete(id)
        _projects.value = _projects.value.filterNot { it.id == id }
        if (_current.value?.id == id) _current.value = null
    }

    suspend fun duplicateProject(id: String) {
        val src = _projects.value.firstOrNull { it.id == id } ?: return
        val newId = UUID.randomUUID().toString()
        val srcDir = store.mediaDir(src.id)
        val dstDir = store.mediaDir(newId)
        val nodes = src.nodes.map { n ->
            val copied = n.mediaName?.let { name ->
                val f = File(srcDir, name)
                if (f.exists()) {
                    f.copyTo(File(dstDir, name), overwrite = true)
                    name
                } else null
            }
            n.copy(
                mediaName = copied,
                status = if (n.status == NodeStatus.RUNNING) NodeStatus.DONE else n.status
            )
        }
        val p = src.copy(
            id = newId,
            name = src.name + " 副本",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            nodes = nodes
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
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(350)
            store.save(p)
        }
    }

    suspend fun saveNow() {
        saveJob?.cancel()
        _current.value?.let { store.save(it) }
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

    fun addMessage(message: ChatMessage) {
        val p = _current.value ?: return
        edit(p.id) { it.copy(messages = it.messages + message) }
    }

    fun updateMessage(id: String, transform: (ChatMessage) -> ChatMessage) {
        val p = _current.value ?: return
        edit(p.id) { proj ->
            proj.copy(messages = proj.messages.map { if (it.id == id) transform(it) else it })
        }
    }

    fun clearMessages() {
        val p = _current.value ?: return
        edit(p.id) { it.copy(messages = emptyList()) }
    }

    fun nodeById(id: String): CanvasNode? = _current.value?.nodes?.firstOrNull { it.id == id }

    fun addLibraryAsset(type: NodeType, file: File): CanvasNode? {
        val p = _current.value ?: return null
        val name = "${UUID.randomUUID().toString().take(8)}-${file.name}"
        val target = File(store.mediaDir(p.id), name)
        runCatching { file.copyTo(target, overwrite = true) }
        val node = CanvasNode(
            type = type,
            x = 80f + (p.nodes.size % 3) * 260f,
            y = 120f + (p.nodes.size / 3) * 200f,
            title = file.nameWithoutExtension,
            mediaName = if (target.exists()) name else null
        )
        addNode(node)
        return node
    }

    suspend fun addAssetFromUri(type: NodeType, uri: Uri, ext: String): CanvasNode? {
        val p = _current.value ?: return null
        val file = store.copyMediaFromUri(p.id, uri, context, ext)
        val node = CanvasNode(
            type = type,
            x = 80f + (p.nodes.size % 3) * 260f,
            y = 120f + (p.nodes.size / 3) * 200f,
            title = "导入素材",
            mediaName = file.name
        )
        addNode(node)
        return node
    }

    /** 把用户选择的音频/图片挂到已有节点上（例如给「转写」节点选音频）。 */
    suspend fun attachMediaToNode(nodeId: String, uri: Uri, ext: String) {
        val p = _current.value ?: return
        val file = store.copyMediaFromUri(p.id, uri, context, ext)
        updateNodeById(p.id, nodeId) {
            it.copy(mediaName = file.name, status = NodeStatus.IDLE, statusText = "", error = null)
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
                val bytes = CloudAigc.generateImage(
                    settings, prompt,
                    node.model.ifBlank { settings.imageModel },
                    node.size.ifBlank { "1024*1024" },
                    progress
                )
                val name = "img-${node.id.take(6)}-${System.currentTimeMillis()}.png"
                store.saveMedia(projectId, name, bytes)
                updateNodeById(projectId, nodeId) {
                    it.copy(status = NodeStatus.DONE, statusText = "已完成", mediaName = name, error = null)
                }
                markCoverIfNeeded(projectId, name)
            }

            NodeType.VIDEO_GEN -> {
                val prompt = buildPrompt(project, node)
                if (prompt.isBlank()) throw IllegalArgumentException("请填写视频描述，或连接文本节点")
                progress("准备首帧…")
                val firstFrame = findUpstreamMedia(project, node.id) { f -> isImage(f) }
                    ?.let { file -> runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() }
                    ?.let { bmp -> runCatching { CloudAigc.firstFrameDataUri(bmp) }.getOrNull() }
                val taskId = CloudAigc.startVideo(
                    settings,
                    node.model.ifBlank { settings.videoModel },
                    prompt,
                    node.resolution.ifBlank { "720P" },
                    node.duration.coerceAtLeast(2),
                    firstFrame,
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
                updateNodeById(projectId, nodeId) {
                    it.copy(status = NodeStatus.DONE, statusText = "已完成", mediaName = name, error = null)
                }
            }

            NodeType.TTS -> {
                val text = buildPrompt(project, node)
                if (text.isBlank()) throw IllegalArgumentException("请填写配音文本，或连接文本节点")
                val (bytes, ext) = CloudAigc.tts(
                    settings, text, node.voice.ifBlank { "longanlingxin" },
                    node.model.ifBlank { settings.ttsModel }, progress
                )
                val name = "tts-${node.id.take(6)}-${System.currentTimeMillis()}.$ext"
                store.saveMedia(projectId, name, bytes)
                updateNodeById(projectId, nodeId) {
                    it.copy(
                        status = NodeStatus.DONE, statusText = "已完成",
                        mediaName = name, text = text, error = null
                    )
                }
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
