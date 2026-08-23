package cn.xzh.thermalassistant

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.preferencesDataStore by preferencesDataStore(name = "thermal_assistant_preferences")

enum class ThemePreference { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val largeText: Boolean = false,
    val highContrast: Boolean = false,
    val decimals: Int = 3,
)

class AppSettingsRepository(private val context: Context) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val largeText = booleanPreferencesKey("large_text")
        val highContrast = booleanPreferencesKey("high_contrast")
        val decimals = intPreferencesKey("decimals")
    }

    val settings: Flow<AppSettings> = context.preferencesDataStore.data.map { preferences ->
        AppSettings(
            theme = preferences[Keys.theme]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.SYSTEM,
            largeText = preferences[Keys.largeText] ?: false,
            highContrast = preferences[Keys.highContrast] ?: false,
            decimals = (preferences[Keys.decimals] ?: 3).coerceIn(0, 6),
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.preferencesDataStore.edit { current ->
            val existing = current.toSettings()
            val next = transform(existing)
            current[Keys.theme] = next.theme.name
            current[Keys.largeText] = next.largeText
            current[Keys.highContrast] = next.highContrast
            current[Keys.decimals] = next.decimals.coerceIn(0, 6)
        }
    }

    private fun Preferences.toSettings() = AppSettings(
        theme = this[Keys.theme]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
            ?: ThemePreference.SYSTEM,
        largeText = this[Keys.largeText] ?: false,
        highContrast = this[Keys.highContrast] ?: false,
        decimals = (this[Keys.decimals] ?: 3).coerceIn(0, 6),
    )
}

class DiagnosticDraftRepository(private val context: Context) {
    private object Keys {
        val rangeMin = stringPreferencesKey("draft_range_min")
        val rangeMax = stringPreferencesKey("draft_range_max")
        val milliamp = stringPreferencesKey("draft_milliamp")
        val dcsValue = stringPreferencesKey("draft_dcs_value")
        val loopType = stringPreferencesKey("draft_loop_type")
        val symptom = stringPreferencesKey("draft_symptom")
        val evidence = stringPreferencesKey("draft_evidence")
        val userConclusion = stringPreferencesKey("draft_user_conclusion")
        val prefillSummary = stringPreferencesKey("draft_prefill_summary")
        val namurEnabled = booleanPreferencesKey("draft_namur_enabled")
    }

    val draft: Flow<PersistedDiagnosticDraft> = context.preferencesDataStore.data.map { preferences ->
        PersistedDiagnosticDraft(
            rangeMin = preferences[Keys.rangeMin] ?: "-50",
            rangeMax = preferences[Keys.rangeMax] ?: "150",
            measuredMilliamp = preferences[Keys.milliamp] ?: "12",
            dcsValue = preferences[Keys.dcsValue] ?: "50",
            loopType = preferences[Keys.loopType] ?: "TEMPERATURE_TRANSMITTER",
            symptom = preferences[Keys.symptom] ?: "LOCAL_DCS_MISMATCH",
            evidence = preferences[Keys.evidence] ?: "",
            userConclusion = preferences[Keys.userConclusion] ?: "",
            prefillSummary = preferences[Keys.prefillSummary] ?: "",
            namurEnabled = preferences[Keys.namurEnabled] ?: false,
        )
    }

    suspend fun save(draft: PersistedDiagnosticDraft) {
        context.preferencesDataStore.edit {
            it[Keys.rangeMin] = draft.rangeMin
            it[Keys.rangeMax] = draft.rangeMax
            it[Keys.milliamp] = draft.measuredMilliamp
            it[Keys.dcsValue] = draft.dcsValue
            it[Keys.loopType] = draft.loopType
            it[Keys.symptom] = draft.symptom
            it[Keys.evidence] = draft.evidence
            it[Keys.userConclusion] = draft.userConclusion
            it[Keys.prefillSummary] = draft.prefillSummary
            it[Keys.namurEnabled] = draft.namurEnabled
        }
    }
}

data class PersistedDiagnosticDraft(
    val rangeMin: String,
    val rangeMax: String,
    val measuredMilliamp: String,
    val dcsValue: String,
    val loopType: String,
    val symptom: String,
    val evidence: String,
    val userConclusion: String,
    val prefillSummary: String,
    val namurEnabled: Boolean,
)
