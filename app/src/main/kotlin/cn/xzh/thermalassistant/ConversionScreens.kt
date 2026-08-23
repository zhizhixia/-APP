package cn.xzh.thermalassistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import cn.xzh.thermalassistant.calculation.ConversionResult
import cn.xzh.thermalassistant.calculation.FlowAndLevel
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

data class ToolDefinition(val id: String, val category: String, val title: String, val description: String)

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
            modifier = Modifier.fillMaxSize().padding(padding),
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
    val expected = model.quickExpectedValue()
    CalculatorColumn {
        Text("公式：y = y₀ + (x-x₀)×(y₁-y₀)/(x₁-x₀)")
        NumberField("工程量下限", form.rangeMin, "quick_range_min") { model.updateForm { s -> s.copy(rangeMin = it) } }
        NumberField("工程量上限", form.rangeMax, "quick_range_max") { model.updateForm { s -> s.copy(rangeMax = it) } }
        NumberField("电流（mA）", form.measuredMilliamp, "quick_measured_ma") { model.updateForm { s -> s.copy(measuredMilliamp = it) } }
        Text(expected?.let { "对应工程量：${it.format(decimals)}" } ?: "请输入有效且不退化的量程", modifier = Modifier.testTag("quick_result"), style = MaterialTheme.typography.titleMedium)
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
            onClick = { if (model.copyQuickConversionIntoDiagnostic()) nav.navigate(Routes.DIAGNOSTIC) },
            modifier = Modifier.fillMaxWidth().testTag("copy_to_diagnostic"),
        ) { Text("结构化带入排查") }
    }
}

@Composable
private fun CalibrationCalculator() {
    var points by rememberSaveable { mutableStateOf("5") }
    var inputMin by rememberSaveable { mutableStateOf("4") }
    var inputMax by rememberSaveable { mutableStateOf("20") }
    var outputMin by rememberSaveable { mutableStateOf("0") }
    var outputMax by rememberSaveable { mutableStateOf("100") }
    val result = listOf(points, inputMin, inputMax, outputMin, outputMax).map { it.number() }
        .takeIf { it.all { value -> value != null } }
        ?.let { SignalCalibration.table(it[0]!!.toInt(), it[1]!!, it[2]!!, it[3]!!, it[4]!!) }
    CalculatorColumn {
        NumberField("点数（2–21）", points, "cal_points") { points = it }
        NumberField("输入下限", inputMin, "cal_input_min") { inputMin = it }
        NumberField("输入上限", inputMax, "cal_input_max") { inputMax = it }
        NumberField("输出下限", outputMin, "cal_output_min") { outputMin = it }
        NumberField("输出上限", outputMax, "cal_output_max") { outputMax = it }
        when (result) {
            is CalculationResult.Success -> result.value.forEach { Text("${it.percentage.format(1)}%  |  ${it.inputValue.format(3)}  →  ${it.outputValue.format(3)}") }
            else -> Text("请输入有效量程；点数须为 2–21。", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun RtdCalculator(nav: NavController, model: MainViewModel) {
    var typeName by rememberSaveable { mutableStateOf(ResistanceThermometerType.PT100.name) }
    var input by rememberSaveable { mutableStateOf("100") }
    var resistanceToTemperature by rememberSaveable { mutableStateOf(true) }
    val type = ResistanceThermometerType.valueOf(typeName)
    val result = input.number()?.let {
        if (resistanceToTemperature) ResistanceThermometer.temperatureFromResistance(type, it)
        else ResistanceThermometer.resistanceFromTemperature(type, it)
    }
    val success = (result as? ConversionResult.Success)?.value
    CalculatorColumn {
        EnumCycleButton("分度号", type.name) { typeName = ResistanceThermometerType.entries[(type.ordinal + 1) % ResistanceThermometerType.entries.size].name }
        OutlinedButton(onClick = { resistanceToTemperature = !resistanceToTemperature }, modifier = Modifier.fillMaxWidth()) {
            Text(if (resistanceToTemperature) "方向：Ω → ℃（点击互换）" else "方向：℃ → Ω（点击互换）")
        }
        NumberField(if (resistanceToTemperature) "电阻（Ω）" else "温度（℃）", input, "rtd_input") { input = it }
        ConversionResultText(result, if (resistanceToTemperature) "℃" else "Ω")
        if (success != null) Button(onClick = {
            model.startDiagnosticFromTool(TemperatureLoopType.RTD_DIRECT, "${type.name}：$input ${if (resistanceToTemperature) "Ω" else "℃"} → ${success.format(3)} ${if (resistanceToTemperature) "℃" else "Ω"}")
            nav.navigate(Routes.DIAGNOSTIC)
        }, modifier = Modifier.fillMaxWidth()) { Text("带入热电阻排查") }
    }
}

@Composable
private fun ThermocoupleCalculator(nav: NavController, model: MainViewModel) {
    var typeName by rememberSaveable { mutableStateOf(ThermocoupleType.K.name) }
    var input by rememberSaveable { mutableStateOf("0") }
    var cold by rememberSaveable { mutableStateOf("0") }
    var emfToTemp by rememberSaveable { mutableStateOf(true) }
    val type = ThermocoupleType.valueOf(typeName)
    val result = input.number()?.let { value ->
        if (emfToTemp) cold.number()?.let { Thermocouple.hotJunctionTemperature(type, value, it) }
        else Thermocouple.emfFromTemperature(type, value)
    }
    val success = (result as? ConversionResult.Success)?.value
    CalculatorColumn {
        EnumCycleButton("分度号", type.name) { typeName = ThermocoupleType.entries[(type.ordinal + 1) % ThermocoupleType.entries.size].name }
        OutlinedButton(onClick = { emfToTemp = !emfToTemp }, modifier = Modifier.fillMaxWidth()) { Text(if (emfToTemp) "方向：mV + 冷端 → ℃" else "方向：℃ → 参考端 0 ℃ 的 mV") }
        NumberField(if (emfToTemp) "实测热电势（mV）" else "温度（℃）", input, "tc_input") { input = it }
        if (emfToTemp) NumberField("冷端温度（℃）", cold, "tc_cold") { cold = it }
        ConversionResultText(result, if (emfToTemp) "℃" else "mV")
        if (success != null) Button(onClick = {
            model.startDiagnosticFromTool(TemperatureLoopType.THERMOCOUPLE_DIRECT, "${type.name} 型：$input ${if (emfToTemp) "mV" else "℃"} → ${success.format(4)} ${if (emfToTemp) "℃" else "mV"}")
            nav.navigate(Routes.DIAGNOSTIC)
        }, modifier = Modifier.fillMaxWidth()) { Text("带入热电偶排查") }
    }
}

@Composable
private fun TemperatureUnitCalculator() {
    var input by rememberSaveable { mutableStateOf("0") }
    var fromName by rememberSaveable { mutableStateOf(TemperatureUnit.CELSIUS.name) }
    var toName by rememberSaveable { mutableStateOf(TemperatureUnit.FAHRENHEIT.name) }
    val from = TemperatureUnit.valueOf(fromName); val to = TemperatureUnit.valueOf(toName)
    val result = input.number()?.let { UnitConversion.temperature(it, from, to) }
    CalculatorColumn {
        NumberField("数值", input, "temperature_unit_input") { input = it }
        EnumCycleButton("从", from.name) { fromName = TemperatureUnit.entries[(from.ordinal + 1) % TemperatureUnit.entries.size].name }
        EnumCycleButton("到", to.name) { toName = TemperatureUnit.entries[(to.ordinal + 1) % TemperatureUnit.entries.size].name }
        OutlinedButton(onClick = { val old = fromName; fromName = toName; toName = old }, modifier = Modifier.fillMaxWidth()) { Text("互换单位") }
        ConversionResultText(result, to.name)
    }
}

@Composable
private fun PressureCalculator() {
    var input by rememberSaveable { mutableStateOf("1") }
    var fromName by rememberSaveable { mutableStateOf(PressureUnit.MEGAPASCAL.name) }
    var toName by rememberSaveable { mutableStateOf(PressureUnit.KILOPASCAL.name) }
    val from = PressureUnit.valueOf(fromName); val to = PressureUnit.valueOf(toName)
    val result = input.number()?.let { UnitConversion.pressure(it, from, to) }
    CalculatorColumn {
        NumberField("压力数值", input, "pressure_input") { input = it }
        EnumCycleButton("从", from.name) { fromName = PressureUnit.entries[(from.ordinal + 1) % PressureUnit.entries.size].name }
        EnumCycleButton("到", to.name) { toName = PressureUnit.entries[(to.ordinal + 1) % PressureUnit.entries.size].name }
        ConversionResultText(result, to.name)
        to.condition?.let { Text("参考条件：$it") }
    }
}

@Composable
private fun FlowCalculator() {
    var input by rememberSaveable { mutableStateOf("1") }
    var density by rememberSaveable { mutableStateOf("1000") }
    var volumeToMass by rememberSaveable { mutableStateOf(true) }
    val result = if (volumeToMass) {
        input.number()?.let { value -> density.number()?.let { FlowAndLevel.massFlowFromVolumetric(value / 3600.0, it) } }
    } else input.number()?.let { value -> density.number()?.let { FlowAndLevel.volumetricFlowFromMass(value / 3600.0, it) } }
    CalculatorColumn {
        Text("跨维换算必须显式输入工况密度。")
        OutlinedButton(onClick = { volumeToMass = !volumeToMass }, modifier = Modifier.fillMaxWidth()) { Text(if (volumeToMass) "m³/h → kg/h" else "kg/h → m³/h") }
        NumberField(if (volumeToMass) "体积流量（m³/h）" else "质量流量（kg/h）", input, "flow_input") { input = it }
        NumberField("密度（kg/m³）", density, "flow_density") { density = it }
        val converted = (result as? ConversionResult.Success)?.value?.times(3600.0)
        Text(converted?.let { "结果：${it.format(3)} ${if (volumeToMass) "kg/h" else "m³/h"}" } ?: conversionError(result))
    }
}

@Composable
private fun DifferentialPressureFlowCalculator() {
    var milliamp by rememberSaveable { mutableStateOf("12") }
    var locationName by rememberSaveable { mutableStateOf(SquareRootLocation.DCS.name) }
    val location = SquareRootLocation.valueOf(locationName)
    val result = milliamp.number()?.let { FlowAndLevel.differentialPressureFlow(it, location) }
    CalculatorColumn {
        NumberField("实测电流（mA）", milliamp, "dp_flow_ma") { milliamp = it }
        EnumCycleButton("开方位置", location.name) { locationName = SquareRootLocation.entries[(location.ordinal + 1) % SquareRootLocation.entries.size].name }
        val value = (result as? ConversionResult.Success)?.value
        Text(value?.let { "差压：${it.differentialPressurePercent.format(2)}%\n流量：${it.flowPercent?.format(2) ?: "未开方"}%" } ?: conversionError(result))
        Text("变送器与 DCS 不得重复开方。")
    }
}

@Composable
private fun LevelCalculator() {
    var height by rememberSaveable { mutableStateOf("1") }
    var density by rememberSaveable { mutableStateOf("1000") }
    var positive by rememberSaveable { mutableStateOf("0") }
    var negative by rememberSaveable { mutableStateOf("0") }
    val result = height.number()?.let { h -> density.number()?.let { d -> positive.number()?.let { p -> negative.number()?.let { n -> FlowAndLevel.differentialLevelRange(h, d, p, n) } } } }
    CalculatorColumn {
        NumberField("测量高度（m）", height, "level_height") { height = it }
        NumberField("介质密度（kg/m³）", density, "level_density") { density = it }
        NumberField("正压侧附加静压（Pa）", positive, "level_positive") { positive = it }
        NumberField("负压侧附加静压（Pa）", negative, "level_negative") { negative = it }
        val range = (result as? ConversionResult.Success)?.value
        Text(range?.let { "差压量程：${it.lowerRangePascal.format(2)} ～ ${it.upperRangePascal.format(2)} Pa" } ?: conversionError(result))
        Text("依据 P=ρgh；密闭容器湿腿、密度变化需按实际条件确认。")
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

@Composable
private fun EnumCycleButton(label: String, value: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text("$label：$value（点击切换）") }
}

@Composable
private fun ConversionResultText(result: ConversionResult<Double>?, unit: String) {
    val decimals = LocalDisplayDecimals.current
    Text(
        text = (result as? ConversionResult.Success)?.value?.let { "结果：${it.format(decimals)} $unit" } ?: conversionError(result),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.testTag("conversion_result"),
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
