package cn.xzh.thermalassistant.calculation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SignalConversionTest {
    @Test
    fun `maps 4 12 and 20 mA to range boundaries and midpoint`() {
        assertSuccess(0.0, SignalConversion.processValueFromMilliamp(4.0, 0.0, 100.0))
        assertSuccess(50.0, SignalConversion.processValueFromMilliamp(12.0, 0.0, 100.0))
        assertSuccess(100.0, SignalConversion.processValueFromMilliamp(20.0, 0.0, 100.0))
    }

    @Test
    fun `supports reverse process ranges`() {
        assertSuccess(100.0, SignalConversion.processValueFromMilliamp(4.0, 100.0, 0.0))
        assertSuccess(50.0, SignalConversion.processValueFromMilliamp(12.0, 100.0, 0.0))
        assertSuccess(0.0, SignalConversion.processValueFromMilliamp(20.0, 100.0, 0.0))
    }

    @Test
    fun `round trips process value through milliamp`() {
        val milliamp = assertIs<CalculationResult.Success<Double>>(
            SignalConversion.milliampFromProcessValue(123.45, -50.0, 250.0),
        ).value
        assertSuccess(123.45, SignalConversion.processValueFromMilliamp(milliamp, -50.0, 250.0))
    }

    @Test
    fun `rejects degenerate process range for reverse conversion`() {
        assertEquals(
            CalculationResult.Failure(CalculationError.DEGENERATE_INPUT_RANGE),
            SignalConversion.milliampFromProcessValue(10.0, 50.0, 50.0),
        )
    }

    @Test
    fun `rejects non finite values`() {
        assertEquals(
            CalculationResult.Failure(CalculationError.NON_FINITE_INPUT),
            SignalConversion.processValueFromMilliamp(Double.NaN, 0.0, 100.0),
        )
    }

    private fun assertSuccess(expected: Double, actual: CalculationResult<Double>) {
        val value = assertIs<CalculationResult.Success<Double>>(actual).value
        assertEquals(expected, value, absoluteTolerance = 1e-9)
    }
}
