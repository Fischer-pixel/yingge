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

    fun send(text: String) {
        val prompt = text.trim()
        val files = _attachments.value
        if ((prompt.isEmpty() && files.isEmpty()) || _running.value) return
        val repo = frameApp.repo
        val project = repo.current.value ?: return

        val history = project.messages
        _running.value = true
        _error.value = null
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
                // 只有模型成功返回后才创建/续写会话
                repo.appendTurn(
                    user = ChatMessage(role = "user", content = prompt, attachments = files),
                    tools = toolEvents,
                    assistant = ChatMessage(role = "assistant", content = answer)
                )
                _attachments.value = emptyList()
                autoRunPendingNodes(startedAt)
            } catch (e: Exception) {
                // 新会话发送失败时不落盘，只显示临时错误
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
        val msg = ChatMessage(role = "assistant", content = "已停止本次编排。画布上已开始的任务可以在节点上单独停止。")
        if (frameApp.repo.current.value?.activeConversation != null) {
            frameApp.repo.appendMessage(msg)
        } else {
            _error.value = msg.content
        }
    }

    fun newConversation() {
        if (_running.value) return
        _attachments.value = emptyList()
        _error.value = null
        frameApp.repo.setActiveConversation(null)
    }

    fun selectConversation(id: String) {
        if (_running.value) return
        _attachments.value = emptyList()
        _error.value = null
        frameApp.repo.setActiveConversation(id)
    }

    fun deleteConversation(id: String) {
        frameApp.repo.deleteConversation(id)
    }

    fun deleteCurrentConversation() {
        frameApp.repo.current.value?.activeConversationId?.let { id ->
            frameApp.repo.deleteConversation(id)
        }
        _attachments.value = emptyList()
        _error.value = null
    }

    fun clearAllConversations() {
        frameApp.repo.clearConversations()
        _attachments.value = emptyList()
        _error.value = null
    }
}
