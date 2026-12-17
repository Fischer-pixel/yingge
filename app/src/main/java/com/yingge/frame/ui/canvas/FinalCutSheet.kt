package com.yingge.frame.ui.canvas

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.yingge.frame.BuildConfig
import com.yingge.frame.FrameApp
import com.yingge.frame.data.AssetKind
import com.yingge.frame.data.FinalCutStore
import com.yingge.frame.data.NodeType
import com.yingge.frame.data.Project
import com.yingge.frame.data.VideoComposer
import com.yingge.frame.ui.components.GhostButton
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Green
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Stroke
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class CutClip(val nodeId: String, val title: String, val file: File, val enabled: Boolean)
private data class CutResult(val file: File, val savedPath: String, val durationSec: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinalCutSheet(
    project: Project,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val clips = remember(project.id) {
        project.nodes
            .filter { it.type == NodeType.VIDEO || it.type == NodeType.VIDEO_GEN }
            .sortedWith(compareBy({ it.x }, { it.y }))
            .mapNotNull { node ->
                val f = app.repo.mediaFile(project.id, node.mediaName)?.takeIf { it.exists() && it.length() > 0 }
                    ?: return@mapNotNull null
                CutClip(node.id, node.title.ifBlank { "视频节点" }, f, true)
            }
    }
    val narrations = remember(project.id) {
        project.nodes
            .filter { it.type == NodeType.TTS || it.type == NodeType.AUDIO }
            .sortedBy { it.x }
            .mapNotNull { node ->
                val f = app.repo.mediaFile(project.id, node.mediaName)?.takeIf { it.exists() && it.length() > 0 }
                    ?: return@mapNotNull null
                (node.title.ifBlank { if (node.type == NodeType.TTS) "配音" else "音频" }) to f
            }
    }

    var entries by remember(project.id) { mutableStateOf(clips) }
    var keepOriginalAudio by remember { mutableStateOf(true) }
    var includeNarration by remember { mutableStateOf(narrations.isNotEmpty()) }
    var resolution by remember { mutableStateOf("720P") }
    var exporting by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<CutResult?>(null) }

    fun share(file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享成片"))
        }.onFailure {
            Toast.makeText(context, "无法分享：${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!exporting) onDismiss() },
        sheetState = sheetState,
        containerColor = Surface2,
        dragHandle = if (exporting) null else {
            { androidx.compose.material3.BottomSheetDefaults.DragHandle() }
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            val done = result
            if (done != null) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Green.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = Green, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("成片已导出", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "时长约 ${done.durationSec} 秒 · 已保存到 ${done.savedPath}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "成片同时已存入资产库，可在「资产」里再次找到。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    Spacer(Modifier.height(18.dp))
                    NeonButton(
                        "分享成片",
                        icon = Icons.Outlined.Share,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { share(done.file) }
                    )
                    Spacer(Modifier.height(10.dp))
                    GhostButton("完成", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
                }
                return@Column
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(Violet, Cyan))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Movie, null, tint = Ink, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("合成成片", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        "按顺序拼接视频节点，混入配音，导出 9:16 竖屏 MP4 到相册",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            if (entries.isEmpty()) {
                GlassCard(corner = 16.dp) {
                    Column(Modifier.padding(16.dp)) {
                        Text("画布里还没有可用的视频", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "先生成一个「生视频」节点并运行完成，或用菜单里的「导入视频」加入本地素材，再回来合成。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                GhostButton("关闭", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
                return@Column
            }

            Text("画面顺序", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(
                "默认按画布从左到右排列，可用箭头调整先后",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEachIndexed { index, clip ->
                    val durationMs = remember(clip.nodeId) { VideoComposer.probe(clip.file)?.durationMs ?: 0L }
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(Surface2.copy(alpha = 0.55f))
                            .border(1.dp, Stroke.copy(alpha = 0.8f), shape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = clip.enabled,
                            onCheckedChange = { checked ->
                                entries = entries.mapIndexed { i, c ->
                                    if (i == index) c.copy(enabled = checked) else c
                                }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Violet,
                                uncheckedColor = Stroke,
                                checkmarkColor = Ink
                            )
                        )
                        Spacer(Modifier.width(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${index + 1}. ${clip.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (clip.enabled) TextPrimary else TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (durationMs > 0) "约 ${(durationMs + 500) / 1000} 秒" else "视频片段",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    entries = entries.toMutableList().also {
                                        val tmp = it[index - 1]; it[index - 1] = it[index]; it[index] = tmp
                                    }
                                }
                            },
                            enabled = index > 0 && !exporting
                        ) {
                            Icon(
                                Icons.Outlined.ArrowUpward, "上移",
                                tint = if (index > 0) TextSecondary else Stroke,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index < entries.lastIndex) {
                                    entries = entries.toMutableList().also {
                                        val tmp = it[index + 1]; it[index + 1] = it[index]; it[index] = tmp
                                    }
                                }
                            },
                            enabled = index < entries.lastIndex && !exporting
                        ) {
                            Icon(
                                Icons.Outlined.ArrowDownward, "下移",
                                tint = if (index < entries.lastIndex) TextSecondary else Stroke,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            Text("声音", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            GlassCard(corner = 14.dp) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !exporting) { keepOriginalAudio = !keepOriginalAudio }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = keepOriginalAudio,
                            onCheckedChange = { keepOriginalAudio = it },
                            enabled = !exporting,
                            colors = CheckboxDefaults.colors(
                                checkedColor = Violet, uncheckedColor = Stroke, checkmarkColor = Ink
                            )
                        )
                        Column(Modifier.weight(1f)) {
                            Text("保留视频原声", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "关闭后只保留配音轨（静音成片）",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = narrations.isNotEmpty() && !exporting) {
                                includeNarration = !includeNarration
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includeNarration && narrations.isNotEmpty(),
                            onCheckedChange = { includeNarration = it },
                            enabled = narrations.isNotEmpty() && !exporting,
                            colors = CheckboxDefaults.colors(
                                checkedColor = Violet, uncheckedColor = Stroke, checkmarkColor = Ink
                            )
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (narrations.isEmpty()) "混入画布配音（没有可用配音）"
                                else "混入画布配音（${narrations.size} 条）",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (narrations.isEmpty()) TextTertiary else TextPrimary
                            )
                            Text(
                                if (narrations.isEmpty()) "生成配音节点或导入音频后会自动出现在这里"
                                else narrations.joinToString(" / ") { it.first },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            Text("分辨率", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("720P · 720×1280", resolution == "720P") { if (!exporting) resolution = "720P" }
                SelectChip("1080P · 1080×1920", resolution == "1080P") { if (!exporting) resolution = "1080P" }
            }

            val enabledCount = entries.count { it.enabled }
            val totalSec = entries.filter { it.enabled }.sumOf {
                ((VideoComposer.probe(it.file)?.durationMs ?: 0L) + 500) / 1000
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "将合成 $enabledCount 段视频，预计时长约 $totalSec 秒。画面会等比拉伸铺满竖屏画幅。",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )

            error?.let { msg ->
                Spacer(Modifier.height(10.dp))
                Text(msg, style = MaterialTheme.typography.bodySmall, color = Pink)
            }

            if (exporting) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = Cyan,
                    trackColor = Surface2,
                    drawStopIndicator = {}
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "正在合成成片… $progress%",
                    style = MaterialTheme.typography.labelMedium,
                    color = Cyan
                )
            }

            Spacer(Modifier.height(16.dp))
            NeonButton(
                text = if (exporting) "正在合成 $progress%" else "开始合成成片",
                icon = Icons.Outlined.Movie,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabledCount > 0,
                loading = exporting,
                onClick = {
                    if (exporting) return@NeonButton
                    val enabled = entries.filter { it.enabled }
                    scope.launch {
                        exporting = true
                        progress = 0
                        error = null
                        try {
                            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                            val fileName = "yingge-${FinalCutStore.sanitizeName(project.name)}-$stamp.mp4"
                            val out = File(File(context.cacheDir, "finalcut").apply { mkdirs() }, fileName)
                            val (w, h) = if (resolution == "1080P") 1080 to 1920 else 720 to 1280
                            val audioTracks = if (includeNarration && narrations.isNotEmpty()) {
                                narrations.map { it.second }
                            } else emptyList()
                            val totalMs = enabled.sumOf { VideoComposer.probe(it.file)?.durationMs ?: 0L }
                            withContext(Dispatchers.IO) {
                                VideoComposer.compose(
                                    context.applicationContext,
                                    VideoComposer.Request(
                                        clips = enabled.map {
                                            VideoComposer.Clip(it.file, keepAudio = keepOriginalAudio)
                                        },
                                        audioTracks = audioTracks,
                                        width = w,
                                        height = h
                                    ),
                                    out
                                ) { p -> progress = p }
                            }
                            val savedPath = withContext(Dispatchers.IO) {
                                FinalCutStore.publishToGallery(context.applicationContext, out, fileName)
                            }
                            withContext(Dispatchers.IO) {
                                val libFile = app.store.saveLibrary("finalcut-$stamp.mp4", out.readBytes())
                                app.assets.recordToolOutput(
                                    libFile,
                                    AssetKind.VIDEO,
                                    name = "${project.name} · 成片",
                                    model = "Media3 Transformer",
                                    size = "${w}x${h}",
                                    resolution = resolution,
                                    duration = (totalMs / 1000).toInt()
                                )
                            }
                            result = CutResult(out, savedPath, ((totalMs + 500) / 1000).toInt())
                            progress = 100
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "合成失败"
                        } finally {
                            exporting = false
                        }
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            GhostButton(
                "取消",
                modifier = Modifier.fillMaxWidth(),
                onClick = { if (!exporting) onDismiss() }
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
