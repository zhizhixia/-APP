package cn.xzh.thermalassistant.diagnostic

import cn.xzh.thermalassistant.calculation.CalculationResult
import cn.xzh.thermalassistant.calculation.ConversionResult
import cn.xzh.thermalassistant.calculation.LinearScale
import cn.xzh.thermalassistant.calculation.ResistanceThermometer
import cn.xzh.thermalassistant.calculation.ResistanceThermometerType
import cn.xzh.thermalassistant.calculation.Thermocouple
import cn.xzh.thermalassistant.calculation.ThermocoupleType
import kotlin.math.abs

object TemperatureDiagnosticEngine {
    fun evaluate(snapshot: DiagnosticSessionSnapshot): DiagnosticEvaluation {
        val causes = linkedMapOf<String, CandidateCause>()
        val facts = calculateFacts(snapshot)
        val contradictions = detectContradictions(snapshot, facts)
        val missingInformation = missingInformation(snapshot)
        contradictions.forEach {
            causes["evidence-conflict"] = CandidateCause(
                "evidence-conflict",
                "实测证据相互矛盾，需要同步复测",
                CauseCategory.EVIDENCE_CONFLICT,
                CauseAssessment.CONSISTENT_WITH_SYMPTOM,
            )
        }

        addStatusCauses(snapshot, causes)
        addNamurCauseOnlyWhenConfigured(snapshot, causes)
        val checks = requiredEvidence(snapshot).mapNotNull { key ->
            if (snapshot.status(key) == EvidenceStatus.UNKNOWN) checkFor(key, snapshot.loopType) else null
        }.take(3)

        if (checks.isEmpty() && causes.isEmpty()) {
            causes["process-or-installation"] = CandidateCause(
                "process-or-installation",
                "电测证据正常，优先核对真实工艺变化与测点安装",
                CauseCategory.PROCESS,
            )
        }

        val conclusion = when {
            contradictions.isNotEmpty() -> "当前证据存在矛盾，先同步复测再定位"
            causes.isNotEmpty() -> "已根据实测证据形成候选原因，不表示概率排序"
            else -> "继续按顺序补充实测证据"
        }
        return DiagnosticEvaluation(
            conclusion = conclusion,
            candidateCauses = causes.values.toList(),
            nextChecks = checks,
            contradictions = contradictions,
            facts = facts,
            missingInformation = missingInformation,
        )
    }

    private fun calculateFacts(snapshot: DiagnosticSessionSnapshot): List<DiagnosticFact> {
        val config = snapshot.configuration
        return currentMeasurements(snapshot.measurements).mapNotNull { measurement ->
            val value = measurement.value
            when (measurement.kind) {
                MeasurementKind.RESISTANCE -> {
                    val type = config.sensorType.toRtdType() ?: config.transmitterInputType.toRtdType()
                    if (type == null || value == null) null else when (
                        val converted = ResistanceThermometer.temperatureFromResistance(type, value)
                    ) {
                        is ConversionResult.Success -> DiagnosticFact(
                            code = "rtd-temperature:${measurement.id}",
                            description = if (config.rtdWiring == RtdWiring.TWO_WIRE) {
                                "${locationLabel(measurement)}测得 ${format(value)} Ω，未扣除引线电阻时指示约 ${format(converted.value)} ℃"
                            } else {
                                "${locationLabel(measurement)}测得 ${format(value)} Ω，对应 ${format(converted.value)} ℃"
                            },
                            sourceMeasurementId = measurement.id,
                            numericValue = converted.value,
                            unit = "℃",
                        )
                        is ConversionResult.OutOfRange -> DiagnosticFact(
                            code = "rtd-out-of-range:${measurement.id}",
                            description = "${locationLabel(measurement)}电阻 ${format(value)} Ω 超出所选热电阻特性范围",
                            sourceMeasurementId = measurement.id,
                        )
                        else -> null
                    }
                }

                MeasurementKind.LEAD_RESISTANCE -> value?.takeIf(Double::isFinite)?.let {
                    DiagnosticFact(
                        code = "lead-resistance:${measurement.id}",
                        description = "${locationLabel(measurement)}引线/线对电阻为 ${format(it)} Ω",
                        sourceMeasurementId = measurement.id,
                        numericValue = it,
                        unit = "Ω",
                    )
                }

                MeasurementKind.THERMOCOUPLE_MILLIVOLT -> {
                    val type = config.sensorType.toThermocoupleType()
                        ?: config.transmitterInputType.toThermocoupleType()
                    val cold = when (config.coldJunctionMode) {
                        ColdJunctionMode.ZERO_REFERENCE -> 0.0
                        ColdJunctionMode.MANUAL_TEMPERATURE -> config.coldJunctionCelsius
                        ColdJunctionMode.INTERNAL_COMPENSATION, ColdJunctionMode.UNKNOWN -> null
                    }
                    if (type == null || value == null || cold == null) null else when (
                        val converted = Thermocouple.hotJunctionTemperature(type, value, cold)
                    ) {
                        is ConversionResult.Success -> DiagnosticFact(
                            code = "tc-temperature:${measurement.id}",
                            description = "${locationLabel(measurement)}测得 ${format(value)} mV，冷端 ${format(cold)} ℃，对应 ${format(converted.value)} ℃",
                            sourceMeasurementId = measurement.id,
                            numericValue = converted.value,
                            unit = "℃",
                        )
                        is ConversionResult.OutOfRange -> DiagnosticFact(
                            code = "tc-out-of-range:${measurement.id}",
                            description = "${locationLabel(measurement)}热电势 ${format(value)} mV 超出所选热电偶参考范围",
                            sourceMeasurementId = measurement.id,
                        )
                        is ConversionResult.Ambiguous -> DiagnosticFact(
                            code = "tc-ambiguous:${measurement.id}",
                            description = "${locationLabel(measurement)}热电势存在多个可能温度，不能选取唯一值",
                            sourceMeasurementId = measurement.id,
                        )
                        else -> null
                    }
                }

                MeasurementKind.LOOP_CURRENT -> if (measurement.location == MeasurementLocation.DCS_INPUT) {
                    signalFact(
                        measurement = measurement,
                        value = value,
                        signalMinimum = config.dcsSignalMinimum,
                        signalMaximum = config.dcsSignalMaximum,
                        rangeMinimum = config.dcsRangeMinimum,
                        rangeMaximum = config.dcsRangeMaximum,
                        unit = config.dcsEngineeringUnit,
                        codePrefix = "dcs-input",
                    )
                } else {
                    signalFact(
                        measurement = measurement,
                        value = value,
                        signalMinimum = config.transmitterSignalMinimum,
                        signalMaximum = config.transmitterSignalMaximum,
                        rangeMinimum = config.transmitterRangeMinimum,
                        rangeMaximum = config.transmitterRangeMaximum,
                        unit = config.transmitterEngineeringUnit,
                        codePrefix = "transmitter-output",
                    )
                }

                MeasurementKind.VOLTAGE -> if (measurement.location == MeasurementLocation.TRANSMITTER_OUTPUT) {
                    signalFact(
                        measurement = measurement,
                        value = value,
                        signalMinimum = config.transmitterSignalMinimum,
                        signalMaximum = config.transmitterSignalMaximum,
                        rangeMinimum = config.transmitterRangeMinimum,
                        rangeMaximum = config.transmitterRangeMaximum,
                        unit = config.transmitterEngineeringUnit,
                        codePrefix = "transmitter-output",
                    )
                } else {
                    signalFact(
                        measurement = measurement,
                        value = value,
                        signalMinimum = config.dcsSignalMinimum,
                        signalMaximum = config.dcsSignalMaximum,
                        rangeMinimum = config.dcsRangeMinimum,
                        rangeMaximum = config.dcsRangeMaximum,
                        unit = config.dcsEngineeringUnit,
                        codePrefix = "dcs-input",
                    )
                }

                MeasurementKind.TEMPERATURE -> value?.takeIf(Double::isFinite)?.let {
                    DiagnosticFact(
                        code = "temperature:${measurement.id}",
                        description = "${locationLabel(measurement)}温度为 ${format(it)} ${measurement.unit}",
                        sourceMeasurementId = measurement.id,
                        numericValue = it,
                        unit = measurement.unit,
                    )
                }

                MeasurementKind.PERCENTAGE -> value?.takeIf(Double::isFinite)?.let {
                    DiagnosticFact(
                        code = "percentage:${measurement.id}",
                        description = "${locationLabel(measurement)}为 ${format(it)} %",
                        sourceMeasurementId = measurement.id,
                        numericValue = it,
                        unit = "%",
                    )
                }

                MeasurementKind.CONTACT_STATE -> measurement.contactState?.let {
                    DiagnosticFact(
                        code = "contact:${measurement.id}",
                        description = "${locationLabel(measurement)}通断状态：${contactLabel(it)}",
                        sourceMeasurementId = measurement.id,
                    )
                }
            }
        }
    }

    private fun signalFact(
        measurement: DiagnosticMeasurement,
        value: Double?,
        signalMinimum: Double,
        signalMaximum: Double,
        rangeMinimum: Double?,
        rangeMaximum: Double?,
        unit: String,
        codePrefix: String,
    ): DiagnosticFact? {
        if (value == null || rangeMinimum == null || rangeMaximum == null) return null
        return when (val result = LinearScale.map(value, signalMinimum, signalMaximum, rangeMinimum, rangeMaximum)) {
            is CalculationResult.Success -> DiagnosticFact(
                code = "$codePrefix:${measurement.id}",
                description = "${locationLabel(measurement)}测得 ${format(value)} ${measurement.unit}，对应 ${format(result.value)} $unit",
                sourceMeasurementId = measurement.id,
                numericValue = result.value,
                unit = unit,
            )
            is CalculationResult.Failure -> null
        }
    }

    private fun currentMeasurements(measurements: List<DiagnosticMeasurement>): List<DiagnosticMeasurement> =
        measurements.groupBy { Triple(it.location, it.kind, it.locationDetail.trim()) }.values.mapNotNull { group ->
            group.lastOrNull(DiagnosticMeasurement::selected) ?: group.lastOrNull()
        }

    private fun missingInformation(snapshot: DiagnosticSessionSnapshot): List<String> {
        val config = snapshot.configuration
        val missing = mutableListOf<String>()
        when (snapshot.loopType) {
            TemperatureLoopType.RTD_DIRECT -> {
                if (config.sensorType.toRtdType() == null) missing += "热电阻分度号"
                if (config.rtdWiring == RtdWiring.UNKNOWN) missing += "RTD 接线制式"
                addRtdWiringMissingInformation(config.rtdWiring, snapshot.measurements, missing)
            }
            TemperatureLoopType.THERMOCOUPLE_DIRECT -> {
                if (config.sensorType.toThermocoupleType() == null) missing += "热电偶分度号"
                if (config.coldJunctionMode == ColdJunctionMode.UNKNOWN) missing += "冷端补偿方式"
                if (config.coldJunctionMode == ColdJunctionMode.MANUAL_TEMPERATURE && config.coldJunctionCelsius == null) {
                    missing += "冷端温度"
                }
                if (config.coldJunctionMode == ColdJunctionMode.INTERNAL_COMPENSATION &&
                    snapshot.measurements.any { it.kind == MeasurementKind.THERMOCOUPLE_MILLIVOLT }
                ) {
                    missing += "设备内部冷端温度（独立毫伏换算需要）"
                }
            }
            TemperatureLoopType.TEMPERATURE_TRANSMITTER -> {
                if (config.transmitterInputType == TemperatureSensorType.UNKNOWN) missing += "变送器输入类型"
                if (config.transmitterInputType.toRtdType() != null) {
                    if (config.rtdWiring == RtdWiring.UNKNOWN) missing += "变送器 RTD 输入接线制式"
                    addRtdWiringMissingInformation(config.rtdWiring, snapshot.measurements, missing)
                }
                if (config.transmitterInputType.toThermocoupleType() != null) {
                    if (config.coldJunctionMode == ColdJunctionMode.UNKNOWN) missing += "变送器热电偶冷端补偿方式"
                    if (config.coldJunctionMode == ColdJunctionMode.MANUAL_TEMPERATURE && config.coldJunctionCelsius == null) {
                        missing += "变送器输入冷端温度"
                    }
                    if (config.coldJunctionMode == ColdJunctionMode.INTERNAL_COMPENSATION &&
                        snapshot.measurements.any { it.kind == MeasurementKind.THERMOCOUPLE_MILLIVOLT }
                    ) {
                        missing += "变送器内部冷端温度（独立毫伏换算需要）"
                    }
                }
                if (config.transmitterRangeMinimum == null || config.transmitterRangeMaximum == null) missing += "变送器量程"
            }
            TemperatureLoopType.LOCAL_VS_DCS -> {
                if (config.dcsRangeMinimum == null || config.dcsRangeMaximum == null) missing += "DCS 量程"
            }
        }
        if (snapshot.measurements.isEmpty() && snapshot.evidence.values.all { it == EvidenceStatus.UNKNOWN }) {
            missing += "至少一项实测值或证据状态"
        }
        return missing.distinct()
    }

    private fun addRtdWiringMissingInformation(
        wiring: RtdWiring,
        measurements: List<DiagnosticMeasurement>,
        missing: MutableList<String>,
    ) {
        val resistancePoints = measurements
            .filter { it.kind == MeasurementKind.LEAD_RESISTANCE }
            .map { it.locationDetail.trim() }
            .filter(String::isNotBlank)
            .distinct()
        when (wiring) {
            RtdWiring.TWO_WIRE -> if (resistancePoints.none { "引线" in it }) {
                missing += "二线制单根引线电阻（用于估算附加温差）"
            }
            RtdWiring.THREE_WIRE -> if (resistancePoints.size < 3) {
                missing += "三线制三组线对/引线电阻（请用测量点/线号区分）"
            }
            RtdWiring.FOUR_WIRE -> if (measurements.count { it.kind == MeasurementKind.CONTACT_STATE } < 2) {
                missing += "四线制激励回路与测量回路通断状态"
            }
            RtdWiring.UNKNOWN -> Unit
        }
    }

    private fun requiredEvidence(snapshot: DiagnosticSessionSnapshot): List<EvidenceKey> {
        val loopSpecific = when (snapshot.loopType) {
            TemperatureLoopType.RTD_DIRECT -> listOf(
                EvidenceKey.SENSOR_SIGNAL,
                EvidenceKey.LEAD_RESISTANCE_BALANCE,
                EvidenceKey.INSULATION_GROUNDING,
                EvidenceKey.TERMINAL_CONNECTION,
            )
            TemperatureLoopType.THERMOCOUPLE_DIRECT -> listOf(
                EvidenceKey.SENSOR_SIGNAL,
                EvidenceKey.WIRING_POLARITY,
                EvidenceKey.COMPENSATION_CABLE,
                EvidenceKey.COLD_JUNCTION,
                EvidenceKey.INSULATION_GROUNDING,
            )
            TemperatureLoopType.TEMPERATURE_TRANSMITTER -> listOf(
                EvidenceKey.SENSOR_SIGNAL,
                EvidenceKey.LOOP_CURRENT,
                EvidenceKey.SUPPLY_VOLTAGE,
                EvidenceKey.DCS_SCALING,
                EvidenceKey.TERMINAL_CONNECTION,
            )
            TemperatureLoopType.LOCAL_VS_DCS -> listOf(
                EvidenceKey.LOOP_CURRENT,
                EvidenceKey.DCS_SCALING,
                EvidenceKey.PROCESS_REFERENCE,
                EvidenceKey.TERMINAL_CONNECTION,
            )
        }
        val symptomSpecific = when (snapshot.symptom) {
            TemperatureSymptom.INDICATION_FLUCTUATING ->
                listOf(EvidenceKey.PROCESS_REFERENCE, EvidenceKey.TERMINAL_CONNECTION)
            TemperatureSymptom.SLOW_RESPONSE ->
                listOf(EvidenceKey.RESPONSE_TIME, EvidenceKey.PROCESS_REFERENCE)
            TemperatureSymptom.LOCAL_DCS_MISMATCH ->
                listOf(EvidenceKey.LOOP_CURRENT, EvidenceKey.DCS_SCALING)
            else -> emptyList()
        }
        return (loopSpecific + symptomSpecific).distinct()
    }

    private fun addStatusCauses(
        snapshot: DiagnosticSessionSnapshot,
        causes: MutableMap<String, CandidateCause>,
    ) {
        fun add(
            code: String,
            title: String,
            category: CauseCategory,
            assessment: CauseAssessment = CauseAssessment.CONSISTENT_WITH_SYMPTOM,
        ) {
            causes.putIfAbsent(code, CandidateCause(code, title, category, assessment))
        }
        when (snapshot.status(EvidenceKey.SENSOR_SIGNAL)) {
            EvidenceStatus.NORMAL -> add("sensor-fault", "传感器开路、短路或信号特性异常", CauseCategory.SENSOR, CauseAssessment.RULED_OUT)
            EvidenceStatus.OPEN -> add("sensor-open", "传感器或输入线路开路", CauseCategory.SENSOR)
            EvidenceStatus.SHORT -> add("sensor-short", "传感器或输入线路短路", CauseCategory.SENSOR)
            EvidenceStatus.HIGH -> add("sensor-high", "传感器信号对应温度偏高", CauseCategory.SENSOR)
            EvidenceStatus.LOW -> add("sensor-low", "传感器信号对应温度偏低", CauseCategory.SENSOR)
            EvidenceStatus.UNSTABLE -> add("sensor-unstable", "传感器信号或接线不稳定", CauseCategory.WIRING)
            EvidenceStatus.MISMATCH -> add("sensor-mismatch", "传感器分度号或输入类型不一致", CauseCategory.SENSOR)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.LOOP_CURRENT)) {
            EvidenceStatus.NORMAL -> add("loop-output-fault", "变送器输出或回路供电异常", CauseCategory.TRANSMITTER, CauseAssessment.RULED_OUT)
            EvidenceStatus.OPEN, EvidenceStatus.LOW -> add("loop-low", "回路开路、供电不足或变送器低输出", CauseCategory.TRANSMITTER)
            EvidenceStatus.SHORT, EvidenceStatus.HIGH -> add("loop-high", "回路短路或变送器高输出", CauseCategory.TRANSMITTER)
            EvidenceStatus.UNSTABLE -> add("loop-unstable", "回路电流不稳定", CauseCategory.WIRING)
            EvidenceStatus.MISMATCH -> add("loop-mismatch", "回路电流与输入侧不一致", CauseCategory.TRANSMITTER)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.DCS_SCALING)) {
            EvidenceStatus.NORMAL -> add("dcs-scaling-fault", "DCS 量程、单位或开方设置错误", CauseCategory.DCS_CONFIGURATION, CauseAssessment.RULED_OUT)
            EvidenceStatus.MISMATCH, EvidenceStatus.HIGH, EvidenceStatus.LOW ->
                add("dcs-scaling", "DCS 量程、单位或开方设置不一致", CauseCategory.DCS_CONFIGURATION)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.WIRING_POLARITY)) {
            EvidenceStatus.MISMATCH -> add("polarity", "热电偶极性接反", CauseCategory.WIRING)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.COMPENSATION_CABLE)) {
            EvidenceStatus.MISMATCH -> add("cable-type", "补偿导线类型或极性不匹配", CauseCategory.WIRING)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.COLD_JUNCTION)) {
            EvidenceStatus.MISMATCH, EvidenceStatus.HIGH, EvidenceStatus.LOW ->
                add("cold-junction", "冷端测量或补偿配置异常", CauseCategory.DCS_CONFIGURATION)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.LEAD_RESISTANCE_BALANCE)) {
            EvidenceStatus.MISMATCH, EvidenceStatus.HIGH ->
                add("lead-imbalance", "三线制引线电阻不平衡或二线制线阻偏大", CauseCategory.WIRING)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.INSULATION_GROUNDING)) {
            EvidenceStatus.LOW, EvidenceStatus.MISMATCH, EvidenceStatus.UNSTABLE ->
                add("insulation", "绝缘下降、多点接地或干扰", CauseCategory.WIRING)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.SUPPLY_VOLTAGE)) {
            EvidenceStatus.LOW, EvidenceStatus.UNSTABLE ->
                add("supply", "变送器供电或回路负载异常", CauseCategory.TRANSMITTER)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.TERMINAL_CONNECTION)) {
            EvidenceStatus.OPEN, EvidenceStatus.MISMATCH, EvidenceStatus.UNSTABLE ->
                add("terminal", "端子松动、氧化或接触不良", CauseCategory.WIRING)
            else -> Unit
        }
        if (snapshot.symptom == TemperatureSymptom.SLOW_RESPONSE &&
            snapshot.status(EvidenceKey.RESPONSE_TIME) != EvidenceStatus.NORMAL
        ) {
            add("slow-installation", "保护套管、插深、导热接触或工艺滞后", CauseCategory.INSTALLATION)
        }
        if (snapshot.status(EvidenceKey.PROCESS_REFERENCE) == EvidenceStatus.MISMATCH) {
            add("process-reference", "就地参考与被测介质并非同一位置或同一时刻", CauseCategory.PROCESS)
        }
    }

    private fun addNamurCauseOnlyWhenConfigured(
        snapshot: DiagnosticSessionSnapshot,
        causes: MutableMap<String, CandidateCause>,
    ) {
        val current = effectiveLoopCurrent(snapshot) ?: return
        if (snapshot.namurNe43Enabled != true || !current.isFinite()) return
        if (current < 3.6 || current > 21.0) {
            causes["namur-ne43"] = CandidateCause(
                "namur-ne43",
                "设备已配置 NAMUR NE 43，当前电流处于故障报警区",
                CauseCategory.TRANSMITTER,
            )
        }
    }

    private fun detectContradictions(
        snapshot: DiagnosticSessionSnapshot,
        facts: List<DiagnosticFact>,
    ): List<EvidenceContradiction> {
        val conflicts = mutableListOf<EvidenceContradiction>()
        if (snapshot.status(EvidenceKey.SENSOR_SIGNAL) == EvidenceStatus.OPEN &&
            snapshot.status(EvidenceKey.TERMINAL_CONNECTION) == EvidenceStatus.SHORT
        ) {
            conflicts += EvidenceContradiction("open-and-short", "同一段线路同时记录为开路和短路")
        }
        if (snapshot.status(EvidenceKey.LOOP_CURRENT) == EvidenceStatus.NORMAL &&
            effectiveLoopCurrent(snapshot)?.let { it < 3.6 || it > 21.0 } == true
        ) {
            conflicts += EvidenceContradiction("current-status", "回路电流状态为正常，但数值超出 3.6–21.0 mA")
        }
        val temperatureFacts = facts.filter { it.unit == "℃" && it.numericValue != null }
        if (temperatureFacts.size >= 2) {
            val lowest = temperatureFacts.minBy { it.numericValue!! }
            val highest = temperatureFacts.maxBy { it.numericValue!! }
            val span = abs((snapshot.configuration.dcsRangeMaximum ?: 0.0) - (snapshot.configuration.dcsRangeMinimum ?: 0.0))
            val tolerance = maxOf(2.0, span * 0.01)
            if (highest.numericValue!! - lowest.numericValue!! > tolerance) {
                conflicts += EvidenceContradiction(
                    "temperature-chain-mismatch",
                    "同一会话的链路温度不一致：${lowest.description}；${highest.description}",
                )
            }
        }
        return conflicts
    }

    private fun effectiveLoopCurrent(snapshot: DiagnosticSessionSnapshot): Double? =
        currentMeasurements(snapshot.measurements)
            .lastOrNull { it.kind == MeasurementKind.LOOP_CURRENT }
            ?.value ?: snapshot.loopCurrentMilliamp

    private fun TemperatureSensorType.toRtdType(): ResistanceThermometerType? = when (this) {
        TemperatureSensorType.PT100 -> ResistanceThermometerType.PT100
        TemperatureSensorType.PT500 -> ResistanceThermometerType.PT500
        TemperatureSensorType.PT1000 -> ResistanceThermometerType.PT1000
        TemperatureSensorType.CU50 -> ResistanceThermometerType.CU50
        TemperatureSensorType.CU100 -> ResistanceThermometerType.CU100
        else -> null
    }

    private fun TemperatureSensorType.toThermocoupleType(): ThermocoupleType? = when (this) {
        TemperatureSensorType.TC_B -> ThermocoupleType.B
        TemperatureSensorType.TC_E -> ThermocoupleType.E
        TemperatureSensorType.TC_J -> ThermocoupleType.J
        TemperatureSensorType.TC_K -> ThermocoupleType.K
        TemperatureSensorType.TC_N -> ThermocoupleType.N
        TemperatureSensorType.TC_R -> ThermocoupleType.R
        TemperatureSensorType.TC_S -> ThermocoupleType.S
        TemperatureSensorType.TC_T -> ThermocoupleType.T
        else -> null
    }

    private fun locationLabel(measurement: DiagnosticMeasurement): String {
        val base = when (measurement.location) {
        MeasurementLocation.SENSOR_TERMINAL -> "传感器端"
        MeasurementLocation.JUNCTION_BOX -> "接线盒"
        MeasurementLocation.TRANSMITTER_INPUT -> "变送器输入"
        MeasurementLocation.TRANSMITTER_OUTPUT -> "变送器输出"
        MeasurementLocation.DCS_INPUT -> "DCS 输入端"
        MeasurementLocation.LOCAL_DISPLAY -> "就地显示"
        MeasurementLocation.PROCESS_REFERENCE -> "工艺参考"
        MeasurementLocation.CUSTOM -> "自定义位置"
        }
        return if (measurement.locationDetail.isBlank()) base else "$base（${measurement.locationDetail.trim()}）"
    }

    private fun contactLabel(state: ContactState): String = when (state) {
        ContactState.OPEN -> "断开"
        ContactState.CLOSED -> "导通"
        ContactState.INTERMITTENT -> "间歇"
        ContactState.UNKNOWN -> "未知"
    }

    private fun format(value: Double): String = "%.4f".format(java.util.Locale.ROOT, value).trimEnd('0').trimEnd('.')

    private fun checkFor(key: EvidenceKey, loopType: TemperatureLoopType): DiagnosticCheck = when (key) {
        EvidenceKey.SENSOR_SIGNAL -> when (loopType) {
            TemperatureLoopType.THERMOCOUPLE_DIRECT ->
                DiagnosticCheck(key, CheckActionType.MEASURE_THERMOCOUPLE_MILLIVOLT, "在输入端测量热电偶毫伏信号并记录极性", "使用合适量程，避免表笔造成端子短接")
            TemperatureLoopType.RTD_DIRECT ->
                DiagnosticCheck(key, CheckActionType.MEASURE_SENSOR_RESISTANCE_DEENERGIZED, "隔离测量回路后测量热电阻及引线电阻", "确认回路已断电并与输入卡隔离后再测电阻")
            TemperatureLoopType.TEMPERATURE_TRANSMITTER, TemperatureLoopType.LOCAL_VS_DCS ->
                DiagnosticCheck(key, CheckActionType.MEASURE_SENSOR_SIGNAL_AS_CONFIGURED, "先核对输入分度号，再按配置以电阻或毫伏方式测量传感器信号", "与输入端隔离并选择正确表计量程后测量")
        }
        EvidenceKey.LOOP_CURRENT -> DiagnosticCheck(key, CheckActionType.MEASURE_LOOP_CURRENT, "在批准的测试点测量 4–20 mA 回路电流", "遵守现场工作票和测试端子操作规程")
        EvidenceKey.SUPPLY_VOLTAGE -> DiagnosticCheck(key, CheckActionType.MEASURE_SUPPLY_VOLTAGE, "测量变送器端子电压并核对允许负载", "使用合适电压量程，不跨接或旁路保护回路")
        EvidenceKey.DCS_SCALING -> DiagnosticCheck(key, CheckActionType.VERIFY_DCS_CONFIGURATION, "核对 DCS 上下限、单位、输入类型和开方位置", "只读核对配置，不在线修改控制逻辑")
        EvidenceKey.WIRING_POLARITY, EvidenceKey.COMPENSATION_CABLE -> DiagnosticCheck(key, CheckActionType.VERIFY_POLARITY_AND_CABLE_TYPE, "核对分度号、补偿导线类型及全链路极性", "按端子图逐段核对，避免带电拆线")
        EvidenceKey.COLD_JUNCTION -> DiagnosticCheck(key, CheckActionType.VERIFY_COLD_JUNCTION, "核对冷端温度测量位置与补偿设置", "记录环境和端子温度，不用手持加热判断")
        EvidenceKey.LEAD_RESISTANCE_BALANCE -> DiagnosticCheck(key, CheckActionType.COMPARE_LEAD_RESISTANCE, "比较三线制各引线电阻或估算二线制总线阻", "隔离并断电后测量，记录每根引线")
        EvidenceKey.INSULATION_GROUNDING -> DiagnosticCheck(key, CheckActionType.CHECK_INSULATION_AND_GROUNDING, "检查绝缘、屏蔽层接地和可能的多点接地", "绝缘测试前确认电子设备已隔离且测试电压适用")
        EvidenceKey.PROCESS_REFERENCE -> DiagnosticCheck(key, CheckActionType.COMPARE_PROCESS_REFERENCE, "同一时刻比较可靠就地参考与工艺状态", "确认参考点位置和响应时间可比")
        EvidenceKey.RESPONSE_TIME -> DiagnosticCheck(key, CheckActionType.PERFORM_SAFE_RESPONSE_TEST, "在批准条件下记录测点对已知工艺变化的响应时间", "不人为扰动运行设备，不绕过联锁或保护")
        EvidenceKey.TERMINAL_CONNECTION -> DiagnosticCheck(key, CheckActionType.INSPECT_TERMINAL_CONNECTION, "检查端子紧固、氧化、进水和振动影响", "按现场规程隔离后操作，不带电紧固端子")
    }
}
