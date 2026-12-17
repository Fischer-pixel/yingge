package com.yingge.frame.agent

import com.yingge.frame.data.AppSettings
import com.yingge.frame.data.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextAssemblerTest {

    private fun msg(role: String, content: String, toolCalls: String? = null) =
        ChatMessage(role = role, content = content, toolCallsJson = toolCalls)

    @Test
    fun compactsEarlierTurnAndKeepsLatestTurn() {
        val tail = listOf(
            msg("user", "第一轮"),
            msg("assistant", "第一轮回答"),
            msg("user", "第二轮"),
            msg("assistant", "第二轮回答")
        )
        val boundary = ContextAssembler.chooseCompactionBoundary(tail, retainTokens = 20, costOf = { 10 })
        assertEquals(2, boundary)
    }

    @Test
    fun boundaryAlignsToToolCallGroupStart() {
        val tail = listOf(
            msg("user", "帮我做个片子"),
            msg("assistant", "", toolCalls = "[{\"id\":\"c1\"}]"),
            msg("tool", "工具结果"),
            msg("assistant", "中间说明"),
            msg("user", "再改一下"),
            msg("assistant", "好的")
        )
        // 10 tokens each，retain=20 时按预算落在最后两条；
        // 若预算只够最后一条，用户轮起点正好在边界上，不会拆开 tool_calls 组。
        assertEquals(4, ContextAssembler.chooseCompactionBoundary(tail, retainTokens = 20, costOf = { 10 }))
        assertEquals(4, ContextAssembler.chooseCompactionBoundary(tail, retainTokens = 10, costOf = { 10 }))

        val tail2 = listOf(
            msg("user", "帮我做个片子"),
            msg("assistant", "", toolCalls = "[{\"id\":\"c1\"}]"),
            msg("tool", "工具结果"),
            msg("user", "再改一下")
        )
        // 预算 20 覆盖最后两条（user + tool），tool 不能作为压缩起点，回退到 assistant(tool_calls) 组起点
        assertEquals(1, ContextAssembler.chooseCompactionBoundary(tail2, retainTokens = 20, costOf = { 10 }))
    }

    @Test
    fun nothingToCompactWhenOnlyOneTurn() {
        val tail = listOf(msg("user", "你好"), msg("assistant", "你好"))
        assertEquals(0, ContextAssembler.chooseCompactionBoundary(tail, retainTokens = 1_000, costOf = { 10 }))
    }

    @Test
    fun localSummaryIncludesPreviousSummaryAndRecentMessages() {
        val summary = ContextAssembler.localSummary(
            listOf(
                msg("user", "写一个雨夜天台的剧本"),
                msg("assistant", "好的，我拆成三个镜头")
            ),
            previousSummary = "更早的摘要"
        )
        assertTrue(summary.contains("此前摘要"))
        assertTrue(summary.contains("更早的摘要"))
        assertTrue(summary.contains("共 2 条"))
        assertTrue(summary.contains("- user: 写一个雨夜天台的剧本"))
        assertTrue(summary.contains("- assistant: 好的，我拆成三个镜头"))
    }

    @Test
    fun checkpointTextWrapsSummary() {
        val text = ContextAssembler.checkpointText("  摘要内容  ")
        assertTrue(text.contains("CONTEXT CHECKPOINT COMPACTION"))
        assertTrue(text.contains("<compacted-summary>\n摘要内容\n</compacted-summary>"))
    }

    @Test
    fun contextBudgetScalesWithWindow() {
        val budget = contextBudget(
            AppSettings(apiKey = "", baseUrl = "", llmModel = "", agentContextWindowTokens = 400_000)
        )
        assertEquals(400_000, budget.window)
        assertEquals(16_000, budget.reservedOutput)
        assertEquals(50_000, budget.headroom)
        assertEquals(320_000, budget.trigger)
        assertEquals(4_000, budget.toolCap)
        assertEquals(1_200, budget.pruneCap)
        assertEquals(61_440, budget.retain)
    }

    @Test
    fun explicitMaxOutputTokensIsUsedForReservation() {
        val budget = contextBudget(
            AppSettings(
                apiKey = "", baseUrl = "", llmModel = "",
                agentContextWindowTokens = 200_000,
                agentMaxOutputTokens = 32_000
            )
        )
        assertEquals(32_000, budget.reservedOutput)
        assertTrue(budget.trigger <= 200_000 - 32_000)
    }
}
