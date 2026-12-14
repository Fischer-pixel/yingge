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

data class CanvasNode(
    val id: String = UUID.randomUUID().toString(),
    val type: NodeType = NodeType.TEXT,
    val x: Float = 0f,
    val y: Float = 0f,
    val title: String = "",
    val prompt: String = "",
    val text: String = "",
    val mediaName: String? = null,
    val status: NodeStatus = NodeStatus.IDLE,
    val statusText: String = "",
    val error: String? = null,
    val model: String = "",
    val size: String = "1024*1024",
    val resolution: String = "720P",
    val duration: Int = 5,
    val voice: String = "longanlingxin",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("type", type.name)
        .put("x", x.toDouble())
        .put("y", y.toDouble())
        .put("title", title)
        .put("prompt", prompt)
        .put("text", text)
        .put("mediaName", mediaName ?: JSONObject.NULL)
        .put("status", status.name)
        .put("statusText", statusText)
        .put("error", error ?: JSONObject.NULL)
        .put("model", model)
        .put("size", size)
        .put("resolution", resolution)
        .put("duration", duration)
        .put("voice", voice)
        .put("createdAt", createdAt)

    companion object {
        fun fromJson(o: JSONObject): CanvasNode = CanvasNode(
            id = o.optString("id", UUID.randomUUID().toString()),
            type = NodeType.from(o.optString("type")),
            x = o.optDouble("x", 0.0).toFloat(),
            y = o.optDouble("y", 0.0).toFloat(),
            title = o.optString("title"),
            prompt = o.optString("prompt"),
            text = o.optString("text"),
            mediaName = if (o.isNull("mediaName")) null else o.optString("mediaName").ifEmpty { null },
            status = runCatching { NodeStatus.valueOf(o.optString("status")) }.getOrDefault(NodeStatus.IDLE),
            statusText = o.optString("statusText"),
            error = if (o.isNull("error")) null else o.optString("error"),
            model = o.optString("model"),
            size = o.optString("size", "1024*1024"),
            resolution = o.optString("resolution", "720P"),
            duration = o.optInt("duration", 5),
            voice = o.optString("voice", "longanlingxin"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )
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

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,               // user / assistant / tool
    val content: String,
    val time: Long = System.currentTimeMillis(),
    val toolName: String? = null,
    val toolState: String? = null   // running / done / error
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("role", role)
        .put("content", content)
        .put("time", time)
        .put("toolName", toolName ?: JSONObject.NULL)
        .put("toolState", toolState ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject) = ChatMessage(
            id = o.optString("id", UUID.randomUUID().toString()),
            role = o.optString("role", "assistant"),
            content = o.optString("content"),
            time = o.optLong("time", System.currentTimeMillis()),
            toolName = if (o.isNull("toolName")) null else o.optString("toolName"),
            toolState = if (o.isNull("toolState")) null else o.optString("toolState")
        )
    }
}

data class Project(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "未命名作品",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val nodes: List<CanvasNode> = emptyList(),
    val edges: List<CanvasEdge> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val coverName: String? = null
) {
    fun toJson(): JSONObject {
        val n = JSONArray().also { arr -> nodes.forEach { arr.put(it.toJson()) } }
        val e = JSONArray().also { arr -> edges.forEach { arr.put(it.toJson()) } }
        val m = JSONArray().also { arr -> messages.forEach { arr.put(it.toJson()) } }
        return JSONObject()
            .put("id", id)
            .put("name", name)
            .put("createdAt", createdAt)
            .put("updatedAt", updatedAt)
            .put("nodes", n)
            .put("edges", e)
            .put("messages", m)
            .put("coverName", coverName ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(o: JSONObject): Project {
            val nodes = mutableListOf<CanvasNode>()
            o.optJSONArray("nodes")?.let { arr ->
                for (i in 0 until arr.length()) nodes.add(CanvasNode.fromJson(arr.getJSONObject(i)))
            }
            val edges = mutableListOf<CanvasEdge>()
            o.optJSONArray("edges")?.let { arr ->
                for (i in 0 until arr.length()) edges.add(CanvasEdge.fromJson(arr.getJSONObject(i)))
            }
            val messages = mutableListOf<ChatMessage>()
            o.optJSONArray("messages")?.let { arr ->
                for (i in 0 until arr.length()) messages.add(ChatMessage.fromJson(arr.getJSONObject(i)))
            }
            return Project(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", "未命名作品"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                nodes = nodes,
                edges = edges,
                messages = messages,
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
    val installed: Boolean = false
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
                installed = o.optBoolean("installed", true)
            )
        }
    }
}

data class AppSettings(
    val apiKey: String,
    val baseUrl: String,
    val llmModel: String,
    val thinking: Boolean,
    val imageModel: String = "wan2.7-image",
    val videoModel: String = "wan3.0-video",
    val ttsModel: String = "qwen-audio-3.0-tts-plus",
    val asrModel: String = "qwen-audio-3.0-asr-flash"
) {
    val configured: Boolean get() = apiKey.isNotBlank()
}
