package com.yingge.frame.ui.agent

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yingge.frame.FrameApp
import com.yingge.frame.agent.AgentEngine
import com.yingge.frame.data.ChatAttachment
import com.yingge.frame.data.ChatMessage
import com.yingge.frame.data.NodeStatus
import com.yingge.frame.data.NodeType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AgentViewModel(app: Application) : AndroidViewModel(app) {

    private val frameApp = app as FrameApp
    private val engine = AgentEngine(frameApp.repo, frameApp.settings, frameApp.skills)

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _skillId = MutableStateFlow<String?>(null)
    val skillId: StateFlow<String?> = _skillId.asStateFlow()

    private val _attachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val attachments: StateFlow<List<ChatAttachment>> = _attachments.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** 正在发送的用户消息：立即显示在对话里，但成功前不落盘。 */
    private val _pendingUser = MutableStateFlow<ChatMessage?>(null)
    val pendingUser: StateFlow<ChatMessage?> = _pendingUser.asStateFlow()

    /** 正在编辑上一条用户消息：发送成功后替换原来的那一轮。 */
    private val _editingLast = MutableStateFlow(false)
    val editingLast: StateFlow<Boolean> = _editingLast.asStateFlow()

    private val _editText = MutableStateFlow<String?>(null)
    val editText: StateFlow<String?> = _editText.asStateFlow()

    private var job: Job? = null

    fun selectSkill(id: String?) {
        _skillId.value = id
    }

    fun setModel(id: String) {
        val s = frameApp.settings.value
        frameApp.settings.save(s.copy(llmModel = id))
    }

    fun setThinking(level: String) {
        val s = frameApp.settings.value
        frameApp.settings.save(s.copy(thinkingLevel = level))
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            runCatching { frameApp.repo.importChatAttachment(uri) }
                .onSuccess { att ->
                    if (att != null) {
                        _attachments.value = _attachments.value + att
                        _error.value = null
                    }
                }
                .onFailure { _error.value = "图片导入失败：${it.message}" }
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
        val project = frameApp.repo.current.value ?: return
        val messages = project.messages
        val lastUserIndex = messages.indexOfLast { it.role == "user" }
        val replaceLast = _editingLast.value && lastUserIndex >= 0
        // 编辑上一条时，把原来的那一轮从上下文里去掉，再发送新的内容。
        val history = if (replaceLast) messages.take(lastUserIndex) else messages
        val userMessage = ChatMessage(role = "user", content = prompt, attachments = files)
        launchTurn(
            prompt = prompt,
            files = files,
            history = history,
            replaceLast = replaceLast,
            userMessage = userMessage,
            optimistic = !replaceLast
        )
    }

    /** 重新生成最近一条助手回复，替换最后的一轮问答。 */
    fun regenerate() {
        if (_running.value) return
        val messages = frameApp.repo.current.value?.messages ?: return
        val lastUserIndex = messages.indexOfLast { it.role == "user" }
        if (lastUserIndex < 0) return
        val lastUser = messages[lastUserIndex]
        _error.value = null
        launchTurn(
            prompt = lastUser.content,
            files = lastUser.attachments,
            history = messages.take(lastUserIndex),
            replaceLast = true,
            userMessage = lastUser,
            optimistic = false
        )
    }

    /** 进入编辑上一条：把文案与附件放回输入区，发送后替换原问答。 */
    fun beginEditLast() {
        if (_running.value) return
        val lastUser = frameApp.repo.current.value?.messages?.lastOrNull { it.role == "user" } ?: return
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
        prompt: String,
        files: List<ChatAttachment>,
        history: List<ChatMessage>,
        replaceLast: Boolean,
        userMessage: ChatMessage,
        optimistic: Boolean
    ) {
        val repo = frameApp.repo
        _running.value = true
        _error.value = null
        if (optimistic) _pendingUser.value = userMessage
        val startedAt = System.currentTimeMillis()
        job = viewModelScope.launch {
            val toolEvents = mutableListOf<ChatMessage>()
            try {
                val skill = _skillId.value?.let { frameApp.skills.byId(it) }
                val answer = engine.run(prompt, files, history, skill) { event ->
                    toolEvents.add(
                        ChatMessage(
                            role = "tool",
                            content = event.summary,
                            toolName = event.name,
                            toolState = if (event.ok) "done" else "error"
                        )
                    )
                }
                val assistant = ChatMessage(role = "assistant", content = answer)
                // 只有模型成功返回后才创建/替换/续写会话
                if (replaceLast) {
                    repo.replaceLastExchange(userMessage, toolEvents, assistant)
                } else {
                    repo.appendTurn(userMessage, toolEvents, assistant)
                }
                _attachments.value = emptyList()
                _pendingUser.value = null
                _editingLast.value = false
                autoRunPendingNodes(startedAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 发送失败不落盘，只显示临时错误
                _pendingUser.value = null
                _editingLast.value = false
                _error.value = "没能完成：${e.message ?: "未知错误"}\n\n检查网络或到「设置」确认 API Key。"
            } finally {
                _running.value = false
            }
        }
    }

    /** Agent 本轮创建、带提示词但还没运行的节点，补一刀让画布真的动起来。 */
    private fun autoRunPendingNodes(since: Long) {
        val app = frameApp
        val p = app.repo.current.value ?: return
        p.nodes.filter {
            it.createdAt >= since &&
                it.type in setOf(NodeType.IMAGE_GEN, NodeType.VIDEO_GEN, NodeType.TTS, NodeType.STT) &&
                it.status == NodeStatus.IDLE &&
                (it.prompt.isNotBlank() || it.mediaName != null)
        }.forEach { app.repo.runNode(it.id) }
    }

    fun stop() {
        job?.cancel()
        job = null
        _running.value = false
        _pendingUser.value = null
        _editingLast.value = false
        val msg = ChatMessage(role = "assistant", content = "已停止本次编排。画布上已开始的任务可以在节点上单独停止。")
        if (frameApp.repo.current.value?.activeConversation != null) {
            frameApp.repo.appendMessage(msg)
        } else {
            _error.value = msg.content
        }
    }

    private fun resetComposer() {
        _attachments.value = emptyList()
        _error.value = null
        _pendingUser.value = null
        _editingLast.value = false
        _editText.value = null
    }

    fun newConversation() {
        if (_running.value) return
        resetComposer()
        frameApp.repo.setActiveConversation(null)
    }

    fun selectConversation(id: String) {
        if (_running.value) return
        resetComposer()
        frameApp.repo.setActiveConversation(id)
    }

    fun deleteConversation(id: String) {
        frameApp.repo.deleteConversation(id)
    }

    fun deleteCurrentConversation() {
        frameApp.repo.current.value?.activeConversationId?.let { id ->
            frameApp.repo.deleteConversation(id)
        }
        resetComposer()
    }

    fun clearAllConversations() {
        frameApp.repo.clearConversations()
        resetComposer()
    }
}
