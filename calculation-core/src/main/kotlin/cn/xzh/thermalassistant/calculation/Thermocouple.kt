package cn.xzh.thermalassistant.calculation

import kotlin.math.abs
import kotlin.math.exp

enum class ThermocoupleType {
    B,
    E,
    J,
    K,
    N,
    R,
    S,
    T,
}

internal data class ThermocouplePolynomialRange(
    val minimumCelsius: Double,
    val maximumCelsius: Double,
    val coefficients: DoubleArray,
    val exponential: ThermocoupleExponentialTerm? = null,
)

internal data class ThermocoupleExponentialTerm(
    val amplitude: Double,
    val exponentFactor: Double,
    val centerCelsius: Double,
)

object Thermocouple {
    fun emfFromTemperature(
        type: ThermocoupleType,
        celsius: Double,
    ): ConversionResult<Double> {
        if (!celsius.isFinite()) return ConversionResult.InvalidInput("温度必须是有限数值")
        val ranges = NistThermocoupleCoefficients.byType.getValue(type)
        val range = ranges.firstOrNull { celsius >= it.minimumCelsius && celsius <= it.maximumCelsius }
            ?: return ConversionResult.OutOfRange(
                minimum = ranges.minOf(ThermocouplePolynomialRange::minimumCelsius),
                maximum = ranges.maxOf(ThermocouplePolynomialRange::maximumCelsius),
            )
        return ConversionResult.Success(evaluate(range, celsius))
    }

    fun temperatureFromEmf(
        type: ThermocoupleType,
        emfMillivolt: Double,
    ): ConversionResult<Double> {
        if (!emfMillivolt.isFinite()) return ConversionResult.InvalidInput("热电势必须是有限数值")
        val ranges = NistThermocoupleCoefficients.byType.getValue(type)
        val minimumCelsius = ranges.minOf(ThermocouplePolynomialRange::minimumCelsius)
        val maximumCelsius = ranges.maxOf(ThermocouplePolynomialRange::maximumCelsius)

        if (type == ThermocoupleType.B) {
            val turningPoint = findTypeBTurningPoint()
            val minimumEmf = emfValue(type, turningPoint)
            val maximumEmf = emfValue(type, maximumCelsius)
            if (emfMillivolt < minimumEmf || emfMillivolt > maximumEmf) {
                return ConversionResult.OutOfRange(minimumEmf, maximumEmf)
            }
            if (emfMillivolt <= 0.0) {
                val lowCandidate = bisect(type, emfMillivolt, minimumCelsius, turningPoint)
                val highCandidate = bisect(type, emfMillivolt, turningPoint, 100.0)
                if (abs(lowCandidate - highCandidate) > 1e-7) {
                    return ConversionResult.Ambiguous(
                        candidates = listOf(lowCandidate, highCandidate),
                        explanation = "B 型热电偶在低温近零热电势区间存在两个可能温度",
                    )
                }
                return ConversionResult.Success(lowCandidate)
            }
        } else {
            val minimumEmf = emfValue(type, minimumCelsius)
            val maximumEmf = emfValue(type, maximumCelsius)
            if (emfMillivolt < minimumEmf || emfMillivolt > maximumEmf) {
                return ConversionResult.OutOfRange(minimumEmf, maximumEmf)
            }
        }

        return ConversionResult.Success(bisect(type, emfMillivolt, minimumCelsius, maximumCelsius))
    }

    fun hotJunctionTemperature(
        type: ThermocoupleType,
        measuredDifferentialMillivolt: Double,
        coldJunctionCelsius: Double,
    ): ConversionResult<Double> {
        if (!measuredDifferentialMillivolt.isFinite()) {
            return ConversionResult.InvalidInput("实测热电势必须是有限数值")
        }
        val coldJunctionEmf = when (val result = emfFromTemperature(type, coldJunctionCelsius)) {
            is ConversionResult.Success -> result.value
            is ConversionResult.OutOfRange -> return result
            is ConversionResult.InvalidInput -> return result
            is ConversionResult.Ambiguous -> error("热电偶正向计算不会产生歧义")
        }
        return temperatureFromEmf(type, measuredDifferentialMillivolt + coldJunctionEmf)
    }

    fun differentialEmf(
        type: ThermocoupleType,
        hotJunctionCelsius: Double,
        coldJunctionCelsius: Double,
    ): ConversionResult<Double> {
        val hot = when (val result = emfFromTemperature(type, hotJunctionCelsius)) {
            is ConversionResult.Success -> result.value
            is ConversionResult.OutOfRange -> return result
            is ConversionResult.InvalidInput -> return result
            is ConversionResult.Ambiguous -> error("热电偶正向计算不会产生歧义")
        }
        val cold = when (val result = emfFromTemperature(type, coldJunctionCelsius)) {
            is ConversionResult.Success -> result.value
            is ConversionResult.OutOfRange -> return result
            is ConversionResult.InvalidInput -> return result
            is ConversionResult.Ambiguous -> error("热电偶正向计算不会产生歧义")
        }
        return ConversionResult.Success(hot - cold)
    }

    private fun evaluate(range: ThermocouplePolynomialRange, celsius: Double): Double {
        var polynomial = 0.0
        for (index in range.coefficients.indices.reversed()) {
            polynomial = polynomial * celsius + range.coefficients[index]
        }
        val exponential = range.exponential ?: return polynomial
        val offset = celsius - exponential.centerCelsius
        return polynomial + exponential.amplitude * exp(exponential.exponentFactor * offset * offset)
    }

    private fun emfValue(type: ThermocoupleType, celsius: Double): Double =
        (emfFromTemperature(type, celsius) as ConversionResult.Success<Double>).value

    private fun bisect(
        type: ThermocoupleType,
        targetEmf: Double,
        lowerCelsius: Double,
        upperCelsius: Double,
    ): Double {
        var low = lowerCelsius
        var high = upperCelsius
        val increasing = emfValue(type, high) >= emfValue(type, low)
        repeat(100) {
            val midpoint = (low + high) / 2.0
            val midpointEmf = emfValue(type, midpoint)
            if ((midpointEmf < targetEmf) == increasing) low = midpoint else high = midpoint
        }
        return (low + high) / 2.0
    }

    private fun findTypeBTurningPoint(): Double {
        var low = 0.0
        var high = 100.0
        repeat(100) {
            val left = low + (high - low) / 3.0
            val right = high - (high - low) / 3.0
            if (emfValue(ThermocoupleType.B, left) < emfValue(ThermocoupleType.B, right)) {
                high = right
            } else {
                low = left
            }
        }
        return (low + high) / 2.0
    }
}
