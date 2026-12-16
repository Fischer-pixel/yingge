package com.yingge.frame.agent

import org.json.JSONArray
import org.json.JSONObject

/** 轻量 token 估算：CJK ≈ 1.05 token/字，ASCII ≈ 3.8 字符/token；用服务端 usage 做校准。 */
object TokenMeter {
    const val IMAGE_TOKENS = 1024

    fun estimateText(text: String?): Int {
        if (text.isNullOrEmpty()) return 0
        var cjk = 0
        var other = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val chars = Character.charCount(cp)
            if (cp >= 0x2E80) cjk++ else other += chars
            i += chars
        }
        return kotlin.math.ceil(cjk * 1.05 + other / 3.8).toInt() + 4
    }

    fun estimateContent(content: Any?): Int = when (content) {
        is String -> estimateText(content)
        is JSONArray -> {
            var sum = 0
            for (i in 0 until content.length()) {
                val block = content.optJSONObject(i) ?: continue
                sum += when (block.optString("type")) {
                    "text" -> estimateText(block.optString("text"))
                    "image_url" -> IMAGE_TOKENS
                    else -> estimateText(block.toString())
                }
            }
            sum
        }
        else -> 0
    }

    fun estimateMessage(msg: JSONObject): Int {
        var total = 12
        total += estimateContent(msg.opt("content"))
        msg.optJSONArray("tool_calls")?.let { total += estimateText(it.toString()) }
        if (msg.has("tool_call_id")) total += 8
        if (msg.has("name")) total += estimateText(msg.optString("name"))
        return total
    }

    fun estimateMessages(messages: JSONArray): Int {
        var total = 0
        for (i in 0 until messages.length()) {
            val m = messages.optJSONObject(i) ?: continue
            total += estimateMessage(m)
        }
        return total
    }

    fun estimateTools(tools: JSONArray?): Int =
        if (tools == null || tools.length() == 0) 0 else estimateText(tools.toString())

    /** 维护“估算值 → 实际 prompt_tokens”的比例，避免低估触发溢出。 */
    class Calibrated {
        var ratio: Double = 1.0
            private set

        fun estimate(raw: Int): Int = kotlin.math.ceil(raw * ratio).toInt()

        fun observe(raw: Int, actualPromptTokens: Int) {
            if (raw <= 200 || actualPromptTokens <= 0) return
            val observed = actualPromptTokens.toDouble() / raw.toDouble()
            ratio = (ratio * 0.7 + observed * 0.3).coerceIn(0.75, 1.6)
        }
    }
}
