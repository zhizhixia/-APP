package cn.xzh.thermalassistant.calculation

enum class TemperatureUnit { CELSIUS, FAHRENHEIT, KELVIN }

enum class PressureUnit(
    val pascalsPerUnit: Double,
    val condition: String? = null,
) {
    PASCAL(1.0),
    KILOPASCAL(1_000.0),
    MEGAPASCAL(1_000_000.0),
    BAR(100_000.0),
    MILLIBAR(100.0),
    PSI(6_894.757_293_168),
    KILOGRAM_FORCE_PER_SQUARE_CENTIMETER(98_066.5),
    MILLIMETER_MERCURY_0C(133.322_387_415, "0 °C 汞柱"),
    MILLIMETER_WATER_4C(9.80665, "4 °C 水柱，标准重力"),
    INCH_WATER_4C(249.08891, "4 °C 水柱，标准重力"),
}

enum class VolumetricFlowUnit(val cubicMetersPerSecondPerUnit: Double) {
    CUBIC_METER_PER_SECOND(1.0),
    CUBIC_METER_PER_HOUR(1.0 / 3_600.0),
    LITER_PER_SECOND(0.001),
    LITER_PER_MINUTE(0.001 / 60.0),
    LITER_PER_HOUR(0.001 / 3_600.0),
}

enum class MassFlowUnit(val kilogramsPerSecondPerUnit: Double) {
    KILOGRAM_PER_SECOND(1.0),
    KILOGRAM_PER_HOUR(1.0 / 3_600.0),
    TONNE_PER_HOUR(1_000.0 / 3_600.0),
}

object UnitConversion {
    fun temperature(value: Double, from: TemperatureUnit, to: TemperatureUnit): ConversionResult<Double> {
        if (!value.isFinite()) return ConversionResult.InvalidInput("温度必须是有限数值")
        val kelvin = when (from) {
            TemperatureUnit.CELSIUS -> value + 273.15
            TemperatureUnit.FAHRENHEIT -> (value - 32.0) * 5.0 / 9.0 + 273.15
            TemperatureUnit.KELVIN -> value
        }
        if (kelvin < 0.0) return ConversionResult.InvalidInput("温度不能低于绝对零度")
        return ConversionResult.Success(
            when (to) {
                TemperatureUnit.CELSIUS -> kelvin - 273.15
                TemperatureUnit.FAHRENHEIT -> (kelvin - 273.15) * 9.0 / 5.0 + 32.0
                TemperatureUnit.KELVIN -> kelvin
            },
        )
    }

    fun pressure(value: Double, from: PressureUnit, to: PressureUnit): ConversionResult<Double> =
        linearUnit(value, from.pascalsPerUnit, to.pascalsPerUnit)

    fun volumetricFlow(
        value: Double,
        from: VolumetricFlowUnit,
        to: VolumetricFlowUnit,
    ): ConversionResult<Double> = linearUnit(
        value,
        from.cubicMetersPerSecondPerUnit,
        to.cubicMetersPerSecondPerUnit,
    )

    fun massFlow(value: Double, from: MassFlowUnit, to: MassFlowUnit): ConversionResult<Double> =
        linearUnit(value, from.kilogramsPerSecondPerUnit, to.kilogramsPerSecondPerUnit)

    private fun linearUnit(value: Double, fromFactor: Double, toFactor: Double): ConversionResult<Double> {
        if (!value.isFinite()) return ConversionResult.InvalidInput("数值必须有限")
        return ConversionResult.Success(value * fromFactor / toFactor)
    }
}
