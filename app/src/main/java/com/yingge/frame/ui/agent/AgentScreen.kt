package com.yingge.frame.ui.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yingge.frame.FrameApp
import com.yingge.frame.data.ChatMessage
import com.yingge.frame.ui.components.EmptyHint
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.components.YinggeTextField
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.GradPrimary
import com.yingge.frame.ui.theme.Green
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

@Composable
fun AgentScreen(onOpenCanvas: () -> Unit, onOpenSkills: () -> Unit) {
    val app = LocalContext.current.applicationContext as FrameApp
    val project by app.repo.current.collectAsStateWithLifecycle()
    val skills by app.skills.skills.collectAsStateWithLifecycle()
    val vm: AgentViewModel = viewModel()
    val running by vm.running.collectAsStateWithLifecycle()
    val skillId by vm.skillId.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var showClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val messages = project?.messages ?: emptyList()
    val installed = skills.filter { it.installed }
    val selectedSkill = installed.firstOrNull { it.id == skillId }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LaunchedEffect(skills) {
        if (skillId != null && skills.none { it.id == skillId && it.installed }) vm.selectSkill(null)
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
                Text(
                    project?.name ?: "未打开作品",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
            if (messages.isNotEmpty()) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { showClear = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Delete, "清空对话", tint = TextTertiary, modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectChip("通用", skillId == null) { vm.selectSkill(null) }
            installed.forEach { skill ->
                SelectChip("${skill.emoji} ${skill.name}", skillId == skill.id) { vm.selectSkill(skill.id) }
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

        if (selectedSkill != null) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 10.dp),
                corner = 14.dp
            ) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(Cyan, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        selectedSkill.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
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
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item { AgentWelcome(onPick = { text ->
                        input = text
                        vm.send(text)
                    }) }
                }
                items(messages, key = { it.id }) { msg ->
                    MessageBubble(msg)
                }
                if (running) {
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
                                    "正在思考、调用工具…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextTertiary
                                )
                            }
                        }
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                YinggeTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = "说出你想拍的镜头，或让我拆解画布…",
                    minLines = 1,
                    maxLines = 4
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
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (input.isNotBlank()) Brush.linearGradient(GradPrimary)
                                else Brush.linearGradient(listOf(Surface2, Surface2))
                            )
                            .clickable(enabled = input.isNotBlank()) {
                                val text = input
                                input = ""
                                vm.send(text)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Send, "发送",
                            tint = if (input.isNotBlank()) Ink else TextTertiary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }

    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            containerColor = Surface1,
            title = { Text("清空对话？", color = TextPrimary) },
            text = { Text("只清空聊天记录，画布节点会保留。", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { showClear = false; vm.clear() }) {
                    Text("清空", color = Pink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClear = false }) { Text("取消", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun AgentWelcome(onPick: (String) -> Unit) {
    val prompts = listOf(
        "把画布上的文字拆成 3 个镜头，并连成生图 → 生视频",
        "写一个雨夜天台的悬疑短剧，先给我分镜",
        "帮我写一条 30 秒口播，再合成配音",
        "给女主做一套角色三视图"
    )
    GlassCard(corner = 20.dp) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssistantAvatar()
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("影格 Agent", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "会拆剧本、建节点、连线、调用模型",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "直接描述你想拍什么，我会在画布上把镜头拆出来，并调用生图、生视频、配音工具。",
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
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    when (message.role) {
        "user" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .fillMaxWidth(0.82f)
                    .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                    .background(Brush.linearGradient(listOf(VioletDeep, Color(0xFF4C2BB8))))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(message.content, style = MaterialTheme.typography.bodyLarge, color = Color.White)
            }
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
            Box(
                Modifier
                    .fillMaxWidth(0.86f)
                    .clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                    .background(Surface1)
                    .border(1.dp, Stroke.copy(alpha = 0.7f), RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(message.content, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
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
