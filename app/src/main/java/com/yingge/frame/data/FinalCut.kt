package com.yingge.frame.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 合成成片：把画布里的视频、配音用 Media3 Transformer 拼成一条竖屏 MP4。 */
@OptIn(markerClass = [UnstableApi::class])
object VideoComposer {

    data class Clip(val file: File, val keepAudio: Boolean = true)

    data class Request(
        val clips: List<Clip>,
        val audioTracks: List<File> = emptyList(),
        val width: Int = 720,
        val height: Int = 1280
    )

    data class ClipInfo(val durationMs: Long, val width: Int, val height: Int)

    fun probe(file: File): ClipInfo? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            ClipInfo(
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L,
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0,
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
            )
        } finally {
            retriever.release()
        }
    }.getOrNull()

    /** 按顺序拼接 [request.clips] 并混入 [request.audioTracks]，输出到 [output]。 */
    suspend fun compose(
        context: Context,
        request: Request,
        output: File,
        onProgress: (Int) -> Unit = {}
    ): File {
        require(request.clips.isNotEmpty()) { "至少需要勾选一个带画面的视频节点" }
        return withContext(Dispatchers.Main) {
            val items = request.clips.map { clip ->
                val info = probe(clip.file)
                val effects = if (info != null && info.width > 0 && info.height > 0) {
                    Effects(
                        emptyList(),
                        listOf(
                            ScaleAndRotateTransformation.Builder()
                                .setScale(
                                    request.width.toFloat() / info.width,
                                    request.height.toFloat() / info.height
                                )
                                .build()
                        )
                    )
                } else {
                    Effects.EMPTY
                }
                EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(clip.file)))
                    .setRemoveAudio(!clip.keepAudio)
                    .setEffects(effects)
                    .build()
            }
            val sequences = mutableListOf(EditedMediaItemSequence(items))
            if (request.audioTracks.isNotEmpty()) {
                sequences.add(
                    EditedMediaItemSequence(
                        request.audioTracks.map { file ->
                            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(file)))
                                .setRemoveVideo(true)
                                .build()
                        }
                    )
                )
            }
            val composition = Composition.Builder(sequences).build()
            output.parentFile?.mkdirs()
            if (output.exists()) output.delete()

            val mainHandler = Handler(Looper.getMainLooper())
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .build()
            suspendCancellableCoroutine { cont ->
                lateinit var poll: Runnable
                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        mainHandler.removeCallbacks(poll)
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        mainHandler.removeCallbacks(poll)
                        if (cont.isActive) {
                            cont.resumeWithException(
                                IllegalStateException("合成失败：${exportException.message ?: "未知错误"}", exportException)
                            )
                        }
                    }
                }
                transformer.addListener(listener)
                cont.invokeOnCancellation {
                    mainHandler.removeCallbacks(poll)
                    transformer.cancel()
                }
                transformer.start(composition, output.absolutePath)
                val holder = ProgressHolder()
                poll = object : Runnable {
                    override fun run() {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                        if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                            mainHandler.postDelayed(this, 250)
                        }
                    }
                }
                mainHandler.postDelayed(poll, 250)
            }
            output
        }
    }
}

/** 成片的对外交付：写入系统相册（Android 10+ 用 MediaStore，Android 9 写应用外部目录）。 */
object FinalCutStore {

    fun sanitizeName(raw: String): String {
        val cleaned = raw.trim().map { ch ->
            if (ch.isLetterOrDigit() || ch == '-') ch else '_'
        }.joinToString("").split('_').filter { it.isNotEmpty() }.joinToString("_").take(24).trim('_')
        return cleaned.ifBlank { "yingge" }
    }

    /** 返回用户可读的保存位置说明，例如 "Movies/Yingge/xxx.mp4"。 */
    fun publishToGallery(context: Context, source: File, displayName: String): String {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Yingge")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法写入系统相册")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { it.copyTo(out) }
                } ?: throw IllegalStateException("无法写入系统相册")
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            return "${Environment.DIRECTORY_MOVIES}/Yingge/$displayName"
        }
        val dir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
            "Yingge"
        ).apply { mkdirs() }
        val target = File(dir, displayName)
        source.copyTo(target, overwrite = true)
        return target.absolutePath
    }
}
