package cn.xzh.thermalassistant.diagnostic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiagnosticPathCoverageTest {
    @Test
    fun `all four loops and eight symptoms terminate after requested evidence is supplied`() {
        for (loop in TemperatureLoopType.entries) {
            for (symptom in TemperatureSymptom.entries) {
                var snapshot = DiagnosticSessionSnapshot(loop, symptom)
                var evaluation = TemperatureDiagnosticEngine.evaluate(snapshot)
                var iterations = 0
                while (!evaluation.isTerminal && iterations < 12) {
                    val supplied = evaluation.nextChecks.associate { it.evidenceKey to EvidenceStatus.NORMAL }
                    snapshot = snapshot.copy(evidence = snapshot.evidence + supplied)
                    evaluation = TemperatureDiagnosticEngine.evaluate(snapshot)
                    iterations++
                }
                assertTrue(evaluation.isTerminal, "$loop / $symptom did not terminate")
                assertTrue(evaluation.candidateCauses.isNotEmpty(), "$loop / $symptom has no terminal conclusion")
            }
        }
    }

    @Test
    fun `key evidence state combinations always yield a finite actionable evaluation`() {
        val states = EvidenceStatus.entries
        for (loop in TemperatureLoopType.entries) {
            for (symptom in TemperatureSymptom.entries) {
                for (sensor in states) {
                    for (current in states) {
                        for (scaling in states) {
                            val snapshot = DiagnosticSessionSnapshot(
                                loopType = loop,
                                symptom = symptom,
                                evidence = mapOf(
                                    EvidenceKey.SENSOR_SIGNAL to sensor,
                                    EvidenceKey.LOOP_CURRENT to current,
                                    EvidenceKey.DCS_SCALING to scaling,
                                ),
                            )
                            val result = TemperatureDiagnosticEngine.evaluate(snapshot)
                            assertTrue(result.candidateCauses.isNotEmpty() || result.nextChecks.isNotEmpty())
                            assertEquals(result.candidateCauses.size, result.candidateCauses.map { it.code }.distinct().size)
                            assertEquals(result.nextChecks.size, result.nextChecks.map { it.evidenceKey }.distinct().size)
                            result.nextChecks.forEach { check ->
                                assertEquals(EvidenceStatus.UNKNOWN, snapshot.status(check.evidenceKey))
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `all generated checks use approved safe action types`() {
        val forbiddenImperatives = listOf("执行短接", "解除联锁", "强制输出", "带电紧固")
        for (loop in TemperatureLoopType.entries) {
            for (symptom in TemperatureSymptom.entries) {
                val checks = TemperatureDiagnosticEngine.evaluate(
                    DiagnosticSessionSnapshot(loop, symptom),
                ).nextChecks
                checks.forEach { check ->
                    assertTrue(check.safetyNote.isNotBlank())
                    forbiddenImperatives.forEach { forbidden ->
                        assertFalse(check.instruction.contains(forbidden), "Unsafe instruction: ${check.instruction}")
                    }
                }
            }
        }
    }

    @Test
    fun `NAMUR interpretation is used only when explicitly configured`() {
        val base = DiagnosticSessionSnapshot(
            loopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER,
            symptom = TemperatureSymptom.OPEN_CIRCUIT_INDICATION,
            loopCurrentMilliamp = 3.5,
        )
        assertFalse(
            TemperatureDiagnosticEngine.evaluate(base).candidateCauses.any { it.code == "namur-ne43" },
        )
        assertTrue(
            TemperatureDiagnosticEngine.evaluate(base.copy(namurNe43Enabled = true))
                .candidateCauses.any { it.code == "namur-ne43" },
        )
    }

    @Test
    fun `contradictory current status and value is called out`() {
        val result = TemperatureDiagnosticEngine.evaluate(
            DiagnosticSessionSnapshot(
                loopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER,
                symptom = TemperatureSymptom.INDICATION_FIXED,
                evidence = mapOf(EvidenceKey.LOOP_CURRENT to EvidenceStatus.NORMAL),
                loopCurrentMilliamp = 2.0,
            ),
        )
        assertTrue(result.contradictions.any { it.code == "current-status" })
    }
}
