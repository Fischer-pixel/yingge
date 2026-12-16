package com.yingge.frame.agent

import com.yingge.frame.cloud.CloudAigc
import com.yingge.frame.data.AppSettings
import com.yingge.frame.data.ChatMessage
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Token 级上下文压缩：
 * 1) 估算 system + tools + transcript；未到阈值直接返回；
 * 2) 先做旧 tool result 的确定性 head/tail 裁剪（无模型调用）；
 * 3) 仍超阈值则复用同一 system+tools+消息前缀，末尾追加压缩指令请求摘要；
 * 4) 摘要把旧区间替换为检查点（持久化到 Conversation），最近消息按 retain 预算保留。
 */
class ContextCompactor(
    private val settings: AppSettings,
    private val budget: ContextBudget,
    private val meter: TokenMeter.Calibrated,
    private val systemText: String,
    private val toolsJson: JSONArray,
    private val toolsTokens: Int,
    private val projectId: String,
    private val mediaFile: (String) -> File?
) {
    data class Outcome(
        val messages: JSONArray,
        val rawEstimate: Int,
        val estimate: Int,
        val summary: String,
        val compactedThroughId: String?,
        val compactedCount: Int,
        val prunedCount: Int
    )

    private val imageCache = HashMap<String, String>()

    suspend fun ensureWithinBudget(
        working: List<ChatMessage>,
        summary: String,
        compactedThroughId: String?,
        force: Boolean = false
    ): Outcome {
        var curSummary = summary
        var curThrough = compactedThroughId
        var prunedCount = 0
        var compactedCount = 0
        var forceCompact = force

        repeat(3) {
            val visible = ContextAssembler.visibleContext(working, curSummary, curThrough)
            val baseMessages = assemble(visible, emptyMap())
            val baseRaw = TokenMeter.estimateMessages(baseMessages) + toolsTokens
            val baseEst = meter.estimate(baseRaw)
            if (baseEst < budget.trigger && !forceCompact) {
                return Outcome(baseMessages, baseRaw, baseEst, curSummary, curThrough, compactedCount, prunedCount)
            }

            val keepFrom = ContextAssembler.chooseCompactionBoundary(
                visible.tail, budget.retain, ::costOf
            )
            val pruned = LinkedHashMap<String, String>()
            visible.tail.take(keepFrom).forEach { msg ->
                if (msg.role == "tool") {
                    val content = msg.modelContent ?: msg.content
                    if (TokenMeter.estimateText(content) > budget.pruneCap) {
                        val cut = ToolResultTruncator.truncate(content, budget.pruneCap)
                        if (cut != content) {
                            pruned[msg.id] = cut
                            prunedCount++
                        }
                    }
                }
            }
            // 压力来自当前保留区本身时（没有可压缩前缀），只裁剪较早的 tool 消息，保留最近 6 条
            if (pruned.isEmpty() && visible.tail.size > 6) {
                val keepRecentIds = visible.tail.takeLast(6).map { it.id }.toSet()
                visible.tail.forEach { msg ->
                    if (msg.role == "tool" && msg.id !in keepRecentIds) {
                        val content = msg.modelContent ?: msg.content
                        if (TokenMeter.estimateText(content) > budget.pruneCap) {
                            val cut = ToolResultTruncator.truncate(content, budget.pruneCap)
                            if (cut != content) {
                                pruned[msg.id] = cut
                                prunedCount++
                            }
                        }
                    }
                }
            }

            var targetMessages = baseMessages
            var raw = baseRaw
            var est = baseEst
            if (pruned.isNotEmpty()) {
                targetMessages = assemble(visible, pruned)
                raw = TokenMeter.estimateMessages(targetMessages) + toolsTokens
                est = meter.estimate(raw)
                if (est < budget.trigger && !forceCompact) {
                    return Outcome(targetMessages, raw, est, curSummary, curThrough, compactedCount, prunedCount)
                }
            }

            if (keepFrom <= 0 || visible.tail.isEmpty()) {
                return Outcome(targetMessages, raw, est, curSummary, curThrough, compactedCount, prunedCount)
            }
            val compactedRaw = visible.tail.subList(0, keepFrom)
            if (compactedRaw.isEmpty()) {
                return Outcome(targetMessages, raw, est, curSummary, curThrough, compactedCount, prunedCount)
            }
            val compactedThrough = compactedRaw.last().id
            if (compactedThrough == curThrough) {
                return Outcome(targetMessages, raw, est, curSummary, curThrough, compactedCount, prunedCount)
            }

            val previousSummary = curSummary
            val summaryMessages = JSONArray()
            for (i in 0 until targetMessages.length()) {
                summaryMessages.put(targetMessages.optJSONObject(i) ?: continue)
            }
            summaryMessages.put(JSONObject().put("role", "user").put("content", COMPACTION_INSTRUCTION))
            val summaryRaw = TokenMeter.estimateMessages(summaryMessages) + toolsTokens
            val newSummary = try {
                val summaryMaxTokens = if (settings.agentMaxOutputTokens > 0) {
                    settings.agentMaxOutputTokens.coerceAtMost(4096).coerceAtLeast(1024)
                } else 4096
                val resp = CloudAigc.chat(
                    settings,
                    settings.llmModel,
                    summaryMessages,
                    toolsJson,
                    settings.thinkingLevel,
                    summaryMaxTokens
                )
                resp.optJSONObject("usage")?.optInt("prompt_tokens", 0)?.let { actual ->
                    if (actual > 0) meter.observe(summaryRaw, actual)
                }
                val content = resp.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "")
                    .orEmpty()
                extractSummary(content).ifBlank { ContextAssembler.localSummary(compactedRaw, previousSummary) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ContextAssembler.localSummary(compactedRaw, previousSummary)
            }
            curSummary = newSummary
            curThrough = compactedThrough
            compactedCount += compactedRaw.size
            forceCompact = false
        }

        val visible = ContextAssembler.visibleContext(working, curSummary, curThrough)
        val messages = assemble(visible, emptyMap())
        val raw = TokenMeter.estimateMessages(messages) + toolsTokens
        return Outcome(messages, raw, meter.estimate(raw), curSummary, curThrough, compactedCount, prunedCount)
    }

    private fun assemble(visible: VisibleContext, pruned: Map<String, String>): JSONArray =
        ContextAssembler.buildRequestMessages(
            projectId = projectId,
            systemText = systemText,
            visible = visible,
            mediaFile = mediaFile,
            prunedContent = pruned,
            imageCache = imageCache
        )

    private fun costOf(msg: ChatMessage): Int {
        val o = ContextAssembler.toModelMessage(projectId, msg, mediaFile, emptyMap(), imageCache) ?: return 0
        return TokenMeter.estimateMessage(o)
    }

    private fun extractSummary(content: String): String {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return ""
        val start = trimmed.indexOf("<compacted-summary>")
        val end = trimmed.lastIndexOf("</compacted-summary>")
        if (start >= 0 && end > start) {
            return trimmed.substring(start + "<compacted-summary>".length, end).trim()
        }
        return trimmed
    }

    companion object {
        private val COMPACTION_INSTRUCTION = listOf(
            "You are performing a CONTEXT CHECKPOINT COMPACTION. Create a handoff summary for another LLM that will resume the task.",
            "",
            "Include:",
            "- Current progress and key decisions made",
            "- Important context, constraints, or user preferences",
            "- What remains to be done (clear next steps)",
            "- Any critical data, examples, or references needed to continue",
            "",
            "Use the conversation language (Chinese). Wrap the summary in <compacted-summary>...</compacted-summary> and keep it under 3000 tokens. Do not call tools."
        ).joinToString("\n")
    }
}
