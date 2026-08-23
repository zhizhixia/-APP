package cn.xzh.thermalassistant.calculation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class EngineeringConversionTest {
    @Test
    fun `differential pressure and flow percentages round trip`() {
        val flow = FlowAndLevel.flowPercentFromDifferentialPressurePercent(25.0)
        assertEquals(50.0, assertIs<ConversionResult.Success<Double>>(flow).value, 1e-12)
        val differential = FlowAndLevel.differentialPressurePercentFromFlowPercent(50.0)
        assertEquals(25.0, assertIs<ConversionResult.Success<Double>>(differential).value, 1e-12)
        assertIs<ConversionResult.OutOfRange>(FlowAndLevel.flowPercentFromDifferentialPressurePercent(-1.0))
    }

    @Test
    fun `custom gravity is used in differential level range`() {
        val result = FlowAndLevel.differentialLevelRange(
            measurementHeightMeters = 2.0,
            processDensityKilogramsPerCubicMeter = 1000.0,
            gravityMetersPerSecondSquared = 10.0,
        )
        assertEquals(20_000.0, assertIs<ConversionResult.Success<DifferentialLevelRange>>(result).value.upperRangePascal, 1e-9)
    }
    @Test
    fun `engineering value keeps full precision separate from display precision`() {
        val value = EngineeringValue(
            value = 1.234_567_89,
            dimension = PhysicalDimension.PRESSURE,
            unitSymbol = "MPa",
        )
        assertEquals("1.235", value.display(3))
        assertEquals(1.234_567_89, value.value)
        assertEquals(RangeStatus.IN_RANGE, value.rangeStatus(0.0, 2.0))
        assertEquals(RangeStatus.ABOVE_RANGE, value.rangeStatus(0.0, 1.0))
    }

    @Test
    fun `signal presets map both directions`() {
        for (preset in SignalPreset.entries) {
            val midpoint = (preset.rangeMin + preset.rangeMax) / 2.0
            val engineering = calculationSuccess(preset.toEngineeringValue(midpoint, -50.0, 150.0))
            assertEquals(50.0, engineering, absoluteTolerance = 1e-12)
            assertEquals(
                midpoint,
                calculationSuccess(preset.fromEngineeringValue(engineering, -50.0, 150.0)),
                absoluteTolerance = 1e-12,
            )
        }
    }

    @Test
    fun `custom voltage range maps bidirectionally with a reverse engineering range`() {
        val engineering = calculationSuccess(
            LinearScale.map(
                value = 1.5,
                inputMin = 0.5,
                inputMax = 2.5,
                outputMin = 200.0,
                outputMax = -200.0,
            ),
        )
        assertEquals(0.0, engineering, absoluteTolerance = 1e-12)
        assertEquals(
            1.5,
            calculationSuccess(
                LinearScale.map(
                    value = engineering,
                    inputMin = 200.0,
                    inputMax = -200.0,
                    outputMin = 0.5,
                    outputMax = 2.5,
                ),
            ),
            absoluteTolerance = 1e-12,
        )
    }

    @Test
    fun `generates calibration tables from 2 through 21 points`() {
        for (count in 2..21) {
            val points = calculationSuccess(
                SignalCalibration.table(count, 4.0, 20.0, -50.0, 150.0),
            )
            assertEquals(count, points.size)
            assertEquals(4.0, points.first().inputValue)
            assertEquals(-50.0, points.first().outputValue)
            assertEquals(20.0, points.last().inputValue)
            assertEquals(150.0, points.last().outputValue)
        }
        assertEquals(
            CalculationResult.Failure(CalculationError.INVALID_POINT_COUNT),
            SignalCalibration.table(22, 4.0, 20.0, 0.0, 100.0),
        )
    }

    @Test
    fun `converts temperature without permitting values below absolute zero`() {
        assertEquals(
            212.0,
            conversionSuccess(UnitConversion.temperature(100.0, TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)),
            absoluteTolerance = 1e-12,
        )
        assertEquals(
            0.0,
            conversionSuccess(UnitConversion.temperature(-459.67, TemperatureUnit.FAHRENHEIT, TemperatureUnit.KELVIN)),
            absoluteTolerance = 1e-9,
        )
        assertIs<ConversionResult.InvalidInput>(
            UnitConversion.temperature(-1.0, TemperatureUnit.KELVIN, TemperatureUnit.CELSIUS),
        )
    }

    @Test
    fun `converts pressure and exposes liquid column reference conditions`() {
        assertEquals(
            10.0,
            conversionSuccess(UnitConversion.pressure(1.0, PressureUnit.MEGAPASCAL, PressureUnit.BAR)),
            absoluteTolerance = 1e-12,
        )
        assertEquals(
            101_325.0 / 6_894.757_293_168,
            conversionSuccess(UnitConversion.pressure(101.325, PressureUnit.KILOPASCAL, PressureUnit.PSI)),
            absoluteTolerance = 1e-12,
        )
        assertEquals("4 °C 水柱，标准重力", PressureUnit.MILLIMETER_WATER_4C.condition)
    }

    @Test
    fun `converts volume and mass flow only with explicit positive density`() {
        val cubicMetersPerSecond = conversionSuccess(
            UnitConversion.volumetricFlow(
                3_600.0,
                VolumetricFlowUnit.CUBIC_METER_PER_HOUR,
                VolumetricFlowUnit.CUBIC_METER_PER_SECOND,
            ),
        )
        assertEquals(1.0, cubicMetersPerSecond, absoluteTolerance = 1e-12)
        assertEquals(
            1_000.0,
            conversionSuccess(FlowAndLevel.massFlowFromVolumetric(cubicMetersPerSecond, 1_000.0)),
            absoluteTolerance = 1e-12,
        )
        assertIs<ConversionResult.InvalidInput>(FlowAndLevel.massFlowFromVolumetric(1.0, 0.0))
    }

    @Test
    fun `converts actual gas flow to an explicit standard condition`() {
        val actual = GasReferenceConditions(200_000.0, 300.0, "工况绝压/绝温")
        val standard = GasReferenceConditions(101_325.0, 273.15, "0 °C、101.325 kPa(a)")
        assertEquals(
            10.0 * 200_000.0 / 101_325.0 * 273.15 / 300.0,
            conversionSuccess(FlowAndLevel.gasVolumetricFlowAtReference(10.0, actual, standard)),
            absoluteTolerance = 1e-12,
        )
        assertIs<ConversionResult.InvalidInput>(
            FlowAndLevel.gasVolumetricFlowAtReference(
                10.0,
                actual.copy(absolutePressurePascal = 0.0),
                standard,
            ),
        )
    }

    @Test
    fun `models square root location without allowing double extraction`() {
        val transmitter = conversionSuccess(
            FlowAndLevel.differentialPressureFlow(12.0, SquareRootLocation.TRANSMITTER),
        )
        assertEquals(25.0, transmitter.differentialPressurePercent, absoluteTolerance = 1e-12)
        assertEquals(50.0, requireNotNull(transmitter.flowPercent), absoluteTolerance = 1e-12)

        val dcs = conversionSuccess(FlowAndLevel.differentialPressureFlow(8.0, SquareRootLocation.DCS))
        assertEquals(25.0, dcs.differentialPressurePercent, absoluteTolerance = 1e-12)
        assertEquals(50.0, requireNotNull(dcs.flowPercent), absoluteTolerance = 1e-12)

        assertIs<ConversionResult.InvalidInput>(
            FlowAndLevel.validateSquareRootConfiguration(true, true),
        )
        assertEquals(
            kotlin.math.sqrt(0.5) * 100.0,
            conversionSuccess(FlowAndLevel.differentialPressureFlow(12.0, SquareRootLocation.NONE)).flowPercent!!,
            1e-12,
        )
    }

    @Test
    fun `calculates hydrostatic level and zero migration`() {
        val pressure = conversionSuccess(FlowAndLevel.hydrostaticPressure(10.0, 1_000.0))
        assertEquals(98_066.5, pressure, absoluteTolerance = 1e-9)
        assertEquals(
            10.0,
            conversionSuccess(FlowAndLevel.heightFromHydrostaticPressure(pressure, 1_000.0)),
            absoluteTolerance = 1e-12,
        )
        val range = conversionSuccess(
            FlowAndLevel.differentialLevelRange(
                measurementHeightMeters = 5.0,
                processDensityKilogramsPerCubicMeter = 800.0,
                negativeSideStaticPressurePascal = 60_000.0,
            ),
        )
        assertEquals(-60_000.0, range.lowerRangePascal)
        assertEquals(-20_773.4, range.upperRangePascal, absoluteTolerance = 1e-9)
        assertIs<ConversionResult.InvalidInput>(FlowAndLevel.hydrostaticPressure(-1.0, 1_000.0))
    }

    private fun <T> calculationSuccess(result: CalculationResult<T>): T =
        assertIs<CalculationResult.Success<T>>(result).value

    private fun <T> conversionSuccess(result: ConversionResult<T>): T =
        assertIs<ConversionResult.Success<T>>(result).value
}
