package com.yingge.frame.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yingge.frame.FrameApp
import com.yingge.frame.cloud.CloudAigc
import com.yingge.frame.ui.components.GhostButton
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.YinggeTextField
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
import kotlinx.coroutines.launch

private const val BAILIAN_CONSOLE_URL = "https://bailian.console.aliyun.com/"

/** 首次启动引导：认识影格 → 填自己的百炼 Key 并验证 → 选一个起点开始创作。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(onDone: (target: String?) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { 3 })
    val scroll = rememberScrollState()

    var apiKey by remember { mutableStateOf(if (app.settings.builtInKeyConfigured) app.settings.value.apiKey else "") }
    var baseUrl by remember { mutableStateOf(app.settings.value.baseUrl) }
    var showKey by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var checkError by remember { mutableStateOf<String?>(null) }
    var verifiedModels by remember { mutableStateOf<Int?>(null) }
    val builtInKey = app.settings.builtInKeyConfigured && app.settings.value.apiKey.isNotBlank()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            userScrollEnabled = !checking
        ) { page ->
            when (page) {
                0 -> WelcomePage()
                1 -> ConnectPage(
                    apiKey = apiKey,
                    onApiKey = { apiKey = it; verifiedModels = null; checkError = null },
                    baseUrl = baseUrl,
                    onBaseUrl = { baseUrl = it; verifiedModels = null; checkError = null },
                    showKey = showKey,
                    onToggleShowKey = { showKey = !showKey },
                    showAdvanced = showAdvanced,
                    onToggleAdvanced = { showAdvanced = !showAdvanced },
                    builtInKey = builtInKey,
                    checking = checking,
                    checkError = checkError,
                    verifiedModels = verifiedModels,
                    scroll = scroll,
                    onOpenConsole = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BAILIAN_CONSOLE_URL)))
                        }
                    },
                    onVerify = {
                        if (checking) return@ConnectPage
                        checkError = null
                        verifiedModels = null
                        val candidate = app.settings.value.copy(
                            apiKey = apiKey.trim(),
                            baseUrl = baseUrl.trim().ifBlank { "https://dashscope.aliyuncs.com/compatible-mode/v1" }
                        )
                        if (candidate.apiKey.isBlank()) {
                            checkError = "请先填入百炼 API Key"
                            return@ConnectPage
                        }
                        scope.launch {
                            checking = true
                            try {
                                val count = CloudAigc.testConnection(candidate)
                                app.settings.save(candidate)
                                verifiedModels = count
                                pager.animateScrollToPage(2)
                            } catch (e: Exception) {
                                checkError = e.message ?: "连接失败，请检查 Key 与网络"
                            } finally {
                                checking = false
                            }
                        }
                    },
                    onSkip = {
                        scope.launch { pager.animateScrollToPage(2) }
                    }
                )
                else -> ReadyPage(
                    configured = app.settings.value.configured || verifiedModels != null,
                    onTemplate = { onDone("storyboard") },
                    onAgent = { onDone("agent") },
                    onLater = { onDone(null) }
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { index ->
                val active = pager.currentPage == index
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(width = if (active) 22.dp else 7.dp, height = 7.dp)
                        .clip(CircleShape)
                        .background(if (active) Cyan else Surface2)
                )
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier
                .size(168.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(168.dp)
                    .background(
                        Brush.radialGradient(listOf(Violet.copy(alpha = 0.42f), Color.Transparent)),
                        CircleShape
                    )
            )
            Box(
                Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(GradPrimary)),
                contentAlignment = Alignment.Center
            ) {
                Text("影", color = Ink, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("影格", style = MaterialTheme.typography.displaySmall, color = TextPrimary, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(4.dp))
        Text("一格一镜，一画成片", style = MaterialTheme.typography.titleSmall, color = Cyan)
        Spacer(Modifier.height(10.dp))
        Text(
            "手机上的 AI 短剧工作台。\n用节点画布把文字、画面、视频、配音连成一条片子，也可以让 Agent 替你拆剧本、建节点、跑生成。",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        FeatureRow(
            icon = Icons.Outlined.GridView,
            tint = Violet,
            title = "节点画布",
            desc = "文字 → 生图 → 生视频 → 配音，连线即工作流，合成成片一键导出"
        )
        Spacer(Modifier.height(10.dp))
        FeatureRow(
            icon = Icons.Outlined.AutoAwesome,
            tint = Cyan,
            title = "Agent 导演",
            desc = "会拆剧本、会调工具、记得上下文，支持技能库与联网检索"
        )
        Spacer(Modifier.height(10.dp))
        FeatureRow(
            icon = Icons.Outlined.Lock,
            tint = Pink,
            title = "本地优先",
            desc = "画布、素材、对话只存在这台手机；云端只负责模型推理"
        )
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, tint: Color, title: String, desc: String) {
    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 16.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(desc, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            }
        }
    }
}

@Composable
private fun ConnectPage(
    apiKey: String,
    onApiKey: (String) -> Unit,
    baseUrl: String,
    onBaseUrl: (String) -> Unit,
    showKey: Boolean,
    onToggleShowKey: () -> Unit,
    showAdvanced: Boolean,
    onToggleAdvanced: () -> Unit,
    builtInKey: Boolean,
    checking: Boolean,
    checkError: String?,
    verifiedModels: Int?,
    scroll: androidx.compose.foundation.ScrollState,
    onOpenConsole: () -> Unit,
    onVerify: () -> Unit,
    onSkip: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Violet.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Key, null, tint = Violet, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("连接百炼", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Text("约 1 分钟", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "影格的生图、生视频、配音、语音识别和 Agent 都通过阿里云百炼（DashScope）调用，需要填入你自己的 API Key。",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(16.dp))
        GlassCard(modifier = Modifier.fillMaxWidth(), corner = 18.dp) {
            Column(Modifier.padding(14.dp)) {
                YinggeTextField(
                    value = apiKey,
                    onValueChange = onApiKey,
                    label = "百炼 API Key",
                    placeholder = "sk-…",
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleShowKey)
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            null,
                            tint = Violet,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (showKey) "隐藏" else "显示", style = MaterialTheme.typography.labelMedium, color = Violet)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenConsole)
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("去百炼控制台创建", style = MaterialTheme.typography.labelMedium, color = Cyan)
                        Spacer(Modifier.width(3.dp))
                        Icon(Icons.Outlined.OpenInNew, null, tint = Cyan, modifier = Modifier.size(13.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "还没有 Key？在百炼控制台开通后点击右上角头像 → API-KEY 创建，新账号有免费额度。",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (showAdvanced) "收起高级选项" else "高级选项：自定义网关地址",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleAdvanced)
                        .padding(vertical = 4.dp)
                )
                if (showAdvanced) {
                    Spacer(Modifier.height(8.dp))
                    YinggeTextField(
                        value = baseUrl,
                        onValueChange = onBaseUrl,
                        label = "兼容模式 Base URL",
                        placeholder = "https://dashscope.aliyuncs.com/compatible-mode/v1",
                        singleLine = true
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "默认使用公共网关；使用私有工作空间网关时再修改。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lock, null, tint = TextTertiary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "Key 只保存在这台手机上（系统 Keystore 加密），不会上传到其他服务器。",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
        if (builtInKey) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, null, tint = Cyan, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "检测到当前构建已内置 Key，可直接点「验证并继续」或跳过",
                    style = MaterialTheme.typography.labelSmall,
                    color = Cyan
                )
            }
        }
        if (checkError != null) {
            Spacer(Modifier.height(12.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), corner = 14.dp) {
                Column(Modifier.padding(12.dp)) {
                    Text("连接失败", style = MaterialTheme.typography.titleSmall, color = Pink)
                    Spacer(Modifier.height(2.dp))
                    Text(checkError, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "请检查 Key 是否正确、网络是否可用；也可以先跳过，稍后在「设置」里再填写。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        NeonButton(
            text = "验证并继续",
            icon = Icons.Outlined.CheckCircle,
            modifier = Modifier.fillMaxWidth(),
            loading = checking,
            onClick = onVerify
        )
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = !checking, onClick = onSkip),
            contentAlignment = Alignment.Center
        ) {
            Text("先跳过，稍后在设置里配置", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ReadyPage(
    configured: Boolean,
    onTemplate: () -> Unit,
    onAgent: () -> Unit,
    onLater: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(36.dp))
        Box(
            Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(GradPrimary)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.CheckCircle, null, tint = Ink, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("一切就绪", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(
            if (configured) "Key 已验证并保存在本机。选一个起点，开始做第一部片子。"
            else "还没配置 Key：画布、模板和技能可以先逛，真正生成前会提示你去「设置」里填写。",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(26.dp))
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            corner = 18.dp,
            onClick = onTemplate
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Violet.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.GridView, null, tint = Violet, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("用「短剧分镜」模板开第一块画布", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("梗概 → 画面 → 视频，已经连好线", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            corner = 18.dp,
            onClick = onAgent
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Cyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = Cyan, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("让 Agent 帮我写一个剧本", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("和它聊想法，它会自己建节点、跑生成", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            corner = 18.dp,
            onClick = onLater
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Surface1.copy(alpha = 0.9f))
                        .border(1.dp, Stroke, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.PhoneAndroid, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("先逛逛首页", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("看看技能库、原子工具和资产库", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
    }
}
