package com.dogwalkmap.app.claude

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class AppSettings(
    val apiKey: String = "",
    val model: String = ClaudeClient.DEFAULT_MODEL,
    val useWebSearch: Boolean = false,
    val imperialUnits: Boolean = true,
    /** User agreed that questions + area are sent to Anthropic. Required before the first request. */
    val aiConsent: Boolean = false,
)

/** Settings, with the Claude API key encrypted at rest using the Android Keystore. */
class SettingsStore(context: Context) {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secure_settings",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings

    private fun read() = AppSettings(
        apiKey = prefs.getString("api_key", "") ?: "",
        model = prefs.getString("model", ClaudeClient.DEFAULT_MODEL) ?: ClaudeClient.DEFAULT_MODEL,
        useWebSearch = prefs.getBoolean("web_search", false),
        imperialUnits = prefs.getBoolean("imperial", true),
        aiConsent = prefs.getBoolean("ai_consent", false),
    )

    fun save(s: AppSettings) {
        prefs.edit()
            .putString("api_key", s.apiKey.trim())
            .putString("model", s.model.trim().ifBlank { ClaudeClient.DEFAULT_MODEL })
            .putBoolean("web_search", s.useWebSearch)
            .putBoolean("imperial", s.imperialUnits)
            .putBoolean("ai_consent", s.aiConsent)
            .apply()
        _settings.value = read()
    }
}
