package cn.xzh.thermalassistant.calculation

import kotlin.math.abs

enum class ResistanceThermometerType(
    val resistanceAtZeroCelsius: Double,
    val minimumCelsius: Double,
    val maximumCelsius: Double,
) {
    PT100(100.0, -200.0, 850.0),
    PT500(500.0, -200.0, 850.0),
    PT1000(1000.0, -200.0, 850.0),
    CU50(50.0, -50.0, 150.0),
    CU100(100.0, -50.0, 150.0),
}

object ResistanceThermometer {
    private const val PLATINUM_A = 3.9083e-3
    private const val PLATINUM_B = -5.7750e-7
    private const val PLATINUM_C = -4.1830e-12
    private const val COPPER_ALPHA = 4.280e-3
    private const val COPPER_BETA = -9.31e-8
    private const val COPPER_GAMMA = 1.23e-9

    fun resistanceFromTemperature(
        type: ResistanceThermometerType,
        celsius: Double,
    ): ConversionResult<Double> {
        if (!celsius.isFinite()) return ConversionResult.InvalidInput("温度必须是有限数值")
        if (celsius < type.minimumCelsius || celsius > type.maximumCelsius) {
            return ConversionResult.OutOfRange(type.minimumCelsius, type.maximumCelsius)
        }

        val ratio = when (type) {
            ResistanceThermometerType.PT100,
            ResistanceThermometerType.PT500,
            ResistanceThermometerType.PT1000,
            -> if (celsius < 0.0) {
                1.0 + PLATINUM_A * celsius + PLATINUM_B * celsius * celsius +
                    PLATINUM_C * (celsius - 100.0) * celsius * celsius * celsius
            } else {
                1.0 + PLATINUM_A * celsius + PLATINUM_B * celsius * celsius
            }

            ResistanceThermometerType.CU50,
            ResistanceThermometerType.CU100,
            -> 1.0 + COPPER_ALPHA * celsius +
                COPPER_BETA * celsius * (celsius - 100.0) +
                COPPER_GAMMA * celsius * celsius * (celsius - 100.0)
        }
        return ConversionResult.Success(type.resistanceAtZeroCelsius * ratio)
    }

    fun temperatureFromResistance(
        type: ResistanceThermometerType,
        resistanceOhm: Double,
    ): ConversionResult<Double> {
        if (!resistanceOhm.isFinite()) return ConversionResult.InvalidInput("电阻必须是有限数值")
        val minimumResistance = successValue(resistanceFromTemperature(type, type.minimumCelsius))
        val maximumResistance = successValue(resistanceFromTemperature(type, type.maximumCelsius))
        if (resistanceOhm < minimumResistance || resistanceOhm > maximumResistance) {
            return ConversionResult.OutOfRange(minimumResistance, maximumResistance)
        }

        var low = type.minimumCelsius
        var high = type.maximumCelsius
        repeat(80) {
            val midpoint = (low + high) / 2.0
            val midpointResistance = successValue(resistanceFromTemperature(type, midpoint))
            if (midpointResistance < resistanceOhm) low = midpoint else high = midpoint
        }
        return ConversionResult.Success((low + high) / 2.0)
    }

    fun twoWireIndicatedTemperature(
        type: ResistanceThermometerType,
        actualCelsius: Double,
        resistancePerLeadOhm: Double,
    ): ConversionResult<Double> {
        if (!resistancePerLeadOhm.isFinite() || resistancePerLeadOhm < 0.0) {
            return ConversionResult.InvalidInput("单根引线电阻必须是非负有限数值")
        }
        val sensorResistance = when (val result = resistanceFromTemperature(type, actualCelsius)) {
            is ConversionResult.Success -> result.value
            is ConversionResult.OutOfRange -> return result
            is ConversionResult.InvalidInput -> return result
            is ConversionResult.Ambiguous -> error("RTD 正向计算不会产生歧义")
        }
        return temperatureFromResistance(type, sensorResistance + 2.0 * resistancePerLeadOhm)
    }

    fun threeWireLeadImbalance(firstLeadOhm: Double, secondLeadOhm: Double): ConversionResult<Double> {
        if (!firstLeadOhm.isFinite() || !secondLeadOhm.isFinite() || firstLeadOhm < 0.0 || secondLeadOhm < 0.0) {
            return ConversionResult.InvalidInput("引线电阻必须是非负有限数值")
        }
        return ConversionResult.Success(abs(firstLeadOhm - secondLeadOhm))
    }

    private fun successValue(result: ConversionResult<Double>): Double =
        (result as ConversionResult.Success<Double>).value
}
