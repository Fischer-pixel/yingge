package com.yingge.frame.ui.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yingge.frame.FrameApp
import com.yingge.frame.data.BUILTIN_AUDIO_ASSETS
import com.yingge.frame.data.CanvasNode
import com.yingge.frame.data.NodeAssetVersion
import com.yingge.frame.data.NodeStatus
import com.yingge.frame.data.NodeType
import com.yingge.frame.data.videoMaxDuration
import com.yingge.frame.ui.components.AudioPlayerBar
import com.yingge.frame.ui.components.AudioUrlPlayerBar
import com.yingge.frame.ui.components.GhostButton
import com.yingge.frame.ui.components.ImagePreview
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.components.StatusPill
import com.yingge.frame.ui.components.TypePill
import com.yingge.frame.ui.components.VideoPreview
import com.yingge.frame.ui.components.VideoUrlPreview
import com.yingge.frame.ui.components.YinggeTextField
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Red
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val IMAGE_MODELS = listOf(
    "wan2.7-image" to "Wan 2.7",
    "wan2.7-image-pro" to "Wan 2.7 Pro",
    "qwen-image-3.0-pro" to "Qwen Image"
)
val VIDEO_MODELS = listOf(
    "wan3.0-video" to "Wan 3.0",
    "happywan" to "HappyWan 长视频"
)
val IMAGE_SIZES = listOf("1024*1024", "1280*720", "720*1280")
val RESOLUTIONS = listOf("480P", "720P", "1080P")
val TTS_VOICES = listOf(
    "longanlingxin" to "灵心 · 女声",
    "longanlufeng" to "鲁风 · 男声"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NodeEditorSheet(
    node: CanvasNode,
    projectId: String,
    onDismiss: () -> Unit,
    onSave: (CanvasNode) -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onDelete: () -> Unit,
    onPickAudio: () -> Unit,
    onSelectVersion: (String) -> Unit = {},
    onSaveAsset: (CanvasNode) -> Unit = {}
) {
    val app = LocalContext.current.applicationContext as FrameApp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(node.id) { mutableStateOf(node.title) }
    var prompt by remember(node.id) { mutableStateOf(if (node.type == NodeType.TEXT) node.prompt.ifBlank { node.text } else node.prompt) }
    var model by remember(node.id) { mutableStateOf(node.model) }
    var size by remember(node.id) { mutableStateOf(node.size) }
    var resolution by remember(node.id) { mutableStateOf(node.resolution) }
    var duration by remember(node.id) { mutableStateOf(node.duration) }
    var durationText by remember(node.id) { mutableStateOf(node.duration.toString()) }
    var voice by remember(node.id) { mutableStateOf(node.voice) }
    var mediaUrl by remember(node.id) { mutableStateOf(node.mediaUrl.orEmpty()) }
    var versionId by remember(node.id) {
        mutableStateOf(node.activeVersionId ?: node.versions.lastOrNull()?.id)
    }
    LaunchedEffect(node.activeVersionId, node.versions.size) {
        node.activeVersionId?.let { versionId = it }
    }

    val selectedVersion = node.versions.firstOrNull { it.id == versionId } ?: node.versions.lastOrNull()
    val mediaFile = app.repo.mediaFile(projectId, selectedVersion?.mediaName ?: node.mediaName)
    val running = node.status == NodeStatus.RUNNING
    val refs = if (node.type == NodeType.VIDEO_GEN) app.repo.referenceHints(node.id) else emptyList()
    val effectiveModel = model.ifBlank {
        if (node.type == NodeType.IMAGE_GEN) "wan2.7-image" else if (node.type == NodeType.VIDEO_GEN) "wan3.0-video" else ""
    }
    val maxDuration = videoMaxDuration(effectiveModel)

    fun build(): CanvasNode {
        val chosen = node.versions.firstOrNull { it.id == versionId }
        val finalDuration = if (node.type == NodeType.VIDEO_GEN) duration.coerceIn(2, maxDuration) else duration
        return node.copy(
            title = title.trim(),
            prompt = prompt.trim(),
            model = model.trim(),
            size = size,
            resolution = resolution,
            duration = finalDuration,
            voice = voice,
            mediaName = chosen?.mediaName ?: node.mediaName,
            mediaUrl = chosen?.mediaUrl ?: mediaUrl.trim().ifBlank { null },
            activeVersionId = chosen?.id ?: node.activeVersionId
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface1,
        dragHandle = { Text("　", Modifier.padding(6.dp)) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypePill(node.type)
                Spacer(Modifier.weight(1f))
                StatusPill(node.status, node.statusText)
                TextButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, null, tint = Pink, modifier = Modifier.height(18.dp))
                    Text("删除", color = Pink, style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(12.dp))
            YinggeTextField(
                value = title,
                onValueChange = { title = it },
                label = "标题",
                placeholder = "给这个节点起个名字",
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))

            when (node.type) {
                NodeType.TEXT -> {
                    YinggeTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = "文本内容",
                        placeholder = "写故事、分镜、台词或提示词…",
                        minLines = 6,
                        maxLines = 14
                    )
                    Spacer(Modifier.height(10.dp))
                    GhostButton(
                        "存入资产库",
                        icon = Icons.Outlined.BookmarkAdd,
                        modifier = Modifier.fillMaxWidth()
                    ) { onSaveAsset(build()) }
                }

                NodeType.IMAGE_GEN, NodeType.VIDEO_GEN -> {
                    YinggeTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = if (node.type == NodeType.IMAGE_GEN) "画面描述" else "视频描述 / 运镜",
                        placeholder = if (node.type == NodeType.VIDEO_GEN)
                            "主体、场景、动作、镜头；可用 @图1 / @视频1 / @音频1 引用连线素材"
                        else "主体、环境、光线、景别、质感…",
                        minLines = 4,
                        maxLines = 10
                    )
                    if (node.type == NodeType.VIDEO_GEN) {
                        Spacer(Modifier.height(8.dp))
                        if (refs.isNotEmpty()) {
                            Text(
                                "已连线参考（点击插入）",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                refs.forEach { (token, name) ->
                                    SelectChip("$token · $name", false) {
                                        prompt = (prompt.trimEnd() + " " + token).trim()
                                    }
                                }
                            }
                        } else {
                            Text(
                                "把图片 / 视频 / 音频节点连到本节点后，可在提示词里用 @图1 / @视频1 / @音频1 引用。",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    val models = if (node.type == NodeType.IMAGE_GEN) IMAGE_MODELS else VIDEO_MODELS
                    Text("模型", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        models.forEach { (id, label) ->
                            val selected = model.ifBlank { if (node.type == NodeType.IMAGE_GEN) "wan2.7-image" else "wan3.0-video" } == id
                            SelectChip(label, selected, Modifier.weight(1f)) {
                                model = id
                                if (node.type == NodeType.VIDEO_GEN) {
                                    val limit = videoMaxDuration(id)
                                    if (duration > limit) {
                                        duration = limit
                                        durationText = limit.toString()
                                    }
                                    if (id == "happywan" && duration < 5) {
                                        duration = 10
                                        durationText = "10"
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (node.type == NodeType.IMAGE_GEN) {
                        Text("画幅", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IMAGE_SIZES.forEach { s ->
                                SelectChip(
                                    when (s) { "1024*1024" -> "1:1"; "1280*720" -> "16:9"; else -> "9:16" },
                                    size == s
                                ) { size = s }
                            }
                        }
                    } else {
                        Text("分辨率", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RESOLUTIONS.forEach { r ->
                                SelectChip(r, resolution == r) { resolution = r }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("时长（秒）", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        val durations = if (model == "happywan") listOf(5, 10, 20, 30, 45)
                        else listOf(3, 5, 10, 15, 30)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            durations.forEach { d ->
                                SelectChip("${d}s", duration == d) {
                                    duration = d
                                    durationText = d.toString()
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        YinggeTextField(
                            value = durationText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(3)
                                durationText = digits
                                digits.toIntOrNull()?.let { duration = it.coerceIn(2, maxDuration) }
                            },
                            label = "自定义时长（2–${maxDuration} 秒的任意整数）",
                            placeholder = "例如 8",
                            singleLine = true
                        )
                    }
                }

                NodeType.TTS -> {
                    YinggeTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = "配音文本（≤600 字）",
                        placeholder = "连接一个文本节点，或直接输入…",
                        minLines = 4,
                        maxLines = 10
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("音色", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TTS_VOICES.forEach { (id, label) ->
                            SelectChip(label, voice == id, Modifier.weight(1f)) { voice = id }
                        }
                    }
                }

                NodeType.STT -> {
                    Text("输入音频", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onPickAudio) {
                        Icon(Icons.Outlined.Upload, null, tint = Violet, modifier = Modifier.height(16.dp))
                        Spacer(Modifier.padding(3.dp))
                        Text(
                            mediaFile?.name ?: "选择本地音频（或连接音频节点）",
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "音频只在本机保存，识别时以加密传输发往云端模型，最大 5 分钟。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    if (node.text.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Text("识别结果", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(node.text, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        }
                        Spacer(Modifier.height(10.dp))
                        GhostButton(
                            "把转写存入资产库",
                            icon = Icons.Outlined.BookmarkAdd,
                            modifier = Modifier.fillMaxWidth()
                        ) { onSaveAsset(build()) }
                    }
                }

                NodeType.IMAGE, NodeType.VIDEO, NodeType.AUDIO -> {
                    Text("素材", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    if (mediaFile == null && mediaUrl.isBlank()) {
                        Text("尚未导入素材，可在画布菜单里导入。", color = TextTertiary, style = MaterialTheme.typography.bodySmall)
                    }
                    if (node.type == NodeType.AUDIO || node.type == NodeType.VIDEO) {
                        Spacer(Modifier.height(10.dp))
                        YinggeTextField(
                            value = mediaUrl,
                            onValueChange = { mediaUrl = it },
                            label = if (node.type == NodeType.AUDIO) "公网音频链接（可选）" else "公网视频链接（可选）",
                            placeholder = if (node.type == NodeType.AUDIO) "https://…/voice.mp3" else "https://…/reference.mp4",
                            singleLine = true
                        )
                        Text(
                            if (node.type == NodeType.AUDIO)
                                "可直接作为 HappyWan / Wan3.0 的 @音频参考；本地 TTS 也能以 Base64 直传。"
                            else "本地视频无法直接当参考视频；填公网 mp4 URL 后可在视频提示词里 @视频1。",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    if (node.type == NodeType.AUDIO) {
                        Spacer(Modifier.height(12.dp))
                        Text("内置参考音频", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BUILTIN_AUDIO_ASSETS.forEach { asset ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                        .background(com.yingge.frame.ui.theme.Surface2.copy(alpha = 0.55f))
                                        .clickable {
                                            mediaUrl = asset.url
                                            if (title.isBlank()) title = "${asset.name} · ${asset.tag}"
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${asset.name} · ${asset.tag}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("使用", style = MaterialTheme.typography.labelSmall, color = Violet)
                                }
                            }
                        }
                        Text(
                            "音频来自百炼官方 CosyVoice 音色试听，第三方平台的配音同源；链接公网可访问。",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    if (mediaUrl.isNotBlank() && (node.type == NodeType.AUDIO || node.type == NodeType.VIDEO)) {
                        Spacer(Modifier.height(10.dp))
                        if (node.type == NodeType.AUDIO) {
                            AudioUrlPlayerBar(mediaUrl, label = title.ifBlank { "参考音频" })
                        } else {
                            VideoUrlPreview(
                                url = mediaUrl,
                                modifier = Modifier.fillMaxWidth().height(190.dp),
                                autoPlay = true
                            )
                        }
                    }
                }
            }

            if (node.error != null) {
                Spacer(Modifier.height(12.dp))
                Text(node.error, style = MaterialTheme.typography.bodySmall, color = Red)
            }

            if (mediaFile != null && mediaFile.exists()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    if (node.versions.size > 1) "当前版本预览" else "输出",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                when {
                    node.type == NodeType.VIDEO || node.type == NodeType.VIDEO_GEN -> {
                        VideoPreview(
                            file = mediaFile,
                            modifier = Modifier.fillMaxWidth().height(210.dp),
                            autoPlay = true
                        )
                    }
                    node.type == NodeType.AUDIO || node.type == NodeType.TTS -> {
                        AudioPlayerBar(file = mediaFile, modifier = Modifier.fillMaxWidth())
                        val shownText = selectedVersion?.text?.takeIf { it.isNotBlank() } ?: node.text
                        if ((node.type == NodeType.TTS || node.versions.isNotEmpty()) && shownText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                shownText,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    else -> {
                        ImagePreview(
                            file = mediaFile,
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                    }
                }
            }

            val canSaveAsset = mediaFile?.exists() == true ||
                mediaUrl.isNotBlank() ||
                selectedVersion?.mediaUrl?.isNotBlank() == true
            if (canSaveAsset) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "当前素材可复用到其他作品",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onSaveAsset(build()) }) {
                        Icon(
                            Icons.Outlined.BookmarkAdd,
                            null,
                            tint = Violet,
                            modifier = Modifier.height(16.dp)
                        )
                        Text("存入资产库", color = Violet, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (node.versions.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("素材版本", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "共 ${node.versions.size} 个 · 点击切换当前素材",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    node.versions.reversed().forEach { v ->
                        val number = node.versions.indexOf(v) + 1
                        SelectChip("V$number", v.id == selectedVersion?.id) {
                            versionId = v.id
                            onSelectVersion(v.id)
                        }
                    }
                }
                selectedVersion?.let { v ->
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        VersionDetailCard(
                            version = v,
                            nodeType = node.type,
                            modifier = Modifier.fillMaxWidth(0.92f)
                        )
                    }
                }
            }

            if (node.status == NodeStatus.RUNNING && node.statusText.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(node.statusText, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("保存", modifier = Modifier.weight(0.8f)) { onSave(build()) }
                if (node.type.isGenerator) {
                    if (running) {
                        GhostButton("停止", modifier = Modifier.weight(1.2f)) { onStop() }
                    } else {
                        NeonButton(
                            when (node.type) {
                                NodeType.IMAGE_GEN -> "生成图片"
                                NodeType.VIDEO_GEN -> "生成视频"
                                NodeType.TTS -> "合成语音"
                                else -> "开始转写"
                            },
                            icon = Icons.Outlined.PlayArrow,
                            modifier = Modifier.weight(1.2f),
                            enabled = true
                        ) {
                            onSave(build())
                            onRun()
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "生成任务在后台执行，产物自动保存到本机；离开此页不会中断。",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}

@Composable
private fun VersionDetailCard(
    version: NodeAssetVersion,
    nodeType: NodeType,
    modifier: Modifier = Modifier
) {
    val time = remember(version.createdAt) {
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(version.createdAt))
    }
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Surface2.copy(alpha = 0.55f))
            .padding(12.dp)
    ) {
        Text("本次生成参数", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        VersionParamRow("生成时间", time)
        if (version.model.isNotBlank()) VersionParamRow("模型", version.model)
        when (nodeType) {
            NodeType.IMAGE, NodeType.IMAGE_GEN -> {
                if (version.size.isNotBlank()) VersionParamRow("尺寸", version.size)
            }
            NodeType.VIDEO, NodeType.VIDEO_GEN -> {
                if (version.resolution.isNotBlank()) VersionParamRow("分辨率", version.resolution)
                if (version.duration > 0) VersionParamRow("时长", "${version.duration} 秒")
            }
            NodeType.AUDIO, NodeType.TTS -> {
                if (version.voice.isNotBlank()) VersionParamRow("音色", version.voice)
            }
            else -> Unit
        }
        if (version.prompt.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("提示词", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            Spacer(Modifier.height(2.dp))
            Text(
                version.prompt,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun VersionParamRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            modifier = Modifier.width(64.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

fun defaultTitleFor(type: NodeType): String = when (type) {
    NodeType.TEXT -> "文本"
    NodeType.IMAGE -> "图片素材"
    NodeType.VIDEO -> "视频素材"
    NodeType.AUDIO -> "音频素材"
    NodeType.IMAGE_GEN -> "AI 画面"
    NodeType.VIDEO_GEN -> "AI 视频"
    NodeType.TTS -> "AI 配音"
    NodeType.STT -> "语音转写"
}

fun mediaExt(uriType: String?, fallback: String): String = when {
    uriType == null -> fallback
    uriType.contains("jpeg") -> "jpg"
    uriType.contains("png") -> "png"
    uriType.contains("webp") -> "webp"
    uriType.contains("mp4") -> "mp4"
    uriType.contains("quicktime") -> "mov"
    uriType.contains("mpeg") -> "mp3"
    uriType.contains("wav") -> "wav"
    uriType.contains("m4a") -> "m4a"
    uriType.contains("aac") -> "aac"
    else -> uriType.substringAfterLast('/')
}
