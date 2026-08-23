package cn.xzh.thermalassistant.calculation

import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ThermocoupleTest {
    @Test
    fun `forward differential emf subtracts cold junction emf and round trips`() {
        val differential = Thermocouple.differentialEmf(ThermocoupleType.K, 100.0, 25.0)
        val millivolt = assertIs<ConversionResult.Success<Double>>(differential).value
        assertEquals(3.096, millivolt, 0.002)
        val recovered = Thermocouple.hotJunctionTemperature(ThermocoupleType.K, millivolt, 25.0)
        assertEquals(100.0, assertIs<ConversionResult.Success<Double>>(recovered).value, 1e-6)
    }
    @Test
    fun `matches every NIST SRD 60 table point`() {
        for (type in ThermocoupleType.entries) {
            val points = readNistTable(type)
            assertTrue(points.size > 400, "Expected a full NIST table for $type")
            for ((temperature, expectedMillivolt) in points) {
                val actual = success(Thermocouple.emfFromTemperature(type, temperature.toDouble()))
                assertEquals(
                    expectedMillivolt,
                    actual,
                    absoluteTolerance = 0.000_501,
                    message = "$type at $temperature °C",
                )
            }
        }
    }

    @Test
    fun `round trips every whole degree while preserving B ambiguity`() {
        for (type in ThermocoupleType.entries) {
            val points = readNistTable(type)
            for (temperature in points.keys) {
                val emf = success(Thermocouple.emfFromTemperature(type, temperature.toDouble()))
                when (val inverse = Thermocouple.temperatureFromEmf(type, emf)) {
                    is ConversionResult.Success -> assertEquals(
                        temperature.toDouble(),
                        inverse.value,
                        absoluteTolerance = 1e-6,
                        message = "$type at $temperature °C",
                    )

                    is ConversionResult.Ambiguous -> assertTrue(
                        type == ThermocoupleType.B && inverse.candidates.any {
                            abs(it - temperature) < 1e-6
                        },
                        "$type at $temperature °C returned ${inverse.candidates}",
                    )

                    else -> error("Unexpected inverse result for $type at $temperature °C: $inverse")
                }
            }
        }
    }

    @Test
    fun `type B zero emf is reported as ambiguous`() {
        val result = assertIs<ConversionResult.Ambiguous>(
            Thermocouple.temperatureFromEmf(ThermocoupleType.B, 0.0),
        )
        assertEquals(2, result.candidates.size)
        assertTrue(result.candidates.min() < 1e-6)
        assertTrue(result.candidates.max() > 40.0)
    }

    @Test
    fun `cold junction compensation restores hot junction temperature`() {
        val hotEmf = success(Thermocouple.emfFromTemperature(ThermocoupleType.K, 500.0))
        val coldEmf = success(Thermocouple.emfFromTemperature(ThermocoupleType.K, 25.0))
        val result = success(
            Thermocouple.hotJunctionTemperature(
                type = ThermocoupleType.K,
                measuredDifferentialMillivolt = hotEmf - coldEmf,
                coldJunctionCelsius = 25.0,
            ),
        )
        assertEquals(500.0, result, absoluteTolerance = 1e-6)
    }

    @Test
    fun `rejects values beyond type range`() {
        assertIs<ConversionResult.OutOfRange>(
            Thermocouple.emfFromTemperature(ThermocoupleType.T, 401.0),
        )
        assertIs<ConversionResult.OutOfRange>(
            Thermocouple.temperatureFromEmf(ThermocoupleType.K, 60.0),
        )
    }

    private fun readNistTable(type: ThermocoupleType): Map<Int, Double> {
        val resourceName = "/golden/nist-srd60/type_${type.name.lowercase()}.tab.txt"
        val lines = requireNotNull(javaClass.getResourceAsStream(resourceName)) { resourceName }
            .bufferedReader(StandardCharsets.ISO_8859_1)
            .readLines()
        val points = linkedMapOf<Int, Double>()
        var direction = 0
        for (line in lines) {
            if (line.startsWith("***")) break
            if (line.contains("0     -1")) direction = -1
            if (line.contains("0      1")) direction = 1
            if (direction == 0 || !line.trimStart().firstOrNull().let { it == '-' || it?.isDigit() == true }) continue
            val values = line.trim().split(Regex("\\s+"))
            val baseTemperature = values.first().toIntOrNull() ?: continue
            values.drop(1).forEachIndexed { index, value ->
                value.toDoubleOrNull()?.let { millivolt ->
                    points[baseTemperature + direction * index] = millivolt
                }
            }
        }
        return points
    }

    private fun success(result: ConversionResult<Double>): Double =
        assertIs<ConversionResult.Success<Double>>(result).value
}
