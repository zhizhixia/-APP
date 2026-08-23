package cn.xzh.thermalassistant.calculation

data class CalibrationPoint(
    val index: Int,
    val percentage: Double,
    val inputValue: Double,
    val outputValue: Double,
)

object SignalCalibration {
    fun percentage(value: Double, rangeMin: Double, rangeMax: Double): CalculationResult<Double> =
        LinearScale.map(value, rangeMin, rangeMax, 0.0, 100.0)

    fun valueAtPercentage(percentage: Double, rangeMin: Double, rangeMax: Double): CalculationResult<Double> =
        LinearScale.map(percentage, 0.0, 100.0, rangeMin, rangeMax)

    fun table(
        pointCount: Int,
        inputMin: Double,
        inputMax: Double,
        outputMin: Double,
        outputMax: Double,
    ): CalculationResult<List<CalibrationPoint>> {
        if (pointCount !in 2..21) return CalculationResult.Failure(CalculationError.INVALID_POINT_COUNT)
        if (!listOf(inputMin, inputMax, outputMin, outputMax).all(Double::isFinite)) {
            return CalculationResult.Failure(CalculationError.NON_FINITE_INPUT)
        }
        if (inputMin == inputMax || outputMin == outputMax) {
            return CalculationResult.Failure(CalculationError.DEGENERATE_INPUT_RANGE)
        }

        return CalculationResult.Success(
            List(pointCount) { index ->
                val percentage = index * 100.0 / (pointCount - 1)
                CalibrationPoint(
                    index = index + 1,
                    percentage = percentage,
                    inputValue = inputMin + (inputMax - inputMin) * percentage / 100.0,
                    outputValue = outputMin + (outputMax - outputMin) * percentage / 100.0,
                )
            },
        )
    }
}
