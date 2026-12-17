package com.yingge.frame.agent

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil

class TokenMeterTest {

    @Test
    fun emptyTextCostsNothing() {
        assertEquals(0, TokenMeter.estimateText(null))
        assertEquals(0, TokenMeter.estimateText(""))
    }

    @Test
    fun cjkCostsMoreThanAsciiPerChar() {
        assertTrue(TokenMeter.estimateText("你好世界") > TokenMeter.estimateText("abcd"))
    }

    @Test
    fun estimateIsDeterministic() {
        val text = "影格：一格一镜，一画成片。Yingge 0.1"
        assertEquals(TokenMeter.estimateText(text), TokenMeter.estimateText(text))
        assertTrue(TokenMeter.estimateText(text) > 4)
    }

    @Test
    fun imageBlocksUseFixedCost() {
        val content = JSONArray().put(
            JSONObject()
                .put("type", "image_url")
                .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,AAAA"))
        )
        assertEquals(TokenMeter.IMAGE_TOKENS, TokenMeter.estimateContent(content))
    }

    @Test
    fun messageOverheadIsCounted() {
        val plain = JSONObject().put("role", "user").put("content", "hi")
        val withToolCall = JSONObject()
            .put("role", "assistant")
            .put("content", "")
            .put("tool_calls", JSONArray().put(JSONObject().put("id", "call_1")))
        assertTrue(TokenMeter.estimateMessage(plain) > 0)
        assertTrue(TokenMeter.estimateMessage(withToolCall) > TokenMeter.estimateMessage(plain))
    }

    @Test
    fun calibrationMovesRatioTowardsObserved() {
        val meter = TokenMeter.Calibrated()
        assertEquals(1000, meter.estimate(1000))
        meter.observe(1000, 1500)
        assertTrue(meter.ratio > 1.0)
        assertTrue(meter.ratio <= 1.6)
        assertEquals(ceil(1000 * meter.ratio).toInt(), meter.estimate(1000))
    }

    @Test
    fun calibrationIgnoresTinyOrInvalidSamples() {
        val meter = TokenMeter.Calibrated()
        meter.observe(100, 500)
        meter.observe(1000, 0)
        assertEquals(1.0, meter.ratio, 0.0)
    }
}
