package cn.xzh.thermalassistant.diagnostic

object TemperatureDiagnosticEngine {
    fun evaluate(snapshot: DiagnosticSessionSnapshot): DiagnosticEvaluation {
        val causes = linkedMapOf<String, CandidateCause>()
        val contradictions = detectContradictions(snapshot)
        contradictions.forEach {
            causes["evidence-conflict"] = CandidateCause(
                "evidence-conflict",
                "实测证据相互矛盾，需要同步复测",
                CauseCategory.EVIDENCE_CONFLICT,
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
        return DiagnosticEvaluation(conclusion, causes.values.toList(), checks, contradictions)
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
        fun add(code: String, title: String, category: CauseCategory) {
            causes.putIfAbsent(code, CandidateCause(code, title, category))
        }
        when (snapshot.status(EvidenceKey.SENSOR_SIGNAL)) {
            EvidenceStatus.OPEN -> add("sensor-open", "传感器或输入线路开路", CauseCategory.SENSOR)
            EvidenceStatus.SHORT -> add("sensor-short", "传感器或输入线路短路", CauseCategory.SENSOR)
            EvidenceStatus.HIGH -> add("sensor-high", "传感器信号对应温度偏高", CauseCategory.SENSOR)
            EvidenceStatus.LOW -> add("sensor-low", "传感器信号对应温度偏低", CauseCategory.SENSOR)
            EvidenceStatus.UNSTABLE -> add("sensor-unstable", "传感器信号或接线不稳定", CauseCategory.WIRING)
            EvidenceStatus.MISMATCH -> add("sensor-mismatch", "传感器分度号或输入类型不一致", CauseCategory.SENSOR)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.LOOP_CURRENT)) {
            EvidenceStatus.OPEN, EvidenceStatus.LOW -> add("loop-low", "回路开路、供电不足或变送器低输出", CauseCategory.TRANSMITTER)
            EvidenceStatus.SHORT, EvidenceStatus.HIGH -> add("loop-high", "回路短路或变送器高输出", CauseCategory.TRANSMITTER)
            EvidenceStatus.UNSTABLE -> add("loop-unstable", "回路电流不稳定", CauseCategory.WIRING)
            EvidenceStatus.MISMATCH -> add("loop-mismatch", "回路电流与输入侧不一致", CauseCategory.TRANSMITTER)
            else -> Unit
        }
        when (snapshot.status(EvidenceKey.DCS_SCALING)) {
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
        val current = snapshot.loopCurrentMilliamp ?: return
        if (snapshot.namurNe43Enabled != true || !current.isFinite()) return
        if (current < 3.6 || current > 21.0) {
            causes["namur-ne43"] = CandidateCause(
                "namur-ne43",
                "设备已配置 NAMUR NE 43，当前电流处于故障报警区",
                CauseCategory.TRANSMITTER,
            )
        }
    }

    private fun detectContradictions(snapshot: DiagnosticSessionSnapshot): List<EvidenceContradiction> {
        val conflicts = mutableListOf<EvidenceContradiction>()
        if (snapshot.status(EvidenceKey.SENSOR_SIGNAL) == EvidenceStatus.OPEN &&
            snapshot.status(EvidenceKey.TERMINAL_CONNECTION) == EvidenceStatus.SHORT
        ) {
            conflicts += EvidenceContradiction("open-and-short", "同一段线路同时记录为开路和短路")
        }
        if (snapshot.status(EvidenceKey.LOOP_CURRENT) == EvidenceStatus.NORMAL &&
            snapshot.loopCurrentMilliamp?.let { it < 3.6 || it > 21.0 } == true
        ) {
            conflicts += EvidenceContradiction("current-status", "回路电流状态为正常，但数值超出 3.6–21.0 mA")
        }
        return conflicts
    }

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
