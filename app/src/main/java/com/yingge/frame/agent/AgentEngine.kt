package com.yingge.frame.agent

import com.yingge.frame.cloud.CloudAigc
import com.yingge.frame.data.AppSettings
import com.yingge.frame.data.BUILTIN_AUDIO_ASSETS
import com.yingge.frame.data.CanvasNode
import com.yingge.frame.data.ChatMessage
import com.yingge.frame.data.NodeType
import com.yingge.frame.data.ProjectRepository
import com.yingge.frame.data.SettingsStore
import com.yingge.frame.data.Skill
import com.yingge.frame.data.SkillStore
import com.yingge.frame.data.videoMaxDuration
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 执行链路中途失败时携带已产生的合法步骤消息，供会话层把失败轨迹与报错落盘。
 * partialTurnMessages 只包含完整的 assistant(tool_calls)+tool 组，不含悬空调用。
 */
class AgentRunException(
    message: String,
    val partialTurnMessages: List<ChatMessage>,
    val projectId: String,
    val compactionSummary: String,
    val compactedThroughId: String?,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Agent 编排循环：OpenAI 兼容 function calling，工具直接操作本地画布。
 * 请求范式：稳定 system + tools + append-only transcript；
 * 历史消息原样回放（含 assistant tool_calls 与 tool 结果），超预算时由 ContextCompactor 压缩。
 */
class AgentEngine(
    private val repo: ProjectRepository,
    private val settingsStore: SettingsStore,
    private val skillStore: SkillStore,
    private val deviceEnvironment: DeviceEnvironment
) {
    private val meter = TokenMeter.Calibrated()

    data class ToolEvent(
        val name: String,
        val summary: String,
        val ok: Boolean,
        val projectId: String? = null
    )

    data class RunResult(
        val text: String,
        val projectId: String,
        val turnMessages: List<ChatMessage>,
        val compactionSummary: String,
        val compactedThroughId: String?
    )

    suspend fun run(
        projectId: String,
        priorMessages: List<ChatMessage>,
        compactionSummary: String,
        compactedThroughId: String?,
        userMessage: ChatMessage,
        skill: Skill?,
        onTool: (ToolEvent) -> Unit
    ): RunResult {
        val project = repo.current.value ?: throw IllegalStateException("请先新建或打开一个作品")
        val settings = settingsStore.value
        if (settings.apiKey.isBlank()) throw IllegalStateException("请先在「设置」里配置 API Key")

        val maxOutputTokens = settings.agentMaxOutputTokens.coerceIn(0, 64_000)
        val maxRounds = settings.agentToolRounds.coerceIn(1, 200)
        val budget = contextBudget(settings)
        val systemText = ContextAssembler.buildSystemPrompt(skillStore, deviceEnvironment.deviceProfile())
        val toolDefs = toolDefinitions(skill)
        val names = toolDefs.map { it.first }.toSet()
        val toolsJson = JSONArray().also { arr -> toolDefs.forEach { arr.put(it.second) } }
        val toolsTokens = TokenMeter.estimateTools(toolsJson)
        val compactor = ContextCompactor(
            settings = settings,
            budget = budget,
            meter = meter,
            systemText = systemText,
            toolsJson = toolsJson,
            toolsTokens = toolsTokens,
            projectId = projectId,
            mediaFile = { name -> repo.mediaFile(projectId, name) }
        )

        val working = mutableListOf<ChatMessage>()
        working.addAll(priorMessages)
        val turnMessages = mutableListOf<ChatMessage>()
        val loadedSkillIds = working
            .filter { it.role == "skill" && it.protected }
            .mapNotNull { it.toolName }
            .toSet()
        if (skill != null && skill.id !in loadedSkillIds) {
            val skillMsg = ChatMessage(
                role = "skill",
                content = "已加载技能：${skill.name}",
                toolName = skill.id,
                modelContent = skillStore.skillContentBlock(skill),
                protected = true
            )
            working.add(skillMsg)
            turnMessages.add(skillMsg)
        }
        working.add(userMessage)
        turnMessages.add(userMessage)

        var workingProjectId = project.id
        var curSummary = compactionSummary
        var curThrough = compactedThroughId
        if (curSummary.isBlank() || curThrough == null || working.none { it.id == curThrough }) {
            curSummary = ""
            curThrough = null
        }

        try {
            var finalText = ""
            var rounds = 0
            while (rounds < maxRounds) {
                rounds++
                var outcome = compactor.ensureWithinBudget(working.toList(), curSummary, curThrough)
                curSummary = outcome.summary
                curThrough = outcome.compactedThroughId
                val resp = try {
                    callChat(outcome, settings, toolsJson, maxOutputTokens, meter)
                } catch (e: CloudAigc.ApiException) {
                    if (!isContextOverflow(e.message.orEmpty())) throw e
                    val forced = compactor.ensureWithinBudget(
                        working.toList(), curSummary, curThrough, force = true
                    )
                    if (forced.messages.toString() == outcome.messages.toString()) throw e
                    curSummary = forced.summary
                    curThrough = forced.compactedThroughId
                    callChat(forced, settings, toolsJson, maxOutputTokens, meter)
                }
                val message = resp.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?: throw IllegalStateException(resp.optString("message", "模型未返回结果"))
                val content = message.optString("content", "")
                val toolCalls = message.optJSONArray("tool_calls")
                val hasToolCalls = toolCalls != null && toolCalls.length() > 0

                if (!hasToolCalls) {
                    finalText = content.ifBlank { "已完成。" }
                    val assistantMsg = ChatMessage(role = "assistant", content = finalText)
                    working.add(assistantMsg)
                    turnMessages.add(assistantMsg)
                    break
                }

                for (i in 0 until toolCalls!!.length()) {
                    val call = toolCalls.optJSONObject(i) ?: continue
                    if (call.optString("id").isBlank()) call.put("id", UUID.randomUUID().toString())
                }
                val assistantMsg = ChatMessage(
                    role = "assistant",
                    content = content,
                    toolCallsJson = toolCalls.toString()
                )
                working.add(assistantMsg)
                turnMessages.add(assistantMsg)

                for (i in 0 until toolCalls.length()) {
                    val call = toolCalls.optJSONObject(i) ?: continue
                    val callId = call.optString("id")
                    val fn = call.optJSONObject("function")
                    val name = fn?.optString("name").orEmpty()
                    val args = runCatching {
                        JSONObject(fn?.optString("arguments", "{}").orEmpty().ifBlank { "{}" })
                    }.getOrDefault(JSONObject())
                    val result = if (name !in names) {
                        """{"ok":false,"error":"工具未授权或不存在"}"""
                    } else {
                        try {
                            executeTool(name, args)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            """{"ok":false,"error":${JSONObject.quote(e.message ?: "执行失败")}}"""
                        }
                    }
                    val parsed = runCatching { JSONObject(result) }.getOrNull()
                    val ok = parsed?.optBoolean("ok", false) ?: false
                    val switchedProject = if (name == "create_canvas" && ok) {
                        parsed?.optString("project_id").orEmpty().ifBlank { null }
                    } else null
                    if (switchedProject != null) workingProjectId = switchedProject
                    val toolMsg = ChatMessage(
                        role = "tool",
                        content = summarize(result),
                        toolName = name.ifBlank { "unknown" },
                        toolState = if (ok) "done" else "error",
                        toolCallId = callId,
                        modelContent = ToolResultTruncator.truncate(result, budget.toolCap)
                    )
                    working.add(toolMsg)
                    turnMessages.add(toolMsg)
                    onTool(ToolEvent(name, toolMsg.content, ok, switchedProject))
                }
            }
            if (finalText.isBlank()) {
                finalText = "工具调用已达 $rounds 轮上限，请到画布查看结果，或继续吩咐我下一步。"
                turnMessages.add(ChatMessage(role = "assistant", content = finalText))
            }
            return RunResult(finalText, workingProjectId, turnMessages.toList(), curSummary, curThrough)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AgentRunException(
                message = e.message?.trim()?.ifBlank { null } ?: "未知错误",
                partialTurnMessages = turnMessages.toList(),
                projectId = workingProjectId,
                compactionSummary = curSummary,
                compactedThroughId = curThrough,
                cause = e
            )
        }
    }

    private suspend fun callChat(
        outcome: ContextCompactor.Outcome,
        settings: AppSettings,
        toolsJson: JSONArray,
        maxOutputTokens: Int,
        meter: TokenMeter.Calibrated
    ): JSONObject {
        val resp = CloudAigc.chat(
            settings,
            settings.llmModel,
            outcome.messages,
            toolsJson,
            settings.thinkingLevel,
            maxOutputTokens.takeIf { it > 0 }
        )
        resp.optJSONObject("usage")?.optInt("prompt_tokens", 0)?.let { actual ->
            if (actual > 0) meter.observe(outcome.rawEstimate, actual)
        }
        return resp
    }

    private fun isContextOverflow(message: String): Boolean {
        val m = message.lowercase()
        return m.contains("context_length") || m.contains("context length") ||
            m.contains("maximum context") || m.contains("context window") ||
            m.contains("too long") || m.contains("input length") ||
            m.contains("prompt length") ||
            (m.contains("tokens") && (m.contains("exceed") || m.contains("limit")))
    }

    // ---------------- 工具定义 ----------------

    private fun toolDefinitions(skill: Skill?): List<Pair<String, JSONObject>> {
        val all = listOf(
            tool(
                "load_skill", "读取一个已安装技能的完整 SKILL.md 正文与允许工具。当任务匹配技能目录或用户点名技能时先调用。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put("id", JSONObject().put("type", "string").put("description", "技能 id，见 system 的 <available_skills> 目录"))
                    )
                    .put("required", JSONArray(listOf("id")))
            ),
            tool(
                "web_search",
                "联网检索最新信息（新闻、天气、股票、赛事、政策、价格、实时事实等）。返回带来源线索的检索摘要；不编造结果。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put(
                                "query",
                                JSONObject().put("type", "string")
                                    .put("description", "检索问题或关键词，尽量写明对象、时间、地点等限定条件")
                            )
                            .put(
                                "freshness_days",
                                JSONObject().put("type", "integer")
                                    .put("enum", JSONArray(listOf(7, 30, 180, 365)))
                                    .put("description", "可选：只检索最近 N 天内的信息（7/30/180/365），不传表示不限时间")
                            )
                    )
                    .put("required", JSONArray(listOf("query")))
            ),
            tool(
                "get_canvas", "读取当前画布的信息、节点与连线，返回每个节点的 id、类型、标题、位置、状态和文本摘要。",
                JSONObject().put("type", "object").put("properties", JSONObject())
            ),
            tool(
                "create_canvas", "新建一块画布（作品）并切换为当前画布，可自行命名；之后创建的节点都会落在新画布上。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put("name", JSONObject().put("type", "string").put("description", "画布名称，简短贴题，如「雨夜天台」"))
                            .put(
                                "template",
                                JSONObject().put("type", "string")
                                    .put("enum", JSONArray(listOf("blank", "storyboard", "character", "talking")))
                                    .put("description", "可选模板，默认 blank 空画布")
                            )
                    )
                    .put("required", JSONArray(listOf("name")))
            ),
            tool(
                "add_node", "在画布上创建一个节点，不执行。返回节点 id。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put("type", JSONObject().put("type", "string")
                                .put("enum", JSONArray(listOf("text", "image_gen", "video_gen", "tts", "stt"))))
                            .put("title", JSONObject().put("type", "string"))
                            .put("prompt", JSONObject().put("type", "string").put("description", "画面描述 / 视频提示词 / 文本内容 / 配音文本"))
                            .put("x", JSONObject().put("type", "number"))
                            .put("y", JSONObject().put("type", "number"))
                            .put("size", JSONObject().put("type", "string").put("description", "生图尺寸，如 1024*1024、1280*720、720*1280"))
                            .put("resolution", JSONObject().put("type", "string").put("enum", JSONArray(listOf("480P", "720P", "1080P"))).put("description", "生视频分辨率"))
                            .put("duration", JSONObject().put("type", "integer").put("description", "生视频时长（秒），模型支持范围内的任意整数：wan3.0-video 2–30，happywan 2–45"))
                            .put("model", JSONObject().put("type", "string").put("description", "覆盖默认模型，如 wan2.7-image / wan3.0-video / happywan"))
                            .put("voice", JSONObject().put("type", "string").put("description", "配音音色：longanlingxin（灵心·女声）或 longanlufeng（鲁风·男声）"))
                    )
                    .put("required", JSONArray(listOf("type")))
            ),
            tool(
                "update_node", "修改已有节点的标题、提示词、模型、尺寸、分辨率、时长、音色等参数，不执行节点。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put("node_id", JSONObject().put("type", "string").put("description", "要修改的节点 id"))
                            .put("title", JSONObject().put("type", "string"))
                            .put("prompt", JSONObject().put("type", "string"))
                            .put("model", JSONObject().put("type", "string"))
                            .put("size", JSONObject().put("type", "string").put("description", "生图尺寸，如 1024*1024、1280*720、720*1280"))
                            .put("resolution", JSONObject().put("type", "string").put("enum", JSONArray(listOf("480P", "720P", "1080P"))))
                            .put("duration", JSONObject().put("type", "integer").put("description", "生视频时长（秒），模型支持范围内的任意整数：wan3.0-video 2–30，happywan 2–45"))
                            .put("voice", JSONObject().put("type", "string").put("description", "配音音色：longanlingxin（灵心·女声）或 longanlufeng（鲁风·男声）"))
                    )
                    .put("required", JSONArray(listOf("node_id")))
            ),
            tool(
                "connect_nodes", "把两个节点连接起来，数据从 from 流向 to。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put("from_id", JSONObject().put("type", "string"))
                            .put("to_id", JSONObject().put("type", "string"))
                    )
                    .put("required", JSONArray(listOf("from_id", "to_id")))
            ),
            tool(
                "run_node", "执行一个节点（生图 / 生视频 / 配音 / 转写），异步开始，立即返回。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject().put("node_id", JSONObject().put("type", "string"))
                    )
                    .put("required", JSONArray(listOf("node_id")))
            ),
            tool(
                "generate_image", "创建并立即执行一个生图节点。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put("prompt", JSONObject().put("type", "string"))
                            .put("title", JSONObject().put("type", "string"))
                            .put("size", JSONObject().put("type", "string").put("description", "生图尺寸，如 1024*1024 / 1280*720 / 720*1280"))
                            .put("model", JSONObject().put("type", "string").put("description", "可选生图模型：wan2.7-image / wan2.7-image-pro / qwen-image-3.0-pro"))
                    )
                    .put("required", JSONArray(listOf("prompt")))
            ),
            tool(
                "generate_video", "创建并立即执行一个生视频节点；可选指定首帧图片节点，也可指定参考音色（内置音色名称或公网音频 URL），自动创建并连接参考音频节点。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put("prompt", JSONObject().put("type", "string"))
                            .put("title", JSONObject().put("type", "string"))
                            .put("first_frame_node_id", JSONObject().put("type", "string"))
                            .put(
                                "reference_audio",
                                JSONObject().put("type", "string").put(
                                    "description",
                                    "参考音色：内置音色名（${BUILTIN_AUDIO_ASSETS.joinToString(" / ") { it.name }}）或公网音频 URL；会自动连接并可用 @音频1 引用"
                                )
                            )
                            .put("resolution", JSONObject().put("type", "string").put("enum", JSONArray(listOf("480P", "720P", "1080P"))).put("description", "分辨率，默认 720P"))
                            .put("duration", JSONObject().put("type", "integer").put("description", "时长（秒），模型支持范围内的任意整数：wan3.0-video 2–30，happywan 2–45"))
                            .put("model", JSONObject().put("type", "string").put("description", "可选视频模型：wan3.0-video / happywan"))
                    )
                    .put("required", JSONArray(listOf("prompt")))
            ),
            tool(
                "add_reference_audio", "在画布上添加参考音频节点（内置参考音色或公网 URL），可选连接到指定生视频节点，供提示词用 @音频1 引用。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put(
                                "voice",
                                JSONObject().put("type", "string").put(
                                    "description",
                                    "内置参考音色：${BUILTIN_AUDIO_ASSETS.joinToString(" / ") { "${it.name}(${it.tag})" }}"
                                )
                            )
                            .put("url", JSONObject().put("type", "string").put("description", "自定义公网音频 URL，与 voice 二选一"))
                            .put("title", JSONObject().put("type", "string"))
                            .put("connect_to_node_id", JSONObject().put("type", "string").put("description", "可选：连接到某个生视频节点"))
                    )
            ),
            tool(
                "generate_tts", "创建并立即执行一个配音节点。",
                JSONObject()
                    .put("type", "object")
                    .put(
                        "properties", JSONObject()
                            .put("text", JSONObject().put("type", "string"))
                            .put("voice", JSONObject().put("type", "string").put("description", "音色：longanlingxin（灵心·女声，默认）或 longanlufeng（鲁风·男声）"))
                            .put("model", JSONObject().put("type", "string").put("description", "可选 TTS 模型"))
                            .put("title", JSONObject().put("type", "string"))
                    )
                    .put("required", JSONArray(listOf("text")))
            )
        )
        val allowed = skill?.allowedTools?.takeIf { it.isNotEmpty() }?.toSet()
            ?: return all
        return all.filter {
            it.first in allowed || it.first in BASELINE_TOOLS
        }
    }

    private companion object {
        /** 技能白名单之外始终可用的基础工具：导航、读取、联网检索与技能正文加载。 */
        val BASELINE_TOOLS = setOf("get_canvas", "update_node", "load_skill", "web_search")
    }

    private fun tool(name: String, description: String, parameters: JSONObject): Pair<String, JSONObject> =
        name to JSONObject()
            .put("type", "function")
            .put(
                "function", JSONObject()
                    .put("name", name)
                    .put("description", description)
                    .put("parameters", parameters)
            )

    // ---------------- 工具执行 ----------------

    private suspend fun executeTool(name: String, args: JSONObject): String {
        val project = repo.current.value ?: return err("没有打开的作品")
        return when (name) {
            "load_skill" -> {
                val id = args.optString("id").trim()
                val target = skillStore.byId(id)
                when {
                    target == null -> err("技能不存在：$id")
                    !target.installed -> err("技能未安装：$id")
                    else -> JSONObject()
                        .put("ok", true)
                        .put("message", "已读取技能：${target.name}")
                        .put("skill_id", target.id)
                        .put("name", target.name)
                        .put("content", skillStore.skillContentBlock(target))
                        .toString()
                }
            }

            "web_search" -> {
                val query = args.optString("query").trim()
                if (query.isBlank()) return err("query 不能为空")
                val freshness = args.opt("freshness_days")?.toString()?.trim()?.toIntOrNull()
                    ?.takeIf { it in setOf(7, 30, 180, 365) }
                try {
                    val found = CloudAigc.webSearch(settingsStore.value, query, freshness)
                    val out = JSONObject()
                        .put("ok", true)
                        .put("message", "已联网检索：${query.replace("\n", " ").take(24)}")
                        .put("query", query)
                        .put("answer", found.answer)
                        .put("model", found.model)
                        .put("search_count", found.searchCount)
                    if (freshness != null) out.put("freshness_days", freshness)
                    if (found.searchCount == 0) {
                        out.put("note", "搜索计数为 0：可能未触发实际联网或触发限流，请谨慎采信并告知用户")
                    }
                    out.toString()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    err("联网检索失败：${e.message ?: "未知错误"}")
                }
            }

            "get_canvas" -> {
                val nodes = JSONArray()
                project.nodes.forEach { n ->
                    nodes.put(
                        JSONObject()
                            .put("id", n.id)
                            .put("type", n.type.name.lowercase())
                            .put("title", n.title)
                            .put("x", n.x)
                            .put("y", n.y)
                            .put("status", n.status.name)
                            .put("model", n.model)
                            .put("size", n.size)
                            .put("resolution", n.resolution)
                            .put("duration", n.duration)
                            .put("voice", n.voice)
                            .put("versions", n.versions.size)
                            .put("prompt", n.prompt.take(160))
                            .put("text", n.text.take(160))
                    )
                }
                JSONObject()
                    .put("ok", true)
                    .put("project_id", project.id)
                    .put("project_name", project.name)
                    .put("nodes", nodes)
                    .put("edges", JSONArray().also { arr ->
                        project.edges.forEach { arr.put(JSONObject().put("from", it.from).put("to", it.to)) }
                    }).toString()
            }

            "create_canvas" -> {
                val canvasName = args.optString("name").trim().ifBlank { "未命名作品" }
                val template = args.optString("template").trim().lowercase()
                    .takeIf { it in setOf("blank", "storyboard", "character", "talking") } ?: "blank"
                val oldProject = repo.current.value
                val oldConversation = oldProject?.activeConversation
                val created = repo.createProject(canvasName, template)
                if (oldProject != null && oldConversation != null && oldConversation.messages.isNotEmpty()) {
                    repo.copyConversationToProject(oldProject.id, created.id, oldConversation)
                }
                ok("已新建并切换到画布「${created.name}」", "project_id" to created.id, "name" to created.name)
            }

            "add_node" -> {
                val type = parseType(args.optString("type", "text"))
                val pos = nextPosition(project.nodes)
                val node = CanvasNode(
                    type = type,
                    x = args.optDouble("x", pos.first.toDouble()).toFloat(),
                    y = args.optDouble("y", pos.second.toDouble()).toFloat(),
                    title = args.optString("title", defaultTitle(type)),
                    prompt = args.optString("prompt"),
                    model = args.optString("model").trim(),
                    size = args.optString("size").trim().ifBlank { "1024*1024" },
                    resolution = normalizeResolution(args.optString("resolution")),
                    duration = args.optInt("duration", 5).coerceIn(2, 45),
                    voice = normalizeVoiceName(args.optString("voice"))
                )
                repo.addNode(node)
                ok("已创建节点", "node_id" to node.id)
            }

            "update_node" -> {
                val id = args.optString("node_id")
                val node = repo.nodeById(id) ?: return err("节点不存在")
                val effectiveModel = if (args.has("model")) args.optString("model").trim()
                else node.model.ifBlank { settingsStore.value.videoModel }
                var updated = node
                if (args.has("title")) updated = updated.copy(title = args.optString("title"))
                if (args.has("prompt")) updated = updated.copy(prompt = args.optString("prompt"))
                if (args.has("model")) updated = updated.copy(model = args.optString("model").trim())
                if (args.has("size") && args.optString("size").isNotBlank()) {
                    updated = updated.copy(size = args.optString("size").trim())
                }
                if (args.has("resolution")) {
                    updated = updated.copy(resolution = normalizeResolution(args.optString("resolution")))
                }
                if (args.has("duration")) {
                    updated = updated.copy(duration = args.optInt("duration", node.duration).coerceIn(2, videoMaxDuration(effectiveModel)))
                }
                if (args.has("voice") && args.optString("voice").isNotBlank()) {
                    updated = updated.copy(voice = normalizeVoiceName(args.optString("voice")))
                }
                repo.updateNode(updated)
                ok(
                    "节点参数已更新", "node_id" to updated.id,
                    "resolution" to updated.resolution, "duration" to updated.duration
                )
            }

            "connect_nodes" -> {
                val from = args.optString("from_id")
                val to = args.optString("to_id")
                val success = repo.connect(from, to)
                if (success) ok("已连线") else err("连线失败：节点不存在或相同")
            }

            "run_node" -> {
                val id = args.optString("node_id")
                val node = repo.nodeById(id) ?: return err("节点不存在")
                if (!node.type.isGenerator) return err("该节点不是可执行节点")
                repo.runNode(id)
                ok("已开始执行", "node_id" to id)
            }

            "generate_image" -> {
                val prompt = args.optString("prompt")
                if (prompt.isBlank()) return err("prompt 不能为空")
                val pos = nextPosition(project.nodes)
                val node = CanvasNode(
                    type = NodeType.IMAGE_GEN,
                    x = pos.first,
                    y = pos.second,
                    title = args.optString("title", "AI 画面"),
                    prompt = prompt,
                    size = args.optString("size").trim().ifBlank { "1024*1024" },
                    model = args.optString("model").trim()
                )
                repo.addNode(node)
                repo.runNode(node.id)
                ok("生图已开始", "node_id" to node.id, "size" to node.size)
            }

            "generate_video" -> {
                var prompt = args.optString("prompt")
                if (prompt.isBlank()) return err("prompt 不能为空")
                val pos = nextPosition(project.nodes)
                val model = args.optString("model").trim()
                val effectiveModel = model.ifBlank { settingsStore.value.videoModel }
                val resolution = normalizeResolution(args.optString("resolution"))
                val duration = args.optInt("duration", 5).coerceIn(2, videoMaxDuration(effectiveModel))
                val referenceAudio = resolveReferenceAudio(args.optString("reference_audio"))
                if (referenceAudio != null && !Regex("@(音频|audio)", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) {
                    prompt = (prompt.trimEnd() + " @音频1").trim()
                }
                val node = CanvasNode(
                    type = NodeType.VIDEO_GEN,
                    x = pos.first,
                    y = pos.second,
                    title = args.optString("title", "AI 视频"),
                    prompt = prompt,
                    model = model,
                    resolution = resolution,
                    duration = duration
                )
                repo.addNode(node)
                args.optString("first_frame_node_id").takeIf { it.isNotBlank() }?.let { src ->
                    repo.connect(src, node.id)
                }
                var audioNodeId: String? = null
                if (referenceAudio != null) {
                    val latest = repo.current.value?.nodes ?: (project.nodes + node)
                    val audioPos = nextPosition(latest)
                    val audioNode = CanvasNode(
                        type = NodeType.AUDIO,
                        x = audioPos.first,
                        y = audioPos.second,
                        title = "音色 · ${referenceAudio.first}",
                        mediaUrl = referenceAudio.second
                    )
                    repo.addNode(audioNode)
                    repo.connect(audioNode.id, node.id)
                    audioNodeId = audioNode.id
                }
                repo.runNode(node.id)
                val extra = mutableListOf<Pair<String, Any>>(
                    "node_id" to node.id,
                    "resolution" to resolution,
                    "duration" to duration
                )
                if (referenceAudio != null) {
                    extra.add("reference_audio" to referenceAudio.first)
                    extra.add("audio_node_id" to (audioNodeId ?: ""))
                }
                ok("生视频已开始", *extra.toTypedArray())
            }

            "add_reference_audio" -> {
                val urlArg = args.optString("url").trim()
                val voiceArg = args.optString("voice").trim()
                val resolved: Pair<String, String>? = when {
                    urlArg.startsWith("http://") || urlArg.startsWith("https://") ->
                        args.optString("title").trim().ifBlank { "参考音频" } to urlArg
                    voiceArg.isNotBlank() -> resolveReferenceAudio(voiceArg)
                    urlArg.isNotBlank() -> resolveReferenceAudio(urlArg)
                    else -> null
                }
                if (resolved == null) {
                    return err("请提供内置参考音色名称（如 龙安洋、龙小淳、Riko）或公网音频 URL")
                }
                val title = args.optString("title").trim().ifBlank { resolved.first }
                val pos = nextPosition(project.nodes)
                val node = CanvasNode(
                    type = NodeType.AUDIO,
                    x = pos.first,
                    y = pos.second,
                    title = title,
                    mediaUrl = resolved.second
                )
                repo.addNode(node)
                val connectTo = args.optString("connect_to_node_id").trim()
                val connectWarning = if (connectTo.isNotBlank()) {
                    if (repo.connect(node.id, connectTo)) {
                        "已连接到节点 $connectTo，可在视频提示词里用 @音频1 引用"
                    } else {
                        "要连接的节点不存在，音频节点已单独创建"
                    }
                } else null
                val extra = mutableListOf<Pair<String, Any>>(
                    "node_id" to node.id,
                    "url" to resolved.second,
                    "title" to title
                )
                if (connectWarning != null) extra.add("message_extra" to connectWarning)
                ok("已创建参考音频节点", *extra.toTypedArray())
            }

            "generate_tts" -> {
                val text = args.optString("text")
                if (text.isBlank()) return err("text 不能为空")
                val pos = nextPosition(project.nodes)
                val node = CanvasNode(
                    type = NodeType.TTS,
                    x = pos.first,
                    y = pos.second,
                    title = args.optString("title", "AI 配音"),
                    prompt = text,
                    model = args.optString("model").trim(),
                    voice = normalizeVoiceName(args.optString("voice"))
                )
                repo.addNode(node)
                repo.runNode(node.id)
                ok("配音已开始", "node_id" to node.id, "voice" to node.voice)
            }

            else -> err("未知工具")
        }
    }

    private fun normalizeVoiceName(raw: String): String {
        val v = raw.trim()
        return when (v.lowercase()) {
            "", "灵心", "女声", "lingxin", "longanlingxin" -> "longanlingxin"
            "鲁风", "男声", "lufeng", "longanlufeng" -> "longanlufeng"
            else -> v
        }
    }

    /** 把内置参考音色名称/标签或公网 URL 解析成（标题，URL）。 */
    private fun resolveReferenceAudio(raw: String): Pair<String, String>? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        if (value.startsWith("http://") || value.startsWith("https://")) return "参考音频" to value
        val asset = BUILTIN_AUDIO_ASSETS.firstOrNull {
            it.name.equals(value, ignoreCase = true) || it.tag.equals(value, ignoreCase = true)
        } ?: BUILTIN_AUDIO_ASSETS.firstOrNull {
            it.name.contains(value, ignoreCase = true) ||
                it.tag.contains(value, ignoreCase = true) ||
                value.contains(it.name, ignoreCase = true) ||
                (it.tag.isNotBlank() && value.contains(it.tag, ignoreCase = true))
        }
        return asset?.let { "${it.name} · ${it.tag}" to it.url }
    }

    private fun normalizeResolution(raw: String): String {
        val r = raw.trim().uppercase()
        return if (r in setOf("480P", "720P", "1080P")) r else "720P"
    }

    private fun parseType(raw: String): NodeType = when (raw.lowercase()) {
        "text", "script" -> NodeType.TEXT
        "image_gen", "imagegen", "image" -> NodeType.IMAGE_GEN
        "video_gen", "videogen", "video" -> NodeType.VIDEO_GEN
        "tts", "audio" -> NodeType.TTS
        "stt" -> NodeType.STT
        else -> NodeType.TEXT
    }

    private fun defaultTitle(type: NodeType): String = when (type) {
        NodeType.TEXT -> "文本"
        NodeType.IMAGE_GEN -> "AI 画面"
        NodeType.VIDEO_GEN -> "AI 视频"
        NodeType.TTS -> "AI 配音"
        NodeType.STT -> "语音转写"
        else -> "节点"
    }

    private fun nextPosition(nodes: List<CanvasNode>): Pair<Float, Float> {
        if (nodes.isEmpty()) return 80f to 120f
        val maxX = nodes.maxOf { it.x }
        val countAtX = nodes.count { it.x == maxX }
        if (countAtX >= 3) return (maxX + 260f) to 120f
        return maxX to (120f + countAtX * 220f)
    }

    private fun ok(message: String, vararg extra: Pair<String, Any>): String {
        val o = JSONObject().put("ok", true).put("message", message)
        extra.forEach { (k, v) -> o.put(k, v) }
        return o.toString()
    }

    private fun err(message: String): String = JSONObject().put("ok", false).put("error", message).toString()

    private fun summarize(result: String): String {
        val o = runCatching { JSONObject(result) }.getOrNull()
            ?: return "完成"
        if (!o.optBoolean("ok", false)) return o.optString("error", "失败")
        val base = o.optString("message", "完成")
        val extra = o.optString("message_extra")
        val id = o.optString("node_id")
        val suffix = if (id.isNotBlank()) " · ${id.take(6)}" else ""
        return if (extra.isNotBlank()) "$base$suffix（$extra）" else "$base$suffix"
    }
}
