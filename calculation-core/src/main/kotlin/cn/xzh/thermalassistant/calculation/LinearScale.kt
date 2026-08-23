package cn.xzh.thermalassistant.calculation

sealed interface CalculationResult<out T> {
    data class Success<T>(val value: T) : CalculationResult<T>
    data class Failure(val error: CalculationError) : CalculationResult<Nothing>
}

enum class CalculationError {
    NON_FINITE_INPUT,
    DEGENERATE_INPUT_RANGE,
    INVALID_POINT_COUNT,
}

object LinearScale {
    fun map(
        value: Double,
        inputMin: Double,
        inputMax: Double,
        outputMin: Double,
        outputMax: Double,
    ): CalculationResult<Double> {
        if (!listOf(value, inputMin, inputMax, outputMin, outputMax).all(Double::isFinite)) {
            return CalculationResult.Failure(CalculationError.NON_FINITE_INPUT)
        }
        if (inputMin == inputMax) {
            return CalculationResult.Failure(CalculationError.DEGENERATE_INPUT_RANGE)
        }

        val fraction = (value - inputMin) / (inputMax - inputMin)
        return CalculationResult.Success(outputMin + fraction * (outputMax - outputMin))
    }
}

object SignalConversion {
    const val LIVE_ZERO_MILLIAMP = 4.0
    const val FULL_SCALE_MILLIAMP = 20.0

    fun processValueFromMilliamp(
        milliamp: Double,
        rangeMin: Double,
        rangeMax: Double,
    ): CalculationResult<Double> = LinearScale.map(
        value = milliamp,
        inputMin = LIVE_ZERO_MILLIAMP,
        inputMax = FULL_SCALE_MILLIAMP,
        outputMin = rangeMin,
        outputMax = rangeMax,
    )

    fun milliampFromProcessValue(
        processValue: Double,
        rangeMin: Double,
        rangeMax: Double,
    ): CalculationResult<Double> = LinearScale.map(
        value = processValue,
        inputMin = rangeMin,
        inputMax = rangeMax,
        outputMin = LIVE_ZERO_MILLIAMP,
        outputMax = FULL_SCALE_MILLIAMP,
    )
}
