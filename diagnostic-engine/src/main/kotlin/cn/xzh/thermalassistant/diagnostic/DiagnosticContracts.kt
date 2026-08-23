package cn.xzh.thermalassistant.diagnostic

enum class TemperatureLoopType {
    RTD_DIRECT,
    THERMOCOUPLE_DIRECT,
    TEMPERATURE_TRANSMITTER,
    LOCAL_VS_DCS,
}

enum class TemperatureSymptom {
    INDICATION_HIGH,
    INDICATION_LOW,
    INDICATION_FIXED,
    INDICATION_FLUCTUATING,
    OPEN_CIRCUIT_INDICATION,
    SHORT_CIRCUIT_INDICATION,
    SLOW_RESPONSE,
    LOCAL_DCS_MISMATCH,
}

enum class EvidenceKey {
    SENSOR_SIGNAL,
    LOOP_CURRENT,
    SUPPLY_VOLTAGE,
    DCS_SCALING,
    WIRING_POLARITY,
    COLD_JUNCTION,
    COMPENSATION_CABLE,
    LEAD_RESISTANCE_BALANCE,
    INSULATION_GROUNDING,
    PROCESS_REFERENCE,
    RESPONSE_TIME,
    TERMINAL_CONNECTION,
}

enum class EvidenceStatus {
    UNKNOWN,
    NORMAL,
    OPEN,
    SHORT,
    HIGH,
    LOW,
    UNSTABLE,
    MISMATCH,
}

data class DiagnosticSessionSnapshot(
    val loopType: TemperatureLoopType,
    val symptom: TemperatureSymptom,
    val evidence: Map<EvidenceKey, EvidenceStatus> = emptyMap(),
    val loopCurrentMilliamp: Double? = null,
    val namurNe43Enabled: Boolean? = null,
) {
    fun status(key: EvidenceKey): EvidenceStatus = evidence[key] ?: EvidenceStatus.UNKNOWN
}

enum class CauseCategory {
    SENSOR,
    WIRING,
    TRANSMITTER,
    DCS_CONFIGURATION,
    INSTALLATION,
    PROCESS,
    EVIDENCE_CONFLICT,
}

data class CandidateCause(
    val code: String,
    val title: String,
    val category: CauseCategory,
)

enum class CheckActionType {
    MEASURE_SENSOR_RESISTANCE_DEENERGIZED,
    MEASURE_THERMOCOUPLE_MILLIVOLT,
    MEASURE_SENSOR_SIGNAL_AS_CONFIGURED,
    MEASURE_LOOP_CURRENT,
    MEASURE_SUPPLY_VOLTAGE,
    VERIFY_DCS_CONFIGURATION,
    VERIFY_POLARITY_AND_CABLE_TYPE,
    VERIFY_COLD_JUNCTION,
    COMPARE_LEAD_RESISTANCE,
    CHECK_INSULATION_AND_GROUNDING,
    COMPARE_PROCESS_REFERENCE,
    PERFORM_SAFE_RESPONSE_TEST,
    INSPECT_TERMINAL_CONNECTION,
}

data class DiagnosticCheck(
    val evidenceKey: EvidenceKey,
    val actionType: CheckActionType,
    val instruction: String,
    val safetyNote: String,
)

data class EvidenceContradiction(
    val code: String,
    val explanation: String,
)

data class DiagnosticEvaluation(
    val conclusion: String,
    val candidateCauses: List<CandidateCause>,
    val nextChecks: List<DiagnosticCheck>,
    val contradictions: List<EvidenceContradiction>,
) {
    val isTerminal: Boolean get() = nextChecks.isEmpty()
}
