package com.yingge.frame.ui.agent

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yingge.frame.FrameApp
import com.yingge.frame.agent.AgentEngine
import com.yingge.frame.data.ChatMessage
import com.yingge.frame.data.NodeStatus
import com.yingge.frame.data.NodeType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class AgentViewModel(app: Application) : AndroidViewModel(app) {

    private val frameApp = app as FrameApp
    private val engine = AgentEngine(frameApp.repo, frameApp.settings, frameApp.skills)

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _skillId = MutableStateFlow<String?>(null)
    val skillId: StateFlow<String?> = _skillId.asStateFlow()

    private var job: Job? = null

    fun selectSkill(id: String?) {
        _skillId.value = id
    }

    fun send(text: String) {
        val prompt = text.trim()
        if (prompt.isEmpty() || _running.value) return
        val repo = frameApp.repo
        if (repo.current.value == null) return

        repo.addMessage(ChatMessage(role = "user", content = prompt))
        _running.value = true
        val startedAt = System.currentTimeMillis()
        job = viewModelScope.launch {
            try {
                val skill = _skillId.value?.let { frameApp.skills.byId(it) }
                val answer = engine.run(prompt, skill) { event ->
                    repo.addMessage(
                        ChatMessage(
                            role = "tool",
                            content = event.summary,
                            toolName = event.name,
                            toolState = if (event.ok) "done" else "error"
                        )
                    )
                }
                repo.addMessage(ChatMessage(role = "assistant", content = answer))
                autoRunPendingNodes(startedAt)
            } catch (e: Exception) {
                repo.addMessage(
                    ChatMessage(
                        role = "assistant",
                        content = "没能完成：${e.message ?: "未知错误"}\n\n检查网络或到「设置」确认 API Key。"
                    )
                )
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
        val repo = frameApp.repo
        repo.addMessage(ChatMessage(role = "assistant", content = "已停止本次编排。画布上已开始的任务可以在节点上单独停止。"))
    }

    fun clear() {
        frameApp.repo.clearMessages()
    }
}
