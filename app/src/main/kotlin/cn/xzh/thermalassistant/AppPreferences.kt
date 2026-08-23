package cn.xzh.thermalassistant

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.xzh.thermalassistant.diagnostic.ColdJunctionMode
import cn.xzh.thermalassistant.diagnostic.ContactState
import cn.xzh.thermalassistant.diagnostic.DiagnosticMeasurement
import cn.xzh.thermalassistant.diagnostic.InstrumentSignalType
import cn.xzh.thermalassistant.diagnostic.LoopConfiguration
import cn.xzh.thermalassistant.diagnostic.MeasurementKind
import cn.xzh.thermalassistant.diagnostic.MeasurementLocation
import cn.xzh.thermalassistant.diagnostic.RtdWiring
import cn.xzh.thermalassistant.diagnostic.SignalProcessing
import cn.xzh.thermalassistant.diagnostic.TemperatureLoopType
import cn.xzh.thermalassistant.diagnostic.TemperatureSensorType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Base64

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
        val configuration = stringPreferencesKey("draft_configuration_v2")
        val measurements = stringPreferencesKey("draft_measurements_v2")
    }

    val draft: Flow<PersistedDiagnosticDraft> = context.preferencesDataStore.data.map { preferences ->
        val rangeMin = preferences[Keys.rangeMin] ?: "-50"
        val rangeMax = preferences[Keys.rangeMax] ?: "150"
        val loopType = preferences[Keys.loopType] ?: "TEMPERATURE_TRANSMITTER"
        val fallbackLoop = loopType.toEnumOr(TemperatureLoopType.TEMPERATURE_TRANSMITTER)
        PersistedDiagnosticDraft(
            rangeMin = rangeMin,
            rangeMax = rangeMax,
            measuredMilliamp = preferences[Keys.milliamp] ?: "12",
            dcsValue = preferences[Keys.dcsValue] ?: "50",
            loopType = loopType,
            symptom = preferences[Keys.symptom] ?: "LOCAL_DCS_MISMATCH",
            evidence = preferences[Keys.evidence] ?: "",
            userConclusion = preferences[Keys.userConclusion] ?: "",
            prefillSummary = preferences[Keys.prefillSummary] ?: "",
            namurEnabled = preferences[Keys.namurEnabled] ?: false,
            configuration = preferences[Keys.configuration]
                ?.decodeConfiguration()
                ?: LoopConfiguration(
                    loopType = fallbackLoop,
                    transmitterRangeMinimum = rangeMin.toStorageDouble(),
                    transmitterRangeMaximum = rangeMax.toStorageDouble(),
                    dcsRangeMinimum = rangeMin.toStorageDouble(),
                    dcsRangeMaximum = rangeMax.toStorageDouble(),
                ),
            measurements = preferences[Keys.measurements]?.decodeMeasurements().orEmpty(),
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
            it[Keys.configuration] = draft.configuration.encodeForStorage()
            it[Keys.measurements] = draft.measurements.encodeForStorage()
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
    val configuration: LoopConfiguration,
    val measurements: List<DiagnosticMeasurement>,
)

private fun LoopConfiguration.encodeForStorage(): String = listOf(
    loopType.name,
    sensorType.name,
    rtdWiring.name,
    coldJunctionMode.name,
    coldJunctionCelsius.storage(),
    transmitterInputType.name,
    transmitterOutputSignal.name,
    transmitterSignalMinimum.storage(),
    transmitterSignalMaximum.storage(),
    transmitterSignalUnit.b64(),
    transmitterRangeMinimum.storage(),
    transmitterRangeMaximum.storage(),
    transmitterEngineeringUnit.b64(),
    dcsInputSignal.name,
    dcsSignalMinimum.storage(),
    dcsSignalMaximum.storage(),
    dcsSignalUnit.b64(),
    dcsRangeMinimum.storage(),
    dcsRangeMaximum.storage(),
    dcsProcessing.name,
    dcsEngineeringUnit.b64(),
    pointName.b64(),
    deviceName.b64(),
    note.b64(),
).joinToString("|")

private fun String.decodeConfiguration(): LoopConfiguration? = runCatching {
    val fields = split('|')
    if (fields.size !in setOf(22, 24)) return@runCatching null
    val currentFormat = fields.size == 24
    val txOffset = if (currentFormat) 1 else 0
    val dcsOffset = if (currentFormat) 2 else 0
    LoopConfiguration(
        loopType = fields[0].toEnumOr(TemperatureLoopType.TEMPERATURE_TRANSMITTER),
        sensorType = fields[1].toEnumOr(TemperatureSensorType.UNKNOWN),
        rtdWiring = fields[2].toEnumOr(RtdWiring.UNKNOWN),
        coldJunctionMode = fields[3].toEnumOr(ColdJunctionMode.UNKNOWN),
        coldJunctionCelsius = fields[4].toStorageDouble(),
        transmitterInputType = fields[5].toEnumOr(TemperatureSensorType.UNKNOWN),
        transmitterOutputSignal = fields[6].toEnumOr(InstrumentSignalType.MILLIAMP_4_20),
        transmitterSignalMinimum = fields[7].toStorageDouble() ?: 4.0,
        transmitterSignalMaximum = fields[8].toStorageDouble() ?: 20.0,
        transmitterSignalUnit = if (currentFormat) fields[9].unb64() else "mA",
        transmitterRangeMinimum = fields[9 + txOffset].toStorageDouble(),
        transmitterRangeMaximum = fields[10 + txOffset].toStorageDouble(),
        transmitterEngineeringUnit = fields[11 + txOffset].unb64(),
        dcsInputSignal = fields[12 + txOffset].toEnumOr(InstrumentSignalType.MILLIAMP_4_20),
        dcsSignalMinimum = fields[13 + txOffset].toStorageDouble() ?: 4.0,
        dcsSignalMaximum = fields[14 + txOffset].toStorageDouble() ?: 20.0,
        dcsSignalUnit = if (currentFormat) fields[16].unb64() else "mA",
        dcsRangeMinimum = fields[15 + dcsOffset].toStorageDouble(),
        dcsRangeMaximum = fields[16 + dcsOffset].toStorageDouble(),
        dcsProcessing = fields[17 + dcsOffset].toEnumOr(SignalProcessing.UNKNOWN),
        dcsEngineeringUnit = fields[18 + dcsOffset].unb64(),
        pointName = fields[19 + dcsOffset].unb64(),
        deviceName = fields[20 + dcsOffset].unb64(),
        note = fields[21 + dcsOffset].unb64(),
    )
}.getOrNull()

private fun List<DiagnosticMeasurement>.encodeForStorage(): String = joinToString("\n") { measurement ->
    listOf(
        measurement.id.b64(),
        measurement.kind.name,
        measurement.location.name,
        measurement.value.storage(),
        measurement.unit.b64(),
        measurement.locationDetail.b64(),
        measurement.contactState?.name.orEmpty(),
        measurement.recordedAtEpochMillis?.toString().orEmpty(),
        measurement.note.b64(),
        measurement.selected.toString(),
    ).joinToString("|")
}

private fun String.decodeMeasurements(): List<DiagnosticMeasurement> = lineSequence().mapNotNull { line ->
    runCatching {
        val fields = line.split('|')
        if (fields.size !in 9..10) return@runCatching null
        val hasLocationDetail = fields.size == 10
        val offset = if (hasLocationDetail) 1 else 0
        DiagnosticMeasurement(
            id = fields[0].unb64(),
            kind = fields[1].toEnumOr(MeasurementKind.TEMPERATURE),
            location = fields[2].toEnumOr(MeasurementLocation.CUSTOM),
            value = fields[3].toStorageDouble(),
            unit = fields[4].unb64(),
            locationDetail = if (hasLocationDetail) fields[5].unb64() else "",
            contactState = fields[5 + offset].takeIf(String::isNotBlank)?.toEnumOr(ContactState.UNKNOWN),
            recordedAtEpochMillis = fields[6 + offset].toLongOrNull(),
            note = fields[7 + offset].unb64(),
            selected = fields[8 + offset].toBooleanStrictOrNull() ?: true,
        )
    }.getOrNull()
}.toList()

private fun Double?.storage(): String = this?.takeIf(Double::isFinite)?.toString().orEmpty()
private fun String.toStorageDouble(): Double? = toDoubleOrNull()?.takeIf(Double::isFinite)
private fun String.b64(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(toByteArray(Charsets.UTF_8))
private fun String.unb64(): String = if (isBlank()) "" else String(Base64.getUrlDecoder().decode(this), Charsets.UTF_8)
private inline fun <reified T : Enum<T>> String.toEnumOr(fallback: T): T =
    runCatching { enumValueOf<T>(this) }.getOrDefault(fallback)
