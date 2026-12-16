package com.yingge.frame.agent

import android.graphics.BitmapFactory
import com.yingge.frame.cloud.CloudAigc
import com.yingge.frame.data.AppSettings
import com.yingge.frame.data.ChatMessage
import com.yingge.frame.data.Project
import com.yingge.frame.data.SkillStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ContextBudget(
    val window: Int,
    val reservedOutput: Int,
    val headroom: Int,
    val trigger: Int,
    val retain: Int,
    val toolCap: Int,
    val pruneCap: Int
)

fun contextBudget(settings: AppSettings): ContextBudget {
    val window = settings.agentContextWindowTokens.coerceIn(200_000, 1_000_000)
    val reservedOutput = if (settings.agentMaxOutputTokens > 0) {
        settings.agentMaxOutputTokens
    } else {
        minOf(16_384, (window * 0.04).toInt())
    }
    val headroom = minOf(65_536, (window * 0.125).toInt())
    val trigger = minOf((window * 0.8).toInt(), window - reservedOutput - headroom)
    val retain = (0.16 * (window - reservedOutput)).toInt()
    val toolCap = (window / 100).coerceIn(2_000, 8_000)
    val pruneCap = maxOf(600, (toolCap * 0.3).toInt())
    return ContextBudget(window, reservedOutput, headroom, trigger, retain, toolCap, pruneCap)
}

data class VisibleContext(
    val checkpointText: String?,
    val pinnedSkills: List<ChatMessage>,
    val tail: List<ChatMessage>,
    val boundaryIndex: Int
)

/** 消息组装：稳定 system 前缀 + append-only transcript + user 信封 + skill 内容块。 */
object ContextAssembler {

    private const val CHECKPOINT_OPEN =
        "[CONTEXT CHECKPOINT COMPACTION]\n" +
            "以下是较早对话的压缩摘要（原始消息仍完整保存在本地设备历史中，可随时回看）。\n" +
            "<compacted-summary>\n"
    private const val CHECKPOINT_CLOSE = "\n</compacted-summary>"

    fun checkpointText(summary: String): String = CHECKPOINT_OPEN + summary.trim() + CHECKPOINT_CLOSE

    /** system 只包含稳定内容：规则 + 工具约定 + 设备档案 + SKILL.md 目录摘要；不含动态时间、画布与技能正文。 */
    fun buildSystemPrompt(skillStore: SkillStore, deviceProfile: String = ""): String {
        val catalog = skillStore.installedSkillCatalog()
        return buildString {
            appendLine("# 身份与工作区")
            appendLine("你是「影格」的 AI 短剧 Agent，在手机无限画布上工作。画布坐标系：x 向右、y 向下，单位 dp。")
            appendLine("所有生成结果保存在用户手机本地；回答简洁、具体，不要编造已经完成的结果；执行中的生成任务要告诉用户在画布等待。")
            if (deviceProfile.isNotBlank()) {
                appendLine()
                appendLine("# 设备档案")
                appendLine("<device_profile>")
                appendLine(deviceProfile.trim())
                appendLine("</device_profile>")
            }
            appendLine()
            appendLine("# 工具与画布约定")
            appendLine("节点类型：text 文本、image_gen 生图、video_gen 生视频、tts 配音、stt 转写、image 图片、video 视频、audio 音频。")
            appendLine("新增节点请排布成清晰的从左到右流程，避免重叠：一般 x=80 + 260*列，y=120 + 200*行。")
            appendLine("视频提示词可以用 @图1 / @视频1 / @音频1 或 @节点标题 引用已连线参考素材。")
            appendLine("生图支持 size（如 1024*1024、1280*720、720*1280）；生视频支持 resolution（480P/720P/1080P）与 duration（整数秒：wan3.0-video 2–30，happywan 2–45）。")
            appendLine("add_node / update_node / generate_image / generate_video / generate_tts 可用 model 覆盖默认模型；修改已有节点参数用 update_node。")
            appendLine("新建画布用 create_canvas（自行取简短贴题的名字并切换为当前画布）；配音音色 longanlingxin（灵心·女声）/ longanlufeng（鲁风·男声）。")
            appendLine("参考音色用 add_reference_audio 或 generate_video.reference_audio（内置音色或公网音频 URL），提示词里用 @音频1 引用。")
            appendLine("每条用户消息里的 <environment_context> 携带当前时间/时区与画布快照（节点/连线/参数）；设备档案在 system 的 <device_profile> 中。回答涉及“现在/今天”的问题时以其中的当前时间为准，需要最新画布详情时调用 get_canvas。")
            appendLine("需要最新信息、实时数据（新闻、天气、价格、赛事等）或你不确定的事实时，调用 web_search 联网检索（可指定 freshness_days）；回答时区分检索结果与自身推断，不要编造来源，检索失败要如实说明。")
            appendLine("如果上一轮执行失败或中断，用户说「请继续」或要求接着做时，结合上文失败信息与最新画布快照从上次进度继续完成原任务，先核对已有节点与结果，避免重复创建或重复执行已经完成的步骤；不确定时调用 get_canvas。")
            appendLine("用户可上传图片与文档（PDF / Word .docx / Markdown / TXT）；文档会解析成正文附在用户消息末尾的 <attached_document name=\"文件名\"> 标签里（过长时带截断说明）。回答文档相关问题时基于这些正文，引用时说明文件名，不要声称读取了未提供的文件。")
            appendLine()
            appendLine("# 可用技能（SKILL.md 目录摘要）")
            appendLine("<available_skills>")
            appendLine(catalog.ifBlank { "（暂无已安装技能）" })
            appendLine("</available_skills>")
            appendLine("如用户点名技能或任务明显匹配某技能，调用 load_skill 读取完整 SKILL.md 正文；不要只凭目录猜测正文。")
        }.trimEnd()
    }

    /** 每轮用户消息里携带的动态环境快照（当前时间 + 画布），append-only，历史消息不重写。 */
    fun environmentContext(project: Project?, timeContext: String): String = buildString {
        appendLine("<environment_context>")
        val time = timeContext.trim()
        if (time.isNotEmpty()) appendLine(time)
        if (project == null) {
            appendLine("未打开作品")
        } else {
            appendLine("当前画布：${project.name}（id=${project.id}）")
            appendLine("节点（共 ${project.nodes.size} 个）：")
            project.nodes.take(40).forEach { n ->
                appendLine(
                    "- id=${n.id} 类型=${n.type.name} 标题=${n.title.ifBlank { "未命名" }} " +
                        "位置=(${n.x.toInt()},${n.y.toInt()}) 状态=${n.status.name} " +
                        "模型=${n.model.ifBlank { "默认" }} 尺寸=${n.size} 分辨率=${n.resolution} " +
                        "时长=${n.duration}s 音色=${n.voice} 版本数=${n.versions.size} " +
                        "prompt=${n.prompt.take(80).replace("\n", " ")} 文本=${n.text.take(60).replace("\n", " ")}"
                )
            }
            appendLine("连线（共 ${project.edges.size} 条）：")
            project.edges.take(60).forEach { appendLine("- ${it.from} -> ${it.to}") }
        }
        append("</environment_context>")
    }

    fun userEnvelope(text: String, environmentContext: String): String = buildString {
        append("<user_request>\n")
        append(text.trim())
        append("\n</user_request>\n")
        append(environmentContext)
    }

    fun visibleContext(
        working: List<ChatMessage>,
        summary: String,
        compactedThroughId: String?
    ): VisibleContext {
        val boundary = if (summary.isNotBlank() && compactedThroughId != null) {
            working.indexOfFirst { it.id == compactedThroughId }
        } else -1
        if (boundary < 0) return VisibleContext(null, emptyList(), working, -1)
        val pinned = working.subList(0, boundary + 1).filter { it.protected && it.role == "skill" }
        val tail = working.subList(boundary + 1, working.size)
        return VisibleContext(checkpointText(summary), pinned, tail, boundary)
    }

    fun buildRequestMessages(
        projectId: String,
        systemText: String,
        visible: VisibleContext,
        mediaFile: (String) -> File?,
        prunedContent: Map<String, String>,
        fileCache: MutableMap<String, String>
    ): JSONArray {
        val arr = JSONArray()
        arr.put(JSONObject().put("role", "system").put("content", systemText))
        visible.checkpointText?.let {
            arr.put(JSONObject().put("role", "user").put("content", it))
        }
        visible.pinnedSkills.forEach { msg ->
            toModelMessage(projectId, msg, mediaFile, prunedContent, fileCache)?.let { arr.put(it) }
        }
        visible.tail.forEach { msg ->
            toModelMessage(projectId, msg, mediaFile, prunedContent, fileCache)?.let { arr.put(it) }
        }
        return arr
    }

    fun toModelMessage(
        projectId: String,
        msg: ChatMessage,
        mediaFile: (String) -> File?,
        prunedContent: Map<String, String>,
        fileCache: MutableMap<String, String>
    ): JSONObject? = when (msg.role) {
        "skill" -> JSONObject().put("role", "user").put("content", msg.modelContent ?: msg.content)
        "user" -> userModelMessage(projectId, msg, mediaFile, fileCache)
        "assistant" -> {
            val o = JSONObject().put("role", "assistant").put("content", msg.content)
            val tcs = msg.toolCallsJson
            if (!tcs.isNullOrBlank()) {
                runCatching { o.put("tool_calls", JSONArray(tcs)) }
            }
            o
        }
        "tool" -> {
            // 旧版本保存的工具展示行没有 tool_call_id，不能作为模型协议消息回放
            val callId = msg.toolCallId
            if (callId.isNullOrBlank()) null else JSONObject()
                .put("role", "tool")
                .put("tool_call_id", callId)
                .put("content", prunedContent[msg.id] ?: msg.modelContent ?: msg.content)
        }
        else -> null
    }

    private fun userModelMessage(
        projectId: String,
        msg: ChatMessage,
        mediaFile: (String) -> File?,
        fileCache: MutableMap<String, String>
    ): JSONObject {
        val text = msg.modelContent ?: msg.content
        val docs = msg.attachments.filter { it.isDocument }
        val images = msg.attachments.filterNot { it.isDocument }
        val docSection = if (docs.isEmpty()) "" else buildString {
            val blocks = docs.mapNotNull { att ->
                val key = "doc:$projectId/${att.mediaName}"
                val body = fileCache.getOrPut(key) {
                    mediaFile(att.mediaName)
                        ?.takeIf { it.exists() }
                        ?.let { f -> runCatching { f.readText() }.getOrNull() }
                        .orEmpty()
                }
                if (body.isBlank()) return@mapNotNull null
                buildString {
                    append("<attached_document name=\"")
                        .append(xmlAttr(att.fileName.ifBlank { "未命名文档" }))
                        .append('"')
                    if (att.chars > 0) append(" chars=\"").append(att.chars).append('"')
                    if (att.truncated) append(" truncated=\"true\"")
                    append(">\n").append(body.trim()).append("\n</attached_document>")
                }
            }
            if (blocks.isNotEmpty()) {
                append(
                    blocks.joinToString(
                        separator = "\n\n",
                        prefix = "<attached_documents>\n",
                        postfix = "\n</attached_documents>"
                    )
                )
            }
        }
        val fullText = when {
            docSection.isBlank() -> text
            text.isBlank() -> docSection
            else -> text + "\n\n" + docSection
        }
        if (images.isEmpty()) {
            return JSONObject().put("role", "user").put("content", fullText)
        }
        val content = JSONArray()
        if (fullText.isNotBlank()) {
            content.put(JSONObject().put("type", "text").put("text", fullText))
        }
        images.forEach { att ->
            val key = "$projectId/${att.mediaName}"
            val uri = fileCache.getOrPut(key) {
                val file = mediaFile(att.mediaName)
                val bmp = file?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
                val encoded = bmp?.let { runCatching { CloudAigc.chatImageDataUri(it) }.getOrNull() }.orEmpty()
                encoded
            }
            if (uri.isNotBlank()) {
                content.put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", uri))
                )
            }
        }
        if (content.length() == 0) {
            return JSONObject().put("role", "user").put("content", text)
        }
        return JSONObject().put("role", "user").put("content", content)
    }

    private fun xmlAttr(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    /**
     * 选择压缩边界：从 tail 末尾按 retain 预算保留最近消息，返回 tail 中保留区的起始下标；
     * 返回 0 表示没有可压缩的前缀。边界对齐到 user/skill 轮次或 assistant tool_calls 组起点，
     * 这样既能压缩长工具循环的较早轮次，也不会拆开 tool_calls 与其 tool 结果。
     */
    fun chooseCompactionBoundary(
        tail: List<ChatMessage>,
        retainTokens: Int,
        costOf: (ChatMessage) -> Int
    ): Int {
        if (tail.isEmpty()) return 0
        var acc = 0
        var keepFrom = tail.size
        for (i in tail.indices.reversed()) {
            val cost = costOf(tail[i])
            if (acc + cost > retainTokens && keepFrom < tail.size) break
            acc += cost
            keepFrom = i
        }
        if (keepFrom == tail.size) {
            // 整个 tail 都在预算内但压力仍高：至少保留最后一整轮，压缩此前的部分
            val lastTurnStart = tail.indexOfLast { it.role == "user" || it.role == "skill" }
            if (lastTurnStart <= 0) return 0
            var start = lastTurnStart
            while (start > 0 && tail[start - 1].role == "skill") start--
            keepFrom = start
        } else {
            while (keepFrom > 0 && !isCompactionStart(tail[keepFrom])) keepFrom--
            while (keepFrom > 0 && tail[keepFrom - 1].role == "skill") keepFrom--
        }
        return keepFrom.coerceIn(0, tail.size - 1)
    }

    private fun isCompactionStart(msg: ChatMessage): Boolean =
        msg.role == "user" || msg.role == "skill" ||
            (msg.role == "assistant" && !msg.toolCallsJson.isNullOrBlank())

    fun localSummary(compacted: List<ChatMessage>, previousSummary: String = ""): String = buildString {
        if (previousSummary.isNotBlank()) {
            appendLine("此前摘要：")
            appendLine(previousSummary.take(3000))
        }
        appendLine("（自动截取摘要，共 ${compacted.size} 条较早消息）")
        compacted.takeLast(16).forEach { m ->
            val text = (m.modelContent ?: m.content).replace("\n", " ").take(160)
            if (text.isNotBlank()) appendLine("- ${m.role}: $text")
        }
    }.trim()
}
