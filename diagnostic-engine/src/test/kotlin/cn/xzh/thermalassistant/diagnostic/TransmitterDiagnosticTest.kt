package cn.xzh.thermalassistant.diagnostic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransmitterDiagnosticTest {
    @Test
    fun `reports a matching signal and DCS value`() {
        val result = TransmitterDiagnostic.evaluate(
            TransmitterDiagnosticInput(0.0, 100.0, 12.0, 50.4),
        )

        assertEquals(DiagnosticClassification.MATCH, result.classification)
        assertEquals(50.0, result.expectedProcessValue)
        assertEquals(0.4, result.deviation!!, absoluteTolerance = 1e-9)
    }

    @Test
    fun `reports DCS scaling mismatch outside tolerance`() {
        val result = TransmitterDiagnostic.evaluate(
            TransmitterDiagnosticInput(-50.0, 150.0, 12.0, 80.0),
        )

        assertEquals(DiagnosticClassification.DCS_SCALING_MISMATCH, result.classification)
        assertEquals(50.0, result.expectedProcessValue)
        assertTrue(result.candidateCauses.isNotEmpty())
        assertTrue(result.nextSteps.isNotEmpty())
    }

    @Test
    fun `reports current outside diagnostic range`() {
        val result = TransmitterDiagnostic.evaluate(
            TransmitterDiagnosticInput(0.0, 100.0, 2.0, 0.0),
        )

        assertEquals(DiagnosticClassification.SIGNAL_OUT_OF_RANGE, result.classification)
        assertNotNull(result.expectedProcessValue)
    }

    @Test
    fun `rejects a degenerate range`() {
        val result = TransmitterDiagnostic.evaluate(
            TransmitterDiagnosticInput(50.0, 50.0, 12.0, 50.0),
        )

        assertEquals(DiagnosticClassification.INVALID_INPUT, result.classification)
        assertNull(result.expectedProcessValue)
    }
}
