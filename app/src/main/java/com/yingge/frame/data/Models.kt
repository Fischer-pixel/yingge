package com.yingge.frame.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class NodeType(val label: String, val emoji: String) {
    TEXT("文本", "✎"),
    IMAGE("图片", "▧"),
    VIDEO("视频", "▶"),
    AUDIO("音频", "♪"),
    IMAGE_GEN("生图", "✦"),
    VIDEO_GEN("生视频", "◉"),
    TTS("配音", "♬"),
    STT("转写", "☰");

    /** 可直接执行、调用云端模型的节点 */
    val isGenerator: Boolean
        get() = this == IMAGE_GEN || this == VIDEO_GEN || this == TTS || this == STT

    companion object {
        fun from(name: String?): NodeType =
            entries.firstOrNull { it.name == name } ?: TEXT
    }
}

enum class NodeStatus { IDLE, RUNNING, DONE, ERROR }

/** 模型支持的最长视频时长（秒）。 */
fun videoMaxDuration(model: String): Int = if (model.startsWith("happywan")) 45 else 30

/** 一次生成留下的素材与参数快照。 */
data class NodeAssetVersion(
    val id: String = UUID.randomUUID().toString(),
    val mediaName: String? = null,
    val mediaUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val model: String = "",
    val prompt: String = "",
    val size: String = "",
    val resolution: String = "",
    val duration: Int = 0,
    val voice: String = "",
    val text: String = ""
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("mediaName", mediaName ?: JSONObject.NULL)
        .put("mediaUrl", mediaUrl ?: JSONObject.NULL)
        .put("createdAt", createdAt)
        .put("model", model)
        .put("prompt", prompt)
        .put("size", size)
        .put("resolution", resolution)
        .put("duration", duration)
        .put("voice", voice)
        .put("text", text)

    companion object {
        fun fromJson(o: JSONObject): NodeAssetVersion = NodeAssetVersion(
            id = o.optString("id", UUID.randomUUID().toString()),
            mediaName = if (o.isNull("mediaName")) null else o.optString("mediaName").ifEmpty { null },
            mediaUrl = if (o.isNull("mediaUrl")) null else o.optString("mediaUrl").ifEmpty { null },
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            model = o.optString("model"),
            prompt = o.optString("prompt"),
            size = o.optString("size"),
            resolution = o.optString("resolution"),
            duration = o.optInt("duration", 0),
            voice = o.optString("voice"),
            text = o.optString("text")
        )
    }
}

data class CanvasNode(
    val id: String = UUID.randomUUID().toString(),
    val type: NodeType = NodeType.TEXT,
    val x: Float = 0f,
    val y: Float = 0f,
    val title: String = "",
    val prompt: String = "",
    val text: String = "",
    val mediaName: String? = null,
    val mediaUrl: String? = null,
    val status: NodeStatus = NodeStatus.IDLE,
    val statusText: String = "",
    val error: String? = null,
    val model: String = "",
    val size: String = "1024*1024",
    val resolution: String = "720P",
    val duration: Int = 5,
    val voice: String = "longanlingxin",
    /** 历史生成结果，按时间从旧到新。 */
    val versions: List<NodeAssetVersion> = emptyList(),
    val activeVersionId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val activeVersion: NodeAssetVersion?
        get() = versions.firstOrNull { it.id == activeVersionId } ?: versions.lastOrNull()

    /** 旧项目里已有素材但没有版本记录时，补一条初始版本。 */
    fun ensureInitialVersion(): CanvasNode {
        if (versions.isNotEmpty() || (mediaName == null && mediaUrl.isNullOrBlank())) return this
        val version = NodeAssetVersion(
            mediaName = mediaName,
            mediaUrl = mediaUrl,
            createdAt = createdAt,
            model = model,
            prompt = prompt,
            size = size,
            resolution = resolution,
            duration = duration,
            voice = voice,
            text = text
        )
        return copy(versions = listOf(version), activeVersionId = version.id)
    }

    fun toJson(): JSONObject {
        val v = JSONArray().also { arr -> versions.forEach { arr.put(it.toJson()) } }
        return JSONObject()
            .put("id", id)
            .put("type", type.name)
            .put("x", x.toDouble())
            .put("y", y.toDouble())
            .put("title", title)
            .put("prompt", prompt)
            .put("text", text)
            .put("mediaName", mediaName ?: JSONObject.NULL)
            .put("mediaUrl", mediaUrl ?: JSONObject.NULL)
            .put("status", status.name)
            .put("statusText", statusText)
            .put("error", error ?: JSONObject.NULL)
            .put("model", model)
            .put("size", size)
            .put("resolution", resolution)
            .put("duration", duration)
            .put("voice", voice)
            .put("versions", v)
            .put("activeVersionId", activeVersionId ?: JSONObject.NULL)
            .put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(o: JSONObject): CanvasNode {
            val versions = mutableListOf<NodeAssetVersion>()
            o.optJSONArray("versions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    runCatching { versions.add(NodeAssetVersion.fromJson(arr.getJSONObject(i))) }
                }
            }
            return CanvasNode(
                id = o.optString("id", UUID.randomUUID().toString()),
                type = NodeType.from(o.optString("type")),
                x = o.optDouble("x", 0.0).toFloat(),
                y = o.optDouble("y", 0.0).toFloat(),
                title = o.optString("title"),
                prompt = o.optString("prompt"),
                text = o.optString("text"),
                mediaName = if (o.isNull("mediaName")) null else o.optString("mediaName").ifEmpty { null },
                mediaUrl = if (o.isNull("mediaUrl")) null else o.optString("mediaUrl").ifEmpty { null },
                status = runCatching { NodeStatus.valueOf(o.optString("status")) }.getOrDefault(NodeStatus.IDLE),
                statusText = o.optString("statusText"),
                error = if (o.isNull("error")) null else o.optString("error"),
                model = o.optString("model"),
                size = o.optString("size", "1024*1024"),
                resolution = o.optString("resolution", "720P"),
                duration = o.optInt("duration", 5),
                voice = o.optString("voice", "longanlingxin"),
                versions = versions,
                activeVersionId = if (o.isNull("activeVersionId")) null else o.optString("activeVersionId").ifEmpty { null },
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            ).ensureInitialVersion()
        }
    }
}

data class CanvasEdge(
    val id: String = UUID.randomUUID().toString(),
    val from: String,
    val to: String
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("from", from).put("to", to)
    companion object {
        fun fromJson(o: JSONObject) = CanvasEdge(
            o.optString("id", UUID.randomUUID().toString()),
            o.optString("from"),
            o.optString("to")
        )
    }
}

data class ChatAttachment(
    /** 图片为压缩后的图片文件名；文档为解析后的 Markdown 文本文件名 */
    val mediaName: String,
    val mime: String = "image/jpeg",
    val width: Int = 0,
    val height: Int = 0,
    /** image / document；旧数据缺省按 image 处理 */
    val kind: String = "image",
    /** 文档原始文件名（展示与提示用） */
    val fileName: String = "",
    /** 解析后正文字符数（文档） */
    val chars: Int = 0,
    /** 是否因长度上限被截断（文档） */
    val truncated: Boolean = false,
    /** 文档解析状态：pending 待解析 / ready 已解析 / error 解析失败；旧数据缺省 ready */
    val state: String = STATE_READY,
    /** 待解析文档的原始上传文件名（项目媒体目录内），解析成功后清空并删除原文件 */
    val rawName: String = ""
) {
    val isDocument: Boolean get() = kind == "document"

    val isReady: Boolean get() = !isDocument || state == STATE_READY

    /** 附件在当前消息/输入区里的唯一标识：已解析文档用 Markdown 文件名，待解析用原始文件名。 */
    val identity: String get() = mediaName.ifBlank { rawName }

    fun toJson(): JSONObject = JSONObject()
        .put("mediaName", mediaName)
        .put("mime", mime)
        .put("width", width)
        .put("height", height)
        .put("kind", kind)
        .put("fileName", fileName)
        .put("chars", chars)
        .put("truncated", truncated)
        .put("state", state)
        .put("rawName", rawName)

    companion object {
        const val STATE_PENDING = "pending"
        const val STATE_READY = "ready"
        const val STATE_ERROR = "error"

        fun fromJson(o: JSONObject): ChatAttachment {
            val mime = o.optString("mime", "image/jpeg")
            val kind = o.optString("kind").ifBlank {
                if (mime.startsWith("image/")) "image" else "document"
            }
            return ChatAttachment(
                mediaName = o.optString("mediaName"),
                mime = mime,
                width = o.optInt("width"),
                height = o.optInt("height"),
                kind = kind,
                fileName = o.optString("fileName"),
                chars = o.optInt("chars"),
                truncated = o.optBoolean("truncated", false),
                state = o.optString("state").ifBlank { STATE_READY },
                rawName = o.optString("rawName")
            )
        }
    }
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,               // user / assistant / tool / skill
    val content: String,
    val time: Long = System.currentTimeMillis(),
    val toolName: String? = null,
    val toolState: String? = null,  // running / done / error
    val attachments: List<ChatAttachment> = emptyList(),
    /** tool 消息对应的 tool_call id */
    val toolCallId: String? = null,
    /** assistant 消息的 tool_calls JSON 数组（原样回放） */
    val toolCallsJson: String? = null,
    /** 真正发给模型的内容（user 为信封、tool 为截断结果、skill 为 <skill_content>） */
    val modelContent: String? = null,
    /** 压缩时受保护保留的片段（如 SKILL.md 正文） */
    val protected: Boolean = false
) {
    /** 工具调用轮次里的 assistant 中间消息（带 tool_calls）不展示，只展示最终总结 */
    val hiddenInUi: Boolean
        get() = role == "assistant" && !toolCallsJson.isNullOrBlank()

    fun toJson(): JSONObject {
        val att = JSONArray().also { arr -> attachments.forEach { arr.put(it.toJson()) } }
        return JSONObject()
            .put("id", id)
            .put("role", role)
            .put("content", content)
            .put("time", time)
            .put("toolName", toolName ?: JSONObject.NULL)
            .put("toolState", toolState ?: JSONObject.NULL)
            .put("attachments", att)
            .put("toolCallId", toolCallId ?: JSONObject.NULL)
            .put("toolCallsJson", toolCallsJson ?: JSONObject.NULL)
            .put("modelContent", modelContent ?: JSONObject.NULL)
            .put("protected", protected)
    }

    companion object {
        fun fromJson(o: JSONObject): ChatMessage {
            val att = mutableListOf<ChatAttachment>()
            o.optJSONArray("attachments")?.let { arr ->
                for (i in 0 until arr.length()) att.add(ChatAttachment.fromJson(arr.getJSONObject(i)))
            }
            return ChatMessage(
                id = o.optString("id", UUID.randomUUID().toString()),
                role = o.optString("role", "assistant"),
                content = o.optString("content"),
                time = o.optLong("time", System.currentTimeMillis()),
                toolName = if (o.isNull("toolName")) null else o.optString("toolName"),
                toolState = if (o.isNull("toolState")) null else o.optString("toolState"),
                attachments = att,
                toolCallId = if (o.isNull("toolCallId")) null else o.optString("toolCallId"),
                toolCallsJson = if (o.isNull("toolCallsJson")) null else o.optString("toolCallsJson"),
                modelContent = if (o.isNull("modelContent")) null else o.optString("modelContent"),
                protected = o.optBoolean("protected", false)
            )
        }
    }
}

data class Conversation(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "新对话",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList(),
    /** 较早历史压缩后的摘要（原始消息仍完整保存在 messages 中） */
    val compactionSummary: String = "",
    /** 摘要覆盖到的最后一条消息 id；为 null 表示尚未压缩 */
    val compactedThroughId: String? = null
) {
    fun toJson(): JSONObject {
        val arr = JSONArray().also { a -> messages.forEach { a.put(it.toJson()) } }
        return JSONObject()
            .put("id", id)
            .put("title", title)
            .put("createdAt", createdAt)
            .put("updatedAt", updatedAt)
            .put("messages", arr)
            .put("compactionSummary", compactionSummary)
            .put("compactedThroughId", compactedThroughId ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(o: JSONObject): Conversation {
            val messages = mutableListOf<ChatMessage>()
            o.optJSONArray("messages")?.let { arr ->
                for (i in 0 until arr.length()) messages.add(ChatMessage.fromJson(arr.getJSONObject(i)))
            }
            return Conversation(
                id = o.optString("id", UUID.randomUUID().toString()),
                title = o.optString("title", "对话"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                messages = messages,
                compactionSummary = o.optString("compactionSummary"),
                compactedThroughId = if (o.isNull("compactedThroughId")) null else o.optString("compactedThroughId").ifEmpty { null }
            )
        }
    }
}

data class Project(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "未命名作品",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val nodes: List<CanvasNode> = emptyList(),
    val edges: List<CanvasEdge> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val activeConversationId: String? = null,
    val coverName: String? = null
) {
    /** 当前对话的消息；没有活动对话时为空。 */
    val messages: List<ChatMessage>
        get() = conversations.firstOrNull { it.id == activeConversationId }?.messages ?: emptyList()

    val activeConversation: Conversation?
        get() = conversations.firstOrNull { it.id == activeConversationId }

    fun toJson(): JSONObject {
        val n = JSONArray().also { arr -> nodes.forEach { arr.put(it.toJson()) } }
        val e = JSONArray().also { arr -> edges.forEach { arr.put(it.toJson()) } }
        val c = JSONArray().also { arr -> conversations.forEach { arr.put(it.toJson()) } }
        return JSONObject()
            .put("schemaVersion", ProjectMigrations.CURRENT)
            .put("id", id)
            .put("name", name)
            .put("createdAt", createdAt)
            .put("updatedAt", updatedAt)
            .put("nodes", n)
            .put("edges", e)
            .put("conversations", c)
            // 空字符串表示用户主动停在「新对话」，与旧版本写入的 null（未设置）区分开
            .put("activeConversationId", activeConversationId ?: "")
            .put("coverName", coverName ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(raw: JSONObject): Project {
            val o = ProjectMigrations.migrate(raw)
            val nodes = mutableListOf<CanvasNode>()
            o.optJSONArray("nodes")?.let { arr ->
                for (i in 0 until arr.length()) nodes.add(CanvasNode.fromJson(arr.getJSONObject(i)))
            }
            val edges = mutableListOf<CanvasEdge>()
            o.optJSONArray("edges")?.let { arr ->
                for (i in 0 until arr.length()) edges.add(CanvasEdge.fromJson(arr.getJSONObject(i)))
            }
            val conversations = mutableListOf<Conversation>()
            o.optJSONArray("conversations")?.let { arr ->
                for (i in 0 until arr.length()) conversations.add(Conversation.fromJson(arr.getJSONObject(i)))
            }
            // 兼容旧版本：messages 平铺在项目里，迁移为一个对话
            if (conversations.isEmpty()) {
                val old = mutableListOf<ChatMessage>()
                o.optJSONArray("messages")?.let { arr ->
                    for (i in 0 until arr.length()) old.add(ChatMessage.fromJson(arr.getJSONObject(i)))
                }
                if (old.isNotEmpty()) {
                    conversations.add(
                        Conversation(
                            title = old.firstOrNull { it.role == "user" }?.content
                                ?.trim()?.take(18)?.ifBlank { null } ?: "旧对话",
                            messages = old
                        )
                    )
                }
            }
            val hasActiveKey = o.has("activeConversationId") && !o.isNull("activeConversationId")
            val rawActive = if (hasActiveKey) o.optString("activeConversationId") else null
            val explicitNew = hasActiveKey && rawActive.isNullOrEmpty()
            val resolvedActive = when {
                explicitNew -> null
                hasActiveKey -> rawActive?.takeIf { id -> conversations.any { it.id == id } }
                    ?: conversations.maxByOrNull { it.updatedAt }?.id
                // 旧项目没有该字段或为 null：沿用原来的默认，打开最近一条对话
                else -> conversations.maxByOrNull { it.updatedAt }?.id
            }
            return Project(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", "未命名作品"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                nodes = nodes,
                edges = edges,
                conversations = conversations,
                activeConversationId = resolvedActive,
                coverName = if (o.isNull("coverName")) null else o.optString("coverName").ifEmpty { null }
            )
        }
    }
}

data class Skill(
    val id: String,
    val name: String,
    val emoji: String = "✦",
    val description: String,
    val systemPrompt: String,
    val allowedTools: List<String> = emptyList(),
    val builtin: Boolean = false,
    val installed: Boolean = false,
    /** json / md */
    val format: String = "json"
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("emoji", emoji)
        .put("description", description)
        .put("systemPrompt", systemPrompt)
        .put("allowedTools", JSONArray(allowedTools))
        .put("builtin", builtin)
        .put("installed", installed)
        .put("format", format)

    companion object {
        fun fromJson(o: JSONObject): Skill {
            val tools = mutableListOf<String>()
            o.optJSONArray("allowedTools")?.let { arr ->
                for (i in 0 until arr.length()) tools.add(arr.optString(i))
            }
            return Skill(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", "未命名技能"),
                emoji = o.optString("emoji", "✦"),
                description = o.optString("description"),
                systemPrompt = o.optString("systemPrompt"),
                allowedTools = tools,
                builtin = o.optBoolean("builtin", false),
                installed = o.optBoolean("installed", true),
                format = o.optString("format", "json")
            )
        }
    }
}

data class AppSettings(
    val apiKey: String,
    val baseUrl: String,
    val llmModel: String,
    /** off / low / medium / high / xhigh */
    val thinkingLevel: String = "medium",
    val imageModel: String = "wan2.7-image",
    val videoModel: String = "wan3.0-video",
    val ttsModel: String = "qwen-audio-3.0-tts-plus",
    val asrModel: String = "qwen-audio-3.0-asr-flash",
    /** Agent 的 token 级上下文窗口（200k–1M，默认 400k），压力触发自动压缩 */
    val agentContextWindowTokens: Int = 400_000,
    /** 单次回复 max_tokens，0 表示不传、沿用模型默认上限 */
    val agentMaxOutputTokens: Int = 0,
    /** 单轮对话内最多执行多少轮工具调用 */
    val agentToolRounds: Int = 64,
    /** 联网检索等辅助工具使用的模型（默认 qwen3.8-flash） */
    val helperModel: String = "qwen3.8-flash"
) {
    val configured: Boolean get() = apiKey.isNotBlank()
}

