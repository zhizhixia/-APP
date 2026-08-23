package cn.xzh.thermalassistant

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.xzh.thermalassistant.data.local.ContentStateEntity
import cn.xzh.thermalassistant.data.local.DiagnosticSessionEntity
import cn.xzh.thermalassistant.data.local.DiagnosticMeasurementEntity
import cn.xzh.thermalassistant.data.local.KnowledgeCardEntity
import cn.xzh.thermalassistant.data.local.UserShortcutEntity
import cn.xzh.thermalassistant.diagnostic.DiagnosticEvaluation
import cn.xzh.thermalassistant.diagnostic.DiagnosticMeasurement
import cn.xzh.thermalassistant.diagnostic.DiagnosticSessionSnapshot
import cn.xzh.thermalassistant.diagnostic.ContactState
import cn.xzh.thermalassistant.diagnostic.EvidenceKey
import cn.xzh.thermalassistant.diagnostic.EvidenceStatus
import cn.xzh.thermalassistant.diagnostic.LoopConfiguration
import cn.xzh.thermalassistant.diagnostic.InstrumentSignalType
import cn.xzh.thermalassistant.diagnostic.MeasurementKind
import cn.xzh.thermalassistant.diagnostic.MeasurementLocation
import cn.xzh.thermalassistant.diagnostic.ColdJunctionMode
import cn.xzh.thermalassistant.diagnostic.RtdWiring
import cn.xzh.thermalassistant.diagnostic.TemperatureDiagnosticEngine
import cn.xzh.thermalassistant.diagnostic.TemperatureLoopType
import cn.xzh.thermalassistant.diagnostic.TemperatureSensorType
import cn.xzh.thermalassistant.diagnostic.TemperatureSymptom
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnostic
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticInput
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class DiagnosticFormState(
    val rangeMin: String = "-50",
    val rangeMax: String = "150",
    val measuredMilliamp: String = "12",
    val dcsValue: String = "50",
    val error: String? = null,
)

data class DiagnosticWizardState(
    val loopType: TemperatureLoopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER,
    val symptom: TemperatureSymptom = TemperatureSymptom.LOCAL_DCS_MISMATCH,
    val evidence: Map<EvidenceKey, EvidenceStatus> = emptyMap(),
    val namurNe43Enabled: Boolean = false,
    val userConclusion: String = "",
    val prefillSummary: String = "",
    val configuration: LoopConfiguration = LoopConfiguration(TemperatureLoopType.TEMPERATURE_TRANSMITTER),
    val measurements: List<DiagnosticMeasurement> = emptyList(),
)

data class DiagnosticOutcome(
    val input: TransmitterDiagnosticInput,
    val result: TransmitterDiagnosticResult,
)

enum class SaveStatus { IDLE, SAVING, FAILED }

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ThermalAssistantApplication
    private val repository = app.diagnosticSessionRepository
    private var draftEdited = false
    private var draftSaveJob: Job? = null
    private var measurementSequence = 0L
    private var evaluatedSnapshot: DiagnosticSessionSnapshot? = null

    private val _form = MutableStateFlow(DiagnosticFormState())
    val form: StateFlow<DiagnosticFormState> = _form.asStateFlow()

    private val _wizard = MutableStateFlow(DiagnosticWizardState())
    val wizard: StateFlow<DiagnosticWizardState> = _wizard.asStateFlow()

    private val _outcome = MutableStateFlow<DiagnosticOutcome?>(null)
    val outcome: StateFlow<DiagnosticOutcome?> = _outcome.asStateFlow()

    private val _evaluation = MutableStateFlow<DiagnosticEvaluation?>(null)
    val evaluation: StateFlow<DiagnosticEvaluation?> = _evaluation.asStateFlow()

    private val _saveStatus = MutableStateFlow(SaveStatus.IDLE)
    val saveStatus: StateFlow<SaveStatus> = _saveStatus.asStateFlow()

    private val _knowledgeSearch = MutableStateFlow<List<KnowledgeCardEntity>>(emptyList())
    val knowledgeSearch: StateFlow<List<KnowledgeCardEntity>> = _knowledgeSearch.asStateFlow()

    private val _historyMeasurements = MutableStateFlow<Map<Long, List<DiagnosticMeasurementEntity>>>(emptyMap())
    val historyMeasurements: StateFlow<Map<Long, List<DiagnosticMeasurementEntity>>> = _historyMeasurements.asStateFlow()

    val history: StateFlow<List<DiagnosticSessionEntity>> = repository.observeAll().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList(),
    )
    val knowledgeCards: StateFlow<List<KnowledgeCardEntity>> = app.contentRepository.observeCards().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList(),
    )
    val contentState: StateFlow<ContentStateEntity?> = app.contentRepository.observeState().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), null,
    )
    val settings: StateFlow<AppSettings> = app.appSettingsRepository.settings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings(),
    )
    val shortcuts: StateFlow<List<UserShortcutEntity>> = app.userShortcutDao.observeAll().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList(),
    )
    val updateStatus: StateFlow<ContentUpdateStatus> = app.contentUpdateManager.status

    init {
        viewModelScope.launch {
            val saved = app.diagnosticDraftRepository.draft.first()
            if (!draftEdited) {
                _form.value = DiagnosticFormState(saved.rangeMin, saved.rangeMax, saved.measuredMilliamp, saved.dcsValue)
                _wizard.value = DiagnosticWizardState(
                    loopType = saved.loopType.toEnumOr(TemperatureLoopType.TEMPERATURE_TRANSMITTER),
                    symptom = saved.symptom.toEnumOr(TemperatureSymptom.LOCAL_DCS_MISMATCH),
                    evidence = decodeEvidence(saved.evidence),
                    userConclusion = saved.userConclusion,
                    prefillSummary = saved.prefillSummary,
                    namurNe43Enabled = saved.namurEnabled,
                    configuration = saved.configuration.copy(
                        loopType = saved.loopType.toEnumOr(TemperatureLoopType.TEMPERATURE_TRANSMITTER),
                    ),
                    measurements = saved.measurements,
                )
            }
        }
    }

    fun updateForm(transform: (DiagnosticFormState) -> DiagnosticFormState) {
        draftEdited = true
        _form.value = transform(_form.value).copy(error = null)
        val form = _form.value
        val minimum = form.rangeMin.toNumberOrNull()
        val maximum = form.rangeMax.toNumberOrNull()
        if (minimum != null && maximum != null) {
            _wizard.value = _wizard.value.copy(
                configuration = _wizard.value.configuration.copy(
                    transmitterRangeMinimum = minimum,
                    transmitterRangeMaximum = maximum,
                ),
            )
        }
        persistDraft()
    }

    fun setLoopType(loopType: TemperatureLoopType) {
        draftEdited = true
        _wizard.value = _wizard.value.copy(
            loopType = loopType,
            evidence = emptyMap(),
            configuration = configurationForLoop(_wizard.value.configuration, loopType),
        )
        persistDraft()
    }

    fun setSymptom(symptom: TemperatureSymptom) {
        draftEdited = true
        _wizard.value = _wizard.value.copy(symptom = symptom)
        persistDraft()
    }

    fun setEvidence(key: EvidenceKey, status: EvidenceStatus) {
        draftEdited = true
        _wizard.value = _wizard.value.copy(evidence = _wizard.value.evidence + (key to status))
        persistDraft()
    }

    fun setNamurEnabled(enabled: Boolean) {
        draftEdited = true
        _wizard.value = _wizard.value.copy(namurNe43Enabled = enabled)
        persistDraft()
    }

    fun setUserConclusion(value: String) {
        draftEdited = true
        _wizard.value = _wizard.value.copy(userConclusion = value)
        persistDraft()
    }

    fun startDiagnosticFromTool(loopType: TemperatureLoopType, summary: String) {
        draftEdited = true
        _wizard.value = _wizard.value.copy(
            loopType = loopType,
            prefillSummary = summary,
            evidence = emptyMap(),
            configuration = configurationForLoop(_wizard.value.configuration, loopType),
        )
        persistDraft()
    }

    fun updateConfiguration(transform: (LoopConfiguration) -> LoopConfiguration) {
        draftEdited = true
        val updated = transform(_wizard.value.configuration).copy(loopType = _wizard.value.loopType)
        _wizard.value = _wizard.value.copy(configuration = updated)
        persistDraft()
    }

    fun addMeasurement(
        kind: MeasurementKind,
        location: MeasurementLocation,
        value: Double?,
        unit: String,
        locationDetail: String,
        contactState: ContactState?,
        note: String,
    ): Boolean {
        if (kind == MeasurementKind.CONTACT_STATE) {
            if (contactState == null) return formError("请选择通断状态")
        } else if (value == null || !value.isFinite()) {
            return formError("请输入有效的实测数值")
        }
        val measurement = DiagnosticMeasurement(
            id = "measurement-${System.currentTimeMillis()}-${measurementSequence++}",
            kind = kind,
            location = location,
            value = value,
            unit = unit.trim().ifBlank { defaultUnit(kind) },
            locationDetail = locationDetail.trim(),
            contactState = if (kind == MeasurementKind.CONTACT_STATE) contactState else null,
            recordedAtEpochMillis = System.currentTimeMillis(),
            note = note.trim(),
            selected = true,
        )
        val existing = _wizard.value.measurements.map {
            if (it.kind == kind && it.location == location && it.locationDetail == measurement.locationDetail) it.copy(selected = false) else it
        }
        draftEdited = true
        _wizard.value = _wizard.value.copy(measurements = existing + measurement)
        persistDraft()
        return true
    }

    fun selectMeasurement(id: String) {
        val selected = _wizard.value.measurements.firstOrNull { it.id == id } ?: return
        draftEdited = true
        _wizard.value = _wizard.value.copy(
            measurements = _wizard.value.measurements.map {
                if (it.kind == selected.kind && it.location == selected.location && it.locationDetail == selected.locationDetail) it.copy(selected = it.id == id) else it
            },
        )
        persistDraft()
    }

    fun deleteMeasurement(id: String) {
        draftEdited = true
        val remaining = _wizard.value.measurements.filterNot { it.id == id }.toMutableList()
        val removed = _wizard.value.measurements.firstOrNull { it.id == id }
        if (removed?.selected == true) {
            val replacement = remaining.indexOfLast {
                it.kind == removed.kind && it.location == removed.location && it.locationDetail == removed.locationDetail
            }
            if (replacement >= 0) remaining[replacement] = remaining[replacement].copy(selected = true)
        }
        _wizard.value = _wizard.value.copy(measurements = remaining)
        persistDraft()
    }

    fun startStructuredTemperatureDiagnostic(
        loopType: TemperatureLoopType,
        sensorType: TemperatureSensorType,
        coldJunctionMode: ColdJunctionMode = ColdJunctionMode.UNKNOWN,
        coldJunctionCelsius: Double? = null,
        measurementKind: MeasurementKind,
        measurementValue: Double,
        measurementUnit: String,
        summary: String,
    ) {
        val configuration = configurationForLoop(_wizard.value.configuration, loopType).copy(
            sensorType = sensorType,
            transmitterInputType = sensorType,
            coldJunctionMode = coldJunctionMode,
            coldJunctionCelsius = coldJunctionCelsius,
        )
        val measurement = DiagnosticMeasurement(
            id = "prefill-${System.currentTimeMillis()}-${measurementSequence++}",
            kind = measurementKind,
            location = MeasurementLocation.SENSOR_TERMINAL,
            value = measurementValue,
            unit = measurementUnit,
            recordedAtEpochMillis = System.currentTimeMillis(),
        )
        draftEdited = true
        _wizard.value = _wizard.value.copy(
            loopType = loopType,
            evidence = emptyMap(),
            prefillSummary = summary,
            configuration = configuration,
            measurements = _wizard.value.measurements.map {
                if (it.kind == measurement.kind && it.location == measurement.location) it.copy(selected = false) else it
            } + measurement,
        )
        persistDraft()
    }

    fun analyze(): Boolean {
        val state = _form.value
        val currentWizard = _wizard.value
        val current = state.measuredMilliamp.toNumberOrNull()
        val configuration = currentWizard.configuration.copy(
            loopType = currentWizard.loopType,
            transmitterRangeMinimum = currentWizard.configuration.transmitterRangeMinimum
                ?: state.rangeMin.toNumberOrNull(),
            transmitterRangeMaximum = currentWizard.configuration.transmitterRangeMaximum
                ?: state.rangeMax.toNumberOrNull(),
            dcsRangeMinimum = currentWizard.configuration.dcsRangeMinimum ?: state.rangeMin.toNumberOrNull(),
            dcsRangeMaximum = currentWizard.configuration.dcsRangeMaximum ?: state.rangeMax.toNumberOrNull(),
        )
        val measurements = currentWizard.measurements.toMutableList()
        if (currentWizard.loopType == TemperatureLoopType.TEMPERATURE_TRANSMITTER ||
            currentWizard.loopType == TemperatureLoopType.LOCAL_VS_DCS
        ) {
            current?.let { milliamp ->
                val outputKind = when (configuration.transmitterOutputSignal) {
                    InstrumentSignalType.VOLT_0_5,
                    InstrumentSignalType.VOLT_1_5,
                    InstrumentSignalType.VOLT_0_10,
                    -> MeasurementKind.VOLTAGE
                    InstrumentSignalType.CUSTOM -> if (configuration.transmitterSignalUnit.equals("V", true)) MeasurementKind.VOLTAGE else MeasurementKind.LOOP_CURRENT
                    else -> MeasurementKind.LOOP_CURRENT
                }
                if (measurements.none { it.kind == outputKind && it.location == MeasurementLocation.TRANSMITTER_OUTPUT }) {
                    measurements += DiagnosticMeasurement(
                        "quick-output",
                        outputKind,
                        MeasurementLocation.TRANSMITTER_OUTPUT,
                        milliamp,
                        configuration.transmitterSignalUnit,
                    )
                }
            }
            state.dcsValue.toNumberOrNull()?.let { dcs ->
                if (measurements.none { it.kind == MeasurementKind.TEMPERATURE && it.location == MeasurementLocation.DCS_INPUT }) {
                    measurements += DiagnosticMeasurement("quick-dcs", MeasurementKind.TEMPERATURE, MeasurementLocation.DCS_INPUT, dcs, configuration.dcsEngineeringUnit)
                }
            }
        }
        val snapshot = DiagnosticSessionSnapshot(
            loopType = currentWizard.loopType,
            symptom = currentWizard.symptom,
            evidence = currentWizard.evidence,
            loopCurrentMilliamp = current.takeIf {
                configuration.transmitterOutputSignal == InstrumentSignalType.MILLIAMP_4_20 ||
                    configuration.transmitterOutputSignal == InstrumentSignalType.MILLIAMP_0_20
            },
            namurNe43Enabled = currentWizard.namurNe43Enabled,
            configuration = configuration,
            measurements = measurements,
        )
        evaluatedSnapshot = snapshot
        _evaluation.value = TemperatureDiagnosticEngine.evaluate(snapshot)

        val legacyCompatible = configuration.transmitterOutputSignal == InstrumentSignalType.MILLIAMP_4_20 &&
            configuration.transmitterSignalMinimum == 4.0 && configuration.transmitterSignalMaximum == 20.0
        if ((currentWizard.loopType == TemperatureLoopType.TEMPERATURE_TRANSMITTER ||
                currentWizard.loopType == TemperatureLoopType.LOCAL_VS_DCS) && legacyCompatible
        ) {
            val input = TransmitterDiagnosticInput(
                rangeMin = state.rangeMin.toNumberOrNull() ?: return formError(),
                rangeMax = state.rangeMax.toNumberOrNull() ?: return formError(),
                measuredMilliamp = current ?: return formError(),
                dcsValue = state.dcsValue.toNumberOrNull() ?: return formError(),
            )
            _outcome.value = DiagnosticOutcome(input, TransmitterDiagnostic.evaluate(input))
        } else {
            _outcome.value = null
        }
        return true
    }

    fun startSignalDiagnostic(
        signalValue: Double,
        signalMinimum: Double,
        signalMaximum: Double,
        signalUnit: String,
        engineeringMinimum: Double,
        engineeringMaximum: Double,
        engineeringUnit: String,
        engineeringValue: Double,
    ) {
        val kind = if (signalUnit.equals("mA", ignoreCase = true)) MeasurementKind.LOOP_CURRENT else MeasurementKind.VOLTAGE
        val signalType = instrumentSignalType(signalMinimum, signalMaximum, signalUnit)
        val summary = "${signalValue} $signalUnit → ${engineeringValue} $engineeringUnit"
        val measurement = DiagnosticMeasurement(
            id = "signal-prefill-${System.currentTimeMillis()}-${measurementSequence++}",
            kind = kind,
            location = MeasurementLocation.TRANSMITTER_OUTPUT,
            value = signalValue,
            unit = signalUnit,
            recordedAtEpochMillis = System.currentTimeMillis(),
        )
        draftEdited = true
        _form.value = _form.value.copy(
            rangeMin = engineeringMinimum.toString(),
            rangeMax = engineeringMaximum.toString(),
            measuredMilliamp = signalValue.toString(),
            dcsValue = engineeringValue.toString(),
            error = null,
        )
        _wizard.value = _wizard.value.copy(
            loopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER,
            evidence = emptyMap(),
            prefillSummary = summary,
            configuration = _wizard.value.configuration.copy(
                loopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER,
                transmitterOutputSignal = signalType,
                transmitterSignalMinimum = signalMinimum,
                transmitterSignalMaximum = signalMaximum,
                transmitterSignalUnit = signalUnit,
                transmitterRangeMinimum = engineeringMinimum,
                transmitterRangeMaximum = engineeringMaximum,
                transmitterEngineeringUnit = engineeringUnit,
                dcsSignalMinimum = signalMinimum,
                dcsSignalMaximum = signalMaximum,
                dcsSignalUnit = signalUnit,
                dcsInputSignal = signalType,
                dcsRangeMinimum = engineeringMinimum,
                dcsRangeMaximum = engineeringMaximum,
                dcsEngineeringUnit = engineeringUnit,
            ),
            measurements = _wizard.value.measurements.map {
                if (it.kind == kind && it.location == MeasurementLocation.TRANSMITTER_OUTPUT) it.copy(selected = false) else it
            } + measurement,
        )
        persistDraft()
    }

    fun saveCurrentOutcome(onSaved: () -> Unit) {
        val currentEvaluation = _evaluation.value ?: return
        if (_saveStatus.value == SaveStatus.SAVING) return
        _saveStatus.value = SaveStatus.SAVING
        viewModelScope.launch {
            try {
                val legacy = _outcome.value
                val snapshot = evaluatedSnapshot ?: return@launch
                repository.saveFull(
                    snapshot = snapshot,
                    evaluation = currentEvaluation,
                    legacyInput = legacy?.input,
                    legacyResult = legacy?.result,
                    userConclusion = _wizard.value.userConclusion,
                )
                _saveStatus.value = SaveStatus.IDLE
                onSaved()
            } catch (_: Exception) {
                _saveStatus.value = SaveStatus.FAILED
            }
        }
    }

    fun deleteSession(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch { repository.deleteById(id); onDeleted() }
    }

    fun loadHistoryMeasurements(id: Long) {
        viewModelScope.launch {
            _historyMeasurements.value = _historyMeasurements.value + (id to repository.findMeasurements(id))
        }
    }

    fun searchKnowledge(query: String) {
        viewModelScope.launch { _knowledgeSearch.value = app.contentRepository.search(query) }
    }

    fun clearKnowledgeSearch() { _knowledgeSearch.value = emptyList() }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { app.appSettingsRepository.update(transform) }
    }

    fun markToolUsed(key: String, title: String, payload: String = "") {
        viewModelScope.launch {
            val old = shortcuts.value.firstOrNull { it.key == key }
            app.userShortcutDao.upsert(
                UserShortcutEntity(key, "TOOL", title, payload, System.currentTimeMillis(), old?.favorite ?: false),
            )
        }
    }

    fun toggleFavorite(key: String, favorite: Boolean) {
        viewModelScope.launch { app.userShortcutDao.setFavorite(key, favorite) }
    }

    fun saveCommonRange() {
        val minimum = _form.value.rangeMin.trim()
        val maximum = _form.value.rangeMax.trim()
        val minValue = minimum.replace(',', '.').toDoubleOrNull() ?: run { formError(); return }
        val maxValue = maximum.replace(',', '.').toDoubleOrNull() ?: run { formError(); return }
        if (minValue == maxValue) { formError(); return }
        val key = "range:${minValue}:${maxValue}"
        viewModelScope.launch {
            app.userShortcutDao.upsert(
                UserShortcutEntity(key, "RANGE", "$minimum ～ $maximum", "$minimum|$maximum", System.currentTimeMillis(), true),
            )
        }
    }

    fun applyCommonRange(payload: String) {
        val values = payload.split('|', limit = 2)
        if (values.size == 2) updateForm { it.copy(rangeMin = values[0], rangeMax = values[1]) }
    }

    fun deleteShortcut(key: String) {
        viewModelScope.launch { app.userShortcutDao.delete(key) }
    }

    fun rollbackContent(onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(app.contentRepository.rollback()) }
    }

    fun checkForContentUpdate() {
        viewModelScope.launch { app.contentUpdateManager.checkNow() }
    }

    private fun persistDraft() {
        val form = _form.value
        val wizard = _wizard.value
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            app.diagnosticDraftRepository.save(
                PersistedDiagnosticDraft(
                    form.rangeMin,
                    form.rangeMax,
                    form.measuredMilliamp,
                    form.dcsValue,
                    wizard.loopType.name,
                    wizard.symptom.name,
                    wizard.evidence.entries.joinToString(";") { "${it.key.name}=${it.value.name}" },
                    wizard.userConclusion,
                    wizard.prefillSummary,
                    wizard.namurNe43Enabled,
                    wizard.configuration,
                    wizard.measurements,
                ),
            )
        }
    }

    private fun formError(message: String = "请输入有效数字，量程上下限不能相同"): Boolean {
        _form.value = _form.value.copy(error = message)
        return false
    }

    private fun configurationForLoop(existing: LoopConfiguration, loopType: TemperatureLoopType): LoopConfiguration {
        val sensor = when (loopType) {
            TemperatureLoopType.RTD_DIRECT -> if (existing.sensorType in RTD_SENSOR_TYPES) existing.sensorType else TemperatureSensorType.PT100
            TemperatureLoopType.THERMOCOUPLE_DIRECT -> if (existing.sensorType in TC_SENSOR_TYPES) existing.sensorType else TemperatureSensorType.TC_K
            TemperatureLoopType.TEMPERATURE_TRANSMITTER, TemperatureLoopType.LOCAL_VS_DCS -> existing.sensorType
        }
        return existing.copy(
            loopType = loopType,
            sensorType = sensor,
            transmitterInputType = if (existing.transmitterInputType == TemperatureSensorType.UNKNOWN) sensor else existing.transmitterInputType,
            rtdWiring = if (loopType == TemperatureLoopType.RTD_DIRECT && existing.rtdWiring == RtdWiring.UNKNOWN) RtdWiring.THREE_WIRE else existing.rtdWiring,
        )
    }

    private fun defaultUnit(kind: MeasurementKind): String = when (kind) {
        MeasurementKind.RESISTANCE -> "Ω"
        MeasurementKind.LEAD_RESISTANCE -> "Ω"
        MeasurementKind.THERMOCOUPLE_MILLIVOLT -> "mV"
        MeasurementKind.LOOP_CURRENT -> "mA"
        MeasurementKind.VOLTAGE -> "V"
        MeasurementKind.TEMPERATURE -> "℃"
        MeasurementKind.PERCENTAGE -> "%"
        MeasurementKind.CONTACT_STATE -> "状态"
    }

    private fun instrumentSignalType(minimum: Double, maximum: Double, unit: String): InstrumentSignalType = when {
        unit.equals("mA", true) && minimum == 4.0 && maximum == 20.0 -> InstrumentSignalType.MILLIAMP_4_20
        unit.equals("mA", true) && minimum == 0.0 && maximum == 20.0 -> InstrumentSignalType.MILLIAMP_0_20
        unit.equals("V", true) && minimum == 0.0 && maximum == 5.0 -> InstrumentSignalType.VOLT_0_5
        unit.equals("V", true) && minimum == 1.0 && maximum == 5.0 -> InstrumentSignalType.VOLT_1_5
        unit.equals("V", true) && minimum == 0.0 && maximum == 10.0 -> InstrumentSignalType.VOLT_0_10
        else -> InstrumentSignalType.CUSTOM
    }

    private fun decodeEvidence(encoded: String): Map<EvidenceKey, EvidenceStatus> = encoded
        .split(';')
        .mapNotNull { token ->
            val parts = token.split('=', limit = 2)
            if (parts.size != 2) null else runCatching {
                EvidenceKey.valueOf(parts[0]) to EvidenceStatus.valueOf(parts[1])
            }.getOrNull()
        }.toMap()

    private inline fun <reified T : Enum<T>> String.toEnumOr(fallback: T): T =
        runCatching { enumValueOf<T>(this) }.getOrDefault(fallback)

    private fun String.toNumberOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()

    companion object {
        private val RTD_SENSOR_TYPES = setOf(
            TemperatureSensorType.PT100,
            TemperatureSensorType.PT500,
            TemperatureSensorType.PT1000,
            TemperatureSensorType.CU50,
            TemperatureSensorType.CU100,
        )
        private val TC_SENSOR_TYPES = setOf(
            TemperatureSensorType.TC_B,
            TemperatureSensorType.TC_E,
            TemperatureSensorType.TC_J,
            TemperatureSensorType.TC_K,
            TemperatureSensorType.TC_N,
            TemperatureSensorType.TC_R,
            TemperatureSensorType.TC_S,
            TemperatureSensorType.TC_T,
        )
    }
}
