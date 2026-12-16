package com.yingge.frame.data

import android.content.Context
import com.yingge.frame.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 应用设置：默认值来自构建期 .env，可在应用内覆盖（覆盖值只存本机）。 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("yingge_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings

    val value: AppSettings get() = _settings.value

    private fun load(): AppSettings {
        val defaultKey = BuildConfig.DASHSCOPE_API_KEY.orEmpty()
        val defaultBase = BuildConfig.DASHSCOPE_BASE_URL.orEmpty()
            .ifBlank { "https://dashscope.aliyuncs.com/compatible-mode/v1" }
        return AppSettings(
            apiKey = prefs.getString("api_key", null) ?: defaultKey,
            baseUrl = prefs.getString("base_url", null) ?: defaultBase,
            llmModel = prefs.getString("llm_model", null) ?: BuildConfig.LLM_MODEL,
            thinkingLevel = prefs.getString("thinking_level", null)
                ?: (if (BuildConfig.LLM_THINKING_MODE == "enabled") "medium" else "off"),
            imageModel = prefs.getString("image_model", null) ?: "wan2.7-image",
            videoModel = prefs.getString("video_model", null) ?: "wan3.0-video",
            ttsModel = prefs.getString("tts_model", null)
                ?.takeUnless { it == "qwen3-tts-flash" }
                ?: "qwen-audio-3.0-tts-plus",
            asrModel = prefs.getString("asr_model", null)
                ?.takeUnless { it == "qwen3-asr-flash" }
                ?: "qwen-audio-3.0-asr-flash",
            agentContextWindowTokens = prefs.getInt("agent_context_window_tokens", 400_000)
                .coerceIn(200_000, 1_000_000),
            agentMaxOutputTokens = prefs.getInt("agent_max_output_tokens", 0).coerceIn(0, 64_000),
            agentToolRounds = prefs.getInt("agent_tool_rounds", 64).coerceIn(1, 200),
            helperModel = prefs.getString("helper_model", null)?.trim().orEmpty()
                .ifBlank { "qwen3.8-flash" }
        )
    }

    fun save(s: AppSettings) {
        prefs.edit()
            .putString("api_key", s.apiKey.trim())
            .putString("base_url", s.baseUrl.trim())
            .putString("llm_model", s.llmModel.trim())
            .putString("thinking_level", s.thinkingLevel)
            .putString("image_model", s.imageModel.trim())
            .putString("video_model", s.videoModel.trim())
            .putString("tts_model", s.ttsModel.trim())
            .putString("asr_model", s.asrModel.trim())
            .putInt("agent_context_window_tokens", s.agentContextWindowTokens.coerceIn(200_000, 1_000_000))
            .putInt("agent_max_output_tokens", s.agentMaxOutputTokens.coerceIn(0, 64_000))
            .putInt("agent_tool_rounds", s.agentToolRounds.coerceIn(1, 200))
            .putString("helper_model", s.helperModel.trim().ifBlank { "qwen3.8-flash" })
            .apply()
        _settings.value = s
    }

    fun resetToBuild() {
        prefs.edit().clear().apply()
        _settings.value = load()
    }
}
