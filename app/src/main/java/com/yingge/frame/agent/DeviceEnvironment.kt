package com.yingge.frame.agent

import android.content.Context
import android.os.Build
import com.yingge.frame.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * 手机环境上下文：
 * - 设备档案（机型、系统、屏幕、语言、应用版本）跨轮次稳定，放进 system 前缀参与缓存命中；
 * - 当前时间/时区每轮变化，随用户消息的 <environment_context> 追加。
 */
class DeviceEnvironment(context: Context) {

    private val appContext = context.applicationContext

    fun timeContext(now: Long = System.currentTimeMillis()): String {
        val tz = TimeZone.getDefault()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss EEEE", Locale.CHINA)
            .apply { timeZone = tz }
            .format(Date(now))
        val offsetMinutes = tz.getOffset(now) / 60_000
        val offset = String.format(
            Locale.US,
            "UTC%s%02d:%02d",
            if (offsetMinutes >= 0) "+" else "-",
            abs(offsetMinutes) / 60,
            abs(offsetMinutes) % 60
        )
        return "当前时间：$time（${tz.id}，$offset）"
    }

    fun deviceProfile(): String {
        val brand = Build.BRAND.trim()
        val model = Build.MODEL.trim()
        val maker = Build.MANUFACTURER.trim()
        val deviceName = listOf(brand, model).filter { it.isNotBlank() }.distinct().joinToString(" ")
        val makerPart = if (maker.isNotBlank() && !deviceName.contains(maker, ignoreCase = true)) {
            "，$maker"
        } else {
            ""
        }
        val dm = appContext.resources.displayMetrics
        return buildString {
            appendLine("手机设备：$deviceName$makerPart，Android ${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）")
            appendLine("屏幕：${dm.widthPixels}×${dm.heightPixels}，${dm.densityDpi}dpi")
            appendLine("系统语言：${Locale.getDefault().toLanguageTag()}")
            append("应用版本：${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）")
        }
    }
}
