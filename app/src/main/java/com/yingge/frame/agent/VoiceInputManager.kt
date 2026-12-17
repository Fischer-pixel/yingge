package com.yingge.frame.agent

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.yingge.frame.cloud.CloudAigc
import com.yingge.frame.data.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Agent 语音输入：MediaRecorder 录 m4a/aac，停止后上传百炼 Qwen-Audio-ASR 转成文字。
 * 识别成功只把文本投递到输入框（由页面追加并消费），不自动发送，便于用户确认和修改。
 */
class VoiceInputManager(
    context: Context,
    private val settingsStore: SettingsStore
) {
    data class State(
        val recording: Boolean = false,
        val recognizing: Boolean = false,
        val elapsedMs: Long = 0L,
        val levels: List<Float> = emptyList(),
        val progress: String = "",
        val error: String? = null
    )

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _draft = MutableStateFlow<String?>(null)
    val draft: StateFlow<String?> = _draft.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null
    private var timerJob: Job? = null
    private var recognizeJob: Job? = null

    fun start(): Boolean {
        val current = _state.value
        if (current.recording || current.recognizing) return false
        recognizeJob?.cancel()
        recognizeJob = null
        cleanupRecordFile()
        val file = File(appContext.cacheDir, "yingge_voice_${System.currentTimeMillis()}.m4a")
        val rec = try {
            createRecorder(file)
        } catch (e: SecurityException) {
            runCatching { file.delete() }
            _state.value = State(error = "没有麦克风权限，无法录音")
            return false
        } catch (e: Exception) {
            runCatching { file.delete() }
            _state.value = State(error = "无法开始录音：${e.message ?: "请检查麦克风是否被占用"}")
            return false
        }
        return try {
            rec.start()
            recorder = rec
            recordFile = file
            _state.value = State(recording = true)
            val startedAt = System.currentTimeMillis()
            timerJob?.cancel()
            timerJob = scope.launch {
                while (isActive) {
                    delay(80)
                    val activeRecorder = recorder ?: break
                    val s = _state.value
                    if (!s.recording) break
                    val elapsed = System.currentTimeMillis() - startedAt
                    val amp = runCatching { activeRecorder.maxAmplitude }.getOrDefault(0)
                    val level = (amp / 32768f).coerceIn(0f, 1f)
                    _state.value = s.copy(
                        elapsedMs = elapsed,
                        levels = (s.levels + level).takeLast(18)
                    )
                    if (elapsed >= MAX_RECORD_MS) {
                        finish()
                        break
                    }
                }
            }
            true
        } catch (e: Exception) {
            runCatching { rec.reset() }
            runCatching { rec.release() }
            runCatching { file.delete() }
            _state.value = State(error = "无法开始录音：${e.message ?: "请检查麦克风是否被占用"}")
            false
        }
    }

    private fun createRecorder(file: File): MediaRecorder {
        fun newRecorder(): MediaRecorder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(appContext)
            else @Suppress("DEPRECATION") MediaRecorder()

        val first = newRecorder()
        try {
            first.setAudioSource(MediaRecorder.AudioSource.MIC)
            first.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            first.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            first.setAudioSamplingRate(16000)
            first.setAudioEncodingBitRate(32000)
            first.setAudioChannels(1)
            first.setOutputFile(file.absolutePath)
            first.prepare()
            return first
        } catch (e: Exception) {
            runCatching { first.reset() }
            runCatching { first.release() }
        }
        // 个别机型不支持 16kHz 单声道参数，退回编码器默认参数
        val fallback = newRecorder()
        try {
            fallback.setAudioSource(MediaRecorder.AudioSource.MIC)
            fallback.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            fallback.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            fallback.setOutputFile(file.absolutePath)
            fallback.prepare()
            return fallback
        } catch (e: Exception) {
            runCatching { fallback.reset() }
            runCatching { fallback.release() }
            throw e
        }
    }

    /** 结束录音并开始识别。 */
    fun finish() {
        val s = _state.value
        if (!s.recording) return
        timerJob?.cancel()
        timerJob = null
        val rec = recorder
        recorder = null
        var stopFailed: String? = null
        if (rec != null) {
            try {
                rec.stop()
            } catch (e: Exception) {
                stopFailed = "录音时间太短或录音失败，请重试"
            } finally {
                runCatching { rec.reset() }
                runCatching { rec.release() }
            }
        }
        val file = recordFile
        recordFile = null
        if (stopFailed != null || file == null || !file.exists() || file.length() < 512) {
            runCatching { file?.delete() }
            _state.value = State(error = stopFailed ?: "没有录到声音，请重试")
            return
        }
        _state.value = State(recognizing = true, progress = "正在上传语音…")
        recognizeJob?.cancel()
        recognizeJob = scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                val settings = settingsStore.value
                val model = settings.asrModel.trim().ifBlank { DEFAULT_ASR_MODEL }
                val text = CloudAigc.transcribe(
                    settings = settings,
                    audioBytes = bytes,
                    mime = "audio/mp4",
                    format = "m4a",
                    model = model
                ) { note ->
                    _state.value = _state.value.copy(progress = note.ifBlank { "正在识别语音…" })
                }.trim()
                if (text.isBlank()) {
                    _state.value = State(error = "没有识别到语音内容，请靠近麦克风重试")
                } else {
                    _draft.value = text
                    _state.value = State()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = State(error = "语音识别失败：${e.message ?: "未知错误"}")
            } finally {
                runCatching { file.delete() }
                recognizeJob = null
            }
        }
    }

    /** 取消录音或取消正在进行的识别。 */
    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        recognizeJob?.cancel()
        recognizeJob = null
        val rec = recorder
        recorder = null
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.reset() }
            runCatching { rec.release() }
        }
        cleanupRecordFile()
        _state.value = State()
    }

    /** 离开 Agent 页面时只取消尚未完成的录音，正在识别的结果仍会回到草稿流。 */
    fun cancelRecording() {
        if (_state.value.recording) cancel()
    }

    fun dismissError() {
        val s = _state.value
        if (s.error != null) _state.value = s.copy(error = null)
    }

    fun reportPermissionDenied() {
        _state.value = State(error = "未授予麦克风权限，无法使用语音输入")
    }

    fun consumeDraft() {
        _draft.value = null
    }

    private fun cleanupRecordFile() {
        runCatching { recordFile?.delete() }
        recordFile = null
    }

    companion object {
        const val MAX_RECORD_MS = 180_000L
        const val DEFAULT_ASR_MODEL = "qwen-audio-3.0-asr-flash"
    }
}
