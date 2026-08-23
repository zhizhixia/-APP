package cn.xzh.thermalassistant

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.xzh.thermalassistant.calculation.CalculationResult
import cn.xzh.thermalassistant.calculation.SignalConversion
import cn.xzh.thermalassistant.data.local.ContentStateEntity
import cn.xzh.thermalassistant.data.local.DiagnosticSessionEntity
import cn.xzh.thermalassistant.data.local.KnowledgeCardEntity
import cn.xzh.thermalassistant.data.local.UserShortcutEntity
import cn.xzh.thermalassistant.diagnostic.DiagnosticEvaluation
import cn.xzh.thermalassistant.diagnostic.DiagnosticSessionSnapshot
import cn.xzh.thermalassistant.diagnostic.EvidenceKey
import cn.xzh.thermalassistant.diagnostic.EvidenceStatus
import cn.xzh.thermalassistant.diagnostic.TemperatureDiagnosticEngine
import cn.xzh.thermalassistant.diagnostic.TemperatureLoopType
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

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
                )
            }
        }
    }

    fun updateForm(transform: (DiagnosticFormState) -> DiagnosticFormState) {
        draftEdited = true
        _form.value = transform(_form.value).copy(error = null)
        persistDraft()
    }

    fun setLoopType(loopType: TemperatureLoopType) {
        draftEdited = true
        _wizard.value = _wizard.value.copy(loopType = loopType, evidence = emptyMap())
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
        _wizard.value = _wizard.value.copy(loopType = loopType, prefillSummary = summary, evidence = emptyMap())
        persistDraft()
    }

    fun analyze(): Boolean {
        val state = _form.value
        val currentWizard = _wizard.value
        val current = state.measuredMilliamp.toNumberOrNull()
        val snapshot = DiagnosticSessionSnapshot(
            loopType = currentWizard.loopType,
            symptom = currentWizard.symptom,
            evidence = currentWizard.evidence,
            loopCurrentMilliamp = current,
            namurNe43Enabled = currentWizard.namurNe43Enabled,
        )
        _evaluation.value = TemperatureDiagnosticEngine.evaluate(snapshot)

        if (currentWizard.loopType == TemperatureLoopType.TEMPERATURE_TRANSMITTER ||
            currentWizard.loopType == TemperatureLoopType.LOCAL_VS_DCS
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

    fun quickExpectedValue(): Double? {
        val state = _form.value
        val milliamp = state.measuredMilliamp.toNumberOrNull() ?: return null
        val rangeMin = state.rangeMin.toNumberOrNull() ?: return null
        val rangeMax = state.rangeMax.toNumberOrNull() ?: return null
        return when (val result = SignalConversion.processValueFromMilliamp(milliamp, rangeMin, rangeMax)) {
            is CalculationResult.Success -> result.value
            is CalculationResult.Failure -> null
        }
    }

    fun copyQuickConversionIntoDiagnostic(): Boolean {
        val expected = quickExpectedValue() ?: return formError()
        updateForm { it.copy(dcsValue = expected.toString()) }
        _wizard.value = _wizard.value.copy(
            loopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER,
            evidence = emptyMap(),
            prefillSummary = "4–20 mA：${_form.value.measuredMilliamp} mA → $expected",
        )
        persistDraft()
        return true
    }

    fun saveCurrentOutcome(onSaved: () -> Unit) {
        val currentEvaluation = _evaluation.value ?: return
        if (_saveStatus.value == SaveStatus.SAVING) return
        _saveStatus.value = SaveStatus.SAVING
        viewModelScope.launch {
            try {
                val legacy = _outcome.value
                repository.saveFull(
                    snapshot = DiagnosticSessionSnapshot(
                        loopType = _wizard.value.loopType,
                        symptom = _wizard.value.symptom,
                        evidence = _wizard.value.evidence,
                        loopCurrentMilliamp = _form.value.measuredMilliamp.toNumberOrNull(),
                        namurNe43Enabled = _wizard.value.namurNe43Enabled,
                    ),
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
                ),
            )
        }
    }

    private fun formError(): Boolean {
        _form.value = _form.value.copy(error = "请输入有效数字，量程上下限不能相同")
        return false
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
}
