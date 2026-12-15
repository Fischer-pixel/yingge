package com.yingge.frame.agent

import android.graphics.BitmapFactory
import com.yingge.frame.cloud.CloudAigc
import com.yingge.frame.data.AppSettings
import com.yingge.frame.data.BUILTIN_AUDIO_ASSETS
import com.yingge.frame.data.CanvasNode
import com.yingge.frame.data.ChatAttachment
import com.yingge.frame.data.ChatMessage
import com.yingge.frame.data.NodeType
import com.yingge.frame.data.ProjectRepository
import com.yingge.frame.data.SettingsStore
import com.yingge.frame.data.Skill
import com.yingge.frame.data.SkillStore
import com.yingge.frame.data.videoMaxDuration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Agent 编排循环：OpenAI 兼容 function calling，工具直接操作本地画布。
 * 只把用户/助手文本回灌历史，画布事实每轮通过系统提示刷新。
 */
class AgentEngine(
    private val repo: ProjectRepository,
    private val settingsStore: SettingsStore,
    private val skillStore: SkillStore
) {

    data class ToolEvent(
        val name: String,
        val summary: String,
        val ok: Boolean,
        val projectId: String? = null
    )

    data class RunResult(val text: String, val projectId: String)

    suspend fun run(
        projectId: String,
        userText: String,
        userAttachments: List<ChatAttachment> = emptyList(),
        history: List<ChatMessage> = emptyList(),
        skill: Skill?,
        onTool: (ToolEvent) -> Unit
    ): RunResult {
        val project = repo.current.value ?: throw IllegalStateException("请先新建或打开一个作品")
        val settings = settingsStore.value
        if (settings.apiKey.isBlank()) throw IllegalStateException("请先在「设置」里配置 API Key")

        val contextLimit = settings.agentContextMessages.coerceIn(4, 200)
        val maxOutputTokens = settings.agentMaxOutputTokens.coerceIn(0, 64_000)
        val maxRounds = settings.agentToolRounds.coerceIn(1, 200)

        var workingProjectId = project.id
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", systemPrompt(skill)))

        val eligible = history.filter { it.role == "user" || it.role == "assistant" }
        val (older, recent) = splitHistory(eligible, contextLimit)
        if (older.isNotEmpty()) {
            val summary = summarizeHistory(settings, older)
            messages.put(
                JSONObject()
                    .put("role", "system")
                    .put("content", "以下是对更早对话的压缩摘要（保留关键事实、已完成操作与未完成事项）：\n$summary")
            )
        }
        withContext(Dispatchers.IO) {
            recent.forEach { msg ->
                messages.put(messageJson(projectId, msg.role, msg.content, msg.attachments))
            }
            messages.put(messageJson(projectId, "user", userText, userAttachments))
        }

        val toolDefs = toolDefinitions(skill)
        val names = toolDefs.map { it.first }.toSet()

        var finalText = ""
        var rounds = 0
        while (rounds < maxRounds) {
            rounds++
            // 画布可能已被上一轮的 create_canvas / add_node 改变，每轮刷新系统提示里的画布快照
            messages.put(0, JSONObject().put("role", "system").put("content", systemPrompt(skill)))
            compactInRunMessages(messages)
            val resp = CloudAigc.chat(
                settings,
                settings.llmModel,
                messages,
                JSONArray().also { arr -> toolDefs.forEach { arr.put(it.second) } },
                settings.thinkingLevel,
                maxOutputTokens.takeIf { it > 0 }
            )
            val message = resp.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?: throw IllegalStateException(resp.optString("message", "模型未返回结果"))
            val content = message.optString("content", "")
            val toolCalls = message.optJSONArray("tool_calls")

            val assistant = JSONObject().put("role", "assistant").put("content", content)
            if (toolCalls != null && toolCalls.length() > 0) {
                assistant.put("tool_calls", toolCalls)
            }
            messages.put(assistant)

            if (toolCalls == null || toolCalls.length() == 0) {
                finalText = content.ifBlank { "已完成。" }
                break
            }

            for (i in 0 until toolCalls.length()) {
                val call = toolCalls.optJSONObject(i) ?: continue
                val callId = call.optString("id", UUID.randomUUID().toString())
                val fn = call.optJSONObject("function") ?: continue
                val name = fn.optString("name")
                val args = runCatching { JSONObject(fn.optString("arguments", "{}")) }.getOrDefault(JSONObject())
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
                onTool(ToolEvent(name, summarize(result), ok, switchedProject))
                messages.put(
                    JSONObject()
                        .put("role", "tool")
                        .put("tool_call_id", callId)
                        .put("content", result)
                )
            }
        }
        if (finalText.isBlank()) {
            finalText = "工具调用已达 $rounds 轮上限，请到画布查看结果，或继续吩咐我下一步。"
        }
        return RunResult(finalText, workingProjectId)
    }

    // ---------------- 上下文压缩 ----------------

    /** 超过保留上限时，把前面的消息交给摘要压缩，最近的消息保留原文。 */
    private fun splitHistory(messages: List<ChatMessage>, limit: Int): Pair<List<ChatMessage>, List<ChatMessage>> {
        if (messages.size <= limit) return emptyList<ChatMessage>() to messages
        val keep = (limit - 1).coerceAtLeast(2)
        var split = (messages.size - keep).coerceAtLeast(1)
        // 尽量让保留的原文从用户消息开始，避免出现没有问题的孤立回答
        while (split < messages.size && messages[split].role != "user") split++
        if (split >= messages.size) split = (messages.size - keep).coerceAtLeast(1)
        return messages.subList(0, split) to messages.subList(split, messages.size)
    }

    private suspend fun summarizeHistory(settings: AppSettings, older: List<ChatMessage>): String {
        val fullTranscript = buildString {
            older.forEach { m ->
                val role = if (m.role == "user") "用户" else "助手"
                appendLine("$role：${m.content.take(1200)}")
            }
        }
        val transcript = if (fullTranscript.length > 24_000) {
            fullTranscript.take(12_000) + "\n……\n" + fullTranscript.takeLast(11_000)
        } else fullTranscript
        val cacheKey = "${settings.llmModel}|${older.size}|${transcript.hashCode()}"
        synchronized(summaryCache) { summaryCache[cacheKey] }?.let { return it }

        val summary = withContext(Dispatchers.IO) {
            runCatching {
                val msgs = JSONArray()
                    .put(
                        JSONObject().put("role", "system").put(
                            "content",
                            "你是对话压缩器。把下面的历史对话压缩成中文要点清单：保留用户目标、关键设定与文案、已创建的节点和已完成操作、未完成事项；不要添加新事实，控制在 500 字以内。"
                        )
                    )
                    .put(JSONObject().put("role", "user").put("content", transcript))
                val resp = CloudAigc.chat(settings, settings.llmModel, msgs, null, "off", 1200)
                resp.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "")
                    .orEmpty()
                    .trim()
            }.getOrNull()
        }.orEmpty().ifBlank { localSummary(older) }

        synchronized(summaryCache) {
            if (summaryCache.size >= 12) summaryCache.keys.firstOrNull()?.let { summaryCache.remove(it) }
            summaryCache[cacheKey] = summary
        }
        return summary
    }

    /** 压缩接口不可用时的本地兜底摘要。 */
    private fun localSummary(older: List<ChatMessage>): String = buildString {
        appendLine("（自动截取摘要，共 ${older.size} 条较早消息）")
        older.takeLast(12).forEach { m ->
            val role = if (m.role == "user") "用户" else "助手"
            appendLine("- $role：${m.content.replace("\n", " ").take(120)}")
        }
    }

    /** 单轮工具循环内消息过长时，截断较早的工具输出，避免上下文继续膨胀。 */
    private fun compactInRunMessages(messages: JSONArray) {
        var total = 0
        for (i in 0 until messages.length()) {
            total += messages.optJSONObject(i)?.optString("content", "")?.length ?: 0
        }
        if (total < 80_000) return
        val cutoff = messages.length() - 8
        for (i in 1 until cutoff) {
            val m = messages.optJSONObject(i) ?: continue
            if (m.optString("role") != "tool") continue
            val content = m.optString("content")
            if (content.length > 400) {
                m.put("content", content.take(400) + "…（早期工具结果已压缩）")
            }
        }
    }

    /** 用户消息带图时，转成 OpenAI 多模态 content 数组。 */
    private fun messageJson(
        projectId: String,
        role: String,
        text: String,
        attachments: List<ChatAttachment>
    ): JSONObject {
        if (attachments.isEmpty() || role != "user") {
            return JSONObject().put("role", role).put("content", text)
        }
        val content = JSONArray()
        if (text.isNotBlank()) {
            content.put(JSONObject().put("type", "text").put("text", text))
        }
        attachments.forEach { att ->
            val file = repo.mediaFile(projectId, att.mediaName) ?: return@forEach
            val bmp = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() ?: return@forEach
            val uri = runCatching { CloudAigc.chatImageDataUri(bmp) }.getOrNull() ?: return@forEach
            content.put(
                JSONObject()
                    .put("type", "image_url")
                    .put("image_url", JSONObject().put("url", uri))
            )
        }
        return JSONObject().put("role", role).put("content", content)
    }

    // ---------------- 系统提示 ----------------

    private fun systemPrompt(skill: Skill?): String {
        val p = repo.current.value
        val nodes = p?.nodes ?: emptyList()
        val edges = p?.edges ?: emptyList()
        val skillNames = skillStore.installedSkills().joinToString("、") { it.name }
        val audioChoices = BUILTIN_AUDIO_ASSETS.joinToString("、") { "${it.name}（${it.tag}）" }
        val canvas = buildString {
            appendLine("当前画布：${p?.name ?: "未打开"}（id=${p?.id ?: "-"}）")
            appendLine("节点（共 ${nodes.size} 个）：")
            nodes.take(40).forEach { n ->
                appendLine(
                    "- id=${n.id} 类型=${n.type.name} 标题=${n.title.ifBlank { "未命名" }} " +
                        "位置=(${n.x.toInt()},${n.y.toInt()}) 状态=${n.status.name} " +
                        "模型=${n.model.ifBlank { "默认" }} 尺寸=${n.size} 分辨率=${n.resolution} " +
                        "时长=${n.duration}s 音色=${n.voice} 版本数=${n.versions.size} " +
                        "prompt=${n.prompt.take(80).replace("\n", " ")} 文本=${n.text.take(60).replace("\n", " ")}"
                )
            }
            appendLine("连线（共 ${edges.size} 条）：")
            edges.take(60).forEach { appendLine("- ${it.from} -> ${it.to}") }
        }
        return buildString {
            appendLine("你是「影格」的 AI 短剧 Agent，在手机无限画布上工作。画布坐标系：x 向右、y 向下，单位是 dp。")
            appendLine("你可以调用工具创建节点、连线、执行节点。所有生成结果都保存在用户手机本地。")
            appendLine("节点类型：text 文本、image_gen 生图、video_gen 生视频、tts 配音、stt 转写、image 图片、video 视频、audio 音频。")
            appendLine("新增节点请排布成清晰的从左到右的流程，避免重叠：一般 x=80 + 260*列，y=120 + 200*行。")
            appendLine("回答简洁、具体，不要编造已经完成的结果；执行中的生成任务要告诉用户在画布等待。")
            appendLine("你会收到当前会话的历史消息与用户上传的图片，请结合上下文连续工作，不要重复询问已经回答过的信息。")
            appendLine("视频节点提示词可以用 @图1 / @视频1 / @音频1 或 @节点标题 引用已连线的参考素材。")
            appendLine("画布参数：生图支持 size（如 1024*1024、1280*720、720*1280）；生视频支持 resolution（480P/720P/1080P）与 duration（整数秒：wan3.0-video 2–30，happywan 2–45）；add_node / update_node / generate_image / generate_video / generate_tts 可用 model 覆盖默认模型。修改已有节点参数用 update_node。")
            appendLine("新建画布：可用 create_canvas 新建一块画布并自行取一个简短贴题的名字（如「雨夜天台」），创建后自动设为当前画布，后续节点和生成都落在新画布上。")
            appendLine("配音音色：longanlingxin（灵心·女声）、longanlufeng（鲁风·男声）。参考音色/参考音频可选内置：$audioChoices，也可用公网音频 URL；用 add_reference_audio 创建参考音频节点，或在 generate_video 里传 reference_audio，提示词里用 @音频1 引用。")
            appendLine("已安装技能：$skillNames")
            if (skill != null) {
                appendLine("---- 当前技能：${skill.name} ----")
                appendLine(skill.systemPrompt)
            }
            appendLine("---- 画布现状 ----")
            append(canvas)
        }
    }

    // ---------------- 工具定义 ----------------

    private fun toolDefinitions(skill: Skill?): List<Pair<String, JSONObject>> {
        val all = listOf(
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
            it.first in allowed || it.first == "get_canvas" || it.first == "update_node"
        }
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

    companion object {
        /** 历史摘要缓存，避免同一段旧历史每次请求都重复压缩。 */
        private val summaryCache = LinkedHashMap<String, String>()
    }
}
