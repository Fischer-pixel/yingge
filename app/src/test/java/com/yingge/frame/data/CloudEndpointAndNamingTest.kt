package com.yingge.frame.data

import com.yingge.frame.cloud.CloudAigc
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudEndpointAndNamingTest {

    @Test
    fun apiRootDerivesFromCompatibleModeGateway() {
        assertEquals(
            "https://ws.cn-beijing.maas.aliyuncs.com/api/v1",
            CloudAigc.apiRoot("https://ws.cn-beijing.maas.aliyuncs.com/compatible-mode/v1")
        )
        assertEquals(
            "https://dashscope.aliyuncs.com/api/v1",
            CloudAigc.apiRoot("https://dashscope.aliyuncs.com/compatible-mode/v1/")
        )
        assertEquals(
            "https://dashscope.aliyuncs.com/api/v1",
            CloudAigc.apiRoot("")
        )
        assertEquals(
            "https://example.com/api/v1",
            CloudAigc.apiRoot("https://example.com/api/v1/services")
        )
    }

    @Test
    fun compatBaseNormalizesGatewayInput() {
        assertEquals(
            "https://dashscope.aliyuncs.com/compatible-mode/v1",
            CloudAigc.compatBase("")
        )
        assertEquals(
            "https://a.example.com/compatible-mode/v1",
            CloudAigc.compatBase("https://a.example.com/compatible-mode/v1/chat/completions")
        )
        assertEquals(
            "https://a.example.com/compatible-mode/v1",
            CloudAigc.compatBase("  https://a.example.com/compatible-mode/v1  ")
        )
    }

    @Test
    fun finalCutFileNamesAreSafe() {
        assertEquals("yingge", FinalCutStore.sanitizeName("   "))
        assertEquals("yingge", FinalCutStore.sanitizeName("///"))
        assertEquals("我的短剧_1_2", FinalCutStore.sanitizeName("我的短剧 1/2"))
        assertEquals(24, FinalCutStore.sanitizeName("a".repeat(40)).length)
        assertEquals("雨夜_天台", FinalCutStore.sanitizeName("..雨夜:天台.."))
    }
}
