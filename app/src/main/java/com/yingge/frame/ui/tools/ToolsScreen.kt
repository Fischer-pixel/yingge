package com.yingge.frame.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.yingge.frame.data.NodeType
import com.yingge.frame.ui.canvas.IMAGE_MODELS
import com.yingge.frame.ui.canvas.IMAGE_SIZES
import com.yingge.frame.ui.canvas.RESOLUTIONS
import com.yingge.frame.ui.canvas.VIDEO_MODELS
import com.yingge.frame.ui.canvas.TTS_VOICES
import com.yingge.frame.ui.components.AudioPlayerBar
import com.yingge.frame.ui.components.GhostButton
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.components.VideoPreview
import com.yingge.frame.ui.components.YinggeTextField
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Red
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import java.util.Locale

private val tabs = listOf("生图", "视频", "配音", "转写")

@Composable
fun ToolsScreen(onOpenCanvas: () -> Unit) {
    val context = LocalContext.current
    val vm: ToolsViewModel = viewModel()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun addOrHint(type: NodeType) {
        if (vm.addFileToCanvas(type)) toast("已加入当前画布") else toast("先打开一个作品，再加入画布")
    }

    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.setAudio(uri, displayName(context, uri))
    }
    val firstFrameLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.setFirstFrame(uri, displayName(context, uri))
    }
    val recognizerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!text.isNullOrBlank()) {
            vm.setRecognizedText(text)
        } else {
            toast("系统听写没有返回结果")
        }
    }

    var systemTtsReady by remember { mutableStateOf(false) }
    val systemTts = remember {
        TextToSpeech(context) { status -> systemTtsReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { systemTts.stop() }
            runCatching { systemTts.shutdown() }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Cyan.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = Cyan, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("原子工具", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Text(
                    "单点生成，产物自动进入资产库，也能加入画布",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }

        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { index, label ->
                SelectChip(label, tab == index) { tab = index }
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (tab) {
                0 -> ImageTool(
                    vm = vm,
                    onOpenCanvas = onOpenCanvas,
                    onAdd = { addOrHint(NodeType.IMAGE) }
                )
                1 -> VideoTool(
                    vm = vm,
                    pickFirstFrame = { firstFrameLauncher.launch("image/*") },
                    onOpenCanvas = onOpenCanvas,
                    onAdd = { addOrHint(NodeType.VIDEO) }
                )
                2 -> TtsTool(
                    vm = vm,
                    speakSystem = {
                        val text = vm.ttsText.trim()
                        if (text.isEmpty()) {
                            toast("先写一段文字")
                        } else if (!systemTtsReady) {
                            toast("系统语音未就绪，请检查系统 TTS 引擎")
                        } else {
                            systemTts.language = Locale.CHINA
                            systemTts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yingge")
                            toast("已交给系统语音朗读（不生成音频文件）")
                        }
                    },
                    onOpenCanvas = onOpenCanvas,
                    onAdd = { addOrHint(NodeType.AUDIO) }
                )
                else -> SttTool(
                    vm = vm,
                    pickAudio = { audioLauncher.launch("audio/*") },
                    systemListen = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "说出要转写的内容")
                        }
                        runCatching { recognizerLauncher.launch(intent) }
                            .onFailure { toast("本机没有可用的系统听写服务") }
                    },
                    copy = { text ->
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm.setPrimaryClip(ClipData.newPlainText("影格转写", text))
                        toast("已复制")
                    },
                    onAdd = {
                        if (vm.addTextToCanvas(vm.sttResult)) toast("已作为文本节点加入画布")
                        else toast("先打开一个作品，再加入画布")
                    }
                )
            }
        }
    }
}

@Composable
private fun ImageTool(
    vm: ToolsViewModel,
    onOpenCanvas: () -> Unit,
    onAdd: () -> Unit
) {
    YinggeTextField(
        value = vm.imagePrompt,
        onValueChange = { vm.imagePrompt = it },
        label = "画面描述",
        placeholder = "例如：雨夜天台，霓虹反光，女孩握着亮起的旧手机，电影感竖版",
        minLines = 4,
        maxLines = 8
    )
    Column {
        Text("模型", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IMAGE_MODELS.forEach { (id, label) ->
                SelectChip(label, vm.imageModel == id, Modifier.weight(1f)) { vm.imageModel = id }
            }
        }
    }
    Column {
        Text("画幅", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IMAGE_SIZES.forEach { size ->
                SelectChip(
                    when (size) {
                        "1024*1024" -> "1:1"
                        "1280*720" -> "16:9"
                        else -> "9:16"
                    },
                    vm.imageSize == size
                ) { vm.imageSize = size }
            }
        }
    }
    NeonButton(
        if (vm.imageRunning) "生成中…" else "生成图片",
        icon = if (vm.imageRunning) null else Icons.Outlined.AutoAwesome,
        loading = vm.imageRunning,
        modifier = Modifier.fillMaxWidth()
    ) { vm.generateImage() }
    if (vm.imageProgress.isNotBlank()) ProgressLine(vm.imageProgress)
    vm.imageError?.let { ErrorLine(it) }
    vm.imageResult?.let { file ->
        GlassCard(corner = 18.dp) {
            Column(Modifier.padding(10.dp)) {
                AsyncImage(
                    model = file,
                    contentDescription = "生成结果",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("加入画布", icon = Icons.Outlined.Add, modifier = Modifier.weight(1f)) {
                        onAdd()
                    }
                    GhostButton("去画布", modifier = Modifier.weight(1f)) { onOpenCanvas() }
                }
            }
        }
    }
}

@Composable
private fun VideoTool(
    vm: ToolsViewModel,
    pickFirstFrame: () -> Unit,
    onOpenCanvas: () -> Unit,
    onAdd: () -> Unit
) {
    YinggeTextField(
        value = vm.videoPrompt,
        onValueChange = { vm.videoPrompt = it },
        label = "视频描述 / 运镜",
        placeholder = "例如：镜头缓慢推进，雨滴下落，手机屏幕闪烁，女孩抬头",
        minLines = 4,
        maxLines = 8
    )
    Column {
        Text("模型", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VIDEO_MODELS.forEach { (id, label) ->
                SelectChip(label, vm.videoModel == id, Modifier.weight(1f)) {
                    vm.videoModel = id
                    if (id == "happywan" && vm.videoDuration < 5) vm.videoDuration = 10
                }
            }
        }
    }
    Column {
        Text("分辨率", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RESOLUTIONS.forEach { r ->
                SelectChip(r, vm.videoResolution == r) { vm.videoResolution = r }
            }
        }
    }
    Column {
        Text("时长", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        val durations = if (vm.videoModel == "happywan") listOf(5, 10, 20, 30) else listOf(3, 5, 10)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            durations.forEach { d ->
                SelectChip("${d}s", vm.videoDuration == d) { vm.videoDuration = d }
            }
        }
    }
    Column {
        Text("首帧（可选）", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        if (vm.firstFrameUri != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = vm.firstFrameUri,
                    contentDescription = "首帧",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    vm.firstFrameName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { vm.clearFirstFrame() }) {
                    Text("移除", color = Pink)
                }
            }
        } else {
            GhostButton("选择首帧图片", icon = Icons.Outlined.Upload) { pickFirstFrame() }
        }
    }
    NeonButton(
        if (vm.videoRunning) "生成中…" else "生成视频",
        icon = if (vm.videoRunning) null else Icons.Outlined.PlayArrow,
        loading = vm.videoRunning,
        modifier = Modifier.fillMaxWidth()
    ) { vm.generateVideo() }
    if (vm.videoProgress.isNotBlank()) ProgressLine(vm.videoProgress)
    vm.videoError?.let { ErrorLine(it) }
    vm.videoResult?.let { file ->
        GlassCard(corner = 18.dp) {
            Column(Modifier.padding(10.dp)) {
                VideoPreview(file = file, modifier = Modifier.fillMaxWidth().height(240.dp))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("加入画布", icon = Icons.Outlined.Add, modifier = Modifier.weight(1f)) {
                        onAdd()
                    }
                    GhostButton("去画布", modifier = Modifier.weight(1f)) { onOpenCanvas() }
                }
            }
        }
    }
    Text(
        "视频任务在云端排队，通常 1–3 分钟；产物会下载到本机。",
        style = MaterialTheme.typography.labelSmall,
        color = TextTertiary
    )
}

@Composable
private fun TtsTool(
    vm: ToolsViewModel,
    speakSystem: () -> Unit,
    onOpenCanvas: () -> Unit,
    onAdd: () -> Unit
) {
    YinggeTextField(
        value = vm.ttsText,
        onValueChange = { if (it.length <= 600) vm.ttsText = it },
        label = "配音文本",
        placeholder = "输入要朗读的文字，最多 600 字",
        minLines = 5,
        maxLines = 10
    )
    Text(
        "${vm.ttsText.length} / 600 字",
        style = MaterialTheme.typography.labelSmall,
        color = if (vm.ttsText.length > 560) Red else TextTertiary
    )
    Column {
        Text("音色", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TTS_VOICES.forEach { (id, label) ->
                SelectChip(label, vm.ttsVoice == id, Modifier.weight(1f)) { vm.ttsVoice = id }
            }
        }
    }
    NeonButton(
        if (vm.ttsRunning) "合成中…" else "合成语音",
        loading = vm.ttsRunning,
        modifier = Modifier.fillMaxWidth()
    ) { vm.generateTts() }
    if (vm.ttsProgress.isNotBlank()) ProgressLine(vm.ttsProgress)
    vm.ttsError?.let { ErrorLine(it) }
    vm.ttsResult?.let { file ->
        GlassCard(corner = 18.dp) {
            Column(Modifier.padding(12.dp)) {
                AudioPlayerBar(file = file, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("加入画布", icon = Icons.Outlined.Add, modifier = Modifier.weight(1f)) {
                        onAdd()
                    }
                    GhostButton("去画布", modifier = Modifier.weight(1f)) { onOpenCanvas() }
                }
            }
        }
    }
    GhostButton("用系统语音朗读（兜底）", icon = Icons.Outlined.Mic, modifier = Modifier.fillMaxWidth()) {
        speakSystem()
    }
}

@Composable
private fun SttTool(
    vm: ToolsViewModel,
    pickAudio: () -> Unit,
    systemListen: () -> Unit,
    copy: (String) -> Unit,
    onAdd: () -> Unit
) {
    Column {
        Text("本地音频", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        GhostButton(
            vm.sttAudioName.ifBlank { "选择音频文件" },
            icon = Icons.Outlined.Upload,
            modifier = Modifier.fillMaxWidth()
        ) { pickAudio() }
        Spacer(Modifier.height(6.dp))
        Text(
            "支持 wav / mp3 / m4a 等，≤5 分钟；音频以 Base64 直传云端，不需要公网链接。",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NeonButton(
            if (vm.sttRunning) "识别中…" else "开始转写",
            loading = vm.sttRunning,
            modifier = Modifier.weight(1.2f)
        ) { vm.transcribe() }
        GhostButton("系统听写", icon = Icons.Outlined.Mic, modifier = Modifier.weight(1f)) {
            systemListen()
        }
    }
    if (vm.sttProgress.isNotBlank()) ProgressLine(vm.sttProgress)
    vm.sttError?.let { ErrorLine(it) }
    if (vm.sttResult.isNotBlank()) {
        GlassCard(corner = 16.dp) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("转写结果", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Surface2)
                            .clickable { copy(vm.sttResult) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.ContentCopy, null,
                                tint = Cyan, modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "复制",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .padding(2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SelectionContainer {
                    Text(vm.sttResult, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("加入画布", icon = Icons.Outlined.Add, modifier = Modifier.weight(1f)) {
                        onAdd()
                    }
                    GhostButton("复制全文", modifier = Modifier.weight(1f)) {
                        copy(vm.sttResult)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).background(Cyan, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = Cyan)
    }
}

@Composable
private fun ErrorLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Red)
}

private fun displayName(context: android.content.Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) {
            val name = cursor.getString(idx)
            if (!name.isNullOrBlank()) return name
        }
    }
    return uri.lastPathSegment ?: "audio"
}
