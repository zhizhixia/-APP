package cn.xzh.thermalassistant

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import cn.xzh.thermalassistant.diagnostic.EvidenceKey
import cn.xzh.thermalassistant.diagnostic.EvidenceStatus
import cn.xzh.thermalassistant.diagnostic.TemperatureLoopType
import cn.xzh.thermalassistant.diagnostic.TemperatureSymptom

@Composable
fun DiagnosticScreen(nav: NavController, model: MainViewModel) {
    val form by model.form.collectAsState()
    val wizard by model.wizard.collectAsState()
    val evidenceKeys = evidenceFor(wizard.loopType, wizard.symptom)
    AppScaffold("温度测点排查", nav) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (wizard.prefillSummary.isNotBlank()) {
                item {
                    Text(
                        "已从换算器带入：${wizard.prefillSummary}",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("diagnostic_prefill"),
                    )
                }
            }
            if (wizard.loopType == TemperatureLoopType.TEMPERATURE_TRANSMITTER ||
                wizard.loopType == TemperatureLoopType.LOCAL_VS_DCS
            ) {
                item { SectionTitle("同步实测值（可先直接检查）") }
                item { NumberField("量程下限", form.rangeMin, "range_min") { model.updateForm { s -> s.copy(rangeMin = it) } } }
                item { NumberField("量程上限", form.rangeMax, "range_max") { model.updateForm { s -> s.copy(rangeMax = it) } } }
                item { NumberField("实测电流（mA）", form.measuredMilliamp, "measured_ma") { model.updateForm { s -> s.copy(measuredMilliamp = it) } } }
                item { NumberField("DCS 示值", form.dcsValue, "dcs_value") { model.updateForm { s -> s.copy(dcsValue = it) } } }
                item {
                    Button(
                        onClick = { if (model.analyze()) nav.navigate(Routes.RESULT) },
                        modifier = Modifier.fillMaxWidth().testTag("analyze"),
                    ) { Text("快速一致性检查") }
                }
            }
            item { Text("步骤 1/3：选择回路结构", fontWeight = FontWeight.Bold) }
            items(TemperatureLoopType.entries) { type ->
                TextChoice(loopLabel(type), wizard.loopType == type, "loop_${type.name}") { model.setLoopType(type) }
            }
            item { Text("步骤 2/3：选择主要异常", fontWeight = FontWeight.Bold) }
            items(TemperatureSymptom.entries) { symptom ->
                TextChoice(symptomLabel(symptom), wizard.symptom == symptom, "symptom_${symptom.name}") {
                    model.setSymptom(symptom)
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
            item { Text("步骤 3/3：录入已知证据（未知可继续）", fontWeight = FontWeight.Bold) }
            items(evidenceKeys) { key ->
                val status = wizard.evidence[key] ?: EvidenceStatus.UNKNOWN
                OutlinedButton(
                    onClick = { model.setEvidence(key, status.next()) },
                    modifier = Modifier.fillMaxWidth().testTag("evidence_${key.name}"),
                ) { Text("${evidenceLabel(key)}：${statusLabel(status)}（点击切换）") }
            }
            form.error?.let { error ->
                item { Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("form_error")) }
            }
            item {
                Button(
                    onClick = { if (model.analyze()) nav.navigate(Routes.RESULT) },
                    modifier = Modifier.fillMaxWidth().testTag("analyze"),
                ) { Text("生成分层排查建议") }
            }
        }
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
            modifier = Modifier.fillMaxSize().padding(padding),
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
                    modifier = Modifier.fillMaxWidth().testTag("save_result"),
                ) { Text(if (saveStatus == SaveStatus.SAVING) "保存中…" else "保存记录") }
            }
            item { SectionTitle("计算事实与规则结论") }
            item { Text(current.conclusion) }
            if (current.contradictions.isNotEmpty()) {
                item { SectionTitle("矛盾点") }
                items(current.contradictions) { Text("• ${it.explanation}") }
            }
            item { SectionTitle("候选原因（不表示概率）") }
            if (current.candidateCauses.isEmpty()) item { Text("当前证据不足，尚不能形成原因结论。") }
            items(current.candidateCauses) { Text("• ${it.title}") }
            item { SectionTitle("下一步低风险检查") }
            if (current.nextChecks.isEmpty()) item { Text("当前分支已结束；如现象仍在，请复核证据时刻与测量位置。") }
            items(current.nextChecks) {
                Text("• ${it.instruction}\n  安全提示：${it.safetyNote}")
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
                    onClick = { copySummary(context, current.conclusion, current.nextChecks.map { it.instruction }) },
                    modifier = Modifier.fillMaxWidth().testTag("copy_summary"),
                ) { Text("复制排查摘要") }
            }
            if (saveStatus == SaveStatus.FAILED) item { Text("保存失败，请重试", color = MaterialTheme.colorScheme.error) }
        }
    }
}

private fun copySummary(context: Context, conclusion: String, steps: List<String>) {
    val text = buildString {
        appendLine("热控助手离线排查摘要")
        appendLine(conclusion)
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

private fun EvidenceStatus.next(): EvidenceStatus = EvidenceStatus.entries[(ordinal + 1) % EvidenceStatus.entries.size]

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
