package cn.xzh.thermalassistant.diagnostic

import cn.xzh.thermalassistant.calculation.CalculationResult
import cn.xzh.thermalassistant.calculation.SignalConversion
import kotlin.math.abs

data class TransmitterDiagnosticInput(
    val rangeMin: Double,
    val rangeMax: Double,
    val measuredMilliamp: Double,
    val dcsValue: Double,
    val tolerancePercentOfSpan: Double = 1.0,
)

enum class DiagnosticClassification {
    MATCH,
    DCS_SCALING_MISMATCH,
    SIGNAL_OUT_OF_RANGE,
    INVALID_INPUT,
}

data class TransmitterDiagnosticResult(
    val classification: DiagnosticClassification,
    val expectedProcessValue: Double?,
    val deviation: Double?,
    val summary: String,
    val candidateCauses: List<String>,
    val nextSteps: List<String>,
)

object TransmitterDiagnostic {
    private const val LOWER_DIAGNOSTIC_LIMIT_MILLIAMP = 3.6
    private const val UPPER_DIAGNOSTIC_LIMIT_MILLIAMP = 21.0

    fun evaluate(input: TransmitterDiagnosticInput): TransmitterDiagnosticResult {
        if (!listOf(
                input.rangeMin,
                input.rangeMax,
                input.measuredMilliamp,
                input.dcsValue,
                input.tolerancePercentOfSpan,
            ).all(Double::isFinite) ||
            input.rangeMin == input.rangeMax ||
            input.tolerancePercentOfSpan < 0.0
        ) {
            return invalidResult()
        }

        val expected = when (
            val conversion = SignalConversion.processValueFromMilliamp(
                input.measuredMilliamp,
                input.rangeMin,
                input.rangeMax,
            )
        ) {
            is CalculationResult.Success -> conversion.value
            is CalculationResult.Failure -> return invalidResult()
        }
        val deviation = input.dcsValue - expected

        if (input.measuredMilliamp < LOWER_DIAGNOSTIC_LIMIT_MILLIAMP ||
            input.measuredMilliamp > UPPER_DIAGNOSTIC_LIMIT_MILLIAMP
        ) {
            return TransmitterDiagnosticResult(
                classification = DiagnosticClassification.SIGNAL_OUT_OF_RANGE,
                expectedProcessValue = expected,
                deviation = deviation,
                summary = "回路电流超出 3.6–21.0 mA 诊断范围",
                candidateCauses = listOf("回路开路或短路", "变送器故障报警", "供电或负载异常"),
                nextSteps = listOf("核对变送器状态与端子电压", "分段测量回路电流并检查接线"),
            )
        }

        val allowedDeviation = abs(input.rangeMax - input.rangeMin) * input.tolerancePercentOfSpan / 100.0
        if (abs(deviation) > allowedDeviation) {
            return TransmitterDiagnosticResult(
                classification = DiagnosticClassification.DCS_SCALING_MISMATCH,
                expectedProcessValue = expected,
                deviation = deviation,
                summary = "实测电流与 DCS 示值不一致",
                candidateCauses = listOf("DCS 量程或开方设置不一致", "模拟量输入通道偏差", "测量位置不同步"),
                nextSteps = listOf("核对变送器与 DCS 的上下限和单位", "在同一时刻复测电流与 DCS 示值"),
            )
        }

        return TransmitterDiagnosticResult(
            classification = DiagnosticClassification.MATCH,
            expectedProcessValue = expected,
            deviation = deviation,
            summary = "实测电流与 DCS 示值在允许偏差内一致",
            candidateCauses = emptyList(),
            nextSteps = listOf("若现场温度仍异常，继续检查传感器输入侧与工艺实际状态"),
        )
    }

    private fun invalidResult() = TransmitterDiagnosticResult(
        classification = DiagnosticClassification.INVALID_INPUT,
        expectedProcessValue = null,
        deviation = null,
        summary = "输入无效：量程上下限不能相同，数值必须有限，容差不能为负",
        candidateCauses = emptyList(),
        nextSteps = listOf("修正输入后重新计算"),
    )
}
