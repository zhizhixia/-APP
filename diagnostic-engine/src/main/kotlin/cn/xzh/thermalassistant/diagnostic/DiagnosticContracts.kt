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

enum class TemperatureSensorType {
    PT100,
    PT500,
    PT1000,
    CU50,
    CU100,
    TC_B,
    TC_E,
    TC_J,
    TC_K,
    TC_N,
    TC_R,
    TC_S,
    TC_T,
    UNKNOWN,
}

enum class RtdWiring { TWO_WIRE, THREE_WIRE, FOUR_WIRE, UNKNOWN }

enum class ColdJunctionMode { MANUAL_TEMPERATURE, INTERNAL_COMPENSATION, ZERO_REFERENCE, UNKNOWN }

enum class InstrumentSignalType {
    MILLIAMP_4_20,
    MILLIAMP_0_20,
    VOLT_0_5,
    VOLT_1_5,
    VOLT_0_10,
    CUSTOM,
    UNKNOWN,
}

enum class SignalProcessing { LINEAR, SQUARE_ROOT, UNKNOWN }

data class LoopConfiguration(
    val loopType: TemperatureLoopType,
    val sensorType: TemperatureSensorType = TemperatureSensorType.UNKNOWN,
    val rtdWiring: RtdWiring = RtdWiring.UNKNOWN,
    val coldJunctionMode: ColdJunctionMode = ColdJunctionMode.UNKNOWN,
    val coldJunctionCelsius: Double? = null,
    val transmitterInputType: TemperatureSensorType = sensorType,
    val transmitterOutputSignal: InstrumentSignalType = InstrumentSignalType.MILLIAMP_4_20,
    val transmitterSignalMinimum: Double = 4.0,
    val transmitterSignalMaximum: Double = 20.0,
    val transmitterSignalUnit: String = "mA",
    val transmitterRangeMinimum: Double? = null,
    val transmitterRangeMaximum: Double? = null,
    val transmitterEngineeringUnit: String = "℃",
    val dcsInputSignal: InstrumentSignalType = InstrumentSignalType.MILLIAMP_4_20,
    val dcsSignalMinimum: Double = 4.0,
    val dcsSignalMaximum: Double = 20.0,
    val dcsSignalUnit: String = "mA",
    val dcsRangeMinimum: Double? = null,
    val dcsRangeMaximum: Double? = null,
    val dcsProcessing: SignalProcessing = SignalProcessing.LINEAR,
    val dcsEngineeringUnit: String = "℃",
    val pointName: String = "",
    val deviceName: String = "",
    val note: String = "",
)

enum class MeasurementKind {
    RESISTANCE,
    LEAD_RESISTANCE,
    THERMOCOUPLE_MILLIVOLT,
    LOOP_CURRENT,
    VOLTAGE,
    TEMPERATURE,
    PERCENTAGE,
    CONTACT_STATE,
}

enum class MeasurementLocation {
    SENSOR_TERMINAL,
    JUNCTION_BOX,
    TRANSMITTER_INPUT,
    TRANSMITTER_OUTPUT,
    DCS_INPUT,
    LOCAL_DISPLAY,
    PROCESS_REFERENCE,
    CUSTOM,
}

enum class ContactState { OPEN, CLOSED, INTERMITTENT, UNKNOWN }

data class DiagnosticMeasurement(
    val id: String,
    val kind: MeasurementKind,
    val location: MeasurementLocation,
    val value: Double? = null,
    val unit: String,
    val locationDetail: String = "",
    val contactState: ContactState? = null,
    val recordedAtEpochMillis: Long? = null,
    val note: String = "",
    val selected: Boolean = true,
)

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
    val configuration: LoopConfiguration = LoopConfiguration(loopType),
    val measurements: List<DiagnosticMeasurement> = emptyList(),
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
    val assessment: CauseAssessment = CauseAssessment.NEEDS_VERIFICATION,
)

enum class CauseAssessment { CONSISTENT_WITH_SYMPTOM, NEEDS_VERIFICATION, RULED_OUT }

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

data class DiagnosticFact(
    val code: String,
    val description: String,
    val sourceMeasurementId: String? = null,
    val numericValue: Double? = null,
    val unit: String? = null,
)

data class DiagnosticEvaluation(
    val conclusion: String,
    val candidateCauses: List<CandidateCause>,
    val nextChecks: List<DiagnosticCheck>,
    val contradictions: List<EvidenceContradiction>,
    val facts: List<DiagnosticFact> = emptyList(),
    val missingInformation: List<String> = emptyList(),
) {
    val isTerminal: Boolean get() = nextChecks.isEmpty()
}
