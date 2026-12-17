package com.yingge.frame.ui.agent

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.yingge.frame.FrameApp
import com.yingge.frame.agent.AgentSession
import com.yingge.frame.agent.VoiceInputManager
import com.yingge.frame.data.ChatAttachment
import com.yingge.frame.data.ChatMessage
import kotlinx.coroutines.flow.StateFlow

/** 页面级壳层，真正的会话与后台编排状态放在应用级的 AgentSession 里。 */
class AgentViewModel(app: Application) : AndroidViewModel(app) {

    private val frameApp = app as FrameApp
    private val session = frameApp.agent
    private val voice = frameApp.voice

    val running: StateFlow<Boolean> = session.running
    val runProjectId: StateFlow<String?> = session.runProjectId
    val skillId: StateFlow<String?> = session.skillId
    val attachments: StateFlow<List<ChatAttachment>> = session.attachments
    val importingDocs: StateFlow<List<AgentSession.ImportingDoc>> = session.importingDocs
    val error: StateFlow<String?> = session.error
    val liveTools: StateFlow<List<ChatMessage>> = session.liveTools
    val liveNote: StateFlow<String?> = session.liveNote
    val editingLast: StateFlow<Boolean> = session.editingLast
    val editText: StateFlow<String?> = session.editText
    val voiceState: StateFlow<VoiceInputManager.State> = voice.state
    val voiceDraft: StateFlow<String?> = voice.draft

    fun selectSkill(id: String?) = session.selectSkill(id)

    fun setModel(id: String) {
        val s = frameApp.settings.value
        frameApp.settings.save(s.copy(llmModel = id))
    }

    fun setThinking(level: String) {
        val s = frameApp.settings.value
        frameApp.settings.save(s.copy(thinkingLevel = level))
    }

    fun attachImage(uri: Uri) = session.attachImage(uri)

    fun attachDocument(uri: Uri) = session.attachDocument(uri)

    fun removeAttachment(mediaName: String) = session.removeAttachment(mediaName)

    fun dismissError() = session.dismissError()

    fun consumeEditText() = session.consumeEditText()

    fun startVoiceInput(): Boolean = voice.start()

    fun finishVoiceInput() = voice.finish()

    fun cancelVoiceInput() = voice.cancel()

    fun dismissVoiceError() = voice.dismissError()

    fun reportVoicePermissionDenied() = voice.reportPermissionDenied()

    fun consumeVoiceDraft() = voice.consumeDraft()

    fun onAgentScreenLeave() = voice.cancelRecording()

    fun send(text: String) {
        voice.cancelRecording()
        session.send(text)
    }

    fun regenerate() = session.regenerate()

    fun beginEditLast() = session.beginEditLast()

    fun cancelEditLast() = session.cancelEditLast()

    fun stop() = session.stop()

    fun newConversation() {
        voice.cancel()
        session.newConversation()
    }

    fun selectConversation(id: String) {
        voice.cancel()
        session.selectConversation(id)
    }

    fun deleteConversation(id: String) = session.deleteConversation(id)

    fun deleteCurrentConversation() {
        voice.cancel()
        session.deleteCurrentConversation()
    }

    fun clearAllConversations() {
        voice.cancel()
        session.clearAllConversations()
    }
}
