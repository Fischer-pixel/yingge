package com.yingge.frame.ui.tools

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yingge.frame.FrameApp
import com.yingge.frame.cloud.CloudAigc
import com.yingge.frame.data.AssetKind
import com.yingge.frame.data.CanvasNode
import com.yingge.frame.data.NodeType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class ToolsViewModel(app: Application) : AndroidViewModel(app) {

    private val frameApp = app as FrameApp
    private val context = app

    // ---- 生图 ----
    var imagePrompt by mutableStateOf("")
    var imageModel by mutableStateOf("wan2.7-image")
    var imageSize by mutableStateOf("1024*1024")
    var imageRunning by mutableStateOf(false)
    var imageProgress by mutableStateOf("")
    var imageError by mutableStateOf<String?>(null)
    var imageResult by mutableStateOf<File?>(null)
    private var imageJob: Job? = null

    fun generateImage() {
        if (imageRunning) return
        val prompt = imagePrompt.trim()
        if (prompt.isEmpty()) {
            imageError = "先写一句画面描述"
            return
        }
        imageJob?.cancel()
        imageRunning = true
        imageError = null
        imageResult = null
        imageProgress = "准备中…"
        imageJob = viewModelScope.launch {
            try {
                val bytes = CloudAigc.generateImage(
                    frameApp.settings.value, prompt, imageModel, imageSize
                ) { imageProgress = it }
                val file = frameApp.store.saveLibrary(
                    "img-${System.currentTimeMillis()}.png", bytes
                )
                imageResult = file
                frameApp.assets.recordToolOutput(
                    file = file,
                    kind = AssetKind.IMAGE,
                    name = prompt.take(24).ifBlank { "AI 图片" },
                    model = imageModel,
                    prompt = prompt,
                    size = imageSize
                )
            } catch (e: Exception) {
                imageError = e.message ?: "生成失败"
            } finally {
                imageRunning = false
                imageProgress = ""
            }
        }
    }

    // ---- 视频 ----
    var videoPrompt by mutableStateOf("")
    var videoModel by mutableStateOf("wan3.0-video")
    var videoResolution by mutableStateOf("720P")
    var videoDuration by mutableStateOf(5)
    var videoRunning by mutableStateOf(false)
    var videoProgress by mutableStateOf("")
    var videoError by mutableStateOf<String?>(null)
    var videoResult by mutableStateOf<File?>(null)
    var firstFrameUri by mutableStateOf<Uri?>(null)
    var firstFrameName by mutableStateOf("")
    private var videoJob: Job? = null

    fun setFirstFrame(uri: Uri, name: String) {
        firstFrameUri = uri
        firstFrameName = name
    }

    fun clearFirstFrame() {
        firstFrameUri = null
        firstFrameName = ""
    }

    fun generateVideo() {
        if (videoRunning) return
        val prompt = videoPrompt.trim()
        if (prompt.isEmpty()) {
            videoError = "先写一句视频描述"
            return
        }
        videoJob?.cancel()
        videoRunning = true
        videoError = null
        videoResult = null
        videoProgress = "准备中…"
        videoJob = viewModelScope.launch {
            try {
                val settings = frameApp.settings.value
                val dataUri = firstFrameUri?.let { uri ->
                    val bmp = context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                    bmp?.let { CloudAigc.firstFrameDataUri(it) }
                }
                val taskId = CloudAigc.startVideo(
                    settings, videoModel, prompt, videoResolution, videoDuration,
                    dataUri?.let { listOf(CloudAigc.VideoMedia("first_frame", it)) } ?: emptyList()
                ) { videoProgress = it }
                val deadline = System.currentTimeMillis() + 15 * 60_000
                var url: String? = null
                while (System.currentTimeMillis() < deadline) {
                    delay(3000)
                    val status = CloudAigc.queryVideo(settings, taskId)
                    if (status.state == 2) throw IllegalStateException(status.error ?: "视频任务失败")
                    if (status.state == 1) {
                        url = status.videoUrl
                        break
                    }
                    videoProgress = "${status.statusText}…"
                }
                val videoUrl = url ?: throw IllegalStateException("生成超时")
                videoProgress = "正在下载视频…"
                val bytes = CloudAigc.download(videoUrl, 300_000)
                val file = frameApp.store.saveLibrary(
                    "vid-${System.currentTimeMillis()}.mp4", bytes
                )
                videoResult = file
                frameApp.assets.recordToolOutput(
                    file = file,
                    kind = AssetKind.VIDEO,
                    name = prompt.take(24).ifBlank { "AI 视频" },
                    model = videoModel,
                    prompt = prompt,
                    resolution = videoResolution,
                    duration = videoDuration
                )
            } catch (e: Exception) {
                videoError = e.message ?: "生成失败"
            } finally {
                videoRunning = false
                videoProgress = ""
            }
        }
    }

    // ---- 配音 ----
    var ttsText by mutableStateOf("")
    var ttsVoice by mutableStateOf("longanlingxin")
    var ttsRunning by mutableStateOf(false)
    var ttsProgress by mutableStateOf("")
    var ttsError by mutableStateOf<String?>(null)
    var ttsResult by mutableStateOf<File?>(null)
    private var ttsJob: Job? = null

    fun generateTts() {
        if (ttsRunning) return
        val text = ttsText.trim()
        if (text.isEmpty()) {
            ttsError = "先写一段要读的文字"
            return
        }
        if (text.length > 600) {
            ttsError = "最多 600 字（当前 ${text.length} 字）"
            return
        }
        ttsJob?.cancel()
        ttsRunning = true
        ttsError = null
        ttsResult = null
        ttsProgress = "准备中…"
        ttsJob = viewModelScope.launch {
            try {
                val (bytes, ext) = CloudAigc.tts(
                    frameApp.settings.value, text, ttsVoice,
                    frameApp.settings.value.ttsModel
                ) { ttsProgress = it }
                val file = frameApp.store.saveLibrary(
                    "tts-${System.currentTimeMillis()}.$ext", bytes
                )
                ttsResult = file
                frameApp.assets.recordToolOutput(
                    file = file,
                    kind = AssetKind.AUDIO,
                    name = text.take(24),
                    model = frameApp.settings.value.ttsModel,
                    prompt = text,
                    text = text,
                    voice = ttsVoice
                )
            } catch (e: Exception) {
                ttsError = e.message ?: "合成失败"
            } finally {
                ttsRunning = false
                ttsProgress = ""
            }
        }
    }

    // ---- 转写 ----
    var sttAudioName by mutableStateOf("")
    var sttAudioUri by mutableStateOf<Uri?>(null)
    var sttRunning by mutableStateOf(false)
    var sttProgress by mutableStateOf("")
    var sttError by mutableStateOf<String?>(null)
    var sttResult by mutableStateOf("")
    private var sttJob: Job? = null

    fun setAudio(uri: Uri, name: String) {
        sttAudioUri = uri
        sttAudioName = name
        sttResult = ""
        sttError = null
    }

    fun transcribe() {
        val uri = sttAudioUri
        if (uri == null) {
            sttError = "先选择一个本地音频"
            return
        }
        if (sttRunning) return
        sttJob?.cancel()
        sttRunning = true
        sttError = null
        sttResult = ""
        sttProgress = "读取音频…"
        sttJob = viewModelScope.launch {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("无法读取音频")
                val mime = context.contentResolver.getType(uri) ?: "audio/mpeg"
                val format = sttAudioName.substringAfterLast('.', "").ifBlank {
                    when {
                        mime.contains("wav") -> "wav"
                        mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
                        mime.contains("mp4") || mime.contains("m4a") -> "m4a"
                        mime.contains("ogg") -> "ogg"
                        mime.contains("flac") -> "flac"
                        mime.contains("aac") -> "aac"
                        else -> "mp3"
                    }
                }
                val text = CloudAigc.transcribe(
                    frameApp.settings.value, bytes, mime, format,
                    frameApp.settings.value.asrModel
                ) { sttProgress = it }
                sttResult = text
                frameApp.assets.recordToolText(
                    name = "转写 · " + text.trim().take(18),
                    text = text,
                    model = frameApp.settings.value.asrModel
                )
            } catch (e: Exception) {
                sttError = e.message ?: "识别失败"
            } finally {
                sttRunning = false
                sttProgress = ""
            }
        }
    }

    /** 系统听写的兜底结果 */
    fun setRecognizedText(text: String) {
        sttResult = text
        sttError = null
    }

    // ---- 加入画布 ----

    fun addFileToCanvas(type: NodeType): Boolean {
        val file = when (type) {
            NodeType.IMAGE -> imageResult
            NodeType.VIDEO -> videoResult
            NodeType.AUDIO -> ttsResult
            else -> null
        } ?: return false
        if (frameApp.repo.current.value == null) return false
        frameApp.repo.addLibraryAsset(type, file)
        return true
    }

    fun addTextToCanvas(text: String): Boolean {
        val p = frameApp.repo.current.value ?: return false
        frameApp.repo.addNode(
            CanvasNode(
                type = NodeType.TEXT,
                x = 80f + (p.nodes.size % 3) * 260f,
                y = 120f + (p.nodes.size / 3) * 200f,
                title = "语音转写",
                text = text
            )
        )
        return true
    }

    override fun onCleared() {
        imageJob?.cancel()
        videoJob?.cancel()
        ttsJob?.cancel()
        sttJob?.cancel()
        super.onCleared()
    }
}
