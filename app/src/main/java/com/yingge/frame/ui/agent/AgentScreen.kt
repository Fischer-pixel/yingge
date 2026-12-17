package com.yingge.frame.ui.agent

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.yingge.frame.FrameApp
import com.yingge.frame.agent.AgentSession
import com.yingge.frame.agent.VoiceInputManager
import com.yingge.frame.data.AGENT_MODELS
import com.yingge.frame.data.ChatAttachment
import com.yingge.frame.data.ChatMessage
import com.yingge.frame.data.Conversation
import com.yingge.frame.data.THINKING_LEVELS
import com.yingge.frame.data.thinkingLabel
import com.yingge.frame.ui.components.EmptyHint
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.MarkdownText
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.components.YinggeTextField
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.GradPrimary
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Red
import com.yingge.frame.ui.theme.Stroke
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import com.yingge.frame.ui.theme.VioletDeep
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentScreen(onOpenCanvas: () -> Unit, onOpenSkills: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val project by app.repo.current.collectAsStateWithLifecycle()
    val skills by app.skills.skills.collectAsStateWithLifecycle()
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val vm: AgentViewModel = viewModel()
    val running by vm.running.collectAsStateWithLifecycle()
    val skillId by vm.skillId.collectAsStateWithLifecycle()
    val pending by vm.attachments.collectAsStateWithLifecycle()
    val importingDocs by vm.importingDocs.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val liveTools by vm.liveTools.collectAsStateWithLifecycle()
    val liveNote by vm.liveNote.collectAsStateWithLifecycle()
    val runProjectId by vm.runProjectId.collectAsStateWithLifecycle()
    val editingLast by vm.editingLast.collectAsStateWithLifecycle()
    val editText by vm.editText.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val voiceDraft by vm.voiceDraft.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var showDelete by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val rawMessages = project?.messages ?: emptyList()
    val messages = rawMessages.filterNot { it.hiddenInUi }
    val conversation = project?.activeConversation
    val compactionSummary = conversation?.compactionSummary.orEmpty()
    val compactedCount = if (compactionSummary.isNotBlank()) {
        val idx = rawMessages.indexOfFirst { it.id == conversation?.compactedThroughId }
        if (idx >= 0) idx + 1 else rawMessages.size
    } else 0
    val lastUserIndex = messages.indexOfLast { it.role == "user" }
    val lastAssistantIndex = messages.indexOfLast { it.role == "assistant" }
    val conversations = project?.conversations?.sortedByDescending { it.updatedAt } ?: emptyList()
    val installed = skills.filter { it.installed }
    val selectedSkill = installed.firstOrNull { it.id == skillId }
    val showRun = running && runProjectId == project?.id

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) vm.attachImage(uri) }

    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vm.attachDocument(uri) }

    val voicePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.startVoiceInput() else vm.reportVoicePermissionDenied()
    }

    fun onVoiceClick() {
        when {
            voiceState.recording -> vm.finishVoiceInput()
            voiceState.recognizing -> Unit
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED -> vm.startVoiceInput()
            else -> voicePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose { vm.onAgentScreenLeave() }
    }

    LaunchedEffect(messages.size, liveTools.size, showRun, error, project?.id, liveNote) {
        val total = messages.size + (if (showRun) liveTools.size else 0) +
            (if (showRun) 1 else 0) + (if (error != null) 1 else 0)
        if (total > 0) listState.animateScrollToItem(total - 1)
    }
    LaunchedEffect(editText) {
        editText?.let {
            input = it
            vm.consumeEditText()
        }
    }
    LaunchedEffect(voiceDraft) {
        voiceDraft?.let { spoken ->
            input = appendVoiceText(input, spoken)
            vm.consumeVoiceDraft()
        }
    }
    LaunchedEffect(skills) {
        if (skillId != null && skills.none { it.id == skillId && it.installed }) vm.selectSkill(null)
    }
    LaunchedEffect(project?.id) {
        input = ""
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
    ) {
        AgentHeader(
            projectName = project?.name ?: "未打开作品",
            hasConversation = project?.activeConversation != null,
            conversationCount = conversations.size,
            onHistory = { showHistory = true },
            onNew = { vm.newConversation() },
            onDelete = { showDelete = true }
        )

        SkillRow(
            installed = installed,
            skillId = skillId,
            onSelect = vm::selectSkill,
            onOpenSkills = onOpenSkills
        )

        ModelRow(
            model = settings.llmModel,
            thinking = settings.thinkingLevel,
            forceThinking = AGENT_MODELS.firstOrNull { it.id == settings.llmModel }?.forceThinking == true,
            onModel = vm::setModel,
            onThinking = vm::setThinking
        )

        if (selectedSkill != null) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp),
                corner = 14.dp
            ) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(Cyan, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        selectedSkill.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (project == null) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyHint(
                        title = "Agent 需要一个画布",
                        desc = "新建作品后，Agent 才能在上面创建节点、连线并执行。",
                        icon = Icons.Outlined.AutoAwesome
                    )
                    NeonButton("去新建画布", icon = Icons.Outlined.Add, modifier = Modifier.width(180.dp)) {
                        onOpenCanvas()
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty() && !showRun && error == null) {
                    item {
                        AgentWelcome(
                            hasHistory = conversations.isNotEmpty(),
                            onPick = { text ->
                                input = text
                                vm.send(text)
                            },
                            onHistory = { showHistory = true }
                        )
                    }
                }
                if (compactionSummary.isNotBlank() && messages.isNotEmpty()) {
                    item(key = "checkpoint") {
                        CheckpointBanner(compactedCount)
                    }
                }
                itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
                    MessageBubble(
                        message = msg,
                        projectId = project?.id.orEmpty(),
                        isLatestAssistant = index == lastAssistantIndex && lastUserIndex >= 0 && !running,
                        isLatestUser = index == lastUserIndex && !running,
                        onRegenerate = vm::regenerate,
                        onEditPrevious = vm::beginEditLast
                    )
                }
                if (showRun) {
                    items(liveTools, key = { "live-${it.id}" }) { tool ->
                        MessageBubble(
                            message = tool,
                            projectId = project?.id.orEmpty()
                        )
                    }
                }
                if (error != null) {
                    item {
                        ErrorBubble(error!!, onDismiss = vm::dismissError)
                    }
                }
                if (showRun) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AssistantAvatar()
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Surface1)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    liveNote ?: "正在思考、调用工具…（最多 ${settings.agentToolRounds} 轮）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextTertiary
                                )
                            }
                        }
                    }
                }
            }

            if (pending.isNotEmpty() || importingDocs.isNotEmpty()) {
                AttachmentStrip(
                    projectId = project?.id.orEmpty(),
                    attachments = pending,
                    importingDocs = importingDocs,
                    onRemove = vm::removeAttachment
                )
            }

            if (voiceState.recording || voiceState.recognizing || voiceState.error != null) {
                VoiceInputStrip(
                    state = voiceState,
                    onCancel = vm::cancelVoiceInput,
                    onFinish = vm::finishVoiceInput,
                    onDismissError = vm::dismissVoiceError
                )
            }

            if (editingLast) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Edit, null, tint = Cyan, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "正在编辑上一条消息，发送后替换原来的问答",
                        style = MaterialTheme.typography.labelSmall,
                        color = Cyan,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "取消",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.clickable {
                            input = ""
                            vm.cancelEditLast()
                        }
                    )
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Surface2)
                        .clickable { showAttachSheet = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Add, "添加图片或文档",
                        tint = TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                YinggeTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = "口述或输入你的需求，也可上传剧本 / 文档…",
                    minLines = 1,
                    maxLines = 4,
                    trailingIcon = {
                        VoiceMicButton(
                            recording = voiceState.recording,
                            recognizing = voiceState.recognizing,
                            onClick = { onVoiceClick() }
                        )
                    }
                )
                Spacer(Modifier.width(10.dp))
                if (running) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Red.copy(alpha = 0.9f))
                            .clickable { vm.stop() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Stop, "停止", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                } else {
                    val canSend = (input.isNotBlank() || pending.isNotEmpty()) && importingDocs.isEmpty()
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) Brush.linearGradient(GradPrimary)
                                else Brush.linearGradient(listOf(Surface2, Surface2))
                            )
                            .clickable(enabled = canSend) {
                                val text = input
                                input = ""
                                vm.send(text)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Send, "发送",
                            tint = if (canSend) Ink else TextTertiary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = Surface1,
            title = { Text("删除当前对话？", color = TextPrimary) },
            text = { Text("只删除聊天记录，画布节点会保留。", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { showDelete = false; vm.deleteCurrentConversation() }) {
                    Text("删除", color = Pink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("取消", color = TextSecondary) }
            }
        )
    }

    if (showHistory && project != null) {
        ModalBottomSheet(
            onDismissRequest = { showHistory = false },
            containerColor = Surface1,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ConversationHistory(
                conversations = conversations,
                activeId = project?.activeConversationId,
                onSelect = { id ->
                    vm.selectConversation(id)
                    showHistory = false
                },
                onDelete = vm::deleteConversation,
                onNew = {
                    vm.newConversation()
                    showHistory = false
                }
            )
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = Surface1,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text("添加素材", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "图片直接作为视觉输入；文档在发送后由 Agent 解析成文本。",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
                Spacer(Modifier.height(14.dp))
                AttachOption(
                    icon = Icons.Outlined.Image,
                    title = "图片",
                    desc = "从相册选择，自动压缩长边到 1568",
                    onClick = {
                        showAttachSheet = false
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
                AttachOption(
                    icon = Icons.Outlined.Description,
                    title = "文档",
                    desc = "PDF / Word（.docx）/ Markdown / TXT，发送后解析，最多保留 6 万字",
                    onClick = {
                        showAttachSheet = false
                        documentPicker.launch(arrayOf("*/*"))
                    }
                )
            }
        }
    }
}

@Composable
private fun AttachOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface2.copy(alpha = 0.6f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(38.dp)
                .background(Cyan.copy(alpha = 0.12f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Cyan, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(desc, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
    }
}

@Composable
private fun AgentHeader(
    projectName: String,
    hasConversation: Boolean,
    conversationCount: Int,
    onHistory: () -> Unit,
    onNew: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Violet, Cyan))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.AutoAwesome, null, tint = Ink, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Agent", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
            Text(projectName, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
        HeaderIcon(Icons.Outlined.History, "历史对话", badge = conversationCount, onClick = onHistory)
        HeaderIcon(Icons.Outlined.AddComment, "新对话", onClick = onNew)
        if (hasConversation) {
            HeaderIcon(Icons.Outlined.Delete, "删除当前对话", onClick = onDelete)
        }
    }
}

@Composable
private fun HeaderIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    badge: Int = 0,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = TextTertiary, modifier = Modifier.size(18.dp))
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 3.dp)
                    .size(13.dp)
                    .background(Cyan, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    badge.coerceAtMost(9).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Ink
                )
            }
        }
    }
}

@Composable
private fun SkillRow(
    installed: List<com.yingge.frame.data.Skill>,
    skillId: String?,
    onSelect: (String?) -> Unit,
    onOpenSkills: () -> Unit
) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SelectChip("通用", skillId == null) { onSelect(null) }
        installed.forEach { skill ->
            SelectChip("${skill.emoji} ${skill.name}", skillId == skill.id) { onSelect(skill.id) }
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, Stroke, RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenSkills)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Extension, null, tint = TextTertiary, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("技能库", style = MaterialTheme.typography.labelMedium, color = TextTertiary)
            }
        }
    }
}

@Composable
private fun ModelRow(
    model: String,
    thinking: String,
    forceThinking: Boolean,
    onModel: (String) -> Unit,
    onThinking: (String) -> Unit
) {
    var modelMenu by remember { mutableStateOf(false) }
    var thinkingMenu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            SmallControl("模型 · ${model}", onClick = { modelMenu = true })
            DropdownMenu(
                expanded = modelMenu,
                onDismissRequest = { modelMenu = false },
                modifier = Modifier.heightIn(max = 420.dp)
            ) {
                AGENT_MODELS.forEach { info ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    info.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (info.id == model) Cyan else TextPrimary
                                )
                                Text(
                                    info.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary
                                )
                            }
                        },
                        onClick = {
                            onModel(info.id)
                            modelMenu = false
                        }
                    )
                }
            }
        }
        Box {
            SmallControl(
                "思考 · ${thinkingLabel(thinking)}" + if (forceThinking && thinking == "off") "（模型强制）" else "",
                onClick = { thinkingMenu = true }
            )
            DropdownMenu(expanded = thinkingMenu, onDismissRequest = { thinkingMenu = false }) {
                THINKING_LEVELS.forEach { (level, label) ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (level == thinking) Cyan else TextPrimary
                                )
                                Text(
                                    when (level) {
                                        "off" -> "不请求推理，速度最快"
                                        "low" -> "轻量推理"
                                        "medium" -> "默认强度"
                                        "high" -> "复杂编排 / 长剧本"
                                        else -> "最大推理预算"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary
                                )
                            }
                        },
                        onClick = {
                            onThinking(level)
                            thinkingMenu = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallControl(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Surface2.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun AgentWelcome(
    hasHistory: Boolean,
    onPick: (String) -> Unit,
    onHistory: () -> Unit
) {
    val prompts = listOf(
        "把画布上的文字拆成 3 个镜头，并连成生图 → 生视频",
        "写一个雨夜天台的悬疑短剧，先给我分镜",
        "帮我写一条 30 秒口播，再合成配音",
        "用 HappyWan 扩一条 30 秒多镜头短片，带音色参考"
    )
    GlassCard(corner = 20.dp) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssistantAvatar()
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("影格 Agent", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "会拆剧本、建节点、看图、写提示词",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "直接描述你想拍什么。每条对话单独记忆，发送后立即出现在历史里。",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(14.dp))
            prompts.forEach { p ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface2.copy(alpha = 0.5f))
                        .border(1.dp, Stroke.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .clickable { onPick(p) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Bolt, null, tint = Cyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(p, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
            if (hasHistory) {
                TextButton(onClick = onHistory) {
                    Icon(Icons.Outlined.History, null, tint = Violet, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("查看历史对话", color = Violet)
                }
            }
        }
    }
}

@Composable
private fun CheckpointBanner(compactedCount: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Cyan.copy(alpha = 0.06f))
            .border(1.dp, Cyan.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.History, null, tint = Cyan, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            if (compactedCount > 0) {
                "较早的 $compactedCount 条消息已压缩为检查点摘要，原始记录仍保存在本机"
            } else {
                "较早的消息已压缩为检查点摘要，原始记录仍保存在本机"
            },
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
    }
}

@Composable
private fun ErrorBubble(message: String, onDismiss: () -> Unit) {    Row(Modifier.fillMaxWidth()) {
        AssistantAvatar()
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                .background(Red.copy(alpha = 0.10f))
                .border(1.dp, Red.copy(alpha = 0.35f), RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column {
                MarkdownText(message, color = TextPrimary)
                TextButton(onClick = onDismiss) {
                    Text("知道了", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun VoiceMicButton(
    recording: Boolean,
    recognizing: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                when {
                    recording -> Red
                    recognizing -> Surface2
                    else -> Cyan.copy(alpha = 0.12f)
                }
            )
            .clickable(enabled = !recognizing, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
            recognizing -> CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = Cyan,
                strokeWidth = 2.dp
            )
            recording -> Icon(
                Icons.Outlined.Stop,
                "完成录音",
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
            else -> Icon(
                Icons.Outlined.Mic,
                "语音输入",
                tint = Cyan,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun VoiceInputStrip(
    state: VoiceInputManager.State,
    onCancel: () -> Unit,
    onFinish: () -> Unit,
    onDismissError: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    when {
        state.recording -> Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp)
                .clip(shape)
                .background(Red.copy(alpha = 0.10f))
                .border(1.dp, Red.copy(alpha = 0.35f), shape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).background(Red, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(
                "正在聆听 ${formatVoiceTime(state.elapsedMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
            Spacer(Modifier.width(10.dp))
            VoiceWaveform(
                levels = state.levels,
                modifier = Modifier
                    .weight(1f)
                    .height(22.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "取消",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Spacer(Modifier.width(4.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(Cyan)
                    .clickable(onClick = onFinish)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Check, null, tint = Ink, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("完成", style = MaterialTheme.typography.labelMedium, color = Ink)
            }
        }

        state.recognizing -> Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp)
                .clip(shape)
                .background(Surface2.copy(alpha = 0.7f))
                .border(1.dp, Stroke.copy(alpha = 0.6f), shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = Cyan,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                state.progress.ifBlank { "正在识别语音…" },
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            Text(
                "取消",
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        state.error != null -> Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp)
                .clip(shape)
                .background(Red.copy(alpha = 0.10f))
                .border(1.dp, Red.copy(alpha = 0.35f), shape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Warning, null, tint = Red, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                state.error.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = Red,
                modifier = Modifier.weight(1f)
            )
            Text(
                "知道了",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismissError)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun VoiceWaveform(levels: List<Float>, modifier: Modifier = Modifier) {
    val bars = remember(levels) {
        if (levels.size >= 14) levels.takeLast(14) else List(14 - levels.size) { 0f } + levels
    }
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        bars.forEach { level ->
            val boosted = (level * 3.2f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .weight(1f)
                    .height((3f + boosted * 17f).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Cyan.copy(alpha = if (level > 0.01f) 0.9f else 0.25f))
            )
        }
    }
}

private fun formatVoiceTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
}

private fun appendVoiceText(existing: String, spoken: String): String {
    val text = spoken.trim()
    if (text.isEmpty()) return existing
    if (existing.isBlank()) return text
    fun asciiWord(c: Char): Boolean = c.code < 128 && c.isLetterOrDigit()
    val sep = if ((asciiWord(existing.last()) || existing.last().isWhitespace()) && asciiWord(text.first())) " " else ""
    return existing.trimEnd() + sep + text
}

@Composable
private fun AttachmentStrip(
    projectId: String,
    attachments: List<ChatAttachment>,
    importingDocs: List<AgentSession.ImportingDoc>,
    onRemove: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        importingDocs.forEach { doc ->
            Row(
                Modifier
                    .height(58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Surface2)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = Cyan,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.widthIn(max = 160.dp)) {
                    Text(
                        doc.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "正在添加…",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }
        attachments.forEach { att ->
            Box {
                if (att.isDocument) {
                    val failed = att.state == ChatAttachment.STATE_ERROR
                    val meta = when (att.state) {
                        ChatAttachment.STATE_PENDING -> "发送后解析"
                        ChatAttachment.STATE_ERROR -> "解析失败，发送时重试"
                        else -> if (att.truncated) "${att.chars} 字 · 已截断" else "${att.chars} 字"
                    }
                    Row(
                        Modifier
                            .height(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Surface2)
                            .padding(start = 10.dp, end = 28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Description,
                            null,
                            tint = if (failed) Red else Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.widthIn(max = 150.dp)) {
                            Text(
                                att.fileName.ifBlank { "文档" },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (failed) Red else TextTertiary
                            )
                        }
                    }
                } else {
                    AsyncImage(
                        model = app.repo.mediaFile(projectId, att.mediaName),
                        contentDescription = "待发送图片",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Surface2)
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(18.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .clickable { onRemove(att.identity) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, "移除", tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    projectId: String,
    isLatestAssistant: Boolean = false,
    isLatestUser: Boolean = false,
    onRegenerate: (() -> Unit)? = null,
    onEditPrevious: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    fun copyText() {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("影格对话", message.content))
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }
    when (message.role) {
        "user" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Column(
                Modifier.fillMaxWidth(0.84f),
                horizontalAlignment = Alignment.End
            ) {
                if (message.attachments.isNotEmpty()) {
                    val docs = message.attachments.filter { it.isDocument }
                    val images = message.attachments.filterNot { it.isDocument }
                    if (docs.isNotEmpty()) {
                        Column(
                            Modifier.padding(bottom = 6.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            docs.forEach { att ->
                                val failed = att.state == ChatAttachment.STATE_ERROR
                                val meta = when (att.state) {
                                    ChatAttachment.STATE_PENDING -> "待解析"
                                    ChatAttachment.STATE_ERROR -> "解析失败"
                                    else -> if (att.truncated) "${att.chars}字·截断" else "${att.chars}字"
                                }
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Surface2)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Description,
                                        null,
                                        tint = if (failed) Red else Cyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        att.fileName.ifBlank { "文档" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 180.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (failed) Red else TextTertiary
                                    )
                                }
                            }
                        }
                    }
                    if (images.isNotEmpty()) {
                        Row(
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            images.forEach { att ->
                                AsyncImage(
                                    model = app.repo.mediaFile(projectId, att.mediaName),
                                    contentDescription = "图片",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Surface2)
                                )
                            }
                        }
                    }
                }
                if (message.content.isNotBlank()) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                            .background(Brush.linearGradient(listOf(VioletDeep, Color(0xFF4C2BB8))))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        SelectionContainer {
                            Text(message.content, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                        }
                    }
                }
                if (message.content.isNotBlank() || isLatestUser) {
                    Row(
                        Modifier.padding(top = 2.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (message.content.isNotBlank()) {
                            MessageAction(Icons.Outlined.ContentCopy, "复制消息", ::copyText)
                        }
                        if (isLatestUser) {
                            MessageAction(Icons.Outlined.Edit, "重新编辑") { onEditPrevious?.invoke() }
                        }
                    }
                }
            }
        }

        "skill" -> Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(22.dp)
                    .background(Violet.copy(alpha = 0.14f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Extension,
                    null,
                    tint = Violet,
                    modifier = Modifier.size(12.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "技能 · ${message.content}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }

        "tool" -> {
            val error = message.toolState == "error"
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(22.dp)
                        .background(
                            if (error) Red.copy(alpha = 0.15f) else Cyan.copy(alpha = 0.12f),
                            RoundedCornerShape(7.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (error) Icons.Outlined.Warning else Icons.Outlined.Bolt,
                        null,
                        tint = if (error) Red else Cyan,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "${message.toolName ?: "工具"} · ${message.content}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (error) Red else TextTertiary
                )
            }
        }

        else -> Row(Modifier.fillMaxWidth()) {
            AssistantAvatar()
            Spacer(Modifier.width(8.dp))
            val isError = message.toolState == "error"
            val shape = RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp)
            Column(Modifier.fillMaxWidth(0.9f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(if (isError) Red.copy(alpha = 0.10f) else Surface1)
                        .border(
                            1.dp,
                            if (isError) Red.copy(alpha = 0.35f) else Stroke.copy(alpha = 0.7f),
                            shape
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    SelectionContainer {
                        MarkdownText(message.content, color = TextPrimary)
                    }
                }
                Row(
                    Modifier.padding(top = 2.dp, start = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.content.isNotBlank()) {
                        MessageAction(Icons.Outlined.ContentCopy, "复制回复", ::copyText)
                    }
                    if (isLatestAssistant) {
                        MessageAction(Icons.Outlined.Refresh, "重新生成") { onRegenerate?.invoke() }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = TextTertiary, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun ConversationHistory(
    conversations: List<Conversation>,
    activeId: String?,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onNew: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("历史对话", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onNew) {
                Icon(Icons.Outlined.Add, null, tint = Cyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("新对话", color = Cyan)
            }
        }
        Text(
            "每条对话独立记忆，可随时回看继续。",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
        Spacer(Modifier.height(10.dp))
        if (conversations.isEmpty()) {
            Text("还没有历史对话", color = TextTertiary, style = MaterialTheme.typography.bodySmall)
        } else {
            LazyColumn(
                Modifier.heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(conversations, key = { it.id }) { c ->
                    val active = c.id == activeId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) Cyan.copy(alpha = 0.10f) else Surface2.copy(alpha = 0.5f))
                            .clickable { onSelect(c.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                c.title.ifBlank { "未命名对话" },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) Cyan else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${c.messages.count { it.role == "user" }} 轮 · " +
                                    DateUtils.getRelativeTimeSpanString(
                                        c.updatedAt,
                                        System.currentTimeMillis(),
                                        DateUtils.MINUTE_IN_MILLIS
                                    ),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable { onDelete(c.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Delete, "删除对话",
                                tint = TextTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantAvatar() {
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Violet, Cyan))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "✦",
            color = Ink,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}
