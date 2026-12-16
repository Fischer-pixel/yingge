package com.yingge.frame.ui.settings

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.yingge.frame.BuildConfig
import com.yingge.frame.FrameApp
import com.yingge.frame.data.AppSettings
import com.yingge.frame.data.THINKING_LEVELS
import com.yingge.frame.ui.components.GhostButton
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SectionHeader
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.components.YinggeTextField
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Stroke
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val initial = app.settings.value
    var form by remember { mutableStateOf(initial) }
    var showKey by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }
    var windowTokensText by remember { mutableStateOf(initial.agentContextWindowTokens.toString()) }
    var maxOutputText by remember { mutableStateOf(initial.agentMaxOutputTokens.toString()) }
    var toolRoundsText by remember { mutableStateOf(initial.agentToolRounds.toString()) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
            Spacer(Modifier.width(8.dp))
            Text("设置", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader("连接", "默认值来自构建期 .env；这里保存的覆盖值只在本机生效")
            GlassCard(corner = 18.dp) {
                Column(Modifier.padding(14.dp)) {
                    YinggeTextField(
                        value = form.apiKey,
                        onValueChange = { form = form.copy(apiKey = it) },
                        label = "百炼 API Key",
                        placeholder = "sk-…",
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showKey = !showKey }) {
                            Icon(
                                if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                null,
                                tint = Violet,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (showKey) "隐藏" else "显示", color = Violet)
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (initial.apiKey.isBlank()) "未配置" else "已配置",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    YinggeTextField(
                        value = form.baseUrl,
                        onValueChange = { form = form.copy(baseUrl = it) },
                        label = "兼容模式 Base URL",
                        placeholder = "https://…/compatible-mode/v1",
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "原生生图 / 视频接口会从该地址自动推导为 /api/v1。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }

            SectionHeader("模型")
            GlassCard(corner = 18.dp) {
                Column(Modifier.padding(14.dp)) {
                    YinggeTextField(
                        value = form.llmModel,
                        onValueChange = { form = form.copy(llmModel = it) },
                        label = "Agent 模型（OpenAI 兼容）",
                        placeholder = "qwen3.8-max",
                        singleLine = true
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Text("思考强度", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "关闭最快；低 / 中 / 高 / 极高对应 reasoning_effort。GLM 部分型号强制思考。",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            THINKING_LEVELS.forEach { (level, label) ->
                                SelectChip(label, form.thinkingLevel == level) {
                                    form = form.copy(thinkingLevel = level)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "支持：qwen3.8-max / qwen4-max / qwen3.7 系 / glm-5.x / deepseek-v4.x / auto",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    YinggeTextField(
                        value = form.helperModel,
                        onValueChange = { form = form.copy(helperModel = it) },
                        label = "工具辅助模型（联网检索 / PDF 解析）",
                        placeholder = "qwen3.8-flash",
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "web_search 与 PDF 解析使用，默认 qwen3.8-flash。联网检索需支持 enable_search 的模型（Qwen3.6+ / Qwen4 / DeepSeek V4，GLM / Kimi 不支持）；PDF 解析支持 qwen3.8-flash / qwen3.8-max / qwen4-max 等。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    Spacer(Modifier.height(10.dp))
                    YinggeTextField(
                        value = form.imageModel,
                        onValueChange = { form = form.copy(imageModel = it) },
                        label = "默认生图模型",
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    YinggeTextField(
                        value = form.videoModel,
                        onValueChange = { form = form.copy(videoModel = it) },
                        label = "默认视频模型",
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    YinggeTextField(
                        value = form.ttsModel,
                        onValueChange = { form = form.copy(ttsModel = it) },
                        label = "TTS 模型",
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    YinggeTextField(
                        value = form.asrModel,
                        onValueChange = { form = form.copy(asrModel = it) },
                        label = "STT 模型",
                        singleLine = true
                    )
                }
            }

            SectionHeader("Agent 上下文", "按 token 预算自动压缩较早对话为检查点摘要；0 表示不限制输出长度")
            GlassCard(corner = 18.dp) {
                Column(Modifier.padding(14.dp)) {
                    YinggeTextField(
                        value = windowTokensText,
                        onValueChange = { raw ->
                            windowTokensText = raw.filter { it.isDigit() }.take(7)
                        },
                        label = "上下文窗口 tokens（200000–1000000）",
                        placeholder = "400000",
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val currentWindow = windowTokensText.toIntOrNull()
                        listOf(
                            200_000 to "200k",
                            400_000 to "400k",
                            600_000 to "600k",
                            800_000 to "800k",
                            1_000_000 to "1M"
                        ).forEach { (value, label) ->
                            SelectChip(label, currentWindow == value) {
                                windowTokensText = value.toString()
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "默认 400k。system、工具定义与历史估算超过约 80% 窗口时，会先裁剪较早的工具结果，再把旧对话压缩成检查点摘要；最近消息按窗口比例保留原文，画布快照随每条用户消息携带，system 前缀保持稳定以命中缓存。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    Spacer(Modifier.height(12.dp))
                    YinggeTextField(
                        value = maxOutputText,
                        onValueChange = { raw ->
                            maxOutputText = raw.filter { it.isDigit() }.take(6)
                        },
                        label = "最长输出 tokens（max_tokens，0 = 模型默认）",
                        placeholder = "0",
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "大于 0 时随请求发送 max_tokens；0 时不传该参数，沿用模型自身的默认输出上限。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    Spacer(Modifier.height(12.dp))
                    YinggeTextField(
                        value = toolRoundsText,
                        onValueChange = { raw ->
                            toolRoundsText = raw.filter { it.isDigit() }.take(3)
                        },
                        label = "工具调用最大轮数（1–200）",
                        placeholder = "64",
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "单轮对话内模型最多连续调用工具的轮数；上下文压缩与单轮工具结果裁剪会自动控制长度。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }

            SectionHeader("关于")
            GlassCard(corner = 18.dp) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Violet.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("影", color = Violet, style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("影格 · 一格一镜，一画成片", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "版本 ${BuildConfig.VERSION_NAME} · 数据全部保存在本机",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Info, null, tint = TextTertiary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "云端只负责推理：生图、生视频、语音合成/识别与 Agent。画布、素材、技能与聊天记录都以文件形式保存在应用私有目录，卸载即删除。",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("恢复构建默认", icon = Icons.Outlined.Refresh, modifier = Modifier.weight(1f)) {
                    showReset = true
                }
                NeonButton("保存设置", modifier = Modifier.weight(1.2f)) {
                    val saved = form.copy(
                        agentContextWindowTokens = windowTokensText.toIntOrNull()?.coerceIn(200_000, 1_000_000) ?: 400_000,
                        agentMaxOutputTokens = maxOutputText.toIntOrNull()?.coerceIn(0, 64_000) ?: 0,
                        agentToolRounds = toolRoundsText.toIntOrNull()?.coerceIn(1, 200) ?: 64
                    )
                    app.settings.save(saved)
                    form = saved
                    windowTokensText = saved.agentContextWindowTokens.toString()
                    maxOutputText = saved.agentMaxOutputTokens.toString()
                    toolRoundsText = saved.agentToolRounds.toString()
                    Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            containerColor = Surface1,
            title = { Text("恢复构建默认？", color = TextPrimary) },
            text = { Text("将清除本机覆盖值，回到 .env 注入的 Key 与地址。", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showReset = false
                    app.settings.resetToBuild()
                    form = app.settings.value
                    windowTokensText = form.agentContextWindowTokens.toString()
                    maxOutputText = form.agentMaxOutputTokens.toString()
                    toolRoundsText = form.agentToolRounds.toString()
                    Toast.makeText(context, "已恢复", Toast.LENGTH_SHORT).show()
                }) { Text("恢复", color = Pink) }
            },
            dismissButton = {
                TextButton(onClick = { showReset = false }) { Text("取消", color = TextSecondary) }
            }
        )
    }
}
