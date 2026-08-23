package cn.xzh.thermalassistant.calculation

import kotlin.math.sqrt

data class GasReferenceConditions(
    val absolutePressurePascal: Double,
    val absoluteTemperatureKelvin: Double,
    val description: String,
)

enum class SquareRootLocation {
    NONE,
    TRANSMITTER,
    DCS,
}

data class DifferentialPressureFlowResult(
    val differentialPressurePercent: Double,
    val flowPercent: Double?,
)

data class DifferentialLevelRange(
    val lowerRangePascal: Double,
    val upperRangePascal: Double,
)

object FlowAndLevel {
    const val STANDARD_GRAVITY_METERS_PER_SECOND_SQUARED = 9.80665

    fun massFlowFromVolumetric(
        cubicMetersPerSecond: Double,
        densityKilogramsPerCubicMeter: Double,
    ): ConversionResult<Double> {
        if (!cubicMetersPerSecond.isFinite() ||
            !densityKilogramsPerCubicMeter.isFinite() ||
            densityKilogramsPerCubicMeter <= 0.0
        ) {
            return ConversionResult.InvalidInput("体积流量必须有限，密度必须为正有限数值")
        }
        return ConversionResult.Success(cubicMetersPerSecond * densityKilogramsPerCubicMeter)
    }

    fun volumetricFlowFromMass(
        kilogramsPerSecond: Double,
        densityKilogramsPerCubicMeter: Double,
    ): ConversionResult<Double> {
        if (!kilogramsPerSecond.isFinite() ||
            !densityKilogramsPerCubicMeter.isFinite() ||
            densityKilogramsPerCubicMeter <= 0.0
        ) {
            return ConversionResult.InvalidInput("质量流量必须有限，密度必须为正有限数值")
        }
        return ConversionResult.Success(kilogramsPerSecond / densityKilogramsPerCubicMeter)
    }

    fun gasVolumetricFlowAtReference(
        actualCubicMetersPerSecond: Double,
        actual: GasReferenceConditions,
        target: GasReferenceConditions,
    ): ConversionResult<Double> {
        if (!actualCubicMetersPerSecond.isFinite() || !valid(actual) || !valid(target)) {
            return ConversionResult.InvalidInput("流量必须有限，绝对压力与绝对温度必须为正，并明确参考条件")
        }
        return ConversionResult.Success(
            actualCubicMetersPerSecond *
                actual.absolutePressurePascal / target.absolutePressurePascal *
                target.absoluteTemperatureKelvin / actual.absoluteTemperatureKelvin,
        )
    }

    fun differentialPressureFlow(
        measuredMilliamp: Double,
        squareRootLocation: SquareRootLocation,
    ): ConversionResult<DifferentialPressureFlowResult> {
        val signalPercent = when (
            val result = SignalCalibration.percentage(measuredMilliamp, 4.0, 20.0)
        ) {
            is CalculationResult.Success -> result.value
            is CalculationResult.Failure -> return ConversionResult.InvalidInput("电流换算失败")
        }
        if (signalPercent !in 0.0..100.0) {
            return ConversionResult.OutOfRange(4.0, 20.0)
        }
        return when (squareRootLocation) {
            SquareRootLocation.TRANSMITTER -> ConversionResult.Success(
                DifferentialPressureFlowResult(
                    differentialPressurePercent = signalPercent * signalPercent / 100.0,
                    flowPercent = signalPercent,
                ),
            )

            SquareRootLocation.DCS -> ConversionResult.Success(
                DifferentialPressureFlowResult(
                    differentialPressurePercent = signalPercent,
                    flowPercent = sqrt(signalPercent / 100.0) * 100.0,
                ),
            )

            SquareRootLocation.NONE -> ConversionResult.Success(
                DifferentialPressureFlowResult(
                    differentialPressurePercent = signalPercent,
                    flowPercent = sqrt(signalPercent / 100.0) * 100.0,
                ),
            )
        }
    }

    fun flowPercentFromDifferentialPressurePercent(
        differentialPressurePercent: Double,
    ): ConversionResult<Double> {
        if (!differentialPressurePercent.isFinite() || differentialPressurePercent !in 0.0..100.0) {
            return ConversionResult.OutOfRange(0.0, 100.0)
        }
        return ConversionResult.Success(sqrt(differentialPressurePercent / 100.0) * 100.0)
    }

    fun differentialPressurePercentFromFlowPercent(flowPercent: Double): ConversionResult<Double> {
        if (!flowPercent.isFinite() || flowPercent !in 0.0..100.0) {
            return ConversionResult.OutOfRange(0.0, 100.0)
        }
        return ConversionResult.Success(flowPercent * flowPercent / 100.0)
    }

    fun validateSquareRootConfiguration(
        transmitterAppliesSquareRoot: Boolean,
        dcsAppliesSquareRoot: Boolean,
    ): ConversionResult<SquareRootLocation> = when {
        transmitterAppliesSquareRoot && dcsAppliesSquareRoot ->
            ConversionResult.InvalidInput("变送器与 DCS 不能同时开方")
        transmitterAppliesSquareRoot -> ConversionResult.Success(SquareRootLocation.TRANSMITTER)
        dcsAppliesSquareRoot -> ConversionResult.Success(SquareRootLocation.DCS)
        else -> ConversionResult.Success(SquareRootLocation.NONE)
    }

    fun hydrostaticPressure(
        heightMeters: Double,
        densityKilogramsPerCubicMeter: Double,
        gravityMetersPerSecondSquared: Double = STANDARD_GRAVITY_METERS_PER_SECOND_SQUARED,
    ): ConversionResult<Double> {
        if (!heightMeters.isFinite() || heightMeters < 0.0 ||
            !densityKilogramsPerCubicMeter.isFinite() ||
            !gravityMetersPerSecondSquared.isFinite() ||
            densityKilogramsPerCubicMeter <= 0.0 ||
            gravityMetersPerSecondSquared <= 0.0
        ) {
            return ConversionResult.InvalidInput("高度必须有限，密度和重力加速度必须为正有限数值")
        }
        return ConversionResult.Success(heightMeters * densityKilogramsPerCubicMeter * gravityMetersPerSecondSquared)
    }

    fun heightFromHydrostaticPressure(
        pressurePascal: Double,
        densityKilogramsPerCubicMeter: Double,
        gravityMetersPerSecondSquared: Double = STANDARD_GRAVITY_METERS_PER_SECOND_SQUARED,
    ): ConversionResult<Double> {
        if (!pressurePascal.isFinite() || pressurePascal < 0.0 ||
            !densityKilogramsPerCubicMeter.isFinite() ||
            !gravityMetersPerSecondSquared.isFinite() ||
            densityKilogramsPerCubicMeter <= 0.0 ||
            gravityMetersPerSecondSquared <= 0.0
        ) {
            return ConversionResult.InvalidInput("压力必须有限，密度和重力加速度必须为正有限数值")
        }
        return ConversionResult.Success(pressurePascal / densityKilogramsPerCubicMeter / gravityMetersPerSecondSquared)
    }

    fun differentialLevelRange(
        measurementHeightMeters: Double,
        processDensityKilogramsPerCubicMeter: Double,
        positiveSideStaticPressurePascal: Double = 0.0,
        negativeSideStaticPressurePascal: Double = 0.0,
        gravityMetersPerSecondSquared: Double = STANDARD_GRAVITY_METERS_PER_SECOND_SQUARED,
    ): ConversionResult<DifferentialLevelRange> {
        if (measurementHeightMeters < 0.0 ||
            !positiveSideStaticPressurePascal.isFinite() ||
            !negativeSideStaticPressurePascal.isFinite()
        ) {
            return ConversionResult.InvalidInput("测量高度必须非负，迁移压力必须有限")
        }
        val span = when (
            val result = hydrostaticPressure(
                measurementHeightMeters,
                processDensityKilogramsPerCubicMeter,
                gravityMetersPerSecondSquared,
            )
        ) {
            is ConversionResult.Success -> result.value
            is ConversionResult.InvalidInput -> return result
            is ConversionResult.OutOfRange -> return result
            is ConversionResult.Ambiguous -> error("液位计算不会产生歧义")
        }
        val lower = positiveSideStaticPressurePascal - negativeSideStaticPressurePascal
        return ConversionResult.Success(DifferentialLevelRange(lower, lower + span))
    }

    private fun valid(conditions: GasReferenceConditions): Boolean =
        conditions.absolutePressurePascal.isFinite() &&
            conditions.absoluteTemperatureKelvin.isFinite() &&
            conditions.absolutePressurePascal > 0.0 &&
            conditions.absoluteTemperatureKelvin > 0.0 &&
            conditions.description.isNotBlank()
}
