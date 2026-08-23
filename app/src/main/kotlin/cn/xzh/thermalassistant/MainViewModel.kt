package cn.xzh.thermalassistant

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.xzh.thermalassistant.calculation.CalculationResult
import cn.xzh.thermalassistant.calculation.SignalConversion
import cn.xzh.thermalassistant.data.local.DiagnosticSessionEntity
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnostic
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticInput
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DiagnosticFormState(
    val rangeMin: String = "-50",
    val rangeMax: String = "150",
    val measuredMilliamp: String = "12",
    val dcsValue: String = "50",
    val error: String? = null,
)

data class DiagnosticOutcome(
    val input: TransmitterDiagnosticInput,
    val result: TransmitterDiagnosticResult,
)

enum class SaveStatus {
    IDLE,
    SAVING,
    FAILED,
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository =
        (application as ThermalAssistantApplication).diagnosticSessionRepository

    private val _form = MutableStateFlow(DiagnosticFormState())
    val form: StateFlow<DiagnosticFormState> = _form.asStateFlow()

    private val _outcome = MutableStateFlow<DiagnosticOutcome?>(null)
    val outcome: StateFlow<DiagnosticOutcome?> = _outcome.asStateFlow()

    private val _saveStatus = MutableStateFlow(SaveStatus.IDLE)
    val saveStatus: StateFlow<SaveStatus> = _saveStatus.asStateFlow()

    val history: StateFlow<List<DiagnosticSessionEntity>> = repository.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun updateForm(transform: (DiagnosticFormState) -> DiagnosticFormState) {
        _form.value = transform(_form.value).copy(error = null)
    }

    fun analyze(): Boolean {
        val state = _form.value
        val input = TransmitterDiagnosticInput(
            rangeMin = state.rangeMin.toNumberOrNull() ?: return formError(),
            rangeMax = state.rangeMax.toNumberOrNull() ?: return formError(),
            measuredMilliamp = state.measuredMilliamp.toNumberOrNull() ?: return formError(),
            dcsValue = state.dcsValue.toNumberOrNull() ?: return formError(),
        )
        _outcome.value = DiagnosticOutcome(input, TransmitterDiagnostic.evaluate(input))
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
        return true
    }

    fun saveCurrentOutcome(onSaved: () -> Unit) {
        val current = _outcome.value ?: return
        if (_saveStatus.value == SaveStatus.SAVING) return
        _saveStatus.value = SaveStatus.SAVING
        viewModelScope.launch {
            try {
                repository.save(current.input, current.result)
                _saveStatus.value = SaveStatus.IDLE
                onSaved()
            } catch (_: Exception) {
                _saveStatus.value = SaveStatus.FAILED
            }
        }
    }

    private fun formError(): Boolean {
        _form.value = _form.value.copy(error = "请输入有效数字，量程上下限不能相同")
        return false
    }

    private fun String.toNumberOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()
}
