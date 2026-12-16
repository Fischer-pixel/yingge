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
 * Agent 会话与运行状态挂在应用级：离开 Agent 页面后编排继续在后台执行，
 * 再进入页面能看到进行中的用户消息、实时工具调用与最终结果。
 */
class AgentSession(
    private val repo: ProjectRepository,
    private val settingsStore: SettingsStore,
    private val skillStore: SkillStore,
    private val deviceEnvironment: DeviceEnvironment,
    private val scope: CoroutineScope
) {
    private val engine = AgentEngine(repo, settingsStore, skillStore)

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    /** 当前编排所属作品；被 create_canvas 切换后会跟着更新。 */
    private val _runProjectId = MutableStateFlow<String?>(null)
    val runProjectId: StateFlow<String?> = _runProjectId.asStateFlow()

    private val _skillId = MutableStateFlow<String?>(null)
    val skillId: StateFlow<String?> = _skillId.asStateFlow()

    private val _attachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val attachments: StateFlow<List<ChatAttachment>> = _attachments.asStateFlow()

    data class ParsingDoc(val id: String, val name: String)

    /** 正在解析（主要是 PDF 云端解析）的文档，解析完成前不可发送。 */
    private val _parsingDocs = MutableStateFlow<List<ParsingDoc>>(emptyList())
    val parsingDocs: StateFlow<List<ParsingDoc>> = _parsingDocs.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** 正在发送的用户消息：立即显示在对话里，但成功前不落盘。 */
    private val _pendingUser = MutableStateFlow<ChatMessage?>(null)
    val pendingUser: StateFlow<ChatMessage?> = _pendingUser.asStateFlow()

    /** 本轮正在执行的工具调用，用于后台运行期间实时展示。 */
    private val _liveTools = MutableStateFlow<List<ChatMessage>>(emptyList())
    val liveTools: StateFlow<List<ChatMessage>> = _liveTools.asStateFlow()

    /** 正在编辑上一条用户消息：发送成功后替换原来的那一轮。 */
    private val _editingLast = MutableStateFlow(false)
    val editingLast: StateFlow<Boolean> = _editingLast.asStateFlow()

    private val _editText = MutableStateFlow<String?>(null)
    val editText: StateFlow<String?> = _editText.asStateFlow()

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

    /** 上传并解析文档（PDF / DOCX / MD / TXT）；PDF 需要联网调用百炼解析。 */
    fun attachDocument(uri: Uri) {
        val epoch = attachEpoch
        scope.launch {
            val label = runCatching { repo.documentDisplayName(uri) }.getOrNull()
                .orEmpty().ifBlank { "文档" }
            if (epoch != attachEpoch) return@launch
            val pid = UUID.randomUUID().toString()
            _parsingDocs.value = _parsingDocs.value + ParsingDoc(pid, label)
            try {
                val att = repo.importDocumentAttachment(uri)
                if (att != null && epoch == attachEpoch) {
                    _attachments.value = _attachments.value + att
                    _error.value = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (epoch == attachEpoch) {
                    _error.value = "文档解析失败：${e.message ?: "未知错误"}"
                }
            } finally {
                _parsingDocs.value = _parsingDocs.value.filterNot { it.id == pid }
            }
        }
    }

    fun removeAttachment(mediaName: String) {
        _attachments.value = _attachments.value.filterNot { it.mediaName == mediaName }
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
        if (_parsingDocs.value.isNotEmpty()) return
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
                ContextAssembler.environmentContext(project, deviceEnvironment.snapshot())
            )
        )
        launchTurn(
            projectId = project.id,
            priorMessages = history,
            compactionSummary = compact.first,
            compactedThroughId = compact.second,
            replaceLast = replaceLast,
            userMessage = userMessage,
            optimistic = !replaceLast,
            skillId = _skillId.value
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
                ContextAssembler.environmentContext(project, deviceEnvironment.snapshot())
            )
        )
        launchTurn(
            projectId = project.id,
            priorMessages = history,
            compactionSummary = compact.first,
            compactedThroughId = compact.second,
            replaceLast = true,
            userMessage = userMessage,
            optimistic = false,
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
        _attachments.value = lastUser.attachments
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
        replaceLast: Boolean,
        userMessage: ChatMessage,
        optimistic: Boolean,
        skillId: String?
    ) {
        _running.value = true
        _runProjectId.value = projectId
        _error.value = null
        _liveTools.value = emptyList()
        if (optimistic) _pendingUser.value = userMessage
        val startedAt = System.currentTimeMillis()
        val turn = ++turnSeq
        job = scope.launch {
            val toolEvents = mutableListOf<ChatMessage>()
            try {
                val skill = skillId?.let { id ->
                    skillStore.byId(id)?.takeIf { it.installed }
                }
                val result = engine.run(
                    projectId = projectId,
                    priorMessages = priorMessages,
                    compactionSummary = compactionSummary,
                    compactedThroughId = compactedThroughId,
                    userMessage = userMessage,
                    skill = skill
                ) { event ->
                    toolEvents.add(
                        ChatMessage(
                            role = "tool",
                            content = event.summary,
                            toolName = event.name,
                            toolState = if (event.ok) "done" else "error"
                        )
                    )
                    _liveTools.value = toolEvents.toList()
                    if (event.projectId != null) _runProjectId.value = event.projectId
                }
                val targetProjectId = result.projectId
                if (targetProjectId != projectId) {
                    repo.copyAttachmentsToProject(projectId, targetProjectId, userMessage.attachments)
                }
                // 只有模型成功返回后才创建/替换/续写会话
                if (replaceLast) {
                    repo.replaceLastExchange(
                        targetProjectId,
                        result.turnMessages,
                        result.compactionSummary,
                        result.compactedThroughId
                    )
                } else {
                    repo.appendTurn(
                        targetProjectId,
                        result.turnMessages,
                        result.compactionSummary,
                        result.compactedThroughId
                    )
                }
                _attachments.value = emptyList()
                _pendingUser.value = null
                _editingLast.value = false
                _liveTools.value = emptyList()
                autoRunPendingNodes(targetProjectId, startedAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 发送失败不落盘，只显示临时错误
                _pendingUser.value = null
                _editingLast.value = false
                _liveTools.value = emptyList()
                _error.value = "没能完成：${e.message ?: "未知错误"}\n\n检查网络或到「设置」确认 API Key。"
            } finally {
                if (turn == turnSeq) {
                    _running.value = false
                    _runProjectId.value = null
                    job = null
                }
            }
        }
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
        _pendingUser.value = null
        _editingLast.value = false
        _liveTools.value = emptyList()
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
        _parsingDocs.value = emptyList()
        _attachments.value = emptyList()
        _error.value = null
        _pendingUser.value = null
        _editingLast.value = false
        _editText.value = null
        _liveTools.value = emptyList()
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
