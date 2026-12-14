package com.yingge.frame.ui.skills

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yingge.frame.FrameApp
import com.yingge.frame.data.Skill
import com.yingge.frame.ui.components.GhostButton
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SectionHeader
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.GradPrimary
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Stroke
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet

@Composable
fun SkillsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val skills by app.skills.skills.collectAsStateWithLifecycle()
    var detail by remember { mutableStateOf<Skill?>(null) }
    var showFormat by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("无法读取文件")
                app.skills.importJson(text)
            }.onSuccess { skill ->
                toast("已安装：${skill.name}")
            }.onFailure { e ->
                toast("导入失败：${e.message}")
            }
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Surface1)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.ArrowBack, "返回",
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("技能库", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        "${skills.count { it.installed }} 个已安装 · 技能决定 Agent 的工作方法",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }

        item {
            GlassCard(corner = 18.dp) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(GradPrimary)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Extension, null, tint = Ink, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("安装自定义技能", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "导入一个 JSON Manifest，就能让 Agent 按你的方法工作",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton("导入 JSON", icon = Icons.Outlined.Upload, modifier = Modifier.weight(1f)) {
                            importLauncher.launch("*/*")
                        }
                        GhostButton("格式说明", icon = Icons.Outlined.Info, modifier = Modifier.weight(1f)) {
                            showFormat = true
                        }
                    }
                }
            }
        }

        val installed = skills.filter { it.installed }
        val available = skills.filterNot { it.installed }

        item {
            SectionHeader("已安装", "在 Agent 顶部选择技能后生效")
        }
        if (installed.isEmpty()) {
            item {
                GlassCard(corner = 16.dp) {
                    Text(
                        "还没有安装任何技能。安装一个内置技能，或导入自己的 JSON。",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(installed, key = { "in-${it.id}" }) { skill ->
                SkillCard(
                    skill = skill,
                    onClick = { detail = skill },
                    actionLabel = "卸载",
                    onAction = {
                        app.skills.uninstall(skill.id)
                        toast("已卸载：${skill.name}")
                        if (detail?.id == skill.id) detail = null
                    }
                )
            }
        }

        if (available.isNotEmpty()) {
            item {
                SectionHeader("可安装", "内置技能，随时装回来")
            }
            items(available, key = { "av-${it.id}" }) { skill ->
                SkillCard(
                    skill = skill,
                    onClick = { detail = skill },
                    actionLabel = "安装",
                    primary = true,
                    onAction = {
                        app.skills.install(skill.id)
                        toast("已安装：${skill.name}")
                        if (detail?.id == skill.id) detail = null
                    }
                )
            }
        }
    }

    detail?.let { skill ->
        AlertDialog(
            onDismissRequest = { detail = null },
            containerColor = Surface1,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Violet.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(skill.emoji, color = Violet, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(skill.name, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (skill.builtin) "内置技能" else "本地导入",
                            color = TextTertiary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            },
            text = {
                Column(
                    Modifier
                        .height(320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(skill.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(12.dp))
                    Text("工具权限", style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (skill.allowedTools.isEmpty()) "全部工具" else skill.allowedTools.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = Cyan
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("系统提示", style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        skill.systemPrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("影格技能", app.skills.exportJson(skill)))
                    toast("技能 JSON 已复制")
                }) {
                    Icon(Icons.Outlined.ContentCopy, null, tint = Violet, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("复制 JSON", color = Violet)
                }
            },
            dismissButton = {
                TextButton(onClick = { detail = null }) { Text("关闭", color = TextSecondary) }
            }
        )
    }

    if (showFormat) {
        AlertDialog(
            onDismissRequest = { showFormat = false },
            containerColor = Surface1,
            title = { Text("技能 JSON 格式", color = TextPrimary) },
            text = {
                Column(
                    Modifier
                        .height(360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "把下面内容保存为 .json 后导入。systemPrompt 是技能的方法说明；allowedTools 限定它能调用的画布工具。",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Surface2)
                            .padding(10.dp)
                    ) {
                        Text(
                            """
{
  "id": "my-skill",
  "name": "我的导演技能",
  "emoji": "✦",
  "description": "一句话说明",
  "systemPrompt": "你是……请先 get_canvas，然后用 add_node 创建节点……",
  "allowedTools": [
    "get_canvas",
    "add_node",
    "connect_nodes",
    "run_node",
    "generate_image",
    "generate_video",
    "generate_tts"
  ]
}
""".trimIndent(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Cyan
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "提示：技能不包含可执行代码，只是提示词与工具白名单，安装不会有额外权限风险。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFormat = false }) { Text("明白了", color = Violet) }
            }
        )
    }
}

@Composable
private fun SkillCard(
    skill: Skill,
    onClick: () -> Unit,
    actionLabel: String,
    primary: Boolean = false,
    onAction: () -> Unit
) {
    GlassCard(corner = 18.dp, onClick = onClick) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Violet.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(skill.emoji, color = Violet, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(skill.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        if (skill.builtin) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Surface2)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    "内置",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary
                                )
                            }
                        }
                    }
                    Text(
                        skill.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        maxLines = 2
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (primary) {
                    NeonButton(actionLabel, modifier = Modifier.width(78.dp), height = 36.dp) { onAction() }
                } else {
                    GhostButton(actionLabel, height = 34.dp) { onAction() }
                }
            }
        }
    }
}
