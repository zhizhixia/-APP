package cn.xzh.thermalassistant.calculation

import java.math.RoundingMode

enum class PhysicalDimension {
    TEMPERATURE,
    ELECTRIC_CURRENT,
    ELECTRIC_VOLTAGE,
    RESISTANCE,
    PRESSURE,
    VOLUMETRIC_FLOW,
    MASS_FLOW,
    LEVEL,
    PERCENTAGE,
}

enum class RangeStatus {
    IN_RANGE,
    BELOW_RANGE,
    ABOVE_RANGE,
    NOT_EVALUATED,
}

data class EngineeringValue(
    val value: Double,
    val dimension: PhysicalDimension,
    val unitSymbol: String,
    val condition: String? = null,
) {
    init {
        require(value.isFinite()) { "Engineering value must be finite" }
        require(unitSymbol.isNotBlank()) { "Unit symbol must not be blank" }
    }

    fun rangeStatus(minimum: Double?, maximum: Double?): RangeStatus = when {
        minimum == null || maximum == null -> RangeStatus.NOT_EVALUATED
        value < minimum -> RangeStatus.BELOW_RANGE
        value > maximum -> RangeStatus.ABOVE_RANGE
        else -> RangeStatus.IN_RANGE
    }

    fun display(decimals: Int): String {
        require(decimals in 0..12) { "Display decimals must be between 0 and 12" }
        return value.toBigDecimal().setScale(decimals, RoundingMode.HALF_UP).toPlainString()
    }
}

enum class SignalPreset(
    val rangeMin: Double,
    val rangeMax: Double,
    val dimension: PhysicalDimension,
    val unitSymbol: String,
) {
    MILLIAMP_4_TO_20(4.0, 20.0, PhysicalDimension.ELECTRIC_CURRENT, "mA"),
    MILLIAMP_0_TO_20(0.0, 20.0, PhysicalDimension.ELECTRIC_CURRENT, "mA"),
    VOLT_0_TO_10(0.0, 10.0, PhysicalDimension.ELECTRIC_VOLTAGE, "V"),
    VOLT_1_TO_5(1.0, 5.0, PhysicalDimension.ELECTRIC_VOLTAGE, "V"),
    MILLIVOLT_0_TO_100(0.0, 100.0, PhysicalDimension.ELECTRIC_VOLTAGE, "mV"),
    PERCENT_0_TO_100(0.0, 100.0, PhysicalDimension.PERCENTAGE, "%"),
    ;

    fun toEngineeringValue(
        signalValue: Double,
        engineeringMin: Double,
        engineeringMax: Double,
    ): CalculationResult<Double> = LinearScale.map(
        signalValue,
        rangeMin,
        rangeMax,
        engineeringMin,
        engineeringMax,
    )

    fun fromEngineeringValue(
        engineeringValue: Double,
        engineeringMin: Double,
        engineeringMax: Double,
    ): CalculationResult<Double> = LinearScale.map(
        engineeringValue,
        engineeringMin,
        engineeringMax,
        rangeMin,
        rangeMax,
    )
}
