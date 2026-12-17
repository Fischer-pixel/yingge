package com.yingge.frame.data

import android.content.Context
import com.yingge.frame.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 应用设置：默认值来自构建期 .env，可在应用内覆盖（覆盖值只存本机，Key 加密保存）。 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("yingge_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings

    private val _onboardingDone = MutableStateFlow(prefs.getBoolean("onboarding_done", false))
    val onboardingDone: StateFlow<Boolean> = _onboardingDone

    val value: AppSettings get() = _settings.value

    /** 构建期是否内置了可用 Key（仅 debug 构建或自行改过构建脚本时可能为 true）。 */
    val builtInKeyConfigured: Boolean get() = BuildConfig.DASHSCOPE_API_KEY.isNotBlank()

    private fun load(): AppSettings {
        val defaultKey = BuildConfig.DASHSCOPE_API_KEY.orEmpty()
        val defaultBase = BuildConfig.DASHSCOPE_BASE_URL.orEmpty()
            .ifBlank { "https://dashscope.aliyuncs.com/compatible-mode/v1" }
        val encryptedKey = prefs.getString("api_key_enc", null)
        val legacyKey = prefs.getString("api_key", null)
        // 旧版本明文保存的 Key 迁移为密文，迁移后删除明文
        if (encryptedKey == null && !legacyKey.isNullOrEmpty()) {
            SecretStore.encrypt(legacyKey)?.let { enc ->
                prefs.edit().putString("api_key_enc", enc).remove("api_key").apply()
            }
        }
        val storedKey = SecretStore.decrypt(prefs.getString("api_key_enc", null)) ?: legacyKey
        return AppSettings(
            apiKey = storedKey ?: defaultKey,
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
        val key = s.apiKey.trim()
        val editor = prefs.edit()
        val enc = SecretStore.encrypt(key)
        if (enc != null) editor.putString("api_key_enc", enc) else editor.remove("api_key_enc")
        editor.remove("api_key")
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

    fun completeOnboarding() {
        prefs.edit().putBoolean("onboarding_done", true).apply()
        _onboardingDone.value = true
    }

    fun resetToBuild() {
        prefs.edit().clear().putBoolean("onboarding_done", _onboardingDone.value).apply()
        _settings.value = load()
    }
}
