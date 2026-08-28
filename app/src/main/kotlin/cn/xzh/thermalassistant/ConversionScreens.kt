package cn.xzh.thermalassistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxWithConstraints

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import cn.xzh.thermalassistant.calculation.CalculationResult
import cn.xzh.thermalassistant.calculation.CalculationError
import cn.xzh.thermalassistant.calculation.ConversionResult
import cn.xzh.thermalassistant.calculation.FlowAndLevel
import cn.xzh.thermalassistant.calculation.GasReferenceConditions
import cn.xzh.thermalassistant.calculation.LinearScale
import cn.xzh.thermalassistant.calculation.MassFlowUnit
import cn.xzh.thermalassistant.calculation.PressureUnit
import cn.xzh.thermalassistant.calculation.ResistanceThermometer
import cn.xzh.thermalassistant.calculation.ResistanceThermometerType
import cn.xzh.thermalassistant.calculation.SignalCalibration
import cn.xzh.thermalassistant.calculation.SquareRootLocation
import cn.xzh.thermalassistant.calculation.TemperatureUnit
import cn.xzh.thermalassistant.calculation.Thermocouple
import cn.xzh.thermalassistant.calculation.ThermocoupleType
import cn.xzh.thermalassistant.calculation.UnitConversion
import cn.xzh.thermalassistant.calculation.VolumetricFlowUnit
import cn.xzh.thermalassistant.diagnostic.TemperatureLoopType
import cn.xzh.thermalassistant.diagnostic.TemperatureSensorType
import cn.xzh.thermalassistant.diagnostic.MeasurementKind
import cn.xzh.thermalassistant.diagnostic.ColdJunctionMode

data class ToolDefinition(val id: String, val category: String, val title: String, val description: String)

private enum class SignalInputMode { SIGNAL, PERCENTAGE, ENGINEERING }

private enum class SignalPreset(val minimum: Double, val maximum: Double, val unit: String, val label: String) {
    MILLIAMP_4_20(4.0, 20.0, "mA", "4–20 mA"),
    MILLIAMP_0_20(0.0, 20.0, "mA", "0–20 mA"),
    VOLT_0_5(0.0, 5.0, "V", "0–5 V"),
    VOLT_1_5(1.0, 5.0, "V", "1–5 V"),
    VOLT_0_10(0.0, 10.0, "V", "0–10 V"),
    CUSTOM(0.0, 100.0, "自定义", "自定义信号"),
}

private data class SignalLinkedResult(val signal: Double, val percentage: Double, val engineering: Double)

private enum class FlowToolMode { VOLUME_UNITS, MASS_UNITS, VOLUME_MASS, REFERENCE_CONDITIONS }
private enum class DifferentialInputMode { MILLIAMP, DIFFERENTIAL_PERCENT, FLOW_PERCENT }
private enum class RtdLeadMode { NONE, TWO_WIRE, THREE_WIRE, FOUR_WIRE }

val tools = listOf(
    ToolDefinition("signal", "信号与校验", "通用信号换算", "4–20 mA 与任意工程量双向换算"),
    ToolDefinition("calibration", "信号与校验", "2–21 点校验表", "生成百分比、输入和输出对照表"),
    ToolDefinition("rtd", "温度", "热电阻换算", "Pt100/Pt500/Pt1000/Cu50/Cu100 温度与电阻"),
    ToolDefinition("thermocouple", "温度", "热电偶换算", "B/E/J/K/N/R/S/T 温度、毫伏与冷端补偿"),
    ToolDefinition("temperature_unit", "单位", "温度单位", "℃、℉、K 双向换算"),
    ToolDefinition("pressure", "单位", "压力单位", "Pa、kPa、MPa、bar、psi 与液柱单位"),
    ToolDefinition("flow", "流量", "流量单位与密度", "体积流量、质量流量及显式密度换算"),
    ToolDefinition("dp_flow", "流量", "差压流量", "4–20 mA、差压百分比、流量百分比和开方位置"),
    ToolDefinition("level", "液位", "静压液位", "P=ρgh 与差压液位量程迁移"),
)

@Composable
fun ConversionCatalogScreen(nav: NavController, model: MainViewModel) {
    val shortcuts by model.shortcuts.collectAsState()
    AppScaffold("快速换算", nav) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("conversion_catalog"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            tools.groupBy { it.category }.forEach { (category, categoryTools) ->
                item { SectionTitle(category) }
                items(categoryTools) { tool ->
                    val favorite = shortcuts.firstOrNull { it.key == tool.id }?.favorite == true
                    Card(
                        onClick = { model.markToolUsed(tool.id, tool.title); nav.navigate(Routes.tool(tool.id)) },
                        modifier = Modifier.fillMaxWidth().testTag("tool_${tool.id}"),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text((if (favorite) "★ " else "") + tool.title, fontWeight = FontWeight.Bold)
                            Text(tool.description)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ToolScreen(nav: NavController, model: MainViewModel, toolId: String) {
    val tool = tools.firstOrNull { it.id == toolId }
    LaunchedEffect(toolId) { tool?.let { model.markToolUsed(it.id, it.title) } }
    AppScaffold(tool?.title ?: "换算工具", nav) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                when (toolId) {
                    "signal" -> SignalCalculator(nav, model)
                    "calibration" -> CalibrationCalculator()
                    "rtd" -> RtdCalculator(nav, model)
                    "thermocouple" -> ThermocoupleCalculator(nav, model)
                    "temperature_unit" -> TemperatureUnitCalculator()
                    "pressure" -> PressureCalculator()
                    "flow" -> FlowCalculator()
                    "dp_flow" -> DifferentialPressureFlowCalculator()
                    "level" -> LevelCalculator()
                    else -> Text("未知工具")
                }
            }
            tool?.let {
                item {
                    FavoriteButton(model, it)
                }
            }
        }
    }
}

@Composable
private fun SignalCalculator(nav: NavController, model: MainViewModel) {
    val decimals = LocalDisplayDecimals.current
    val form by model.form.collectAsState()
    val shortcuts by model.shortcuts.collectAsState()
    val commonRanges = shortcuts.filter { it.kind == "RANGE" }
    var presetName by rememberSaveable { mutableStateOf(SignalPreset.MILLIAMP_4_20.name) }
    var inputModeName by rememberSaveable { mutableStateOf(SignalInputMode.SIGNAL.name) }
    var input by rememberSaveable { mutableStateOf("12") }
    var customMinimum by rememberSaveable { mutableStateOf("0") }
    var customMaximum by rememberSaveable { mutableStateOf("10") }
    var customUnit by rememberSaveable { mutableStateOf("V") }
    var engineeringUnit by rememberSaveable { mutableStateOf("℃") }
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val preset = SignalPreset.valueOf(presetName)
    val inputMode = SignalInputMode.valueOf(inputModeName)
    val signalMinimum = if (preset == SignalPreset.CUSTOM) customMinimum.number() else preset.minimum
    val signalMaximum = if (preset == SignalPreset.CUSTOM) customMaximum.number() else preset.maximum
    val signalUnit = if (preset == SignalPreset.CUSTOM) customUnit.ifBlank { "信号" } else preset.unit
    val rawInputUnit = when (inputMode) {
        SignalInputMode.SIGNAL -> signalUnit
        SignalInputMode.PERCENTAGE -> "%"
        SignalInputMode.ENGINEERING -> engineeringUnit
    }
    val signalRangeSummary = if (signalMinimum != null && signalMaximum != null) {
        "$signalMinimum～$signalMaximum $signalUnit"
    } else {
        "$customMinimum～$customMaximum $signalUnit（无效）"
    }
    val signalConditions = "原始输入 $input $rawInputUnit；预置 ${preset.label}；输入类型 ${signalInputModeLabel(inputMode)}；" +
        "信号范围 $signalRangeSummary；工程量程 ${form.rangeMin}～${form.rangeMax} $engineeringUnit"
    val linked = linkedSignalResult(
        input = input.number(),
        inputMode = inputMode,
        signalMinimum = signalMinimum,
        signalMaximum = signalMaximum,
        engineeringMinimum = form.rangeMin.number(),
        engineeringMaximum = form.rangeMax.number(),
    )
    CalculatorColumn {
        FieldSection(
            title = "输入与量程",
            description = "先选预置和输入类型，再录入现场读数。",
            modifier = Modifier.testTag("signal_input_panel"),
        ) {
            FieldChoiceButton("信号预置", preset.label, "signal_preset") { choiceDialog = "preset" }
            if (preset == SignalPreset.CUSTOM) {
                NumberField("信号下限", customMinimum, "quick_signal_min") { customMinimum = it }
                NumberField("信号上限", customMaximum, "quick_signal_max") { customMaximum = it }
                FieldChoiceButton("信号单位", customUnit, "custom_signal_unit") { choiceDialog = "custom_unit" }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val twoColumns = maxWidth >= 360.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.2f
                if (twoColumns) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField("工程量下限", form.rangeMin, "quick_range_min") { model.updateForm { s -> s.copy(rangeMin = it) } }
                        FieldChoiceButton("输入类型", signalInputModeLabel(inputMode), "signal_input_mode") { choiceDialog = "input_mode" }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField("工程量上限", form.rangeMax, "quick_range_max") { model.updateForm { s -> s.copy(rangeMax = it) } }
                        NumberField(signalInputLabel(inputMode, signalUnit, engineeringUnit), input, "quick_measured_ma") { input = it }
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField("工程量下限", form.rangeMin, "quick_range_min") { model.updateForm { s -> s.copy(rangeMin = it) } }
                    NumberField("工程量上限", form.rangeMax, "quick_range_max") { model.updateForm { s -> s.copy(rangeMax = it) } }
                    FieldChoiceButton("输入类型", signalInputModeLabel(inputMode), "signal_input_mode") { choiceDialog = "input_mode" }
                    NumberField(signalInputLabel(inputMode, signalUnit, engineeringUnit), input, "quick_measured_ma") { input = it }
                }
            }
            androidx.compose.material3.OutlinedTextField(
                value = engineeringUnit,
                onValueChange = { engineeringUnit = it },
                label = { Text("工程单位") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val rangeStatus = when {
            linked == null -> "输入有误"
            linked.percentage < 0.0 -> "低于量程"
            linked.percentage > 100.0 -> "高于量程"
            else -> "量程内"
        }
        ResultConsole(
            value = linked?.engineering?.format(decimals) ?: "—",
            unit = engineeringUnit,
            supporting = linked?.let {
                "$signalConditions；换算信号 ${it.signal.format(decimals)} $signalUnit｜${it.percentage.format(decimals)} %"
            } ?: "$signalConditions；请输入有效且不退化的量程。",
            status = when {
                linked == null -> FieldStatus.ERROR
                linked.percentage !in 0.0..100.0 -> FieldStatus.WARNING
                else -> FieldStatus.SUCCESS
            },
            statusText = rangeStatus,
            copyText = linked?.let {
                "$signalConditions；换算信号 ${it.signal.format(decimals)} $signalUnit；百分比 ${it.percentage.format(decimals)} %；" +
                    "工程量 ${it.engineering.format(decimals)} $engineeringUnit；状态 $rangeStatus"
            } ?: "$signalConditions；状态 $rangeStatus",
        )
        OutlinedButton(onClick = model::saveCommonRange, modifier = Modifier.fillMaxWidth().testTag("save_common_range")) {
            Text("保存为常用量程")
        }
        if (commonRanges.isNotEmpty()) {
            SectionTitle("常用量程")
            commonRanges.forEach { range ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { model.applyCommonRange(range.payload) }, modifier = Modifier.weight(1f)) { Text("应用 ${range.title}") }
                    OutlinedButton(onClick = { model.deleteShortcut(range.key) }) { Text("删除") }
                }
            }
        }
        Button(
            onClick = {
                val result = linked ?: return@Button
                model.startSignalDiagnostic(
                    signalValue = result.signal,
                    signalMinimum = signalMinimum ?: return@Button,
                    signalMaximum = signalMaximum ?: return@Button,
                    signalUnit = signalUnit,
                    engineeringMinimum = form.rangeMin.number() ?: return@Button,
                    engineeringMaximum = form.rangeMax.number() ?: return@Button,
                    engineeringUnit = engineeringUnit,
                    engineeringValue = result.engineering,
                )
                nav.navigate(Routes.DIAGNOSTIC)
            },
            modifier = Modifier.fillMaxWidth().testTag("copy_to_diagnostic"),
        ) { Text("结构化带入排查") }
    }

    when (choiceDialog) {
        "preset" -> FieldChoiceDialog(
            title = "选择信号预置",
            choices = SignalPreset.entries.map { FieldChoice(it, it.label, "signal_preset_${it.name}") },
            selected = preset,
            onSelect = { selected -> presetName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "input_mode" -> FieldChoiceDialog(
            title = "选择输入类型",
            choices = SignalInputMode.entries.map { FieldChoice(it, signalInputModeLabel(it), "signal_input_mode_${it.name}") },
            selected = inputMode,
            onSelect = { selected -> inputModeName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "custom_unit" -> FieldChoiceDialog(
            title = "选择信号单位",
            choices = listOf("mA", "V").map { FieldChoice(it, it, "custom_signal_unit_$it") },
            selected = customUnit,
            onSelect = { selected -> customUnit = selected; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        else -> Unit
    }
}

@Composable
private fun CalibrationCalculator() {
    var points by rememberSaveable { mutableStateOf("5") }
    var inputMin by rememberSaveable { mutableStateOf("4") }
    var inputMax by rememberSaveable { mutableStateOf("20") }
    var engineeringMin by rememberSaveable { mutableStateOf("0") }
    var engineeringMax by rememberSaveable { mutableStateOf("100") }
    var outputMin by rememberSaveable { mutableStateOf("4") }
    var outputMax by rememberSaveable { mutableStateOf("20") }
    val tableInputs = listOf(points, inputMin, inputMax, outputMin, outputMax).map { it.number() }
    val pointCount = tableInputs.firstOrNull()
    val engineeringMinimum = engineeringMin.number()
    val engineeringMaximum = engineeringMax.number()
    val result: CalculationResult<List<cn.xzh.thermalassistant.calculation.CalibrationPoint>>? = when {
        tableInputs.any { it == null } || engineeringMinimum == null || engineeringMaximum == null -> null
        pointCount != pointCount?.toInt()?.toDouble() -> CalculationResult.Failure(CalculationError.INVALID_POINT_COUNT)
        engineeringMinimum == engineeringMaximum -> CalculationResult.Failure(CalculationError.DEGENERATE_INPUT_RANGE)
        else -> SignalCalibration.table(
            pointCount!!.toInt(),
            tableInputs[1]!!,
            tableInputs[2]!!,
            tableInputs[3]!!,
            tableInputs[4]!!,
        )
    }
    CalculatorColumn {
        NumberField("点数（2–21）", points, "cal_points") { points = it }
        NumberField("输入信号下限", inputMin, "cal_input_min") { inputMin = it }
        NumberField("输入信号上限", inputMax, "cal_input_max") { inputMax = it }
        NumberField("工程量下限", engineeringMin, "cal_engineering_min") { engineeringMin = it }
        NumberField("工程量上限", engineeringMax, "cal_engineering_max") { engineeringMax = it }
        NumberField("输出信号下限", outputMin, "cal_output_min") { outputMin = it }
        NumberField("输出信号上限", outputMax, "cal_output_max") { outputMax = it }
        when (result) {
            is CalculationResult.Success -> result.value.forEach { point ->
                val engineering = (SignalCalibration.valueAtPercentage(
                    point.percentage,
                    engineeringMinimum!!,
                    engineeringMaximum!!,
                ) as? CalculationResult.Success<Double>)?.value
                Text(
                    "${point.percentage.format(1)}%  |  输入 ${point.inputValue.format(3)}  |  工程量 ${engineering?.format(3) ?: "—"}  |  输出 ${point.outputValue.format(3)}",
                )
            }
            else -> Text("请输入有效量程；点数须为 2–21。", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun RtdCalculator(nav: NavController, model: MainViewModel) {
    val decimals = LocalDisplayDecimals.current
    var typeName by rememberSaveable { mutableStateOf(ResistanceThermometerType.PT100.name) }
    var input by rememberSaveable { mutableStateOf("100") }
    var resistanceToTemperature by rememberSaveable { mutableStateOf(true) }
    var leadModeName by rememberSaveable { mutableStateOf(RtdLeadMode.NONE.name) }
    var actualTemperature by rememberSaveable { mutableStateOf("0") }
    var firstLead by rememberSaveable { mutableStateOf("0.5") }
    var secondLead by rememberSaveable { mutableStateOf("0.5") }
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val type = ResistanceThermometerType.valueOf(typeName)
    val leadMode = RtdLeadMode.valueOf(leadModeName)
    val result = input.number()?.let {
        if (resistanceToTemperature) ResistanceThermometer.temperatureFromResistance(type, it)
        else ResistanceThermometer.resistanceFromTemperature(type, it)
    }
    val success = (result as? ConversionResult.Success)?.value
    val leadResult: ConversionResult<Double>? = when (leadMode) {
        RtdLeadMode.NONE, RtdLeadMode.FOUR_WIRE -> null
        RtdLeadMode.TWO_WIRE -> actualTemperature.number()?.let { temperature ->
            firstLead.number()?.let { lead -> ResistanceThermometer.twoWireIndicatedTemperature(type, temperature, lead) }
        }
        RtdLeadMode.THREE_WIRE -> firstLead.number()?.let { first ->
            secondLead.number()?.let { second -> ResistanceThermometer.threeWireLeadImbalance(first, second) }
        }
    }
    val leadSummary = when (leadMode) {
        RtdLeadMode.NONE -> "引线辅助未启用"
        RtdLeadMode.TWO_WIRE -> (leadResult as? ConversionResult.Success<Double>)?.value?.let {
            "二线制指示约 ${it.format(3)} ℃；实际温度 ${actualTemperature} ℃；单根引线 ${firstLead} Ω"
        } ?: conversionError(leadResult)
        RtdLeadMode.THREE_WIRE -> (leadResult as? ConversionResult.Success<Double>)?.value?.let {
            "两根引线不平衡量 ${it.format(4)} Ω；引线 1 ${firstLead} Ω；引线 2 ${secondLead} Ω"
        } ?: conversionError(leadResult)
        RtdLeadMode.FOUR_WIRE -> "四线制检查：分别核对激励回路和测量回路，正常换算不扣除引线电阻"
    }
    CalculatorColumn {
        FieldChoiceButton("分度号", type.name, "rtd_type") { choiceDialog = "type" }
        OutlinedButton(onClick = { resistanceToTemperature = !resistanceToTemperature }, modifier = Modifier.fillMaxWidth()) {
            Text(if (resistanceToTemperature) "方向：Ω → ℃（点击互换）" else "方向：℃ → Ω（点击互换）")
        }
        NumberField(if (resistanceToTemperature) "电阻（Ω）" else "温度（℃）", input, "rtd_input") { input = it }
        ConversionResultConsole(
            result = result,
            unit = if (resistanceToTemperature) "℃" else "Ω",
            inputSummary = "$input ${if (resistanceToTemperature) "Ω" else "℃"}；分度号 ${type.name}",
            conditionSummary = "方向 ${if (resistanceToTemperature) "Ω → ℃" else "℃ → Ω"}；$leadSummary",
            formatValue = { it.format(decimals) },
            emptyMessage = "请输入有效的 RTD 输入",
        )
        FieldChoiceButton("引线辅助", rtdLeadModeLabel(leadMode), "rtd_lead_mode") { choiceDialog = "lead_mode" }
        when (leadMode) {
            RtdLeadMode.NONE -> Unit
            RtdLeadMode.TWO_WIRE -> {
                NumberField("实际温度（℃）", actualTemperature, "rtd_actual_temperature") { actualTemperature = it }
                NumberField("单根引线电阻（Ω）", firstLead, "rtd_lead_one") { firstLead = it }
            }
            RtdLeadMode.THREE_WIRE -> {
                NumberField("引线 1 电阻（Ω）", firstLead, "rtd_lead_one") { firstLead = it }
                NumberField("引线 2 电阻（Ω）", secondLead, "rtd_lead_two") { secondLead = it }
            }
            RtdLeadMode.FOUR_WIRE -> Unit
        }
        if (success != null) Button(onClick = {
            model.startStructuredTemperatureDiagnostic(
                loopType = TemperatureLoopType.RTD_DIRECT,
                sensorType = type.toDiagnosticSensorType(),
                measurementKind = if (resistanceToTemperature) MeasurementKind.RESISTANCE else MeasurementKind.TEMPERATURE,
                measurementValue = input.number()!!,
                measurementUnit = if (resistanceToTemperature) "Ω" else "℃",
                summary = "${type.name}：$input ${if (resistanceToTemperature) "Ω" else "℃"} → ${success.format(3)} ${if (resistanceToTemperature) "℃" else "Ω"}",
            )
            nav.navigate(Routes.DIAGNOSTIC)
        }, modifier = Modifier.fillMaxWidth()) { Text("带入热电阻排查") }
    }
    when (choiceDialog) {
        "type" -> FieldChoiceDialog(
            title = "选择热电阻分度号",
            choices = ResistanceThermometerType.entries.map { FieldChoice(it, it.name, "rtd_type_${it.name}") },
            selected = type,
            onSelect = { selected -> typeName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "lead_mode" -> FieldChoiceDialog(
            title = "选择引线辅助",
            choices = RtdLeadMode.entries.map { FieldChoice(it, rtdLeadModeLabel(it), "rtd_lead_mode_${it.name}") },
            selected = leadMode,
            onSelect = { selected -> leadModeName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        else -> Unit
    }
}

@Composable
private fun ThermocoupleCalculator(nav: NavController, model: MainViewModel) {
    val decimals = LocalDisplayDecimals.current
    var typeName by rememberSaveable { mutableStateOf(ThermocoupleType.K.name) }
    var input by rememberSaveable { mutableStateOf("0") }
    var cold by rememberSaveable { mutableStateOf("0") }
    var emfToTemp by rememberSaveable { mutableStateOf(true) }
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val type = ThermocoupleType.valueOf(typeName)
    val result = input.number()?.let { value ->
        if (emfToTemp) cold.number()?.let { Thermocouple.hotJunctionTemperature(type, value, it) }
        else cold.number()?.let { Thermocouple.differentialEmf(type, value, it) }
    }
    val success = (result as? ConversionResult.Success)?.value
    CalculatorColumn {
        FieldChoiceButton("分度号", type.name, "tc_type") { choiceDialog = "type" }
        OutlinedButton(onClick = { emfToTemp = !emfToTemp }, modifier = Modifier.fillMaxWidth()) { Text(if (emfToTemp) "方向：mV + 冷端 → ℃" else "方向：℃ + 冷端 → 实测差分 mV") }
        NumberField(if (emfToTemp) "实测热电势（mV）" else "温度（℃）", input, "tc_input") { input = it }
        NumberField("冷端温度（℃；0 表示 0 ℃参考）", cold, "tc_cold") { cold = it }
        ConversionResultConsole(
            result = result,
            unit = if (emfToTemp) "℃" else "mV",
            inputSummary = "$input ${if (emfToTemp) "mV" else "℃"}；分度号 ${type.name}",
            conditionSummary = "方向 ${if (emfToTemp) "mV + 冷端 → ℃" else "℃ + 冷端 → 差分 mV"}；冷端 $cold ℃",
            formatValue = { it.format(decimals) },
            emptyMessage = "请输入有效的热电偶输入和冷端温度",
        )
        if (success != null) Button(onClick = {
            model.startStructuredTemperatureDiagnostic(
                loopType = TemperatureLoopType.THERMOCOUPLE_DIRECT,
                sensorType = type.toDiagnosticSensorType(),
                coldJunctionMode = if (cold.number() == 0.0) ColdJunctionMode.ZERO_REFERENCE else ColdJunctionMode.MANUAL_TEMPERATURE,
                coldJunctionCelsius = cold.number(),
                measurementKind = if (emfToTemp) MeasurementKind.THERMOCOUPLE_MILLIVOLT else MeasurementKind.TEMPERATURE,
                measurementValue = input.number()!!,
                measurementUnit = if (emfToTemp) "mV" else "℃",
                summary = "${type.name} 型：$input ${if (emfToTemp) "mV" else "℃"} → ${success.format(4)} ${if (emfToTemp) "℃" else "mV"}",
            )
            nav.navigate(Routes.DIAGNOSTIC)
        }, modifier = Modifier.fillMaxWidth()) { Text("带入热电偶排查") }
    }
    if (choiceDialog == "type") {
        FieldChoiceDialog(
            title = "选择热电偶分度号",
            choices = ThermocoupleType.entries.map { FieldChoice(it, it.name, "tc_type_${it.name}") },
            selected = type,
            onSelect = { selected -> typeName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
    }
}

@Composable
private fun TemperatureUnitCalculator() {
    val decimals = LocalDisplayDecimals.current
    var input by rememberSaveable { mutableStateOf("0") }
    var fromName by rememberSaveable { mutableStateOf(TemperatureUnit.CELSIUS.name) }
    var toName by rememberSaveable { mutableStateOf(TemperatureUnit.FAHRENHEIT.name) }
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val from = TemperatureUnit.valueOf(fromName); val to = TemperatureUnit.valueOf(toName)
    val result = input.number()?.let { UnitConversion.temperature(it, from, to) }
    CalculatorColumn {
        NumberField("数值", input, "temperature_unit_input") { input = it }
        FieldChoiceButton("从", temperatureUnitLabel(from), "temperature_unit_from") { choiceDialog = "from" }
        FieldChoiceButton("到", temperatureUnitLabel(to), "temperature_unit_to") { choiceDialog = "to" }
        OutlinedButton(onClick = { val old = fromName; fromName = toName; toName = old }, modifier = Modifier.fillMaxWidth()) { Text("互换单位") }
        ConversionResultConsole(
            result = result,
            unit = temperatureUnitLabel(to),
            inputSummary = "$input ${temperatureUnitLabel(from)}",
            conditionSummary = "输入单位 ${temperatureUnitLabel(from)}；输出单位 ${temperatureUnitLabel(to)}",
            formatValue = { it.format(decimals) },
        )
    }
    when (choiceDialog) {
        "from" -> FieldChoiceDialog(
            title = "选择输入温度单位",
            choices = TemperatureUnit.entries.map { FieldChoice(it, temperatureUnitLabel(it), "temperature_unit_from_${it.name}") },
            selected = from,
            onSelect = { selected -> fromName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "to" -> FieldChoiceDialog(
            title = "选择输出温度单位",
            choices = TemperatureUnit.entries.map { FieldChoice(it, temperatureUnitLabel(it), "temperature_unit_to_${it.name}") },
            selected = to,
            onSelect = { selected -> toName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        else -> Unit
    }
}

@Composable
private fun PressureCalculator() {
    val decimals = LocalDisplayDecimals.current
    var input by rememberSaveable { mutableStateOf("1") }
    var fromName by rememberSaveable { mutableStateOf(PressureUnit.MEGAPASCAL.name) }
    var toName by rememberSaveable { mutableStateOf(PressureUnit.KILOPASCAL.name) }
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val from = PressureUnit.valueOf(fromName); val to = PressureUnit.valueOf(toName)
    val result = input.number()?.let { UnitConversion.pressure(it, from, to) }
    CalculatorColumn {
        NumberField("压力数值", input, "pressure_input") { input = it }
        FieldChoiceButton("从", pressureUnitLabel(from), "pressure_from") { choiceDialog = "from" }
        FieldChoiceButton("到", pressureUnitLabel(to), "pressure_to") { choiceDialog = "to" }
        OutlinedButton(onClick = { val old = fromName; fromName = toName; toName = old }, modifier = Modifier.fillMaxWidth()) { Text("互换单位") }
        ConversionResultConsole(
            result = result,
            unit = pressureUnitLabel(to),
            inputSummary = "$input ${pressureUnitLabel(from)}",
            conditionSummary = listOfNotNull(
                "输入单位 ${pressureUnitLabel(from)}",
                "输出单位 ${pressureUnitLabel(to)}",
                from.condition?.let { "输入参考条件 $it" },
                to.condition?.let { "输出参考条件 $it" },
            ).joinToString("；"),
            formatValue = { it.format(decimals) },
        )
    }
    when (choiceDialog) {
        "from" -> FieldChoiceDialog(
            title = "选择输入压力单位",
            choices = PressureUnit.entries.map { FieldChoice(it, pressureUnitLabel(it), "pressure_from_${it.name}") },
            selected = from,
            onSelect = { selected -> fromName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "to" -> FieldChoiceDialog(
            title = "选择输出压力单位",
            choices = PressureUnit.entries.map { FieldChoice(it, pressureUnitLabel(it), "pressure_to_${it.name}") },
            selected = to,
            onSelect = { selected -> toName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        else -> Unit
    }
}

@Composable
private fun FlowCalculator() {
    val decimals = LocalDisplayDecimals.current
    var modeName by rememberSaveable { mutableStateOf(FlowToolMode.VOLUME_UNITS.name) }
    var input by rememberSaveable { mutableStateOf("1") }
    var density by rememberSaveable { mutableStateOf("1000") }
    var volumeToMass by rememberSaveable { mutableStateOf(true) }
    var volumeFromName by rememberSaveable { mutableStateOf(VolumetricFlowUnit.CUBIC_METER_PER_HOUR.name) }
    var volumeToName by rememberSaveable { mutableStateOf(VolumetricFlowUnit.LITER_PER_MINUTE.name) }
    var massFromName by rememberSaveable { mutableStateOf(MassFlowUnit.KILOGRAM_PER_HOUR.name) }
    var massToName by rememberSaveable { mutableStateOf(MassFlowUnit.TONNE_PER_HOUR.name) }
    var actualPressure by rememberSaveable { mutableStateOf("101325") }
    var actualTemperature by rememberSaveable { mutableStateOf("293.15") }
    var targetPressure by rememberSaveable { mutableStateOf("101325") }
    var targetTemperature by rememberSaveable { mutableStateOf("273.15") }
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val mode = FlowToolMode.valueOf(modeName)
    val volumeFrom = VolumetricFlowUnit.valueOf(volumeFromName)
    val volumeTo = VolumetricFlowUnit.valueOf(volumeToName)
    val massFrom = MassFlowUnit.valueOf(massFromName)
    val massTo = MassFlowUnit.valueOf(massToName)
    val result: ConversionResult<Double>? = when (mode) {
        FlowToolMode.VOLUME_UNITS -> input.number()?.let { UnitConversion.volumetricFlow(it, volumeFrom, volumeTo) }
        FlowToolMode.MASS_UNITS -> input.number()?.let { UnitConversion.massFlow(it, massFrom, massTo) }
        FlowToolMode.VOLUME_MASS -> if (volumeToMass) {
            input.number()?.let { value -> density.number()?.let { FlowAndLevel.massFlowFromVolumetric(value / 3600.0, it) } }
        } else input.number()?.let { value -> density.number()?.let { FlowAndLevel.volumetricFlowFromMass(value / 3600.0, it) } }
        FlowToolMode.REFERENCE_CONDITIONS -> input.number()?.let { value ->
            val actualP = actualPressure.number()
            val actualT = actualTemperature.number()
            val targetP = targetPressure.number()
            val targetT = targetTemperature.number()
            if (actualP == null || actualT == null || targetP == null || targetT == null) null
            else FlowAndLevel.gasVolumetricFlowAtReference(
                actualCubicMetersPerSecond = value / 3600.0,
                actual = GasReferenceConditions(actualP, actualT, "输入工况"),
                target = GasReferenceConditions(targetP, targetT, "目标参考条件"),
            )
        }
    }
    val outputUnit = when (mode) {
        FlowToolMode.VOLUME_UNITS -> volumetricFlowLabel(volumeTo)
        FlowToolMode.MASS_UNITS -> massFlowLabel(massTo)
        FlowToolMode.VOLUME_MASS -> if (volumeToMass) "kg/h" else "m³/h"
        FlowToolMode.REFERENCE_CONDITIONS -> "m³/h"
    }
    val resultFormatter: (Double) -> String = when (mode) {
        FlowToolMode.VOLUME_UNITS, FlowToolMode.MASS_UNITS -> { value -> value.format(decimals) }
        FlowToolMode.VOLUME_MASS, FlowToolMode.REFERENCE_CONDITIONS -> { value -> (value * 3600.0).format(decimals) }
    }
    val inputSummary = when (mode) {
        FlowToolMode.VOLUME_UNITS -> "$input ${volumetricFlowLabel(volumeFrom)}"
        FlowToolMode.MASS_UNITS -> "$input ${massFlowLabel(massFrom)}"
        FlowToolMode.VOLUME_MASS -> "$input ${if (volumeToMass) "m³/h" else "kg/h"}；密度 $density kg/m³"
        FlowToolMode.REFERENCE_CONDITIONS -> "$input m³/h；输入工况 $actualPressure Pa / $actualTemperature K；目标工况 $targetPressure Pa / $targetTemperature K"
    }
    val conditionSummary = when (mode) {
        FlowToolMode.VOLUME_UNITS -> "体积流量 ${volumetricFlowLabel(volumeFrom)} → ${volumetricFlowLabel(volumeTo)}"
        FlowToolMode.MASS_UNITS -> "质量流量 ${massFlowLabel(massFrom)} → ${massFlowLabel(massTo)}"
        FlowToolMode.VOLUME_MASS -> "${if (volumeToMass) "体积 → 质量" else "质量 → 体积"}；显式密度换算"
        FlowToolMode.REFERENCE_CONDITIONS -> "绝对压力与绝对温度；输入工况 → 目标参考条件"
    }
    CalculatorColumn {
        FieldChoiceButton("模式", flowModeLabel(mode), "flow_mode") { choiceDialog = "mode" }
        when (mode) {
            FlowToolMode.VOLUME_UNITS -> {
                NumberField("体积流量", input, "flow_input") { input = it }
                FieldChoiceButton("从", volumetricFlowLabel(volumeFrom), "flow_volume_from") { choiceDialog = "volume_from" }
                FieldChoiceButton("到", volumetricFlowLabel(volumeTo), "flow_volume_to") { choiceDialog = "volume_to" }
            }
            FlowToolMode.MASS_UNITS -> {
                NumberField("质量流量", input, "flow_input") { input = it }
                FieldChoiceButton("从", massFlowLabel(massFrom), "flow_mass_from") { choiceDialog = "mass_from" }
                FieldChoiceButton("到", massFlowLabel(massTo), "flow_mass_to") { choiceDialog = "mass_to" }
            }
            FlowToolMode.VOLUME_MASS -> {
                Text("跨维换算必须显式输入当前介质密度。")
                OutlinedButton(onClick = { volumeToMass = !volumeToMass }, modifier = Modifier.fillMaxWidth()) { Text(if (volumeToMass) "m³/h → kg/h" else "kg/h → m³/h") }
                NumberField(if (volumeToMass) "体积流量（m³/h）" else "质量流量（kg/h）", input, "flow_input") { input = it }
                NumberField("密度（kg/m³）", density, "flow_density") { density = it }
            }
            FlowToolMode.REFERENCE_CONDITIONS -> {
                Text("气体标况/工况换算必须使用绝对压力与绝对温度；不进行表压猜测。")
                NumberField("输入工况体积流量（m³/h）", input, "flow_input") { input = it }
                NumberField("输入绝对压力（Pa）", actualPressure, "flow_actual_pressure") { actualPressure = it }
                NumberField("输入绝对温度（K）", actualTemperature, "flow_actual_temperature") { actualTemperature = it }
                NumberField("目标绝对压力（Pa）", targetPressure, "flow_target_pressure") { targetPressure = it }
                NumberField("目标绝对温度（K）", targetTemperature, "flow_target_temperature") { targetTemperature = it }
                OutlinedButton(
                    onClick = {
                        val oldPressure = actualPressure
                        val oldTemperature = actualTemperature
                        actualPressure = targetPressure
                        actualTemperature = targetTemperature
                        targetPressure = oldPressure
                        targetTemperature = oldTemperature
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("交换输入工况与目标条件") }
            }
        }
        ConversionResultConsole(
            result = result,
            unit = outputUnit,
            inputSummary = inputSummary,
            conditionSummary = conditionSummary,
            formatValue = resultFormatter,
            emptyMessage = "请输入当前模式所需的有效流量和条件",
        )
    }
    when (choiceDialog) {
        "mode" -> FieldChoiceDialog(
            title = "选择流量工具模式",
            choices = FlowToolMode.entries.map { FieldChoice(it, flowModeLabel(it), "flow_mode_${it.name}") },
            selected = mode,
            onSelect = { selected -> modeName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "volume_from" -> FieldChoiceDialog(
            title = "选择体积流量输入单位",
            choices = VolumetricFlowUnit.entries.map { FieldChoice(it, volumetricFlowLabel(it), "flow_volume_from_${it.name}") },
            selected = volumeFrom,
            onSelect = { selected -> volumeFromName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "volume_to" -> FieldChoiceDialog(
            title = "选择体积流量输出单位",
            choices = VolumetricFlowUnit.entries.map { FieldChoice(it, volumetricFlowLabel(it), "flow_volume_to_${it.name}") },
            selected = volumeTo,
            onSelect = { selected -> volumeToName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "mass_from" -> FieldChoiceDialog(
            title = "选择质量流量输入单位",
            choices = MassFlowUnit.entries.map { FieldChoice(it, massFlowLabel(it), "flow_mass_from_${it.name}") },
            selected = massFrom,
            onSelect = { selected -> massFromName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "mass_to" -> FieldChoiceDialog(
            title = "选择质量流量输出单位",
            choices = MassFlowUnit.entries.map { FieldChoice(it, massFlowLabel(it), "flow_mass_to_${it.name}") },
            selected = massTo,
            onSelect = { selected -> massToName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        else -> Unit
    }
}

@Composable
private fun DifferentialPressureFlowCalculator() {
    val decimals = LocalDisplayDecimals.current
    var input by rememberSaveable { mutableStateOf("12") }
    var inputModeName by rememberSaveable { mutableStateOf(DifferentialInputMode.MILLIAMP.name) }
    var locationName by rememberSaveable { mutableStateOf(SquareRootLocation.DCS.name) }
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val location = SquareRootLocation.valueOf(locationName)
    val inputMode = DifferentialInputMode.valueOf(inputModeName)
    CalculatorColumn {
        FieldChoiceButton("输入类型", differentialInputLabel(inputMode), "dp_input_mode") { choiceDialog = "input_mode" }
        NumberField(differentialInputFieldLabel(inputMode), input, "dp_flow_ma") { input = it }
        FieldChoiceButton("开方位置", squareRootLocationLabel(location), "dp_square_root_location") { choiceDialog = "location" }
        when (inputMode) {
            DifferentialInputMode.MILLIAMP -> {
                val result = input.number()?.let { FlowAndLevel.differentialPressureFlow(it, location) }
                ConversionResultConsole(
                    result = result,
                    unit = "差压 / 流量 (%)",
                    inputSummary = "$input mA",
                    conditionSummary = "开方位置 ${squareRootLocationLabel(location)}",
                    formatValue = {
                        "差压 ${it.differentialPressurePercent.format(decimals)}；流量 ${it.flowPercent?.format(decimals) ?: "未开方"}${if (it.flowPercent == null) "" else "%"}"
                    },
                    emptyMessage = "请输入有效的 4–20 mA",
                )
            }
            DifferentialInputMode.DIFFERENTIAL_PERCENT -> {
                val result = input.number()?.let(FlowAndLevel::flowPercentFromDifferentialPressurePercent)
                val flow = (result as? ConversionResult.Success<Double>)?.value
                val current = input.number()?.let { percentage ->
                    val signalPercentage = if (location == SquareRootLocation.TRANSMITTER) flow else percentage
                    signalPercentage?.let { (LinearScale.map(it, 0.0, 100.0, 4.0, 20.0) as? CalculationResult.Success<Double>)?.value }
                }
                ConversionResultConsole(
                    result = result,
                    unit = "%",
                    inputSummary = "$input %（差压）",
                    conditionSummary = "开方位置 ${squareRootLocationLabel(location)}；对应输出 ${current?.format(decimals) ?: "—"} mA",
                    formatValue = { it.format(decimals) },
                    emptyMessage = "请输入 0–100% 的有效差压",
                )
            }
            DifferentialInputMode.FLOW_PERCENT -> {
                val result = input.number()?.let(FlowAndLevel::differentialPressurePercentFromFlowPercent)
                val differential = (result as? ConversionResult.Success<Double>)?.value
                val current = input.number()?.let { flow ->
                    val signalPercentage = if (location == SquareRootLocation.TRANSMITTER) flow else differential
                    signalPercentage?.let { (LinearScale.map(it, 0.0, 100.0, 4.0, 20.0) as? CalculationResult.Success<Double>)?.value }
                }
                ConversionResultConsole(
                    result = result,
                    unit = "%",
                    inputSummary = "$input %（流量）",
                    conditionSummary = "开方位置 ${squareRootLocationLabel(location)}；对应输出 ${current?.format(decimals) ?: "—"} mA",
                    formatValue = { it.format(decimals) },
                    emptyMessage = "请输入 0–100% 的有效流量",
                )
            }
        }
        Text("变送器与 DCS 不得重复开方。")
    }
    when (choiceDialog) {
        "input_mode" -> FieldChoiceDialog(
            title = "选择差压流量输入类型",
            choices = DifferentialInputMode.entries.map { FieldChoice(it, differentialInputLabel(it), "dp_input_mode_${it.name}") },
            selected = inputMode,
            onSelect = { selected -> inputModeName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        "location" -> FieldChoiceDialog(
            title = "选择开方位置",
            choices = SquareRootLocation.entries.map { FieldChoice(it, squareRootLocationLabel(it), "dp_square_root_location_${it.name}") },
            selected = location,
            onSelect = { selected -> locationName = selected.name; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
        else -> Unit
    }
}

@Composable
private fun LevelCalculator() {
    val decimals = LocalDisplayDecimals.current
    var height by rememberSaveable { mutableStateOf("1") }
    var density by rememberSaveable { mutableStateOf("1000") }
    var useSpecificGravity by rememberSaveable { mutableStateOf(false) }
    var gravity by rememberSaveable { mutableStateOf("9.80665") }
    var positive by rememberSaveable { mutableStateOf("0") }
    var negative by rememberSaveable { mutableStateOf("0") }
    var milliamp by rememberSaveable { mutableStateOf("12") }
    var singleInput by rememberSaveable { mutableStateOf("1") }
    var heightToPressure by rememberSaveable { mutableStateOf(true) }
    var choiceDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val effectiveDensity = density.number()?.let { if (useSpecificGravity) it * 1000.0 else it }
    val result = height.number()?.let { h ->
        effectiveDensity?.let { d ->
            positive.number()?.let { p ->
                negative.number()?.let { n ->
                    gravity.number()?.let { g -> FlowAndLevel.differentialLevelRange(h, d, p, n, g) }
                }
            }
        }
    }
    CalculatorColumn {
        NumberField("测量高度（m）", height, "level_height") { height = it }
        FieldChoiceButton("密度输入", if (useSpecificGravity) "比重 SG" else "密度 kg/m³", "level_density_mode") { choiceDialog = "density_mode" }
        NumberField(if (useSpecificGravity) "介质比重 SG" else "介质密度（kg/m³）", density, "level_density") { density = it }
        NumberField("重力加速度 g（m/s²）", gravity, "level_gravity") { gravity = it }
        NumberField("正压侧附加静压（Pa）", positive, "level_positive") { positive = it }
        NumberField("负压侧附加静压（Pa）", negative, "level_negative") { negative = it }
        val range = (result as? ConversionResult.Success)?.value
        NumberField("实测电流（mA）", milliamp, "level_milliamp") { milliamp = it }
        val currentPressure = range?.let { limits ->
            milliamp.number()?.takeIf { it in 4.0..20.0 }?.let { current ->
                (LinearScale.map(current, 4.0, 20.0, limits.lowerRangePascal, limits.upperRangePascal) as? CalculationResult.Success<Double>)?.value
            }
        }
        val levelPercent = milliamp.number()?.takeIf { it in 4.0..20.0 }?.let { current ->
            (LinearScale.map(current, 4.0, 20.0, 0.0, 100.0) as? CalculationResult.Success<Double>)?.value
        }
        val indicatedHeight = levelPercent?.let { percent -> height.number()?.times(percent / 100.0) }
        OutlinedButton(onClick = { heightToPressure = !heightToPressure }, modifier = Modifier.fillMaxWidth()) {
            Text(if (heightToPressure) "单点换算：高度 → 压力" else "单点换算：压力 → 高度")
        }
        NumberField(if (heightToPressure) "单点高度（m）" else "单点压力（Pa）", singleInput, "level_single_input") { singleInput = it }
        val singleResult = singleInput.number()?.let { value ->
            effectiveDensity?.let { d ->
                gravity.number()?.let { g ->
                    if (heightToPressure) FlowAndLevel.hydrostaticPressure(value, d, g)
                    else FlowAndLevel.heightFromHydrostaticPressure(value, d, g)
                }
            }
        }
        val currentSummary = if (currentPressure != null && indicatedHeight != null) {
            "实测电流 $milliamp mA → 差压 ${currentPressure.format(decimals)} Pa；液位 ${levelPercent.format(decimals)}% / ${indicatedHeight.format(decimals)} m"
        } else {
            "实测电流 $milliamp mA：请输入 4–20 mA 范围内的有效电流"
        }
        val singleSummary = (singleResult as? ConversionResult.Success<Double>)?.value?.let {
            "单点 $singleInput ${if (heightToPressure) "m" else "Pa"} → ${it.format(decimals)} ${if (heightToPressure) "Pa" else "m"}"
        } ?: "单点换算：${conversionError(singleResult)}"
        val rangePresentation = conversionConsolePresentation(
            result = result,
            unit = "Pa",
            inputSummary = "高度 $height m；密度 $density ${if (useSpecificGravity) "SG" else "kg/m³"}；正压 $positive Pa；负压 $negative Pa",
            conditionSummary = "差压量程对象；$currentSummary；$singleSummary；依据 P=ρgh",
            formatValue = {
                "${it.lowerRangePascal.format(decimals)} ～ ${it.upperRangePascal.format(decimals)}"
            },
            emptyMessage = "请输入有效的液位高度、密度、静压和重力条件",
        )
        val subResultErrors = buildList {
            if (currentPressure == null || indicatedHeight == null) add("实测电流换算无效")
            if (singleResult !is ConversionResult.Success<Double>) add("单点换算无效")
        }
        val overallStatus = if (rangePresentation.status == FieldStatus.ERROR || subResultErrors.isNotEmpty()) {
            FieldStatus.ERROR
        } else {
            rangePresentation.status
        }
        val overallStatusText = if (subResultErrors.isNotEmpty()) {
            (listOf(rangePresentation.statusText).takeUnless { rangePresentation.status == FieldStatus.SUCCESS }.orEmpty() + subResultErrors)
                .joinToString("；")
        } else {
            rangePresentation.statusText
        }
        ResultConsole(
            value = rangePresentation.value,
            unit = rangePresentation.unit,
            supporting = rangePresentation.supporting,
            status = overallStatus,
            statusText = overallStatusText,
            copyText = "${rangePresentation.copyText}；电流状态：$currentSummary；单点状态：$singleSummary；总体状态：$overallStatusText",
        )
    }

    if (choiceDialog == "density_mode") {
        FieldChoiceDialog(
            title = "选择密度输入方式",
            choices = listOf(false to "密度 kg/m³", true to "比重 SG").map { (value, label) ->
                FieldChoice(value, label, "level_density_mode_$value")
            },
            selected = useSpecificGravity,
            onSelect = { selected -> useSpecificGravity = selected; choiceDialog = null },
            onDismiss = { choiceDialog = null },
        )
    }
}

@Composable
private fun FavoriteButton(model: MainViewModel, tool: ToolDefinition) {
    val shortcuts by model.shortcuts.collectAsState()
    val favorite = shortcuts.firstOrNull { it.key == tool.id }?.favorite == true
    OutlinedButton(onClick = { model.toggleFavorite(tool.id, !favorite) }, modifier = Modifier.fillMaxWidth().testTag("favorite_tool")) {
        Text(if (favorite) "取消收藏" else "收藏此工具")
    }
}

@Composable
private fun CalculatorColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

private data class ConversionConsolePresentation(
    val value: String,
    val unit: String,
    val supporting: String,
    val status: FieldStatus,
    val statusText: String,
    val copyText: String,
)

private fun <T> conversionConsolePresentation(
    result: ConversionResult<T>?,
    unit: String,
    inputSummary: String,
    conditionSummary: String,
    formatValue: (T) -> String,
    emptyMessage: String,
): ConversionConsolePresentation {
    val status = when (result) {
        null, is ConversionResult.InvalidInput -> FieldStatus.ERROR
        is ConversionResult.OutOfRange, is ConversionResult.Ambiguous -> FieldStatus.WARNING
        is ConversionResult.Success -> FieldStatus.SUCCESS
    }
    val value = (result as? ConversionResult.Success<T>)?.value?.let(formatValue) ?: "—"
    val statusText = when (result) {
        null -> emptyMessage
        is ConversionResult.InvalidInput -> result.explanation
        is ConversionResult.OutOfRange -> "超出适用范围：${result.minimum} ～ ${result.maximum}"
        is ConversionResult.Ambiguous -> "结果存在歧义：${result.candidates.joinToString()}；${result.explanation}"
        is ConversionResult.Success -> "换算成功"
    }
    val supporting = "输入：$inputSummary；条件：$conditionSummary"
    return ConversionConsolePresentation(
        value = value,
        unit = unit,
        supporting = supporting,
        status = status,
        statusText = statusText,
        copyText = "结果：$value $unit；$supporting；状态：$statusText",
    )
}

@Composable
private fun <T> ConversionResultConsole(
    result: ConversionResult<T>?,
    unit: String,
    inputSummary: String,
    conditionSummary: String,
    formatValue: (T) -> String,
    emptyMessage: String = "请输入有效数字",
) {
    val presentation = conversionConsolePresentation(
        result = result,
        unit = unit,
        inputSummary = inputSummary,
        conditionSummary = conditionSummary,
        formatValue = formatValue,
        emptyMessage = emptyMessage,
    )
    ResultConsole(
        value = presentation.value,
        unit = presentation.unit,
        supporting = presentation.supporting,
        status = presentation.status,
        statusText = presentation.statusText,
        copyText = presentation.copyText,
    )
}

private fun conversionError(result: ConversionResult<*>?): String = when (result) {
    null -> "请输入有效数字"
    is ConversionResult.OutOfRange -> "超出适用范围：${result.minimum} ～ ${result.maximum}"
    is ConversionResult.Ambiguous -> "结果存在歧义：${result.candidates.joinToString()}；${result.explanation}"
    is ConversionResult.InvalidInput -> result.explanation
    is ConversionResult.Success -> ""
}

private fun String.number(): Double? = trim().replace(',', '.').toDoubleOrNull()

private fun linkedSignalResult(
    input: Double?,
    inputMode: SignalInputMode,
    signalMinimum: Double?,
    signalMaximum: Double?,
    engineeringMinimum: Double?,
    engineeringMaximum: Double?,
): SignalLinkedResult? {
    if (input == null || signalMinimum == null || signalMaximum == null ||
        engineeringMinimum == null || engineeringMaximum == null
    ) return null
    fun mapped(value: Double, fromMinimum: Double, fromMaximum: Double, toMinimum: Double, toMaximum: Double): Double? =
        (LinearScale.map(value, fromMinimum, fromMaximum, toMinimum, toMaximum) as? CalculationResult.Success<Double>)?.value
    return when (inputMode) {
        SignalInputMode.SIGNAL -> {
            val percentage = mapped(input, signalMinimum, signalMaximum, 0.0, 100.0) ?: return null
            val engineering = mapped(input, signalMinimum, signalMaximum, engineeringMinimum, engineeringMaximum) ?: return null
            SignalLinkedResult(input, percentage, engineering)
        }
        SignalInputMode.PERCENTAGE -> {
            val signal = mapped(input, 0.0, 100.0, signalMinimum, signalMaximum) ?: return null
            val engineering = mapped(input, 0.0, 100.0, engineeringMinimum, engineeringMaximum) ?: return null
            SignalLinkedResult(signal, input, engineering)
        }
        SignalInputMode.ENGINEERING -> {
            val percentage = mapped(input, engineeringMinimum, engineeringMaximum, 0.0, 100.0) ?: return null
            val signal = mapped(input, engineeringMinimum, engineeringMaximum, signalMinimum, signalMaximum) ?: return null
            SignalLinkedResult(signal, percentage, input)
        }
    }
}

private fun signalInputModeLabel(mode: SignalInputMode): String = when (mode) {
    SignalInputMode.SIGNAL -> "信号"
    SignalInputMode.PERCENTAGE -> "百分比"
    SignalInputMode.ENGINEERING -> "工程量"
}

private fun signalInputLabel(mode: SignalInputMode, signalUnit: String, engineeringUnit: String): String = when (mode) {
    SignalInputMode.SIGNAL -> "输入信号（$signalUnit）"
    SignalInputMode.PERCENTAGE -> "输入百分比（%）"
    SignalInputMode.ENGINEERING -> "输入工程量（$engineeringUnit）"
}

private fun rtdLeadModeLabel(mode: RtdLeadMode): String = when (mode) {
    RtdLeadMode.NONE -> "不启用"
    RtdLeadMode.TWO_WIRE -> "二线制误差"
    RtdLeadMode.THREE_WIRE -> "三线制线阻比较"
    RtdLeadMode.FOUR_WIRE -> "四线制检查"
}

private fun temperatureUnitLabel(unit: TemperatureUnit): String = when (unit) {
    TemperatureUnit.CELSIUS -> "℃"
    TemperatureUnit.FAHRENHEIT -> "℉"
    TemperatureUnit.KELVIN -> "K"
}

private fun pressureUnitLabel(unit: PressureUnit): String = when (unit) {
    PressureUnit.PASCAL -> "Pa"
    PressureUnit.KILOPASCAL -> "kPa"
    PressureUnit.MEGAPASCAL -> "MPa"
    PressureUnit.BAR -> "bar"
    PressureUnit.MILLIBAR -> "mbar"
    PressureUnit.PSI -> "psi"
    PressureUnit.KILOGRAM_FORCE_PER_SQUARE_CENTIMETER -> "kgf/cm²"
    PressureUnit.MILLIMETER_MERCURY_0C -> "mmHg"
    PressureUnit.MILLIMETER_WATER_4C -> "mmH₂O"
    PressureUnit.INCH_WATER_4C -> "inH₂O"
}

private fun flowModeLabel(mode: FlowToolMode): String = when (mode) {
    FlowToolMode.VOLUME_UNITS -> "体积流量单位"
    FlowToolMode.MASS_UNITS -> "质量流量单位"
    FlowToolMode.VOLUME_MASS -> "体积 ↔ 质量（需密度）"
    FlowToolMode.REFERENCE_CONDITIONS -> "标况 ↔ 工况（绝对温压）"
}

private fun volumetricFlowLabel(unit: VolumetricFlowUnit): String = when (unit) {
    VolumetricFlowUnit.CUBIC_METER_PER_SECOND -> "m³/s"
    VolumetricFlowUnit.CUBIC_METER_PER_HOUR -> "m³/h"
    VolumetricFlowUnit.LITER_PER_SECOND -> "L/s"
    VolumetricFlowUnit.LITER_PER_MINUTE -> "L/min"
    VolumetricFlowUnit.LITER_PER_HOUR -> "L/h"
}

private fun massFlowLabel(unit: MassFlowUnit): String = when (unit) {
    MassFlowUnit.KILOGRAM_PER_SECOND -> "kg/s"
    MassFlowUnit.KILOGRAM_PER_HOUR -> "kg/h"
    MassFlowUnit.TONNE_PER_HOUR -> "t/h"
}

private fun differentialInputLabel(mode: DifferentialInputMode): String = when (mode) {
    DifferentialInputMode.MILLIAMP -> "4–20 mA"
    DifferentialInputMode.DIFFERENTIAL_PERCENT -> "差压百分比"
    DifferentialInputMode.FLOW_PERCENT -> "流量百分比"
}

private fun differentialInputFieldLabel(mode: DifferentialInputMode): String = when (mode) {
    DifferentialInputMode.MILLIAMP -> "实测电流（mA）"
    DifferentialInputMode.DIFFERENTIAL_PERCENT -> "差压（%）"
    DifferentialInputMode.FLOW_PERCENT -> "流量（%）"
}

private fun squareRootLocationLabel(location: SquareRootLocation): String = when (location) {
    SquareRootLocation.NONE -> "当前工具（设备与 DCS 均未开方）"
    SquareRootLocation.TRANSMITTER -> "变送器"
    SquareRootLocation.DCS -> "DCS"
}

private fun ResistanceThermometerType.toDiagnosticSensorType(): TemperatureSensorType = when (this) {
    ResistanceThermometerType.PT100 -> TemperatureSensorType.PT100
    ResistanceThermometerType.PT500 -> TemperatureSensorType.PT500
    ResistanceThermometerType.PT1000 -> TemperatureSensorType.PT1000
    ResistanceThermometerType.CU50 -> TemperatureSensorType.CU50
    ResistanceThermometerType.CU100 -> TemperatureSensorType.CU100
}

private fun ThermocoupleType.toDiagnosticSensorType(): TemperatureSensorType = when (this) {
    ThermocoupleType.B -> TemperatureSensorType.TC_B
    ThermocoupleType.E -> TemperatureSensorType.TC_E
    ThermocoupleType.J -> TemperatureSensorType.TC_J
    ThermocoupleType.K -> TemperatureSensorType.TC_K
    ThermocoupleType.N -> TemperatureSensorType.TC_N
    ThermocoupleType.R -> TemperatureSensorType.TC_R
    ThermocoupleType.S -> TemperatureSensorType.TC_S
    ThermocoupleType.T -> TemperatureSensorType.TC_T
}
