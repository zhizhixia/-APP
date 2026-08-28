package cn.xzh.thermalassistant

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import cn.xzh.thermalassistant.diagnostic.EvidenceKey
import cn.xzh.thermalassistant.diagnostic.EvidenceStatus
import cn.xzh.thermalassistant.diagnostic.ColdJunctionMode
import cn.xzh.thermalassistant.diagnostic.CauseAssessment
import cn.xzh.thermalassistant.diagnostic.ContactState
import cn.xzh.thermalassistant.diagnostic.InstrumentSignalType
import cn.xzh.thermalassistant.diagnostic.LoopConfiguration
import cn.xzh.thermalassistant.diagnostic.MeasurementKind
import cn.xzh.thermalassistant.diagnostic.MeasurementLocation
import cn.xzh.thermalassistant.diagnostic.RtdWiring
import cn.xzh.thermalassistant.diagnostic.SignalProcessing
import cn.xzh.thermalassistant.diagnostic.TemperatureLoopType
import cn.xzh.thermalassistant.diagnostic.TemperatureSensorType
import cn.xzh.thermalassistant.diagnostic.TemperatureSymptom

enum class DiagnosticUiStep {
    OBJECT,
    SYMPTOM,
    CONFIGURATION,
    EVIDENCE,
    MEASUREMENTS,
    REVIEW,
}

@Composable
private fun DiagnosticStepPicker(step: DiagnosticUiStep, onSelect: (DiagnosticUiStep) -> Unit) {
    FieldSection("诊断步骤", "按对象、现象、配置、证据、实测和复核顺序填写。", Modifier.testTag("diagnostic_step_picker")) {
        DiagnosticUiStep.entries.forEach { candidate ->
            TextChoice(
                label = "${candidate.ordinal + 1}. ${diagnosticStepLabel(candidate)}",
                selected = candidate == step,
                tag = "diagnostic_step_${candidate.name}",
                onClick = { onSelect(candidate) },
            )
        }
    }
}

@Composable
private fun DiagnosticStepNavigation(
    step: DiagnosticUiStep,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (step.ordinal > 0) {
            OutlinedButton(onClick = onPrevious, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("diagnostic_previous")) { Text("上一步") }
        }
        if (step.ordinal < DiagnosticUiStep.entries.lastIndex) {
            Button(onClick = onNext, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("diagnostic_next")) { Text("下一步") }
        }
    }
}

private fun diagnosticStepLabel(step: DiagnosticUiStep): String = when (step) {
    DiagnosticUiStep.OBJECT -> "对象"
    DiagnosticUiStep.SYMPTOM -> "现象"
    DiagnosticUiStep.CONFIGURATION -> "配置"
    DiagnosticUiStep.EVIDENCE -> "证据"
    DiagnosticUiStep.MEASUREMENTS -> "实测"
    DiagnosticUiStep.REVIEW -> "复核"
}

@Composable
fun DiagnosticScreen(nav: NavController, model: MainViewModel) {
    val form by model.form.collectAsState()
    val wizard by model.wizard.collectAsState()
    val evidenceKeys = evidenceFor(wizard.loopType, wizard.symptom)
    var measurementKindName by rememberSaveable { mutableStateOf(defaultMeasurementKind(wizard.loopType).name) }
    var measurementLocationName by rememberSaveable { mutableStateOf(defaultMeasurementLocation(wizard.loopType).name) }
    var measurementLocationDetail by rememberSaveable { mutableStateOf("") }
    var measurementValue by rememberSaveable { mutableStateOf("") }
    var measurementUnit by rememberSaveable { mutableStateOf(defaultMeasurementUnit(defaultMeasurementKind(wizard.loopType))) }
    var contactStateName by rememberSaveable { mutableStateOf(ContactState.UNKNOWN.name) }
    var measurementNote by rememberSaveable { mutableStateOf("") }
    var evidenceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    var uiStepName by rememberSaveable { mutableStateOf(DiagnosticUiStep.OBJECT.name) }
    val uiStep = DiagnosticUiStep.valueOf(uiStepName)
    LaunchedEffect(wizard.loopType) {
        val kind = defaultMeasurementKind(wizard.loopType)
        measurementKindName = kind.name
        measurementLocationName = defaultMeasurementLocation(wizard.loopType).name
        measurementUnit = defaultMeasurementUnit(kind)
    }
    AppScaffold("温度测点排查", nav) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("diagnostic_list"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { DiagnosticStepPicker(uiStep) { uiStepName = it.name } }
            if (wizard.prefillSummary.isNotBlank()) {
                item {
                    Text(
                        "已从换算器带入：${wizard.prefillSummary}",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("diagnostic_prefill"),
                    )
                }
            }
            if (uiStep == DiagnosticUiStep.OBJECT) {
            item { StepHeader(1, 5, "选择回路结构", "先确认信号链路，后续输入会随回路类型调整。") }
            items(TemperatureLoopType.entries) { type ->
                TextChoice(loopLabel(type), wizard.loopType == type, "loop_${type.name}") { model.setLoopType(type) }
            }
            }
            if (uiStep == DiagnosticUiStep.SYMPTOM) {
            item { StepHeader(2, 5, "选择主要异常", "选择最接近现场表现的一项。") }
            items(TemperatureSymptom.entries) { symptom ->
                TextChoice(symptomLabel(symptom), wizard.symptom == symptom, "symptom_${symptom.name}") {
                    model.setSymptom(symptom)
                }
            }
            }
            if (uiStep == DiagnosticUiStep.CONFIGURATION) {
            item { StepHeader(3, 5, "填写回路配置", "不知道的配置可保留未知，不影响继续排查。") }
            item {
                FieldSection("设备与量程输入", "仅填写现场已确认的信息。") {
                    DiagnosticConfigurationEditor(wizard.configuration, wizard.loopType, form, model)
                }
            }
            item {
                FieldSection("关联换算器", "打开换算器往返不会丢失当前草稿。") {
                    diagnosticCalculatorIds(wizard).forEach { toolId ->
                        OutlinedButton(
                            onClick = { nav.navigate(Routes.tool(toolId)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_${toolId}_calculator"),
                        ) { Text("打开${tools.firstOrNull { it.id == toolId }?.title ?: "换算器"}") }
                    }
                }
            }
            if (wizard.loopType == TemperatureLoopType.TEMPERATURE_TRANSMITTER ||
                wizard.loopType == TemperatureLoopType.LOCAL_VS_DCS
            ) {
                item {
                    FieldSection("快速链路一致性输入", "对比变送器输出与 DCS 示值。") {
                        NumberField(
                            "实测输出信号（${instrumentSignalUnit(wizard.configuration)}）",
                            form.measuredMilliamp,
                            "measured_ma",
                        ) { model.updateForm { s -> s.copy(measuredMilliamp = it) } }
                        NumberField("DCS 示值", form.dcsValue, "dcs_value") { model.updateForm { s -> s.copy(dcsValue = it) } }
                    }
                }
            }
            if (wizard.loopType == TemperatureLoopType.TEMPERATURE_TRANSMITTER || wizard.loopType == TemperatureLoopType.LOCAL_VS_DCS) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("设备明确采用 NAMUR NE 43")
                        Checkbox(
                            checked = wizard.namurNe43Enabled,
                            onCheckedChange = model::setNamurEnabled,
                            modifier = Modifier.testTag("namur_enabled"),
                        )
                    }
                }
            }
            }
            if (uiStep == DiagnosticUiStep.MEASUREMENTS) {
            item { StepHeader(5, 6, "添加带位置的实测值", "每次测量都记录位置，可连续添加多次。") }
            item {
                FieldSection("本次实测输入") { MeasurementEditor(
                    kind = MeasurementKind.valueOf(measurementKindName),
                    location = MeasurementLocation.valueOf(measurementLocationName),
                    value = measurementValue,
                    unit = measurementUnit,
                    locationDetail = measurementLocationDetail,
                    contactState = ContactState.valueOf(contactStateName),
                    note = measurementNote,
                     onKindSelect = { selected ->
                         measurementKindName = selected.name
                         measurementUnit = defaultMeasurementUnit(selected)
                     },
                     onLocationSelect = { selected -> measurementLocationName = selected.name },
                    onValueChange = { measurementValue = it },
                    onLocationDetailChange = { measurementLocationDetail = it },
                     onContactSelect = { selected -> contactStateName = selected.name },
                    onNoteChange = { measurementNote = it },
                    onAdd = {
                        if (model.addMeasurement(
                                kind = MeasurementKind.valueOf(measurementKindName),
                                location = MeasurementLocation.valueOf(measurementLocationName),
                                value = measurementValue.toDiagnosticNumber(),
                                unit = measurementUnit,
                                locationDetail = measurementLocationDetail,
                                contactState = ContactState.valueOf(contactStateName),
                                note = measurementNote,
                            )
                        ) {
                            measurementValue = ""
                            measurementNote = ""
                        }
                    },
                ) }
            }
            items(wizard.measurements, key = { it.id }) { measurement ->
                Card(modifier = Modifier.fillMaxWidth().testTag("measurement_row")) {
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "${if (measurement.selected) "当前值｜" else "历史值｜"}${measurementKindLabel(measurement.kind)}｜${measurementLocationLabel(measurement.location)}" +
                                (measurement.locationDetail.takeIf(String::isNotBlank)?.let { "（$it）" } ?: ""),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (measurement.kind == MeasurementKind.CONTACT_STATE) contactStateLabel(measurement.contactState)
                            else "${measurement.value?.format(4) ?: "—"} ${measurement.unit}",
                        )
                        if (measurement.note.isNotBlank()) Text("备注：${measurement.note}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!measurement.selected) OutlinedButton(onClick = { model.selectMeasurement(measurement.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("设为当前") }
                            OutlinedButton(onClick = { model.deleteMeasurement(measurement.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("删除") }
                        }
                    }
                }
            }
            }
            if (uiStep == DiagnosticUiStep.EVIDENCE) {
            item { StepHeader(4, 6, "录入已知证据", "未知项可保留未知并继续生成建议。") }
            items(evidenceKeys) { key ->
                val status = wizard.evidence[key] ?: EvidenceStatus.UNKNOWN
                FieldChoiceButton(
                    evidenceLabel(key),
                    statusLabel(status),
                    "evidence_${key.name}",
                ) { evidenceDialog = key.name }
            }
            }
            if (uiStep == DiagnosticUiStep.REVIEW) {
            item { StepHeader(6, 6, "复核并生成结果", "信息不足时只显示缺少信息，不输出确定性结论。") }
            form.error?.let { error ->
                item { Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("form_error")) }
            }
            item {
                FieldSection("生成结果", "将当前配置、实测值和证据汇总为分层建议。") {
                    Button(
                        onClick = { if (model.analyze()) nav.navigate(Routes.RESULT) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("analyze"),
                    ) { Text("生成分层排查建议") }
                }
            }
            }
            item {
                DiagnosticStepNavigation(
                    step = uiStep,
                    onPrevious = { uiStepName = DiagnosticUiStep.entries[uiStep.ordinal - 1].name },
                    onNext = { uiStepName = DiagnosticUiStep.entries[uiStep.ordinal + 1].name },
                )
            }
        }
    }
    evidenceDialog?.let { keyName ->
        val key = EvidenceKey.valueOf(keyName)
        val selected = wizard.evidence[key] ?: EvidenceStatus.UNKNOWN
        FieldChoiceDialog(
            title = "选择${evidenceLabel(key)}状态",
            choices = EvidenceStatus.entries.map { FieldChoice(it, statusLabel(it), "evidence_${key.name}_${it.name}") },
            selected = selected,
            onSelect = { status -> model.setEvidence(key, status); evidenceDialog = null },
            onDismiss = { evidenceDialog = null },
        )
    }
}

@Composable
private fun DiagnosticConfigurationEditor(
    configuration: LoopConfiguration,
    loopType: TemperatureLoopType,
    form: DiagnosticFormState,
    model: MainViewModel,
) {
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = configuration.pointName,
            onValueChange = { value -> model.updateConfiguration { it.copy(pointName = value) } },
            label = { Text("测点名称（可选）") },
            modifier = Modifier.fillMaxWidth().testTag("point_name"),
        )
        OutlinedTextField(
            value = configuration.deviceName,
            onValueChange = { value -> model.updateConfiguration { it.copy(deviceName = value) } },
            label = { Text("设备名称（可选）") },
            modifier = Modifier.fillMaxWidth().testTag("device_name"),
        )
        when (loopType) {
            TemperatureLoopType.RTD_DIRECT -> {
                FieldChoiceButton("热电阻分度号", sensorLabel(configuration.sensorType), "rtd_sensor_type") { choiceDialog = "rtd_sensor" }
                FieldChoiceButton("接线制式", rtdWiringLabel(configuration.rtdWiring), "rtd_wiring") { choiceDialog = "rtd_wiring" }
            }
            TemperatureLoopType.THERMOCOUPLE_DIRECT -> {
                FieldChoiceButton("热电偶分度号", sensorLabel(configuration.sensorType), "tc_sensor_type") { choiceDialog = "tc_sensor" }
                FieldChoiceButton("冷端处理", coldJunctionLabel(configuration.coldJunctionMode), "tc_cold_junction_mode") { choiceDialog = "cold_junction" }
                if (configuration.coldJunctionMode == ColdJunctionMode.MANUAL_TEMPERATURE) {
                    NumberField("冷端温度（℃）", configuration.coldJunctionCelsius?.toString().orEmpty(), "cold_junction") { value ->
                        model.updateConfiguration { it.copy(coldJunctionCelsius = value.toDiagnosticNumber()) }
                    }
                }
            }
            TemperatureLoopType.TEMPERATURE_TRANSMITTER, TemperatureLoopType.LOCAL_VS_DCS -> {
                FieldChoiceButton("变送器输入类型", sensorLabel(configuration.transmitterInputType), "transmitter_input_type") { choiceDialog = "transmitter_input" }
                if (configuration.transmitterInputType in RTD_SENSOR_TYPES) {
                    FieldChoiceButton("输入 RTD 接线", rtdWiringLabel(configuration.rtdWiring), "transmitter_rtd_wiring") { choiceDialog = "rtd_wiring" }
                }
                if (configuration.transmitterInputType in TC_SENSOR_TYPES) {
                    FieldChoiceButton("输入冷端处理", coldJunctionLabel(configuration.coldJunctionMode), "transmitter_cold_junction_mode") { choiceDialog = "cold_junction" }
                    if (configuration.coldJunctionMode == ColdJunctionMode.MANUAL_TEMPERATURE) {
                        NumberField("输入冷端温度（℃）", configuration.coldJunctionCelsius?.toString().orEmpty(), "tx_cold_junction") { value ->
                            model.updateConfiguration { it.copy(coldJunctionCelsius = value.toDiagnosticNumber()) }
                        }
                    }
                }
                FieldChoiceButton("变送器输出信号", signalTypeLabel(configuration.transmitterOutputSignal), "transmitter_output_signal") { choiceDialog = "transmitter_output" }
                if (configuration.transmitterOutputSignal == InstrumentSignalType.CUSTOM) {
                    NumberField("输出信号下限", configuration.transmitterSignalMinimum.toString(), "tx_signal_min") { value ->
                        value.toDiagnosticNumber()?.let { parsed -> model.updateConfiguration { it.copy(transmitterSignalMinimum = parsed) } }
                    }
                    NumberField("输出信号上限", configuration.transmitterSignalMaximum.toString(), "tx_signal_max") { value ->
                        value.toDiagnosticNumber()?.let { parsed -> model.updateConfiguration { it.copy(transmitterSignalMaximum = parsed) } }
                    }
                    FieldChoiceButton("输出信号单位", configuration.transmitterSignalUnit, "transmitter_signal_unit") { choiceDialog = "transmitter_unit" }
                }
                NumberField("变送器量程下限", form.rangeMin, "range_min") { model.updateForm { state -> state.copy(rangeMin = it) } }
                NumberField("变送器量程上限", form.rangeMax, "range_max") { model.updateForm { state -> state.copy(rangeMax = it) } }
                OutlinedTextField(
                    value = configuration.transmitterEngineeringUnit,
                    onValueChange = { value -> model.updateConfiguration { it.copy(transmitterEngineeringUnit = value) } },
                    label = { Text("变送器工程单位") },
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldChoiceButton("DCS 输入信号", signalTypeLabel(configuration.dcsInputSignal), "dcs_input_signal") { choiceDialog = "dcs_input" }
                if (configuration.dcsInputSignal == InstrumentSignalType.CUSTOM) {
                    NumberField("DCS 信号下限", configuration.dcsSignalMinimum.toString(), "dcs_signal_min") { value ->
                        value.toDiagnosticNumber()?.let { parsed -> model.updateConfiguration { it.copy(dcsSignalMinimum = parsed) } }
                    }
                    NumberField("DCS 信号上限", configuration.dcsSignalMaximum.toString(), "dcs_signal_max") { value ->
                        value.toDiagnosticNumber()?.let { parsed -> model.updateConfiguration { it.copy(dcsSignalMaximum = parsed) } }
                    }
                    FieldChoiceButton("DCS 信号单位", configuration.dcsSignalUnit, "dcs_signal_unit") { choiceDialog = "dcs_unit" }
                }
                NumberField("DCS 量程下限", configuration.dcsRangeMinimum?.toString().orEmpty(), "dcs_range_min") { value ->
                    model.updateConfiguration { it.copy(dcsRangeMinimum = value.toDiagnosticNumber()) }
                }
                NumberField("DCS 量程上限", configuration.dcsRangeMaximum?.toString().orEmpty(), "dcs_range_max") { value ->
                    model.updateConfiguration { it.copy(dcsRangeMaximum = value.toDiagnosticNumber()) }
                }
                OutlinedTextField(
                    value = configuration.dcsEngineeringUnit,
                    onValueChange = { value -> model.updateConfiguration { it.copy(dcsEngineeringUnit = value) } },
                    label = { Text("DCS 工程单位") },
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldChoiceButton("DCS 处理", processingLabel(configuration.dcsProcessing), "dcs_processing") { choiceDialog = "dcs_processing" }
            }
        }
        OutlinedTextField(
            value = configuration.note,
            onValueChange = { value -> model.updateConfiguration { it.copy(note = value) } },
            label = { Text("现场备注（可选）") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    when (choiceDialog) {
        "rtd_sensor" -> FieldChoiceDialog(
            title = "选择热电阻分度号",
            choices = RTD_SENSOR_OPTIONS.map { FieldChoice(it, sensorLabel(it), "rtd_sensor_${it.name}") },
            selected = configuration.sensorType,
            onSelect = { selected -> model.updateConfiguration { it.copy(sensorType = selected) }; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "tc_sensor" -> FieldChoiceDialog(
            title = "选择热电偶分度号",
            choices = TC_SENSOR_OPTIONS.map { FieldChoice(it, sensorLabel(it), "tc_sensor_${it.name}") },
            selected = configuration.sensorType,
            onSelect = { selected -> model.updateConfiguration { it.copy(sensorType = selected) }; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "transmitter_input" -> FieldChoiceDialog(
            title = "选择变送器输入类型",
            choices = ALL_SENSOR_TYPES.map { FieldChoice(it, sensorLabel(it), "transmitter_input_${it.name}") },
            selected = configuration.transmitterInputType,
            onSelect = { selected -> model.updateConfiguration { it.copy(transmitterInputType = selected) }; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "rtd_wiring" -> FieldChoiceDialog(
            title = "选择 RTD 接线制式",
            choices = RtdWiring.entries.map { FieldChoice(it, rtdWiringLabel(it), "rtd_wiring_${it.name}") },
            selected = configuration.rtdWiring,
            onSelect = { selected -> model.updateConfiguration { it.copy(rtdWiring = selected) }; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "cold_junction" -> FieldChoiceDialog(
            title = "选择冷端处理",
            choices = ColdJunctionMode.entries.map { FieldChoice(it, coldJunctionLabel(it), "cold_junction_${it.name}") },
            selected = configuration.coldJunctionMode,
            onSelect = { selected -> model.updateConfiguration { it.copy(coldJunctionMode = selected) }; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "transmitter_output", "dcs_input" -> {
            val selected = if (choiceDialog == "transmitter_output") configuration.transmitterOutputSignal else configuration.dcsInputSignal
            FieldChoiceDialog(
                title = if (choiceDialog == "transmitter_output") "选择变送器输出信号" else "选择 DCS 输入信号",
                choices = InstrumentSignalType.entries.map { FieldChoice(it, signalTypeLabel(it), "signal_type_${it.name}") },
                selected = selected,
                onSelect = { next ->
                    val bounds = signalBounds(next)
                    model.updateConfiguration { current ->
                        if (choiceDialog == "transmitter_output") current.copy(
                            transmitterOutputSignal = next,
                            transmitterSignalMinimum = bounds?.first ?: current.transmitterSignalMinimum,
                            transmitterSignalMaximum = bounds?.second ?: current.transmitterSignalMaximum,
                            transmitterSignalUnit = signalUnit(next) ?: current.transmitterSignalUnit,
                        ) else current.copy(
                            dcsInputSignal = next,
                            dcsSignalMinimum = bounds?.first ?: current.dcsSignalMinimum,
                            dcsSignalMaximum = bounds?.second ?: current.dcsSignalMaximum,
                            dcsSignalUnit = signalUnit(next) ?: current.dcsSignalUnit,
                        )
                    }
                    choiceDialog = null
                },
                onDismiss = { choiceDialog = null },
            )
        }
        "transmitter_unit", "dcs_unit" -> {
            val currentUnit = if (choiceDialog == "transmitter_unit") configuration.transmitterSignalUnit else configuration.dcsSignalUnit
            FieldChoiceDialog(
                title = "选择信号单位",
                choices = listOf("mA", "V").map { FieldChoice(it, it, "signal_unit_$it") },
                selected = currentUnit,
                onSelect = { selected ->
                    model.updateConfiguration {
                        if (choiceDialog == "transmitter_unit") it.copy(transmitterSignalUnit = selected) else it.copy(dcsSignalUnit = selected)
                    }
                    choiceDialog = null
                },
                onDismiss = { choiceDialog = null },
            )
        }
        "dcs_processing" -> FieldChoiceDialog(
            title = "选择 DCS 处理方式",
            choices = SignalProcessing.entries.map { FieldChoice(it, processingLabel(it), "dcs_processing_${it.name}") },
            selected = configuration.dcsProcessing,
            onSelect = { selected -> model.updateConfiguration { it.copy(dcsProcessing = selected) }; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        else -> Unit
    }
}

@Composable
private fun MeasurementEditor(
    kind: MeasurementKind,
    location: MeasurementLocation,
    value: String,
    unit: String,
    locationDetail: String,
    contactState: ContactState,
    note: String,
    onKindSelect: (MeasurementKind) -> Unit,
    onLocationSelect: (MeasurementLocation) -> Unit,
    onValueChange: (String) -> Unit,
    onLocationDetailChange: (String) -> Unit,
    onContactSelect: (ContactState) -> Unit,
    onNoteChange: (String) -> Unit,
    onAdd: () -> Unit,
) {
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FieldChoiceButton("实测类型", measurementKindLabel(kind), "measurement_kind") { choiceDialog = "kind" }
        FieldChoiceButton("测量位置", measurementLocationLabel(location), "measurement_location") { choiceDialog = "location" }
        OutlinedTextField(
            value = locationDetail,
            onValueChange = onLocationDetailChange,
            label = { Text("测量点/线号（可选，如 A-B、端子 3）") },
            modifier = Modifier.fillMaxWidth().testTag("measurement_location_detail"),
        )
        if (kind == MeasurementKind.CONTACT_STATE) {
            FieldChoiceButton("通断状态", contactStateLabel(contactState), "measurement_contact_state") { choiceDialog = "contact" }
        } else {
            NumberField("实测数值", value, "measurement_value", onValueChange)
            Text("单位：$unit（按实测类型固定，其他单位请先在换算器转换）")
        }
        OutlinedTextField(value = note, onValueChange = onNoteChange, label = { Text("测量备注（可选）") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("add_measurement")) { Text("添加这次实测") }
    }
    when (choiceDialog) {
        "kind" -> FieldChoiceDialog(
            title = "选择实测类型",
            choices = MeasurementKind.entries.map { FieldChoice(it, measurementKindLabel(it), "measurement_kind_${it.name}") },
            selected = kind,
            onSelect = { selected -> onKindSelect(selected); choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "location" -> FieldChoiceDialog(
            title = "选择测量位置",
            choices = MeasurementLocation.entries.map { FieldChoice(it, measurementLocationLabel(it), "measurement_location_${it.name}") },
            selected = location,
            onSelect = { selected -> onLocationSelect(selected); choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "contact" -> FieldChoiceDialog(
            title = "选择通断状态",
            choices = ContactState.entries.map { FieldChoice(it, contactStateLabel(it), "measurement_contact_state_${it.name}") },
            selected = contactState,
            onSelect = { selected -> onContactSelect(selected); choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        else -> Unit
    }
}

@Composable
fun ResultScreen(nav: NavController, model: MainViewModel) {
    val evaluation by model.evaluation.collectAsState()
    val legacy by model.outcome.collectAsState()
    val saveStatus by model.saveStatus.collectAsState()
    val wizard by model.wizard.collectAsState()
    val context = LocalContext.current
    AppScaffold("排查结论", nav) { padding ->
        val current = evaluation
        if (current == null) {
            Text("尚无排查结果", modifier = Modifier.padding(padding).padding(20.dp))
            return@AppScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("result_list"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            legacy?.let { outcome ->
                item {
                    Text(
                        outcome.result.summary,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("diagnostic_summary"),
                    )
                }
                item { ResultLine("4–20 mA 对应工程量", outcome.result.expectedProcessValue?.format(3) ?: "—") }
                item { ResultLine("DCS 偏差", outcome.result.deviation?.format(3) ?: "—") }
            }
            item {
                Button(
                    onClick = { model.saveCurrentOutcome { nav.navigate(Routes.HISTORY) } },
                    enabled = saveStatus != SaveStatus.SAVING,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_result"),
                ) { Text(if (saveStatus == SaveStatus.SAVING) "保存中…" else "保存记录") }
            }
            item {
                FieldSection("计算事实与规则结论", "基于当前结构化输入形成，不替代现场安全规程。") {
                    Text(current.conclusion, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            if (current.facts.isNotEmpty()) {
                items(current.facts) { Text("• ${it.description}", modifier = Modifier.testTag("diagnostic_fact")) }
            } else {
                item { Text("尚无可计算的结构化实测值；可返回补充测量。") }
            }
            if (current.missingInformation.isNotEmpty()) {
                item { StepHeader(1, 3, "缺少信息", "这些信息不阻止继续，但补充后可提高判断质量。") }
                items(current.missingInformation) { Text("• $it") }
            }
            if (current.contradictions.isNotEmpty()) {
                item { StatusBadge(FieldStatus.WARNING, "发现输入或证据矛盾") }
                items(current.contradictions) { Text("• ${it.explanation}") }
            }
            item { StepHeader(2, 3, "候选原因", "按证据支持程度分层，不表示发生概率。") }
            if (current.candidateCauses.isEmpty()) item { Text("当前证据不足，尚不能形成原因结论。") }
            items(current.candidateCauses) { Text("• [${assessmentLabel(it.assessment)}] ${it.title}") }
            item { StepHeader(3, 3, "下一步低风险检查", "按顺序执行，并遵守每项安全提示。") }
            if (current.nextChecks.isEmpty()) item { Text("当前分支已结束；如现象仍在，请复核证据时刻与测量位置。") }
            items(current.nextChecks) {
                Text("• ${it.instruction}\n  安全提示：${it.safetyNote}")
            }
            item {
                OutlinedButton(
                    onClick = nav::popBackStack,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("continue_diagnostic"),
                ) { Text("返回补充检查结果并重新分析") }
            }
            item {
                OutlinedTextField(
                    value = wizard.userConclusion,
                    onValueChange = model::setUserConclusion,
                    label = { Text("现场结论或备注（可选）") },
                    modifier = Modifier.fillMaxWidth().testTag("user_conclusion"),
                )
            }
            item {
                OutlinedButton(
                    onClick = {
                        copySummary(
                            context = context,
                            conclusion = current.conclusion,
                            facts = current.facts.map { it.description },
                            contradictions = current.contradictions.map { it.explanation },
                            missing = current.missingInformation,
                            steps = current.nextChecks.map { it.instruction },
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("copy_summary"),
                ) { Text("复制排查摘要") }
            }
            if (saveStatus == SaveStatus.FAILED) item { Text("保存失败，请重试", color = MaterialTheme.colorScheme.error) }
        }
    }
}

private fun copySummary(
    context: Context,
    conclusion: String,
    facts: List<String>,
    contradictions: List<String>,
    missing: List<String>,
    steps: List<String>,
) {
    val text = buildString {
        appendLine("热控助手离线排查摘要")
        appendLine(conclusion)
        if (facts.isNotEmpty()) {
            appendLine("计算事实：")
            facts.forEach { appendLine("- $it") }
        }
        if (contradictions.isNotEmpty()) {
            appendLine("矛盾点：")
            contradictions.forEach { appendLine("- $it") }
        }
        if (missing.isNotEmpty()) {
            appendLine("缺少信息：")
            missing.forEach { appendLine("- $it") }
        }
        if (steps.isNotEmpty()) {
            appendLine("下一步：")
            steps.forEachIndexed { index, step -> appendLine("${index + 1}. $step") }
        }
        append("提示：本结果为只读辅助，不替代现场安全规程。")
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("排查摘要", text))
}

private fun evidenceFor(loop: TemperatureLoopType, symptom: TemperatureSymptom): List<EvidenceKey> {
    val base = when (loop) {
        TemperatureLoopType.RTD_DIRECT -> listOf(EvidenceKey.SENSOR_SIGNAL, EvidenceKey.LEAD_RESISTANCE_BALANCE, EvidenceKey.INSULATION_GROUNDING, EvidenceKey.TERMINAL_CONNECTION)
        TemperatureLoopType.THERMOCOUPLE_DIRECT -> listOf(EvidenceKey.SENSOR_SIGNAL, EvidenceKey.WIRING_POLARITY, EvidenceKey.COMPENSATION_CABLE, EvidenceKey.COLD_JUNCTION, EvidenceKey.INSULATION_GROUNDING)
        TemperatureLoopType.TEMPERATURE_TRANSMITTER -> listOf(EvidenceKey.SENSOR_SIGNAL, EvidenceKey.LOOP_CURRENT, EvidenceKey.SUPPLY_VOLTAGE, EvidenceKey.DCS_SCALING, EvidenceKey.TERMINAL_CONNECTION)
        TemperatureLoopType.LOCAL_VS_DCS -> listOf(EvidenceKey.LOOP_CURRENT, EvidenceKey.DCS_SCALING, EvidenceKey.PROCESS_REFERENCE, EvidenceKey.TERMINAL_CONNECTION)
    }
    val extra = when (symptom) {
        TemperatureSymptom.INDICATION_FLUCTUATING -> listOf(EvidenceKey.PROCESS_REFERENCE, EvidenceKey.TERMINAL_CONNECTION)
        TemperatureSymptom.SLOW_RESPONSE -> listOf(EvidenceKey.RESPONSE_TIME, EvidenceKey.PROCESS_REFERENCE)
        else -> emptyList()
    }
    return (base + extra).distinct()
}

fun loopLabel(value: TemperatureLoopType) = when (value) {
    TemperatureLoopType.RTD_DIRECT -> "热电阻直入"
    TemperatureLoopType.THERMOCOUPLE_DIRECT -> "热电偶直入"
    TemperatureLoopType.TEMPERATURE_TRANSMITTER -> "温度变送器"
    TemperatureLoopType.LOCAL_VS_DCS -> "就地 / DCS 不一致"
}

fun symptomLabel(value: TemperatureSymptom) = when (value) {
    TemperatureSymptom.INDICATION_HIGH -> "示值偏高"
    TemperatureSymptom.INDICATION_LOW -> "示值偏低"
    TemperatureSymptom.INDICATION_FIXED -> "示值固定"
    TemperatureSymptom.INDICATION_FLUCTUATING -> "示值跳变"
    TemperatureSymptom.OPEN_CIRCUIT_INDICATION -> "疑似开路 / 超量程"
    TemperatureSymptom.SHORT_CIRCUIT_INDICATION -> "疑似短路 / 欠量程"
    TemperatureSymptom.SLOW_RESPONSE -> "响应慢"
    TemperatureSymptom.LOCAL_DCS_MISMATCH -> "就地与 DCS 不一致"
}

private fun evidenceLabel(key: EvidenceKey) = when (key) {
    EvidenceKey.SENSOR_SIGNAL -> "传感器输入信号"
    EvidenceKey.LOOP_CURRENT -> "回路电流"
    EvidenceKey.SUPPLY_VOLTAGE -> "供电与负载"
    EvidenceKey.DCS_SCALING -> "DCS 量程/单位/开方"
    EvidenceKey.WIRING_POLARITY -> "极性"
    EvidenceKey.COLD_JUNCTION -> "冷端补偿"
    EvidenceKey.COMPENSATION_CABLE -> "补偿导线"
    EvidenceKey.LEAD_RESISTANCE_BALANCE -> "引线电阻平衡"
    EvidenceKey.INSULATION_GROUNDING -> "绝缘与接地"
    EvidenceKey.PROCESS_REFERENCE -> "同刻工艺参考"
    EvidenceKey.RESPONSE_TIME -> "响应时间"
    EvidenceKey.TERMINAL_CONNECTION -> "端子连接"
}

private fun statusLabel(status: EvidenceStatus) = when (status) {
    EvidenceStatus.UNKNOWN -> "未知"
    EvidenceStatus.NORMAL -> "正常"
    EvidenceStatus.OPEN -> "开路"
    EvidenceStatus.SHORT -> "短路"
    EvidenceStatus.HIGH -> "偏高"
    EvidenceStatus.LOW -> "偏低"
    EvidenceStatus.UNSTABLE -> "不稳定"
    EvidenceStatus.MISMATCH -> "不一致"
}

private val RTD_SENSOR_TYPES = listOf(
    TemperatureSensorType.PT100,
    TemperatureSensorType.PT500,
    TemperatureSensorType.PT1000,
    TemperatureSensorType.CU50,
    TemperatureSensorType.CU100,
)

private val TC_SENSOR_TYPES = listOf(
    TemperatureSensorType.TC_B,
    TemperatureSensorType.TC_E,
    TemperatureSensorType.TC_J,
    TemperatureSensorType.TC_K,
    TemperatureSensorType.TC_N,
    TemperatureSensorType.TC_R,
    TemperatureSensorType.TC_S,
    TemperatureSensorType.TC_T,
)

private val RTD_SENSOR_OPTIONS = RTD_SENSOR_TYPES + TemperatureSensorType.UNKNOWN
private val TC_SENSOR_OPTIONS = TC_SENSOR_TYPES + TemperatureSensorType.UNKNOWN
private val ALL_SENSOR_TYPES = RTD_SENSOR_TYPES + TC_SENSOR_TYPES + TemperatureSensorType.UNKNOWN

private fun sensorLabel(value: TemperatureSensorType): String = when (value) {
    TemperatureSensorType.PT100 -> "Pt100"
    TemperatureSensorType.PT500 -> "Pt500"
    TemperatureSensorType.PT1000 -> "Pt1000"
    TemperatureSensorType.CU50 -> "Cu50"
    TemperatureSensorType.CU100 -> "Cu100"
    TemperatureSensorType.TC_B -> "B 型热电偶"
    TemperatureSensorType.TC_E -> "E 型热电偶"
    TemperatureSensorType.TC_J -> "J 型热电偶"
    TemperatureSensorType.TC_K -> "K 型热电偶"
    TemperatureSensorType.TC_N -> "N 型热电偶"
    TemperatureSensorType.TC_R -> "R 型热电偶"
    TemperatureSensorType.TC_S -> "S 型热电偶"
    TemperatureSensorType.TC_T -> "T 型热电偶"
    TemperatureSensorType.UNKNOWN -> "未知"
}

private fun rtdWiringLabel(value: RtdWiring): String = when (value) {
    RtdWiring.TWO_WIRE -> "二线制"
    RtdWiring.THREE_WIRE -> "三线制"
    RtdWiring.FOUR_WIRE -> "四线制"
    RtdWiring.UNKNOWN -> "未知"
}

private fun coldJunctionLabel(value: ColdJunctionMode): String = when (value) {
    ColdJunctionMode.MANUAL_TEMPERATURE -> "输入冷端温度"
    ColdJunctionMode.INTERNAL_COMPENSATION -> "设备内部补偿"
    ColdJunctionMode.ZERO_REFERENCE -> "0 ℃参考"
    ColdJunctionMode.UNKNOWN -> "未知"
}

private fun signalTypeLabel(value: InstrumentSignalType): String = when (value) {
    InstrumentSignalType.MILLIAMP_4_20 -> "4–20 mA"
    InstrumentSignalType.MILLIAMP_0_20 -> "0–20 mA"
    InstrumentSignalType.VOLT_0_5 -> "0–5 V"
    InstrumentSignalType.VOLT_1_5 -> "1–5 V"
    InstrumentSignalType.VOLT_0_10 -> "0–10 V"
    InstrumentSignalType.CUSTOM -> "自定义"
    InstrumentSignalType.UNKNOWN -> "未知"
}

private fun instrumentSignalUnit(configuration: LoopConfiguration): String =
    signalUnit(configuration.transmitterOutputSignal) ?: configuration.transmitterSignalUnit.ifBlank { "未知" }

private fun signalUnit(value: InstrumentSignalType): String? = when (value) {
    InstrumentSignalType.MILLIAMP_4_20, InstrumentSignalType.MILLIAMP_0_20 -> "mA"
    InstrumentSignalType.VOLT_0_5, InstrumentSignalType.VOLT_1_5, InstrumentSignalType.VOLT_0_10 -> "V"
    InstrumentSignalType.CUSTOM, InstrumentSignalType.UNKNOWN -> null
}

private fun processingLabel(value: SignalProcessing): String = when (value) {
    SignalProcessing.LINEAR -> "线性"
    SignalProcessing.SQUARE_ROOT -> "开方"
    SignalProcessing.UNKNOWN -> "未知"
}

private fun measurementKindLabel(value: MeasurementKind): String = when (value) {
    MeasurementKind.RESISTANCE -> "电阻"
    MeasurementKind.LEAD_RESISTANCE -> "引线/线对电阻"
    MeasurementKind.THERMOCOUPLE_MILLIVOLT -> "热电势"
    MeasurementKind.LOOP_CURRENT -> "电流"
    MeasurementKind.VOLTAGE -> "电压"
    MeasurementKind.TEMPERATURE -> "温度"
    MeasurementKind.PERCENTAGE -> "百分比"
    MeasurementKind.CONTACT_STATE -> "通断状态"
}

private fun measurementLocationLabel(value: MeasurementLocation): String = when (value) {
    MeasurementLocation.SENSOR_TERMINAL -> "传感器端"
    MeasurementLocation.JUNCTION_BOX -> "接线盒"
    MeasurementLocation.TRANSMITTER_INPUT -> "变送器输入"
    MeasurementLocation.TRANSMITTER_OUTPUT -> "变送器输出"
    MeasurementLocation.DCS_INPUT -> "DCS 输入端"
    MeasurementLocation.LOCAL_DISPLAY -> "就地显示"
    MeasurementLocation.PROCESS_REFERENCE -> "工艺参考"
    MeasurementLocation.CUSTOM -> "自定义位置"
}

private fun contactStateLabel(value: ContactState?): String = when (value) {
    ContactState.OPEN -> "断开"
    ContactState.CLOSED -> "导通"
    ContactState.INTERMITTENT -> "间歇"
    ContactState.UNKNOWN, null -> "未知"
}

private fun assessmentLabel(value: CauseAssessment): String = when (value) {
    CauseAssessment.CONSISTENT_WITH_SYMPTOM -> "符合现象"
    CauseAssessment.NEEDS_VERIFICATION -> "需要验证"
    CauseAssessment.RULED_OUT -> "已排除"
}

private fun defaultMeasurementKind(loopType: TemperatureLoopType): MeasurementKind = when (loopType) {
    TemperatureLoopType.RTD_DIRECT -> MeasurementKind.RESISTANCE
    TemperatureLoopType.THERMOCOUPLE_DIRECT -> MeasurementKind.THERMOCOUPLE_MILLIVOLT
    TemperatureLoopType.TEMPERATURE_TRANSMITTER, TemperatureLoopType.LOCAL_VS_DCS -> MeasurementKind.LOOP_CURRENT
}

private fun defaultMeasurementLocation(loopType: TemperatureLoopType): MeasurementLocation = when (loopType) {
    TemperatureLoopType.RTD_DIRECT, TemperatureLoopType.THERMOCOUPLE_DIRECT -> MeasurementLocation.SENSOR_TERMINAL
    TemperatureLoopType.TEMPERATURE_TRANSMITTER, TemperatureLoopType.LOCAL_VS_DCS -> MeasurementLocation.TRANSMITTER_OUTPUT
}

private fun defaultMeasurementUnit(kind: MeasurementKind): String = when (kind) {
    MeasurementKind.RESISTANCE -> "Ω"
    MeasurementKind.LEAD_RESISTANCE -> "Ω"
    MeasurementKind.THERMOCOUPLE_MILLIVOLT -> "mV"
    MeasurementKind.LOOP_CURRENT -> "mA"
    MeasurementKind.VOLTAGE -> "V"
    MeasurementKind.TEMPERATURE -> "℃"
    MeasurementKind.PERCENTAGE -> "%"
    MeasurementKind.CONTACT_STATE -> "状态"
}

private fun signalBounds(type: InstrumentSignalType): Pair<Double, Double>? = when (type) {
    InstrumentSignalType.MILLIAMP_4_20 -> 4.0 to 20.0
    InstrumentSignalType.MILLIAMP_0_20 -> 0.0 to 20.0
    InstrumentSignalType.VOLT_0_5 -> 0.0 to 5.0
    InstrumentSignalType.VOLT_1_5 -> 1.0 to 5.0
    InstrumentSignalType.VOLT_0_10 -> 0.0 to 10.0
    InstrumentSignalType.CUSTOM, InstrumentSignalType.UNKNOWN -> null
}

private fun String.toDiagnosticNumber(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite)

private fun diagnosticCalculatorIds(wizard: DiagnosticWizardState): List<String> = when (wizard.loopType) {
    TemperatureLoopType.RTD_DIRECT -> listOf("rtd")
    TemperatureLoopType.THERMOCOUPLE_DIRECT -> listOf("thermocouple")
    TemperatureLoopType.TEMPERATURE_TRANSMITTER -> buildList {
        add("signal")
        if (wizard.configuration.transmitterInputType in RTD_SENSOR_TYPES) add("rtd")
        if (wizard.configuration.transmitterInputType in TC_SENSOR_TYPES) add("thermocouple")
    }
    TemperatureLoopType.LOCAL_VS_DCS -> listOf("signal", "temperature_unit")
}
