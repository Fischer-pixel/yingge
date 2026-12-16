package com.yingge.frame.agent

import android.net.Uri
import com.yingge.frame.data.ChatAttachment
import com.yingge.frame.data.ChatMessage
import com.yingge.frame.data.Conversation
import com.yingge.frame.data.NodeStatus
import com.yingge.frame.data.NodeType
import com.yingge.frame.data.ProjectRepository
import com.yingge.frame.data.SettingsStore
import com.yingge.frame.data.SkillStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Agent 会话与运行状态挂在应用级：离开 Agent 页面后编排继续在后台执行。
 * 用户消息发出即落盘并清空输入区；文档解析作为执行链路第一步，解析完成后再调用模型。
 */
class AgentSession(
    private val repo: ProjectRepository,
    private val settingsStore: SettingsStore,
    private val skillStore: SkillStore,
    private val deviceEnvironment: DeviceEnvironment,
    private val scope: CoroutineScope
) {
    private val engine = AgentEngine(repo, settingsStore, skillStore, deviceEnvironment)

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    /** 当前编排所属作品；被 create_canvas 切换后会跟着更新。 */
    private val _runProjectId = MutableStateFlow<String?>(null)
    val runProjectId: StateFlow<String?> = _runProjectId.asStateFlow()

    private val _skillId = MutableStateFlow<String?>(null)
    val skillId: StateFlow<String?> = _skillId.asStateFlow()

    private val _attachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val attachments: StateFlow<List<ChatAttachment>> = _attachments.asStateFlow()

    data class ImportingDoc(val id: String, val name: String)

    /** 正在把选中文档复制到本地项目目录（仅本地复制，发送前不做云端解析）。 */
    private val _importingDocs = MutableStateFlow<List<ImportingDoc>>(emptyList())
    val importingDocs: StateFlow<List<ImportingDoc>> = _importingDocs.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** 本轮正在执行的工具调用与文档解析步骤，用于后台运行期间实时展示。 */
    private val _liveTools = MutableStateFlow<List<ChatMessage>>(emptyList())
    val liveTools: StateFlow<List<ChatMessage>> = _liveTools.asStateFlow()

    /** 执行链路当前正在做的事（如解析文档），展示在思考状态行。 */
    private val _liveNote = MutableStateFlow<String?>(null)
    val liveNote: StateFlow<String?> = _liveNote.asStateFlow()

    /** 正在编辑上一条用户消息：发送后替换原来的那一轮。 */
    private val _editingLast = MutableStateFlow(false)
    val editingLast: StateFlow<Boolean> = _editingLast.asStateFlow()

    private val _editText = MutableStateFlow<String?>(null)
    val editText: StateFlow<String?> = _editText.asStateFlow()

    private enum class TurnMode { AppendTail, ReplaceLast }

    private var job: Job? = null
    private var turnSeq = 0
    private var attachEpoch = 0

    fun selectSkill(id: String?) {
        _skillId.value = id
    }

    fun attachImage(uri: Uri) {
        val epoch = attachEpoch
        scope.launch {
            runCatching { repo.importChatAttachment(uri) }
                .onSuccess { att ->
                    if (att != null && epoch == attachEpoch) {
                        _attachments.value = _attachments.value + att
                        _error.value = null
                    }
                }
                .onFailure { if (epoch == attachEpoch) _error.value = "图片导入失败：${it.message}" }
        }
    }

    /** 选中文档：只复制原文件并立即挂到输入区，发送后在 Agent 执行链路里解析。 */
    fun attachDocument(uri: Uri) {
        val epoch = attachEpoch
        scope.launch {
            val label = runCatching { repo.documentDisplayName(uri) }.getOrNull()
                .orEmpty().ifBlank { "文档" }
            if (epoch != attachEpoch) return@launch
            val pid = UUID.randomUUID().toString()
            _importingDocs.value = _importingDocs.value + ImportingDoc(pid, label)
            try {
                val att = repo.importDocumentDraft(uri)
                if (att != null && epoch == attachEpoch) {
                    _attachments.value = _attachments.value + att
                    _error.value = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (epoch == attachEpoch) {
                    _error.value = "文档添加失败：${e.message ?: "未知错误"}"
                }
            } finally {
                _importingDocs.value = _importingDocs.value.filterNot { it.id == pid }
            }
        }
    }

    fun removeAttachment(key: String) {
        _attachments.value = _attachments.value.filterNot {
            it.identity == key || it.mediaName == key || it.rawName == key
        }
    }

    fun dismissError() {
        _error.value = null
    }

    fun consumeEditText() {
        _editText.value = null
    }

    fun send(text: String) {
        val prompt = text.trim()
        val files = _attachments.value
        if ((prompt.isEmpty() && files.isEmpty()) || _running.value) return
        if (_importingDocs.value.isNotEmpty()) return
        val effectivePrompt = if (prompt.isEmpty() && files.any { it.isDocument }) {
            "请阅读并解析这份文档，概括主要内容。"
        } else prompt
        val project = repo.current.value ?: return
        val messages = project.messages
        val lastUserIndex = messages.indexOfLast { it.role == "user" }
        val replaceLast = _editingLast.value && lastUserIndex >= 0
        // 编辑上一条时，把原来的那一轮从上下文里去掉，再发送新的内容。
        val history = if (replaceLast) messages.take(lastUserIndex) else messages
        val compact = compactionFor(project.activeConversation, history)
        val userMessage = ChatMessage(
            role = "user",
            content = effectivePrompt,
            attachments = files,
            modelContent = ContextAssembler.userEnvelope(
                effectivePrompt,
                ContextAssembler.environmentContext(project, deviceEnvironment.timeContext())
            )
        )
        val createdConversation = !replaceLast && project.activeConversation == null
        if (repo.persistUserMessage(project.id, userMessage, replaceLast) == null) return

        // 发送即清空输入区，消息已落盘并出现在对话流里，不再等待 Agent 返回。
        attachEpoch++
        _importingDocs.value = emptyList()
        _attachments.value = emptyList()
        _editingLast.value = false
        _editText.value = null
        _error.value = null
        launchTurn(
            projectId = project.id,
            priorMessages = history,
            compactionSummary = compact.first,
            compactedThroughId = compact.second,
            mode = TurnMode.AppendTail,
            userMessage = userMessage,
            skillId = _skillId.value,
            dropSourceConversationOnSwitch = createdConversation
        )
    }

    /** 重新生成最近一条助手回复，替换最后的一轮问答。 */
    fun regenerate() {
        if (_running.value) return
        val project = repo.current.value ?: return
        val messages = project.messages
        val lastUserIndex = messages.indexOfLast { it.role == "user" }
        if (lastUserIndex < 0) return
        val lastUser = messages[lastUserIndex]
        val history = messages.take(lastUserIndex)
        val compact = compactionFor(project.activeConversation, history)
        _error.value = null
        val userMessage = lastUser.copy(
            modelContent = ContextAssembler.userEnvelope(
                lastUser.content,
                ContextAssembler.environmentContext(project, deviceEnvironment.timeContext())
            )
        )
        launchTurn(
            projectId = project.id,
            priorMessages = history,
            compactionSummary = compact.first,
            compactedThroughId = compact.second,
            mode = TurnMode.ReplaceLast,
            userMessage = userMessage,
            skillId = _skillId.value
        )
    }

    /** 若压缩检查点已被编辑/重生成移除，则丢弃失效摘要，避免引用不存在的边界。 */
    private fun compactionFor(
        conversation: Conversation?,
        history: List<ChatMessage>
    ): Pair<String, String?> {
        val summary = conversation?.compactionSummary.orEmpty()
        val through = conversation?.compactedThroughId
        if (summary.isBlank() || through.isNullOrBlank()) return "" to null
        return if (history.any { it.id == through }) summary to through else "" to null
    }

    /** 进入编辑上一条：把文案与附件放回输入区，发送后替换原问答。 */
    fun beginEditLast() {
        if (_running.value) return
        val lastUser = repo.current.value?.messages?.lastOrNull { it.role == "user" } ?: return
        _editingLast.value = true
        _attachments.value = lastUser.attachments.map { att ->
            if (att.isDocument && att.state != ChatAttachment.STATE_READY) {
                att.copy(state = ChatAttachment.STATE_PENDING)
            } else att
        }
        _editText.value = lastUser.content
        _error.value = null
    }

    fun cancelEditLast() {
        if (_running.value) return
        _editingLast.value = false
        _editText.value = null
        _attachments.value = emptyList()
    }

    private fun launchTurn(
        projectId: String,
        priorMessages: List<ChatMessage>,
        compactionSummary: String,
        compactedThroughId: String?,
        mode: TurnMode,
        userMessage: ChatMessage,
        skillId: String?,
        dropSourceConversationOnSwitch: Boolean = false
    ) {
        _running.value = true
        _runProjectId.value = projectId
        _error.value = null
        _liveTools.value = emptyList()
        _liveNote.value = null
        val startedAt = System.currentTimeMillis()
        val turn = ++turnSeq
        job = scope.launch {
            val liveEvents = mutableListOf<ChatMessage>()
            fun emitLive(msg: ChatMessage) {
                liveEvents.add(msg)
                _liveTools.value = liveEvents.toList()
            }
            val docTools = mutableListOf<ChatMessage>()
            var currentUser = userMessage
            try {
                // 执行链路第一步：解析本轮携带的文档（本地解析 / 云端 PDF 理解）
                val (preparedUser, parsedTools) = prepareDocuments(projectId, userMessage) { msg ->
                    docTools.add(msg)
                    emitLive(msg)
                }
                currentUser = preparedUser
                docTools.clear()
                docTools.addAll(parsedTools)
                _liveNote.value = null

                val skill = skillId?.let { id ->
                    skillStore.byId(id)?.takeIf { it.installed }
                }
                val result = engine.run(
                    projectId = projectId,
                    priorMessages = priorMessages,
                    compactionSummary = compactionSummary,
                    compactedThroughId = compactedThroughId,
                    userMessage = currentUser,
                    skill = skill
                ) { event ->
                    emitLive(
                        ChatMessage(
                            role = "tool",
                            content = event.summary,
                            toolName = event.name,
                            toolState = if (event.ok) "done" else "error"
                        )
                    )
                    if (event.projectId != null) _runProjectId.value = event.projectId
                }
                val targetProjectId = result.projectId
                val effectiveUser = currentUser
                if (mode == TurnMode.ReplaceLast) {
                    val ordered = result.turnMessages.toMutableList()
                    val userIdx = ordered.indexOfFirst { it.id == effectiveUser.id }
                    if (userIdx >= 0) ordered.addAll(userIdx + 1, docTools) else ordered.addAll(0, docTools)
                    repo.replaceLastExchange(
                        targetProjectId,
                        ordered,
                        result.compactionSummary,
                        result.compactedThroughId
                    )
                } else {
                    if (targetProjectId != projectId) {
                        repo.copyAttachmentsToProject(projectId, targetProjectId, effectiveUser.attachments)
                        repo.revertPersistedUser(projectId, effectiveUser.id, dropSourceConversationOnSwitch)
                    }
                    val engineTail = result.turnMessages.filterNot { it.id == effectiveUser.id }
                    val tail = engineTail.filter { it.role == "skill" } +
                        docTools +
                        engineTail.filterNot { it.role == "skill" }
                    repo.appendTurnTail(
                        targetProjectId,
                        tail,
                        result.compactionSummary,
                        result.compactedThroughId
                    )
                }
                _editingLast.value = false
                _liveTools.value = emptyList()
                _liveNote.value = null
                autoRunPendingNodes(targetProjectId, startedAt)
            } catch (e: CancellationException) {
                _liveNote.value = null
                throw e
            } catch (e: Exception) {
                _editingLast.value = false
                _liveTools.value = emptyList()
                _liveNote.value = null
                persistFailure(
                    sourceProjectId = projectId,
                    currentUser = currentUser,
                    docTools = docTools,
                    mode = mode,
                    dropSourceConversationOnSwitch = dropSourceConversationOnSwitch,
                    fallbackSummary = compactionSummary,
                    fallbackThrough = compactedThroughId,
                    error = e
                )
            } finally {
                if (turn == turnSeq) {
                    _running.value = false
                    _runProjectId.value = null
                    job = null
                    _liveNote.value = null
                }
            }
        }
    }

    /**
     * 失败也写进会话：保留已完成步骤与报错消息，用户可发「请继续」接着做；
     * 重新编辑上一条时会把这一轮（含失败轨迹）整体替换掉。
     */
    private suspend fun persistFailure(
        sourceProjectId: String,
        currentUser: ChatMessage,
        docTools: List<ChatMessage>,
        mode: TurnMode,
        dropSourceConversationOnSwitch: Boolean,
        fallbackSummary: String,
        fallbackThrough: String?,
        error: Exception
    ) {
        val runError = error as? AgentRunException
        val targetProjectId = runError?.projectId ?: sourceProjectId
        val summary = runError?.compactionSummary ?: fallbackSummary
        val through = runError?.compactedThroughId ?: fallbackThrough
        val partialTurn = runError?.partialTurnMessages.orEmpty()
        val detail = error.message?.trim().orEmpty().ifBlank { "未知错误" }
        val errorMessage = ChatMessage(
            role = "assistant",
            content = "⚠️ 执行失败：$detail\n\n可以发送「请继续」从当前进度接着执行，或点击上一条消息的重新编辑。",
            toolState = "error"
        )
        if (mode == TurnMode.ReplaceLast) {
            val persistedUser = repo.findMessage(targetProjectId, currentUser.id) ?: currentUser
            val ordered = partialTurn.toMutableList()
            if (ordered.none { it.id == persistedUser.id }) ordered.add(persistedUser)
            val userIdx = ordered.indexOfFirst { it.id == persistedUser.id }
            if (userIdx >= 0) ordered.addAll(userIdx + 1, docTools) else ordered.addAll(0, docTools)
            ordered.add(errorMessage)
            repo.replaceLastExchange(targetProjectId, ordered, summary, through)
        } else {
            if (targetProjectId != sourceProjectId) {
                repo.copyAttachmentsToProject(sourceProjectId, targetProjectId, currentUser.attachments)
                repo.revertPersistedUser(sourceProjectId, currentUser.id, dropSourceConversationOnSwitch)
            }
            val engineTail = partialTurn.filterNot { it.id == currentUser.id }
            val tail = engineTail.filter { it.role == "skill" } +
                docTools +
                engineTail.filterNot { it.role == "skill" } +
                errorMessage
            repo.appendTurnTail(targetProjectId, tail, summary, through)
        }
        if (repo.findMessage(targetProjectId, errorMessage.id) == null) {
            _error.value = errorMessage.content
        }
    }

    /** 解析本轮用户消息里尚未解析的文档，并把解析结果写回已落盘的用户消息。 */
    private suspend fun prepareDocuments(
        projectId: String,
        message: ChatMessage,
        onTool: (ChatMessage) -> Unit
    ): Pair<ChatMessage, List<ChatMessage>> {
        if (message.attachments.none { it.isDocument && it.state != ChatAttachment.STATE_READY }) {
            return message to emptyList()
        }
        val attachments = message.attachments.toMutableList()
        val toolMessages = mutableListOf<ChatMessage>()
        for (i in attachments.indices) {
            val att = attachments[i]
            if (!att.isDocument || att.state == ChatAttachment.STATE_READY) continue
            val label = att.fileName.ifBlank { "未命名文档" }
            _liveNote.value = "正在解析文档：$label…"
            val updated = try {
                repo.parseDocumentAttachment(projectId, att)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                attachments[i] = att.copy(state = ChatAttachment.STATE_ERROR)
                repo.updateMessageAttachments(projectId, message.id, attachments.toList())
                _liveNote.value = null
                throw IllegalStateException("文档解析失败（$label）：${e.message ?: "未知错误"}")
            }
            attachments[i] = updated
            repo.updateMessageAttachments(projectId, message.id, attachments.toList())
            val toolMsg = ChatMessage(
                role = "tool",
                content = buildString {
                    append("已读取 ${updated.fileName.ifBlank { "文档" }}")
                    if (updated.chars > 0) {
                        append("（${updated.chars} 字${if (updated.truncated) "，已截断" else ""}）")
                    }
                },
                toolName = "parse_document",
                toolState = "done"
            )
            toolMessages.add(toolMsg)
            onTool(toolMsg)
        }
        _liveNote.value = null
        return message.copy(attachments = attachments.toList()) to toolMessages
    }

    /** Agent 本轮创建、带提示词但还没运行的节点，补一刀让画布真的动起来。 */
    private fun autoRunPendingNodes(projectId: String, since: Long) {
        val p = repo.current.value?.takeIf { it.id == projectId } ?: return
        p.nodes.filter {
            it.createdAt >= since &&
                it.type in setOf(NodeType.IMAGE_GEN, NodeType.VIDEO_GEN, NodeType.TTS, NodeType.STT) &&
                it.status == NodeStatus.IDLE &&
                (it.prompt.isNotBlank() || it.mediaName != null)
        }.forEach { repo.runNode(it.id) }
    }

    fun stop() {
        turnSeq++
        job?.cancel()
        job = null
        _running.value = false
        _runProjectId.value = null
        _editingLast.value = false
        _liveTools.value = emptyList()
        _liveNote.value = null
        val msg = ChatMessage(role = "assistant", content = "已停止本次编排。画布上已开始的任务可以在节点上单独停止。")
        val current = repo.current.value
        if (current != null && current.activeConversation != null) {
            repo.appendMessage(current.id, msg)
        } else {
            _error.value = msg.content
        }
    }

    private fun resetComposer() {
        attachEpoch++
        _importingDocs.value = emptyList()
        _attachments.value = emptyList()
        _error.value = null
        _editingLast.value = false
        _editText.value = null
        _liveTools.value = emptyList()
        _liveNote.value = null
    }

    fun newConversation() {
        if (_running.value) return
        resetComposer()
        repo.setActiveConversation(null)
    }

    fun selectConversation(id: String) {
        if (_running.value) return
        resetComposer()
        repo.setActiveConversation(id)
    }

    fun deleteConversation(id: String) {
        if (_running.value && repo.current.value?.activeConversationId == id) return
        repo.deleteConversation(id)
    }

    fun deleteCurrentConversation() {
        if (_running.value) return
        repo.current.value?.activeConversationId?.let { id ->
            repo.deleteConversation(id)
        }
        resetComposer()
    }

    fun clearAllConversations() {
        if (_running.value) return
        repo.clearConversations()
        resetComposer()
    }
}
