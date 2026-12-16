package com.yingge.frame.agent

import kotlin.math.ceil

/** 工具结果确定性截断：保留 head 60% + tail 20% + 中间截断标记，无模型调用。 */
object ToolResultTruncator {

    fun truncate(text: String, maxTokens: Int): String {
        if (text.isBlank() || maxTokens <= 0) return text
        val total = TokenMeter.estimateText(text)
        if (total <= maxTokens) return text
        val headBudget = (maxTokens * 0.6).toInt().coerceAtLeast(64)
        val tailBudget = (maxTokens * 0.2).toInt().coerceAtLeast(32)
        val head = prefixWithin(text, headBudget)
        val tail = suffixWithin(text, tailBudget)
        if (head.length + tail.length >= text.length) return text
        val removedChars = text.length - head.length - tail.length
        val removedTokens = (total - TokenMeter.estimateText(head) - TokenMeter.estimateText(tail))
            .coerceAtLeast(1)
        return buildString {
            append(head)
            append("\n…[truncated ").append(removedTokens)
                .append(" tokens / ").append(removedChars).append(" chars]…\n")
            append(tail)
        }
    }

    private fun prefixWithin(text: String, budget: Int): String {
        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            // 避免切到代理对中间
            val safeMid = if (mid < text.length && mid > 0 && text[mid - 1].isHighSurrogate() && text[mid].isLowSurrogate()) mid - 1 else mid
            if (TokenMeter.estimateText(text.substring(0, safeMid)) <= budget) lo = safeMid else hi = safeMid - 1
        }
        return safeEnd(text, lo).let { text.substring(0, it) }
    }

    private fun suffixWithin(text: String, budget: Int): String {
        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            val start = text.length - mid
            val safeStart = if (start > 0 && start < text.length && text[start - 1].isHighSurrogate() && text[start].isLowSurrogate()) start + 1 else start
            if (TokenMeter.estimateText(text.substring(safeStart)) <= budget) lo = text.length - safeStart else hi = mid - 1
        }
        return text.substring(text.length - lo)
    }

    private fun safeEnd(text: String, end: Int): Int =
        if (end > 0 && end < text.length && text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()) end - 1 else end
}
