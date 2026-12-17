package com.yingge.frame.cloud

import android.graphics.Bitmap
import android.util.Base64
import com.yingge.frame.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * 百炼（DashScope）云端能力：生图 / 视频 / TTS / STT / LLM。
 * 密钥与地址来自设置（构建期 .env 注入，应用内可覆盖）。所有产物由调用方存入本地。
 */
object CloudAigc {

    class ApiException(message: String) : IOException(message)

    /** 兼容模式地址推导出原生接口根 */
    fun apiRoot(baseUrl: String): String {
        val base = baseUrl.trim().trimEnd('/')
        val i = base.indexOf("/compatible-mode")
        if (i > 0) return base.substring(0, i) + "/api/v1"
        val j = base.indexOf("/api/v1")
        if (j > 0) return base.substring(0, j) + "/api/v1"
        return "https://dashscope.aliyuncs.com/api/v1"
    }

    fun compatBase(baseUrl: String): String {
        val base = baseUrl.trim().trimEnd('/')
        if (base.isEmpty()) return "https://dashscope.aliyuncs.com/compatible-mode/v1"
        if (base.endsWith("/chat/completions")) return base.removeSuffix("/chat/completions")
        return base
    }

    // ---------------- 连接校验 ----------------

    /** 用兼容模式 GET /models 校验 Key 与网关地址，返回可用模型数量。 */
    suspend fun testConnection(settings: AppSettings): Int = withContext(Dispatchers.IO) {
        requireKey(settings)
        val url = "${compatBase(settings.baseUrl)}/models"
        val conn = open(settings, url, "GET", 20_000)
        try {
            val code = conn.responseCode
            val text = (if (code >= 400) conn.errorStream else conn.inputStream)
                ?.use { it.readBytes().toString(StandardCharsets.UTF_8) }
                .orEmpty()
            val resp = runCatching { JSONObject(text) }.getOrNull()
            if (code != HttpURLConnection.HTTP_OK) {
                if (code == HttpURLConnection.HTTP_UNAUTHORIZED || code == HttpURLConnection.HTTP_FORBIDDEN) {
                    throw ApiException("API Key 无效或没有权限（HTTP $code）")
                }
                throw ApiException(errorText(resp, text, "HTTP $code"))
            }
            resp?.optJSONArray("data")?.length() ?: 0
        } finally {
            conn.disconnect()
        }
    }

    // ---------------- 生图 ----------------

    suspend fun generateImage(
        settings: AppSettings,
        prompt: String,
        model: String,
        size: String,
        onProgress: (String) -> Unit = {}
    ): ByteArray = withContext(Dispatchers.IO) {
        requireKey(settings)
        onProgress("正在请求云端模型…")
        val content = JSONObject().put("text", prompt)
        val message = JSONObject()
            .put("role", "user")
            .put("content", JSONArray().put(content))
        val body = JSONObject()
            .put("model", model)
            .put("input", JSONObject().put("messages", JSONArray().put(message)))
            .put(
                "parameters", JSONObject()
                    .put("size", size)
                    .put("n", 1)
                    .put("watermark", false)
                    .put("prompt_extend", true)
            )
        val resp = postJson(
            settings,
            "${apiRoot(settings.baseUrl)}/services/aigc/multimodal-generation/generation",
            body,
            180_000
        )
        val url = firstImageUrl(resp)
            ?: throw ApiException(errorText(resp, "云端未返回图片"))
        onProgress("正在下载生成结果…")
        download(url, 180_000)
    }

    private fun firstImageUrl(resp: JSONObject): String? {
        val output = resp.optJSONObject("output") ?: return null
        val choices = output.optJSONArray("choices") ?: return null
        for (i in 0 until choices.length()) {
            val message = choices.optJSONObject(i)?.optJSONObject("message") ?: continue
            val content = message.optJSONArray("content") ?: continue
            for (j in 0 until content.length()) {
                val item = content.optJSONObject(j) ?: continue
                val url = item.optString("image")
                if (item.optString("type") == "image" && url.isNotEmpty()) return url
            }
        }
        return null
    }

    // ---------------- 视频 ----------------

    data class VideoMedia(val type: String, val url: String)

    suspend fun startVideo(
        settings: AppSettings,
        model: String,
        prompt: String,
        resolution: String,
        durationSec: Int,
        media: List<VideoMedia> = emptyList(),
        onProgress: (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        requireKey(settings)
        val input = JSONObject().put("prompt", prompt)
        if (media.isNotEmpty()) {
            input.put(
                "media",
                JSONArray().also { arr ->
                    media.forEach { m ->
                        arr.put(JSONObject().put("type", m.type).put("url", m.url))
                    }
                }
            )
        }
        val params = JSONObject()
            .put("resolution", resolution)
            .put("ratio", "adaptive")
            .put("duration", durationSec)
            .put("watermark", false)
            .put("prompt_extend", true)
            .put("audio", true)
        if (model.startsWith("happywan")) {
            val hasReference = media.any {
                it.type == "reference_image" || it.type == "reference_video" || it.type == "reference_audio"
            }
            params.put("reference_task_type", if (hasReference) "reference" else "auto")
        }
        val body = JSONObject()
            .put("model", model)
            .put("input", input)
            .put("parameters", params)
        onProgress("正在提交视频任务…")
        val resp = postJson(
            settings,
            "${apiRoot(settings.baseUrl)}/services/aigc/video-generation/video-synthesis",
            body,
            60_000,
            async = true
        )
        val taskId = resp.optJSONObject("output")?.optString("task_id").orEmpty()
        if (taskId.isEmpty()) throw ApiException(errorText(resp, "未返回视频任务 ID"))
        taskId
    }

    data class VideoStatus(
        val state: Int,          // 0 running, 1 succeeded, 2 failed
        val statusText: String,
        val videoUrl: String? = null,
        val error: String? = null
    )

    suspend fun queryVideo(settings: AppSettings, taskId: String): VideoStatus =
        withContext(Dispatchers.IO) {
            val resp = request(
                settings, "GET", "${apiRoot(settings.baseUrl)}/tasks/$taskId",
                null, 30_000
            )
            val output = resp.optJSONObject("output")
                ?: throw ApiException(errorText(resp, "任务状态解析失败"))
            when (output.optString("task_status")) {
                "SUCCEEDED" -> VideoStatus(1, "已完成", output.optString("video_url"))
                "FAILED" -> VideoStatus(
                    2, "失败", null,
                    (output.optString("code") + " " + output.optString("message")).trim()
                )
                "CANCELED" -> VideoStatus(2, "已取消", null, "任务已被取消")
                "PENDING" -> VideoStatus(0, "排队中")
                "RUNNING" -> VideoStatus(0, "正在生成")
                else -> VideoStatus(0, output.optString("task_status", "处理中"))
            }
        }

    suspend fun cancelVideoQuietly(settings: AppSettings, taskId: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = open(settings, "${apiRoot(settings.baseUrl)}/tasks/$taskId/cancel", "POST", 10_000)
                try {
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.doOutput = true
                    conn.outputStream.close()
                    conn.inputStream.close()
                } finally {
                    conn.disconnect()
                }
            }
        }
    }

    // ---------------- TTS ----------------

    /** @return 音频字节 + 扩展名（mp3） */
    suspend fun tts(
        settings: AppSettings,
        text: String,
        voice: String,
        model: String,
        onProgress: (String) -> Unit = {}
    ): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        requireKey(settings)
        if (text.length > 600) throw ApiException("配音文本最多 600 字（当前 ${text.length} 字），请拆分")
        onProgress("正在合成语音…")
        val body = JSONObject()
            .put("model", model)
            .put(
                "input", JSONObject()
                    .put("text", text)
                    .put("voice", normalizeVoice(voice))
                    .put("format", "mp3")
                    .put("sample_rate", 22050)
            )
        val resp = postJson(
            settings,
            "${apiRoot(settings.baseUrl)}/services/audio/tts/SpeechSynthesizer",
            body,
            180_000
        )
        val audio = resp.optJSONObject("output")?.optJSONObject("audio")
        val url = audio?.optString("url").orEmpty()
        if (url.isEmpty()) throw ApiException(errorText(resp, "未返回音频"))
        onProgress("正在下载音频…")
        download(url, 180_000) to "mp3"
    }

    // ---------------- STT ----------------

    /**
     * Qwen-Audio-ASR：本地音频转 Data URI 直传，无需公网 URL。
     * 限制 10MB / 5 分钟；format 传真实容器格式（wav/mp3 等）。
     */
    suspend fun transcribe(
        settings: AppSettings,
        audioBytes: ByteArray,
        mime: String,
        format: String,
        model: String,
        onProgress: (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        requireKey(settings)
        if (audioBytes.size > 7 * 1024 * 1024) {
            throw ApiException("音频过大（>7MB），请压缩或截短后再试")
        }
        onProgress("正在上传本地音频…")
        val b64 = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val safeMime = normalizeAudioMime(mime)
        val dataUri = "data:$safeMime;base64,$b64"
        val content = JSONObject()
            .put("type", "input_audio")
            .put("input_audio", JSONObject().put("data", dataUri))
        val message = JSONObject()
            .put("role", "user")
            .put("content", JSONArray().put(content))
        val body = JSONObject()
            .put("model", model)
            .put("input", JSONObject().put("messages", JSONArray().put(message)))
            .put(
                "parameters", JSONObject()
                    .put("format", normalizeAudioFormat(format, mime))
            )
        onProgress("正在识别…")
        val resp = postJson(
            settings,
            "${apiRoot(settings.baseUrl)}/services/aigc/multimodal-generation/generation",
            body,
            180_000
        )
        val output = resp.optJSONObject("output")
        val text = output?.optString("text").orEmpty()
            .ifBlank { output?.optJSONObject("sentence")?.optString("text").orEmpty() }
        if (text.isBlank()) throw ApiException(errorText(resp, "识别结果为空"))
        text.trim()
    }

    // ---------------- LLM ----------------

    suspend fun chat(
        settings: AppSettings,
        model: String,
        messages: JSONArray,
        tools: JSONArray?,
        thinkingLevel: String,
        maxTokens: Int? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        requireKey(settings)
        val level = thinkingLevel.lowercase()
        val body = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("stream", false)
        if (maxTokens != null && maxTokens > 0) body.put("max_tokens", maxTokens)
        if (tools != null && tools.length() > 0) {
            body.put("tools", tools)
            body.put("tool_choice", "auto")
        }
        if (level == "off") {
            // GLM 部分型号强制思考，显式关闭会被拒；先不带参数，失败后再试 false
            if (!model.startsWith("glm-")) body.put("enable_thinking", false)
        } else {
            body.put("reasoning_effort", level)
        }
        try {
            postJson(settings, "${compatBase(settings.baseUrl)}/chat/completions", body, 180_000)
        } catch (e: ApiException) {
            // 兼容不支持该参数的模型：去掉不支持的参数重试一次
            val msg = e.message.orEmpty()
            if (body.has("max_tokens") && (msg.contains("max_tokens") || msg.contains("max_completion_tokens"))) {
                body.remove("max_tokens")
                postJson(settings, "${compatBase(settings.baseUrl)}/chat/completions", body, 180_000)
            } else if (level == "off" && msg.contains("enable_thinking")) {
                body.remove("enable_thinking")
                postJson(settings, "${compatBase(settings.baseUrl)}/chat/completions", body, 180_000)
            } else if (level != "off" && (msg.contains("reasoning_effort") || msg.contains("thinking"))) {
                body.remove("reasoning_effort")
                postJson(settings, "${compatBase(settings.baseUrl)}/chat/completions", body, 180_000)
            } else {
                throw e
            }
        }
    }

    // ---------------- 联网搜索 ----------------

    data class WebSearchResult(
        val answer: String,
        val model: String,
        val searchCount: Int
    )

    fun helperModel(settings: AppSettings): String =
        settings.helperModel.trim().ifBlank { DEFAULT_HELPER_MODEL }

    /**
     * 百炼模型模式联网检索：单次非流式 Chat Completions + enable_search。
     * 兼容普通 API Key 与 Token Plan Key（MCP 检索在 Token Plan 下不可用）。
     */
    suspend fun webSearch(
        settings: AppSettings,
        query: String,
        freshnessDays: Int? = null
    ): WebSearchResult = withContext(Dispatchers.IO) {
        requireKey(settings)
        val candidates = listOfNotNull(
            helperModel(settings),
            DEFAULT_HELPER_MODEL,
            settings.llmModel.trim().ifBlank { null }
        ).filter { !isChatSearchUnsupported(it) }.distinct()
        if (candidates.isEmpty()) {
            throw ApiException("当前模型不支持联网搜索，请在「设置」把工具辅助模型设为 qwen3.8-flash 等 Qwen/DeepSeek 模型")
        }
        var lastError: ApiException? = null
        for (model in candidates) {
            try {
                val resp = searchOnce(settings, model, query, freshnessDays)
                return@withContext parseSearchResponse(resp, model)
            } catch (e: ApiException) {
                lastError = e
                val unsupported = shouldFallbackSearchModel(e.message.orEmpty())
                if (unsupported && model != candidates.last()) continue
                throw ApiException(
                    if (unsupported) {
                        "${e.message}（请在「设置」把工具辅助模型设为支持联网搜索的 qwen3.8-flash / qwen3.8-max / qwen3.7 系列 / DeepSeek V4）"
                    } else e.message ?: "联网检索失败"
                )
            }
        }
        throw lastError ?: ApiException("联网检索失败")
    }

    private suspend fun searchOnce(
        settings: AppSettings,
        model: String,
        query: String,
        freshnessDays: Int?
    ): JSONObject {
        val searchOptions = JSONObject()
            .put("search_strategy", "max")
            .put("forced_search", true)
        if (freshnessDays != null && freshnessDays in setOf(7, 30, 180, 365)) {
            searchOptions.put("freshness", freshnessDays)
        }
        val body = JSONObject()
            .put("model", model)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SEARCH_SYSTEM_PROMPT))
                    .put(JSONObject().put("role", "user").put("content", query))
            )
            .put("stream", false)
            .put("enable_search", true)
            .put("search_options", searchOptions)
            .put("include_tool_usage", true)
            .put("enable_thinking", false)
        val url = "${compatBase(settings.baseUrl)}/chat/completions"
        return try {
            postJson(settings, url, body, 180_000)
        } catch (e: ApiException) {
            val msg = e.message.orEmpty()
            if (msg.contains("enable_thinking") || msg.contains("thinking")) {
                body.remove("enable_thinking")
                postJson(settings, url, body, 180_000)
            } else {
                throw e
            }
        }
    }

    private fun parseSearchResponse(resp: JSONObject, model: String): WebSearchResult {
        val content = resp.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
            .trim()
        if (content.isEmpty()) throw ApiException("联网检索未返回内容")
        val count = resp.optJSONObject("usage")
            ?.optJSONObject("x_tools")
            ?.optJSONObject("search")
            ?.optInt("count", 0)
            ?: 0
        return WebSearchResult(content, model, count)
    }

    private fun isChatSearchUnsupported(model: String): Boolean {
        val m = model.lowercase()
        return m.startsWith("glm-") || m.startsWith("kimi-")
    }

    private fun shouldFallbackSearchModel(message: String): Boolean {
        val m = message.lowercase()
        return m.contains("enable_search") || m.contains("search_options") ||
            m.contains("not support") || m.contains("unsupported") || m.contains("不支持") ||
            m.contains("model_not_found") || m.contains("model not exist") ||
            m.contains("model_not_exist") || m.contains("does not exist") ||
            m.contains("模型不存在")
    }

    private const val DEFAULT_HELPER_MODEL = "qwen3.8-flash"

    private const val SEARCH_SYSTEM_PROMPT =
        "你是联网检索子任务助手。根据联网搜索结果回答用户的信息需求：\n" +
            "- 只陈述搜索结果支持的事实，优先给出关键数字、日期、地点和结论；\n" +
            "- 尽量注明来源名称或链接（如果搜索结果中出现）；\n" +
            "- 信息不足、互相矛盾或可能过时，要明确说明；\n" +
            "- 用中文输出简洁摘要（不超过 600 字），不要客套话，不要编造。"

    // ---------------- PDF 解析 ----------------

    data class PdfParseResult(
        val text: String,
        val truncated: Boolean,
        val pages: Int,
        val model: String
    )

    /**
     * 百炼 PDF 理解：Base64 直传本地 PDF，一次调用提取完整正文（含扫描件 OCR）。
     * 只在用户上传文档时调用一次，解析结果由应用保存为 Markdown 本地复用。
     */
    suspend fun parsePdfText(
        settings: AppSettings,
        pdfBytes: ByteArray,
        filename: String
    ): PdfParseResult = withContext(Dispatchers.IO) {
        requireKey(settings)
        val candidates = listOf(
            helperModel(settings),
            DEFAULT_HELPER_MODEL,
            settings.llmModel.trim()
        ).filter { it in PDF_MODELS }.distinct()
        if (candidates.isEmpty()) {
            throw ApiException("PDF 解析需要支持 PDF 理解的模型，请在「设置」把工具辅助模型设为 qwen3.8-flash / qwen3.8-max / qwen4-max")
        }
        val dataUri = "data:application/pdf;base64," + Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
        var lastError: ApiException? = null
        for (model in candidates) {
            try {
                val resp = parsePdfOnce(settings, model, dataUri, filename)
                return@withContext parsePdfResponse(resp, model)
            } catch (e: ApiException) {
                lastError = e
                val unsupported = shouldFallbackPdfModel(e.message.orEmpty())
                if (unsupported && model != candidates.last()) continue
                throw ApiException(
                    if (unsupported) {
                        "${e.message}（请在「设置」确认工具辅助模型支持 PDF 理解，如 qwen3.8-flash / qwen3.8-max / qwen4-max）"
                    } else e.message ?: "PDF 解析失败"
                )
            }
        }
        throw lastError ?: ApiException("PDF 解析失败")
    }

    private suspend fun parsePdfOnce(
        settings: AppSettings,
        model: String,
        fileDataUri: String,
        filename: String
    ): JSONObject {
        val content = JSONArray()
            .put(
                JSONObject().put("type", "file").put(
                    "file",
                    JSONObject().put("file_data", fileDataUri).put("filename", filename)
                )
            )
            .put(JSONObject().put("type", "text").put("text", PDF_PARSE_PROMPT))
        val body = JSONObject()
            .put("model", model)
            .put(
                "messages",
                JSONArray().put(JSONObject().put("role", "user").put("content", content))
            )
            .put("stream", false)
            .put("max_tokens", 32768)
            .put("include_tool_usage", true)
            .put("enable_thinking", false)
        val url = "${compatBase(settings.baseUrl)}/chat/completions"
        var attempt = 0
        while (attempt < 3) {
            attempt++
            try {
                return postJson(settings, url, body, 300_000)
            } catch (e: ApiException) {
                val msg = e.message.orEmpty()
                if (body.has("max_tokens") && (msg.contains("max_tokens") || msg.contains("max_completion_tokens"))) {
                    body.remove("max_tokens")
                    continue
                }
                if (body.has("enable_thinking") && (msg.contains("enable_thinking") || msg.contains("thinking"))) {
                    body.remove("enable_thinking")
                    continue
                }
                throw e
            }
        }
        throw ApiException("PDF 解析失败")
    }

    private fun parsePdfResponse(resp: JSONObject, model: String): PdfParseResult {
        val choice = resp.optJSONArray("choices")?.optJSONObject(0)
            ?: throw ApiException("PDF 解析未返回结果")
        val content = choice.optJSONObject("message")?.optString("content").orEmpty().trim()
        if (content.isEmpty()) {
            throw ApiException("PDF 未解析出文本内容（可能被安全策略拦截或文件异常）")
        }
        val pages = resp.optJSONObject("usage")
            ?.optJSONObject("x_tools")
            ?.optJSONObject("pdf_page_parser")
            ?.optInt("count", 0)
            ?: 0
        return PdfParseResult(
            text = content,
            truncated = choice.optString("finish_reason") == "length",
            pages = pages,
            model = model
        )
    }

    private fun shouldFallbackPdfModel(message: String): Boolean {
        val m = message.lowercase()
        return m.contains("not support") || m.contains("unsupported") || m.contains("不支持") ||
            m.contains("model_not_found") || m.contains("model not exist") ||
            m.contains("model_not_exist") || m.contains("does not exist") ||
            m.contains("模型不存在")
    }

    /**
     * PDF 逐页图像理解的兜底路径：把本地渲染的页面图像（data URI）交给视觉模型提取 Markdown。
     * 用于网关不支持 file 内容块或模型不支持 PDF 解析时（Token Plan / 普通 Key 均可用）。
     */
    suspend fun extractPdfPages(
        settings: AppSettings,
        pageImages: List<String>,
        firstPage: Int
    ): PdfParseResult = withContext(Dispatchers.IO) {
        requireKey(settings)
        if (pageImages.isEmpty()) throw ApiException("没有可解析的 PDF 页面")
        val candidates = listOf(
            helperModel(settings),
            DEFAULT_HELPER_MODEL,
            settings.llmModel.trim()
        ).filter { it in VISION_MODELS }.distinct().ifEmpty { listOf(DEFAULT_HELPER_MODEL) }
        val lastPage = firstPage + pageImages.size - 1
        val content = JSONArray()
        content.put(
            JSONObject().put("type", "text").put(
                "text",
                "以下是 PDF 第 $firstPage–$lastPage 页的图像，请按页顺序完整提取文字并输出 Markdown。"
            )
        )
        pageImages.forEachIndexed { index, imageUri ->
            content.put(JSONObject().put("type", "text").put("text", "第 ${firstPage + index} 页："))
            content.put(
                JSONObject().put("type", "image_url")
                    .put("image_url", JSONObject().put("url", imageUri))
            )
        }
        content.put(JSONObject().put("type", "text").put("text", PDF_IMAGE_PARSE_PROMPT))
        var lastError: ApiException? = null
        for (model in candidates) {
            try {
                val body = JSONObject()
                    .put("model", model)
                    .put(
                        "messages",
                        JSONArray().put(JSONObject().put("role", "user").put("content", content))
                    )
                    .put("stream", false)
                    .put("max_tokens", 8192)
                    .put("include_tool_usage", true)
                    .put("enable_thinking", false)
                val url = "${compatBase(settings.baseUrl)}/chat/completions"
                var attempt = 0
                var resp: JSONObject? = null
                while (attempt < 3 && resp == null) {
                    attempt++
                    try {
                        resp = postJson(settings, url, body, 240_000)
                    } catch (e: ApiException) {
                        val msg = e.message.orEmpty()
                        if (body.has("max_tokens") && (msg.contains("max_tokens") || msg.contains("max_completion_tokens"))) {
                            body.remove("max_tokens")
                            continue
                        }
                        if (body.has("enable_thinking") && (msg.contains("enable_thinking") || msg.contains("thinking"))) {
                            body.remove("enable_thinking")
                            continue
                        }
                        throw e
                    }
                }
                return@withContext parsePdfResponse(resp ?: throw ApiException("PDF 解析失败"), model)
            } catch (e: ApiException) {
                lastError = e
                val unsupported = shouldFallbackPdfModel(e.message.orEmpty())
                if (unsupported && model != candidates.last()) continue
                throw ApiException(
                    if (unsupported) {
                        "${e.message}（PDF 图像解析需要视觉模型，请在「设置」把工具辅助模型设为 qwen3.8-flash / qwen3.8-max / qwen4-max）"
                    } else e.message ?: "PDF 解析失败"
                )
            }
        }
        throw lastError ?: ApiException("PDF 解析失败")
    }

    private val PDF_MODELS = setOf(
        "qwen4-max", "qwen4-35b-a3b",
        "qwen3.8-max", "qwen3.8-max-0902", "qwen3.8-flash", "qwen3.8-27b",
        "kimi-k3.1-pro"
    )

    private val VISION_MODELS = setOf(
        "qwen4-max", "qwen3.8-max", "qwen3.8-flash",
        "qwen3.7-plus", "qwen3.6-flash",
        "deepseek-v4.1-flash", "deepseek-v4.1-flash-1017"
    )

    private const val PDF_PARSE_PROMPT =
        "请完整、准确地提取这份 PDF 的全部正文内容，并输出为 Markdown：\n" +
            "1. 保留原文的标题层级、段落顺序、列表、表格（用 Markdown 表格）以及关键数字与专有名词；\n" +
            "2. 不要总结、不要省略、不要改写；\n" +
            "3. 如果是扫描件，请识别其中的文字；\n" +
            "4. 图片可忽略，或用简短的 [图片：说明] 占位；\n" +
            "5. 只输出文档内容本身，不要添加任何前后说明、代码块围栏或额外评论。"

    private const val PDF_IMAGE_PARSE_PROMPT =
        "请逐页完整提取图像中的文档内容，输出为 Markdown：\n" +
            "1. 保留标题层级、段落顺序、列表、表格（用 Markdown 表格）以及关键数字与专有名词；\n" +
            "2. 不要总结、不要省略、不要改写；\n" +
            "3. 每页输出之间用单独一行 --- 分隔，不要输出“第 N 页”之类的额外说明或代码块围栏；\n" +
            "4. 模糊或无法辨认的文字用 [无法辨认] 标注。"

    // ---------------- 工具 ----------------

    /** 画布图转首帧 data URI：长边 1280，短边不低于 272。 */
    fun firstFrameDataUri(src: Bitmap): String {
        val w = src.width
        val h = src.height
        val scale = 1280f / maxOf(w, h)
        var tw = maxOf(1, Math.round(w * scale))
        var th = maxOf(1, Math.round(h * scale))
        if (minOf(tw, th) < 272) {
            val up = 272f / minOf(tw, th)
            tw = Math.round(tw * up)
            th = Math.round(th * up)
        }
        val scaled = Bitmap.createScaledBitmap(src, tw, th, true)
        val bos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, bos)
        if (scaled !== src) scaled.recycle()
        return "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }

    /** 聊天图片：长边限制 1568，保留更多细节。 */
    fun chatImageDataUri(src: Bitmap): String {
        val scale = 1568f / maxOf(src.width, src.height)
        val dst = if (scale >= 1f) src else {
            Bitmap.createScaledBitmap(
                src,
                maxOf(1, Math.round(src.width * scale)),
                maxOf(1, Math.round(src.height * scale)),
                true
            )
        }
        val bos = ByteArrayOutputStream()
        dst.compress(Bitmap.CompressFormat.JPEG, 86, bos)
        if (dst !== src) dst.recycle()
        return "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }

    fun audioDataUri(bytes: ByteArray, mime: String): String {
        val safe = normalizeAudioMime(mime)
        return "data:$safe;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    suspend fun download(url: String, timeoutMs: Int = 120_000): ByteArray =
        withContext(Dispatchers.IO) { downloadRaw(url, timeoutMs) }

    private fun downloadRaw(url: String, timeoutMs: Int): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", "Yingge/0.1")
        }
        try {
            val code = conn.responseCode
            val input = if (code >= 400) conn.errorStream else conn.inputStream
            val bytes = input?.use { it.readBytes() } ?: ByteArray(0)
            if (code != HttpURLConnection.HTTP_OK) {
                throw ApiException("下载失败 HTTP $code")
            }
            return bytes
        } finally {
            conn.disconnect()
        }
    }

    private fun requireKey(settings: AppSettings) {
        if (settings.apiKey.isBlank()) {
            throw ApiException("未配置 API Key：请在「设置」中填写，或构建前配置 .env")
        }
    }

    private fun open(settings: AppSettings, url: String, method: String, readTimeout: Int): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            this.readTimeout = readTimeout
            setRequestProperty("Authorization", "Bearer ${settings.apiKey}")
            setRequestProperty("User-Agent", "Yingge/0.1")
        }

    private fun postJson(
        settings: AppSettings,
        url: String,
        body: JSONObject,
        readTimeout: Int,
        async: Boolean = false
    ): JSONObject = request(settings, "POST", url, body, readTimeout, async)

    private fun request(
        settings: AppSettings,
        method: String,
        url: String,
        body: JSONObject?,
        readTimeout: Int,
        async: Boolean = false
    ): JSONObject {
        val conn = open(settings, url, method, readTimeout)
        try {
            if (async) conn.setRequestProperty("X-DashScope-Async", "enable")
            if (body != null) {
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = (if (code >= 400) conn.errorStream else conn.inputStream)
                ?.use { it.readBytes().toString(StandardCharsets.UTF_8) }
                .orEmpty()
            val resp = runCatching { JSONObject(text) }.getOrNull()
            if (code != HttpURLConnection.HTTP_OK) {
                throw ApiException(errorText(resp, text, "HTTP $code"))
            }
            return resp ?: throw ApiException("响应解析失败")
        } finally {
            conn.disconnect()
        }
    }

    private fun errorText(resp: JSONObject?, fallback: String): String =
        errorText(resp, null, fallback)

    private fun normalizeAudioMime(mime: String): String {
        val m = mime.lowercase()
        return when {
            m.contains("wav") -> "audio/wav"
            m.contains("mpeg") || m.contains("mp3") -> "audio/mpeg"
            m.contains("mp4") || m.contains("m4a") -> "audio/mp4"
            m.contains("ogg") -> "audio/ogg"
            m.contains("flac") -> "audio/flac"
            m.contains("amr") -> "audio/amr"
            m.contains("aac") -> "audio/aac"
            else -> "audio/mpeg"
        }
    }

    private fun normalizeAudioFormat(format: String, mime: String): String {
        val f = format.lowercase().removePrefix(".")
        if (f in setOf("wav", "mp3", "opus", "pcm", "aac", "amr", "m4a", "ogg", "flac")) return f
        return when {
            mime.contains("wav") -> "wav"
            mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
            mime.contains("m4a") || mime.contains("mp4") -> "m4a"
            mime.contains("ogg") -> "ogg"
            mime.contains("flac") -> "flac"
            mime.contains("amr") -> "amr"
            mime.contains("aac") -> "aac"
            else -> "mp3"
        }
    }

    /** 兼容旧节点的英文音色名；自定义复刻音色 ID 原样透传。 */
    private fun normalizeVoice(voice: String): String = when (voice) {
        "", "Cherry", "Serena", "Chelsie", "Jada", "Sunny" -> "longanlingxin"
        "Ethan", "Dylan" -> "longanlufeng"
        else -> voice
    }

    private fun errorText(resp: JSONObject?, raw: String?, fallback: String): String {
        if (resp != null) {
            val code = resp.optString("code")
            val message = resp.optString("message")
            if (code.isNotEmpty() || message.isNotEmpty()) return "$code $message".trim()
        }
        if (!raw.isNullOrBlank() && raw.length < 300) return raw
        return fallback
    }
}
