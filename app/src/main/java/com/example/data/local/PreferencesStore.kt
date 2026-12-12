package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiModelOption
import com.example.data.model.IntelligenceMode
import com.example.data.model.LanguageMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "botulinum_owner_prefs")

data class PlatformPreferences(
    val boundOwnerUid: String = "",
    val boundOwnerEmail: String = "",
    val deviceId: String = "",
    val darkTheme: Boolean = true,
    val highContrast: Boolean = false,
    val textScale: Float = 1.0f,
    val intelligenceMode: IntelligenceMode = IntelligenceMode.HYBRID,
    val preferredLanguage: LanguageMode = LanguageMode.ENGLISH,
    val activeModelId: String = AiModelOption.GEMINI_4_HYDROGEN.modelId,
    val autoRedactPii: Boolean = true,
    val dailyTokenBudget: Long = 250_000L,
    val quietHoursEnabled: Boolean = false,
    val debugModeEnabled: Boolean = false,
    val circuitBreakerEnabled: Boolean = true
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val BOUND_OWNER_UID = stringPreferencesKey("bound_owner_uid")
        val BOUND_OWNER_EMAIL = stringPreferencesKey("bound_owner_email")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val INTELLIGENCE_MODE = stringPreferencesKey("intelligence_mode")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val ACTIVE_MODEL_ID = stringPreferencesKey("active_model_id")
        val AUTO_REDACT_PII = booleanPreferencesKey("auto_redact_pii")
        val DAILY_TOKEN_BUDGET = longPreferencesKey("daily_token_budget")
        val QUIET_HOURS = booleanPreferencesKey("quiet_hours")
        val DEBUG_MODE = booleanPreferencesKey("debug_mode")
        val CIRCUIT_BREAKER = booleanPreferencesKey("circuit_breaker")
    }

    val preferencesFlow: Flow<PlatformPreferences> = context.dataStore.data.map { prefs ->
        PlatformPreferences(
            boundOwnerUid = prefs[Keys.BOUND_OWNER_UID].orEmpty(),
            boundOwnerEmail = prefs[Keys.BOUND_OWNER_EMAIL].orEmpty(),
            deviceId = prefs[Keys.DEVICE_ID].orEmpty(),
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            highContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
            textScale = prefs[Keys.TEXT_SCALE] ?: 1.0f,
            intelligenceMode = IntelligenceMode.entries.firstOrNull {
                it.name == prefs[Keys.INTELLIGENCE_MODE]
            } ?: IntelligenceMode.HYBRID,
            preferredLanguage = LanguageMode.entries.firstOrNull {
                it.name == prefs[Keys.PREFERRED_LANGUAGE]
            } ?: LanguageMode.ENGLISH,
            activeModelId = prefs[Keys.ACTIVE_MODEL_ID] ?: AiModelOption.GEMINI_4_HYDROGEN.modelId,
            autoRedactPii = prefs[Keys.AUTO_REDACT_PII] ?: true,
            dailyTokenBudget = prefs[Keys.DAILY_TOKEN_BUDGET] ?: 250_000L,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS] ?: false,
            debugModeEnabled = prefs[Keys.DEBUG_MODE] ?: false,
            circuitBreakerEnabled = prefs[Keys.CIRCUIT_BREAKER] ?: true
        )
    }

    suspend fun ensureDeviceId(): String {
        var resolved = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.DEVICE_ID]
            if (existing.isNullOrBlank()) {
                val created = "dev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                prefs[Keys.DEVICE_ID] = created
                resolved = created
            } else {
                resolved = existing
            }
        }
        return resolved
    }

    suspend fun bindOwnerIfUnbound(uid: String, email: String): Boolean {
        var allowed = false
        context.dataStore.edit { prefs ->
            val currentBound = prefs[Keys.BOUND_OWNER_UID].orEmpty()
            if (currentBound.isBlank() || currentBound == uid) {
                prefs[Keys.BOUND_OWNER_UID] = uid
                prefs[Keys.BOUND_OWNER_EMAIL] = email
                allowed = true
            } else {
                allowed = false
            }
        }
        return allowed
    }

    suspend fun resetOwnerBinding() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.BOUND_OWNER_UID)
            prefs.remove(Keys.BOUND_OWNER_EMAIL)
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setHighContrast(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_CONTRAST] = enabled }
    }

    suspend fun setTextScale(scale: Float) {
        context.dataStore.edit { it[Keys.TEXT_SCALE] = scale.coerceIn(0.85f, 1.35f) }
    }

    suspend fun setIntelligenceMode(mode: IntelligenceMode) {
        context.dataStore.edit { it[Keys.INTELLIGENCE_MODE] = mode.name }
    }

    suspend fun setPreferredLanguage(language: LanguageMode) {
        context.dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language.name }
    }

    suspend fun setActiveModelId(modelId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_MODEL_ID] = modelId }
    }

    suspend fun setAutoRedactPii(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_REDACT_PII] = enabled }
    }

    suspend fun setDailyTokenBudget(budget: Long) {
        context.dataStore.edit { it[Keys.DAILY_TOKEN_BUDGET] = budget.coerceIn(10_000L, 5_000_000L) }
    }

    suspend fun setQuietHours(enabled: Boolean) {
        context.dataStore.edit { it[Keys.QUIET_HOURS] = enabled }
    }

    suspend fun setDebugMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEBUG_MODE] = enabled }
    }

    suspend fun setCircuitBreaker(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CIRCUIT_BREAKER] = enabled }
    }
}
