package com.yingge.frame.data

/** Agent 可切换的对话模型（来自当前百炼业务空间的 /models 列表）。 */
data class AgentModelInfo(
    val id: String,
    val label: String,
    val note: String,
    val vision: Boolean = false,
    val forceThinking: Boolean = false
)

val AGENT_MODELS = listOf(
    AgentModelInfo("qwen3.8-max", "Qwen3.8 Max", "默认旗舰 · 视觉 + 工具调用最稳", vision = true),
    AgentModelInfo("qwen4-max", "Qwen4 Max", "最新旗舰 · 多模态", vision = true),
    AgentModelInfo("qwen3.7-max", "Qwen3.7 Max", "上一代旗舰 · 通用编排"),
    AgentModelInfo("qwen3.7-plus", "Qwen3.7 Plus", "均衡速度与质量"),
    AgentModelInfo("qwen3.8-flash", "Qwen3.8 Flash", "低延迟 · 适合简单编排"),
    AgentModelInfo("qwen3.6-flash", "Qwen3.6 Flash", "最轻量 · 快速响应"),
    AgentModelInfo("glm-5.4", "GLM-5.4", "强制思考 · 中文写作强", forceThinking = true),
    AgentModelInfo("glm-5.3", "GLM-5.3", "强制思考 · 稳定通用", forceThinking = true),
    AgentModelInfo("glm-5.2", "GLM-5.2", "强制思考 · 旧版", forceThinking = true),
    AgentModelInfo("deepseek-v4.1-flash", "DeepSeek V4.1 Flash", "高性价比 · 推理强"),
    AgentModelInfo("deepseek-v4.1-flash-1017", "DeepSeek V4.1 Flash 1017", "快照版"),
    AgentModelInfo("deepseek-v4-pro", "DeepSeek V4 Pro", "深度推理 · 复杂剧本"),
    AgentModelInfo("deepseek-v4-pro-0813", "DeepSeek V4 Pro 0813", "深度推理快照版"),
    AgentModelInfo("deepseek-v4-flash-0731", "DeepSeek V4 Flash 0731", "轻量快照版"),
    AgentModelInfo("auto", "Auto", "由网关自动路由")
)

val THINKING_LEVELS = listOf(
    "off" to "关闭",
    "low" to "低",
    "medium" to "中",
    "high" to "高",
    "xhigh" to "极高"
)

fun thinkingLabel(level: String): String =
    THINKING_LEVELS.firstOrNull { it.first == level }?.second ?: "中"
