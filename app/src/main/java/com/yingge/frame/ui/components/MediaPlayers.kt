package com.yingge.frame.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.view.ViewGroup
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun VideoPreview(file: File, modifier: Modifier = Modifier, autoPlay: Boolean = false) {
    val context = LocalContext.current
    AndroidView(
        factory = {
            VideoView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                val controller = MediaController(context)
                controller.setAnchorView(this)
                setMediaController(controller)
                setOnPreparedListener {
                    it.isLooping = true
                    if (autoPlay) {
                        start()
                        controller.show(0)
                    }
                }
                setVideoPath(file.absolutePath)
                tag = file.absolutePath
            }
        },
        update = { view ->
            if (view.tag != file.absolutePath) {
                view.tag = file.absolutePath
                view.setVideoPath(file.absolutePath)
            }
        },
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
    )
}

/** 播放公网视频链接（参考视频或素材链接）。 */
@Composable
fun VideoUrlPreview(url: String, modifier: Modifier = Modifier, autoPlay: Boolean = false) {
    val context = LocalContext.current
    AndroidView(
        factory = {
            VideoView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                val controller = MediaController(context)
                controller.setAnchorView(this)
                setMediaController(controller)
                setOnPreparedListener {
                    it.isLooping = true
                    if (autoPlay) {
                        start()
                        controller.show(0)
                    }
                }
                setVideoURI(Uri.parse(url))
                tag = url
            }
        },
        update = { view ->
            if (view.tag != url) {
                view.tag = url
                view.setVideoURI(Uri.parse(url))
            }
        },
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
    )
}

@Composable
fun AudioPlayerBar(file: File, modifier: Modifier = Modifier, autoPlay: Boolean = false) {
    var playing by remember(file) { mutableStateOf(false) }
    val player = remember(file) {
        runCatching {
            MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener { playing = false }
            }
        }.getOrNull()
    }
    DisposableEffect(file) {
        onDispose { runCatching { player?.release() } }
    }
    LaunchedEffect(player, autoPlay) {
        if (autoPlay && player != null) {
            runCatching { if (!player.isPlaying) player.start() }
            playing = true
        }
    }
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2.copy(alpha = 0.8f))
            .clickable {
                val p = player ?: return@clickable
                if (playing) {
                    runCatching { p.pause() }
                    playing = false
                } else {
                    runCatching {
                        if (!p.isPlaying) {
                            p.seekTo(0)
                            p.start()
                        }
                    }
                    playing = true
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(30.dp)
                .background(Cyan.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (playing) "暂停" else "播放",
                tint = Cyan,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val heights = listOf(6, 12, 18, 10, 22, 14, 8, 16, 24, 12, 18, 9, 14, 20, 7, 11)
            heights.forEach { h ->
                Box(
                    Modifier
                        .width(3.dp)
                        .height(h.dp)
                        .background(Cyan.copy(alpha = 0.55f), RoundedCornerShape(2.dp))
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text("语音", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
    }
}

/** 公网音频：直接流式播放参考音频资产。 */
@Composable
fun AudioUrlPlayerBar(
    url: String,
    label: String = "参考音频",
    modifier: Modifier = Modifier,
    autoPlay: Boolean = false
) {
    var playing by remember(url) { mutableStateOf(false) }
    var prepared by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    val player = remember(url) {
        runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener {
                    failed = false
                    prepared = true
                }
                setOnErrorListener { _, _, _ ->
                    prepared = false
                    playing = false
                    failed = true
                    true
                }
                setOnCompletionListener { playing = false }
                prepareAsync()
            }
        }.getOrNull()
    }
    DisposableEffect(url) {
        onDispose { runCatching { player?.release() } }
    }
    LaunchedEffect(prepared, autoPlay) {
        if (prepared && autoPlay && player != null) {
            runCatching { if (!player.isPlaying) player.start() }
            playing = true
        }
    }
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2.copy(alpha = 0.8f))
            .clickable(enabled = !failed) {
                val p = player ?: return@clickable
                if (!prepared) return@clickable
                if (playing) {
                    runCatching { p.pause() }
                    playing = false
                } else {
                    runCatching { p.start() }
                    playing = true
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(30.dp)
                .background(Cyan.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (playing) "暂停" else "播放",
                tint = Cyan,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            when {
                failed -> "加载失败"
                prepared -> label
                else -> "加载中…"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (failed) Color(0xFFF87171) else TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text("公网", style = MaterialTheme.typography.labelSmall, color = Cyan)
    }
}

/** 视频文件首帧缩略图 */
@Composable
fun VideoThumb(file: File?, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            val f = file ?: return@withContext null
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(f.absolutePath)
                    retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
    }
    Box(modifier.background(Color.Black)) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "视频封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.PlayArrow, "播放",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** 全屏播放弹层：画布上直接播放生成的视频或音频。 */
@Composable
fun MediaPlaybackDialog(
    title: String,
    video: Boolean,
    file: File?,
    url: String?,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF07070C))
                .systemBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title.ifBlank { if (video) "视频" else "音频" },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, "关闭", tint = TextPrimary)
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val local = file?.takeIf { it.exists() }
                if (video) {
                    when {
                        local != null -> VideoPreview(
                            file = local,
                            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                            autoPlay = true
                        )
                        !url.isNullOrBlank() -> VideoUrlPreview(
                            url = url,
                            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                            autoPlay = true
                        )
                        else -> Text("暂无可播放的视频", color = TextSecondary)
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(120.dp)
                                .background(Cyan.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                null,
                                tint = Cyan,
                                modifier = Modifier.size(54.dp)
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                        when {
                            local != null -> AudioPlayerBar(
                                file = local,
                                modifier = Modifier.fillMaxWidth(),
                                autoPlay = true
                            )
                            !url.isNullOrBlank() -> AudioUrlPlayerBar(
                                url = url,
                                label = title.ifBlank { "音频" },
                                modifier = Modifier.fillMaxWidth(),
                                autoPlay = true
                            )
                            else -> Text("暂无可播放的音频", color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImagePreview(file: File?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    if (file != null) {
        AsyncImage(
            model = file,
            contentDescription = "图片",
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(modifier.background(Surface2.copy(alpha = 0.4f)))
    }
}
