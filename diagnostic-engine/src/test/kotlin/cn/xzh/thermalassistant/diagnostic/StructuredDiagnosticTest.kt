package cn.xzh.thermalassistant.diagnostic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StructuredDiagnosticTest {
    @Test
    fun `RTD resistance and DCS current become comparable temperature facts`() {
        val configuration = LoopConfiguration(
            loopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER,
            sensorType = TemperatureSensorType.PT100,
            transmitterInputType = TemperatureSensorType.PT100,
            transmitterRangeMinimum = 0.0,
            transmitterRangeMaximum = 100.0,
            dcsRangeMinimum = 0.0,
            dcsRangeMaximum = 100.0,
        )
        val result = TemperatureDiagnosticEngine.evaluate(
            DiagnosticSessionSnapshot(
                loopType = configuration.loopType,
                symptom = TemperatureSymptom.LOCAL_DCS_MISMATCH,
                configuration = configuration,
                measurements = listOf(
                    DiagnosticMeasurement(
                        id = "sensor",
                        kind = MeasurementKind.RESISTANCE,
                        location = MeasurementLocation.TRANSMITTER_INPUT,
                        value = 109.7347,
                        unit = "Ω",
                    ),
                    DiagnosticMeasurement(
                        id = "output",
                        kind = MeasurementKind.LOOP_CURRENT,
                        location = MeasurementLocation.TRANSMITTER_OUTPUT,
                        value = 16.8,
                        unit = "mA",
                    ),
                ),
            ),
        )

        assertEquals(2, result.facts.count { it.numericValue != null && it.unit == "℃" })
        assertTrue(result.contradictions.any { it.code == "temperature-chain-mismatch" })
    }

    @Test
    fun `thermocouple measurement uses manual cold junction through emf addition`() {
        val configuration = LoopConfiguration(
            loopType = TemperatureLoopType.THERMOCOUPLE_DIRECT,
            sensorType = TemperatureSensorType.TC_K,
            coldJunctionMode = ColdJunctionMode.MANUAL_TEMPERATURE,
            coldJunctionCelsius = 25.0,
        )
        val result = TemperatureDiagnosticEngine.evaluate(
            DiagnosticSessionSnapshot(
                loopType = configuration.loopType,
                symptom = TemperatureSymptom.INDICATION_LOW,
                configuration = configuration,
                measurements = listOf(
                    DiagnosticMeasurement(
                        id = "tc",
                        kind = MeasurementKind.THERMOCOUPLE_MILLIVOLT,
                        location = MeasurementLocation.DCS_INPUT,
                        value = 3.096,
                        unit = "mV",
                    ),
                ),
            ),
        )

        val temperature = result.facts.single { it.code.startsWith("tc-temperature") }.numericValue!!
        assertTrue(temperature in 99.8..100.2)
        assertTrue(result.missingInformation.isEmpty())
    }

    @Test
    fun `unknown configuration lists missing information without blocking safe checks`() {
        val result = TemperatureDiagnosticEngine.evaluate(
            DiagnosticSessionSnapshot(
                loopType = TemperatureLoopType.RTD_DIRECT,
                symptom = TemperatureSymptom.INDICATION_FIXED,
            ),
        )

        assertTrue("热电阻分度号" in result.missingInformation)
        assertTrue("RTD 接线制式" in result.missingInformation)
        assertTrue(result.nextChecks.isNotEmpty())
    }

    @Test
    fun `only selected measurement in a location and kind group drives facts`() {
        val configuration = LoopConfiguration(
            loopType = TemperatureLoopType.RTD_DIRECT,
            sensorType = TemperatureSensorType.PT100,
            rtdWiring = RtdWiring.THREE_WIRE,
        )
        val result = TemperatureDiagnosticEngine.evaluate(
            DiagnosticSessionSnapshot(
                loopType = configuration.loopType,
                symptom = TemperatureSymptom.INDICATION_HIGH,
                configuration = configuration,
                measurements = listOf(
                    DiagnosticMeasurement("old", MeasurementKind.RESISTANCE, MeasurementLocation.SENSOR_TERMINAL, 100.0, "Ω", selected = false),
                    DiagnosticMeasurement("current", MeasurementKind.RESISTANCE, MeasurementLocation.SENSOR_TERMINAL, 119.397, "Ω", selected = true),
                ),
            ),
        )

        assertEquals("current", result.facts.single().sourceMeasurementId)
    }

    @Test
    fun `lead resistance is recorded without being misinterpreted as sensor temperature`() {
        val configuration = LoopConfiguration(
            loopType = TemperatureLoopType.RTD_DIRECT,
            sensorType = TemperatureSensorType.PT100,
            rtdWiring = RtdWiring.THREE_WIRE,
        )
        val result = TemperatureDiagnosticEngine.evaluate(
            DiagnosticSessionSnapshot(
                loopType = configuration.loopType,
                symptom = TemperatureSymptom.INDICATION_HIGH,
                configuration = configuration,
                measurements = listOf(
                    DiagnosticMeasurement(
                        id = "ab",
                        kind = MeasurementKind.LEAD_RESISTANCE,
                        location = MeasurementLocation.JUNCTION_BOX,
                        value = 0.8,
                        unit = "Ω",
                        locationDetail = "A-B",
                    ),
                ),
            ),
        )

        assertTrue(result.facts.any { it.code == "lead-resistance:ab" && it.unit == "Ω" })
        assertTrue(result.facts.none { it.unit == "℃" })
    }

    @Test
    fun `candidate causes expose engineering status instead of probability`() {
        val result = TemperatureDiagnosticEngine.evaluate(
            DiagnosticSessionSnapshot(
                loopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER,
                symptom = TemperatureSymptom.INDICATION_LOW,
                evidence = mapOf(
                    EvidenceKey.SENSOR_SIGNAL to EvidenceStatus.NORMAL,
                    EvidenceKey.LOOP_CURRENT to EvidenceStatus.LOW,
                ),
            ),
        )

        assertTrue(result.candidateCauses.any { it.code == "sensor-fault" && it.assessment == CauseAssessment.RULED_OUT })
        assertTrue(result.candidateCauses.any { it.code == "loop-low" && it.assessment == CauseAssessment.CONSISTENT_WITH_SYMPTOM })
    }
}
