package com.yingge.frame.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolResultTruncatorTest {

    @Test
    fun shortTextIsReturnedUnchanged() {
        assertEquals("hello", ToolResultTruncator.truncate("hello", 100))
    }

    @Test
    fun blankAndZeroBudgetAreReturnedUnchanged() {
        assertEquals("", ToolResultTruncator.truncate("", 50))
        val text = "x".repeat(500)
        assertEquals(text, ToolResultTruncator.truncate(text, 0))
    }

    @Test
    fun longTextKeepsHeadTailAndTruncationMarker() {
        val text = (1..200).joinToString("\n") { "第 $it 行：影格的分镜脚本内容" }
        val out = ToolResultTruncator.truncate(text, 80)
        assertTrue(out.length < text.length)
        assertTrue(out.contains("[truncated"))
        assertTrue(out.startsWith(text.take(8)))
        assertTrue(out.endsWith(text.takeLast(4)))
    }

    @Test
    fun truncationIsDeterministic() {
        val text = "镜".repeat(4000)
        val a = ToolResultTruncator.truncate(text, 120)
        val b = ToolResultTruncator.truncate(text, 120)
        assertEquals(a, b)
    }

    @Test
    fun largerBudgetKeepsAtLeastAsMuch() {
        val text = (1..300).joinToString("\n") { "镜头 $it 的提示词与描述" }
        val small = ToolResultTruncator.truncate(text, 60)
        val large = ToolResultTruncator.truncate(text, 400)
        assertTrue(large.length >= small.length)
    }
}
