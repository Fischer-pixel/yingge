package com.yingge.frame.data

import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 资产库素材类型。 */
enum class AssetKind(val label: String) {
    IMAGE("图片"),
    VIDEO("视频"),
    AUDIO("音频"),
    TEXT("文本");

    val nodeType: NodeType
        get() = when (this) {
            IMAGE -> NodeType.IMAGE
            VIDEO -> NodeType.VIDEO
            AUDIO -> NodeType.AUDIO
            TEXT -> NodeType.TEXT
        }

    val defaultExtension: String
        get() = when (this) {
            IMAGE -> "jpg"
            VIDEO -> "mp4"
            AUDIO -> "mp3"
            TEXT -> "txt"
        }

    companion object {
        fun fromNodeType(type: NodeType): AssetKind? = when (type) {
            NodeType.IMAGE, NodeType.IMAGE_GEN -> IMAGE
            NodeType.VIDEO, NodeType.VIDEO_GEN -> VIDEO
            NodeType.AUDIO, NodeType.TTS -> AUDIO
            NodeType.TEXT, NodeType.STT -> TEXT
        }

        fun fromFileName(name: String?): AssetKind? {
            val ext = name?.substringAfterLast('.', "")?.lowercase() ?: return null
            return when (ext) {
                "png", "jpg", "jpeg", "webp", "gif", "bmp", "heic" -> IMAGE
                "mp4", "mov", "webm", "m4v", "mkv" -> VIDEO
                "mp3", "wav", "m4a", "aac", "ogg", "flac", "amr" -> AUDIO
                "txt", "md" -> TEXT
                else -> null
            }
        }

        fun fromMime(mime: String?): AssetKind? {
            val m = mime?.lowercase() ?: return null
            return when {
                m.startsWith("image/") -> IMAGE
                m.startsWith("video/") -> VIDEO
                m.startsWith("audio/") -> AUDIO
                m.startsWith("text/") -> TEXT
                else -> null
            }
        }
    }
}

/**
 * 全局资产库条目。
 *
 * storage:
 * - library：文件在 filesDir/yingge/library，删除条目时可按需删除文件
 * - project：引用某个作品的原素材，不复制、不额外占空间；删除作品时引用一并移除
 * - url：公网素材（官方音色、带链接的画布素材）
 * - text：纯文本资产（转写、脚本）
 */
data class AssetItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: AssetKind = AssetKind.IMAGE,
    val name: String = "未命名素材",
    val storage: String = "library",
    val fileName: String? = null,
    val projectId: String? = null,
    val projectName: String = "",
    val mediaUrl: String? = null,
    val text: String = "",
    val builtin: Boolean = false,
    val favorite: Boolean = false,
    val source: String = "tool",
    val originNodeId: String? = null,
    val originVersionId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val model: String = "",
    val prompt: String = "",
    val size: String = "",
    val resolution: String = "",
    val duration: Int = 0,
    val voice: String = ""
) {
    val hasMedia: Boolean
        get() = !fileName.isNullOrBlank() || !mediaUrl.isNullOrBlank()

    fun resolveFile(store: ProjectStore): File? = when (storage) {
        "library" -> fileName?.takeIf { it.isNotBlank() }?.let { store.libraryFile(it) }
        "project" -> projectId?.let { pid ->
            fileName?.takeIf { it.isNotBlank() }?.let { store.mediaFile(pid, it) }
        }
        else -> null
    }?.takeIf { it.exists() }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("kind", kind.name)
        .put("name", name)
        .put("storage", storage)
        .put("fileName", fileName ?: JSONObject.NULL)
        .put("projectId", projectId ?: JSONObject.NULL)
        .put("projectName", projectName)
        .put("mediaUrl", mediaUrl ?: JSONObject.NULL)
        .put("text", text)
        .put("builtin", builtin)
        .put("favorite", favorite)
        .put("source", source)
        .put("originNodeId", originNodeId ?: JSONObject.NULL)
        .put("originVersionId", originVersionId ?: JSONObject.NULL)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)
        .put("model", model)
        .put("prompt", prompt)
        .put("size", size)
        .put("resolution", resolution)
        .put("duration", duration)
        .put("voice", voice)

    companion object {
        fun fromJson(o: JSONObject): AssetItem = AssetItem(
            id = o.optString("id", UUID.randomUUID().toString()),
            kind = runCatching { AssetKind.valueOf(o.optString("kind")) }
                .getOrDefault(AssetKind.IMAGE),
            name = o.optString("name", "未命名素材"),
            storage = o.optString("storage", "library"),
            fileName = if (o.isNull("fileName")) null else o.optString("fileName").ifEmpty { null },
            projectId = if (o.isNull("projectId")) null else o.optString("projectId").ifEmpty { null },
            projectName = o.optString("projectName"),
            mediaUrl = if (o.isNull("mediaUrl")) null else o.optString("mediaUrl").ifEmpty { null },
            text = o.optString("text"),
            builtin = o.optBoolean("builtin", false),
            favorite = o.optBoolean("favorite", false),
            source = o.optString("source", "tool"),
            originNodeId = if (o.isNull("originNodeId")) null else o.optString("originNodeId").ifEmpty { null },
            originVersionId = if (o.isNull("originVersionId")) null else o.optString("originVersionId").ifEmpty { null },
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            model = o.optString("model"),
            prompt = o.optString("prompt"),
            size = o.optString("size"),
            resolution = o.optString("resolution"),
            duration = o.optInt("duration", 0),
            voice = o.optString("voice")
        )
    }
}
