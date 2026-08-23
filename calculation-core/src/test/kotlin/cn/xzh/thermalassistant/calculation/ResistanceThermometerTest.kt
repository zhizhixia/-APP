package cn.xzh.thermalassistant.calculation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ResistanceThermometerTest {
    @Test
    fun `matches IEC 60751 platinum reference points`() {
        assertResistance(18.52008, ResistanceThermometerType.PT100, -200.0)
        assertResistance(100.0, ResistanceThermometerType.PT100, 0.0)
        assertResistance(138.5055, ResistanceThermometerType.PT100, 100.0)
        assertResistance(390.481125, ResistanceThermometerType.PT100, 850.0)
        assertResistance(692.5275, ResistanceThermometerType.PT500, 100.0)
        assertResistance(1385.055, ResistanceThermometerType.PT1000, 100.0)
    }

    @Test
    fun `matches JJG 229 copper reference function points`() {
        assertResistance(39.24, ResistanceThermometerType.CU50, -50.0, tolerance = 0.0051)
        assertResistance(50.0, ResistanceThermometerType.CU50, 0.0, tolerance = 0.0051)
        assertResistance(71.4, ResistanceThermometerType.CU50, 100.0, tolerance = 0.0051)
        assertResistance(82.13, ResistanceThermometerType.CU50, 150.0, tolerance = 0.0051)
        assertResistance(142.8, ResistanceThermometerType.CU100, 100.0, tolerance = 0.0101)
    }

    @Test
    fun `all RTD types round trip across their ranges`() {
        for (type in ResistanceThermometerType.entries) {
            var temperature = type.minimumCelsius
            while (temperature <= type.maximumCelsius) {
                val resistance = success(
                    ResistanceThermometer.resistanceFromTemperature(type, temperature),
                )
                val roundTrip = success(
                    ResistanceThermometer.temperatureFromResistance(type, resistance),
                )
                assertEquals(temperature, roundTrip, absoluteTolerance = 1e-8, message = "$type at $temperature °C")
                temperature += 1.0
            }
        }
    }

    @Test
    fun `rejects out of range values`() {
        assertIs<ConversionResult.OutOfRange>(
            ResistanceThermometer.resistanceFromTemperature(ResistanceThermometerType.PT100, 851.0),
        )
        assertIs<ConversionResult.OutOfRange>(
            ResistanceThermometer.temperatureFromResistance(ResistanceThermometerType.CU50, 10.0),
        )
    }

    @Test
    fun `calculates two wire bias and three wire imbalance`() {
        val indicated = success(
            ResistanceThermometer.twoWireIndicatedTemperature(
                ResistanceThermometerType.PT100,
                actualCelsius = 100.0,
                resistancePerLeadOhm = 1.0,
            ),
        )
        assertTrue(indicated > 105.0)
        assertEquals(
            0.15,
            success(ResistanceThermometer.threeWireLeadImbalance(1.2, 1.05)),
            absoluteTolerance = 1e-12,
        )
    }

    private fun assertResistance(
        expected: Double,
        type: ResistanceThermometerType,
        celsius: Double,
        tolerance: Double = 1e-9,
    ) {
        assertEquals(
            expected,
            success(ResistanceThermometer.resistanceFromTemperature(type, celsius)),
            absoluteTolerance = tolerance,
        )
    }

    private fun success(result: ConversionResult<Double>): Double =
        assertIs<ConversionResult.Success<Double>>(result).value
}
