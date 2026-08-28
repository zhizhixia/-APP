package cn.xzh.thermalassistant

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import cn.xzh.thermalassistant.data.local.DiagnosticSessionEntity
import cn.xzh.thermalassistant.data.local.KnowledgeCardEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KnowledgeScreen(nav: NavController, model: MainViewModel) {
    val allCards by model.knowledgeCards.collectAsState()
    val searchResults by model.knowledgeSearch.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = when {
        query.isNotBlank() -> searchResults
        selectedCategory != null -> allCards.filter { it.category == selectedCategory }
        else -> allCards
    }
    AppScaffold("离线知识", nav, showBottomBar = true) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("knowledge_list"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        selectedCategory = null
                        if (it.isBlank()) model.clearKnowledgeSearch() else model.searchKnowledge(it)
                    },
                    label = { Text("离线全文检索") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("knowledge_search"),
                )
            }
            if (allCards.isNotEmpty()) {
                item { StatusBadge(FieldStatus.SUCCESS, "已载入 ${allCards.size} 张离线知识卡", Modifier.testTag("knowledge_loaded")) }
            }
            if (shown.isEmpty()) {
                item { Text(if (query.isBlank()) "正在导入内置资料…" else "未找到相关资料；可从以下离线分类浏览") }
                if (query.isNotBlank()) {
                    allCards.map(KnowledgeCardEntity::category).distinct().forEach { category ->
                        item {
                            OutlinedButton(
                                onClick = { query = ""; selectedCategory = category; model.clearKnowledgeSearch() },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("查看 $category 分类") }
                        }
                    }
                }
            }
            selectedCategory?.let { category ->
                item {
                    OutlinedButton(
                        onClick = { selectedCategory = null },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("当前分类：$category｜返回全部") }
                }
            }
            items(shown, key = KnowledgeCardEntity::uid) { card ->
                Card(onClick = { nav.navigate(Routes.knowledge(card.cardId)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("knowledge_${card.cardId}")) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(card.category, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(card.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(card.summary)
                        Text("来源：${card.sourceTitle}｜${card.sourceEdition}｜审核 ${card.reviewedAt}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun KnowledgeDetailScreen(nav: NavController, model: MainViewModel, cardId: String) {
    val cards by model.knowledgeCards.collectAsState()
    val card = cards.firstOrNull { it.cardId == cardId }
    AppScaffold(card?.title ?: "知识详情", nav) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (card == null) item { Text("正在读取离线资料…") }
            else {
                item { Text(card.summary, style = MaterialTheme.typography.titleMedium) }
                card.body.split("\n\n").forEach { section -> item { Text(section) } }
                item { SectionTitle("来源与版本") }
                item { Text("${card.sourceTitle}\n${card.sourceEdition}\n${card.sourcePublisher}\n审核日期：${card.reviewedAt}") }
                item { Text("提示：资料卡用于现场辅助，设备专用阈值与接线仍应以制造商手册和现场规程为准。") }
            }
        }
    }
}

@Composable
fun HistoryScreen(nav: NavController, model: MainViewModel) {
    val history by model.history.collectAsState()
    AppScaffold("排查记录", nav, showBottomBar = true) { padding ->
        if (history.isEmpty()) FieldSection(
            "暂无排查记录",
            "完成排查后可在结果页保存，记录仅保存在本机。",
            Modifier.padding(padding).padding(20.dp).testTag("empty_history"),
        ) {}
        else LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("history_list"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(history, key = DiagnosticSessionEntity::id) { session ->
                val tag = if (session.id == history.first().id) "history_first" else "history_${session.id}"
                Card(onClick = { nav.navigate(Routes.historyDetail(session.id)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(session.summary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${loopName(session.loopType)}｜${symptomName(session.symptom)}")
                        Text(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date(session.createdAtEpochMillis)))
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryDetailScreen(nav: NavController, model: MainViewModel, sessionId: Long) {
    val history by model.history.collectAsState()
    val measurementsBySession by model.historyMeasurements.collectAsState()
    val session = history.firstOrNull { it.id == sessionId }
    val measurements = measurementsBySession[sessionId].orEmpty()
    val context = LocalContext.current
    var showDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(sessionId) { model.loadHistoryMeasurements(sessionId) }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除本地记录？") },
            text = { Text("此操作仅删除本机上的这条排查记录，无法撤销。") },
            confirmButton = { Button(onClick = { model.deleteSession(sessionId) { nav.popBackStack() }; showDelete = false }, modifier = Modifier.testTag("confirm_delete")) { Text("确认删除") } },
            dismissButton = { OutlinedButton(onClick = { showDelete = false }) { Text("取消") } },
        )
    }
    AppScaffold("记录详情", nav) { padding ->
        if (session == null) Text("正在读取记录…", modifier = Modifier.padding(padding).padding(20.dp))
        else LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text(session.summary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("history_detail_summary")) }
            item { ResultLine("回路", loopName(session.loopType)) }
            item { ResultLine("现象", symptomName(session.symptom)) }
            if (session.pointName.isNotBlank()) item { ResultLine("测点", session.pointName) }
            if (session.deviceName.isNotBlank()) item { ResultLine("设备", session.deviceName) }
            if (session.sensorType != "UNKNOWN") item { ResultLine("传感器", session.sensorType) }
            if (session.rtdWiring != "UNKNOWN") item { ResultLine("RTD 接线", session.rtdWiring) }
            if (session.coldJunctionMode != "UNKNOWN") item {
                ResultLine("冷端处理", session.coldJunctionMode + (session.coldJunctionCelsius?.let { " / ${it.format(2)} ℃" } ?: ""))
            }
            if (session.transmitterInputType != "UNKNOWN") item { ResultLine("变送器输入", session.transmitterInputType) }
            if (session.loopType == "TEMPERATURE_TRANSMITTER" || session.loopType == "LOCAL_VS_DCS") {
                item {
                    ResultLine(
                        "变送器输出",
                        "${session.transmitterOutputSignal} / ${session.transmitterSignalMinimum.format(3)}～${session.transmitterSignalMaximum.format(3)} ${session.transmitterSignalUnit}",
                    )
                }
                session.transmitterRangeMinimum?.let { minimum ->
                    session.transmitterRangeMaximum?.let { maximum ->
                        item { ResultLine("变送器量程", "${minimum.format(3)}～${maximum.format(3)} ${session.transmitterEngineeringUnit}") }
                    }
                }
                item {
                    ResultLine(
                        "DCS 输入",
                        "${session.dcsInputSignal} / ${session.dcsSignalMinimum.format(3)}～${session.dcsSignalMaximum.format(3)} ${session.dcsSignalUnit}",
                    )
                }
                session.dcsRangeMinimum?.let { minimum ->
                    session.dcsRangeMaximum?.let { maximum ->
                        item { ResultLine("DCS 量程", "${minimum.format(3)}～${maximum.format(3)} ${session.dcsEngineeringUnit}") }
                    }
                }
                item { ResultLine("DCS 处理", session.dcsProcessing) }
            }
            if (session.rangeMin != session.rangeMax) item { ResultLine("量程", "${session.rangeMin.format(3)} ～ ${session.rangeMax.format(3)}") }
            if (session.classification != "RULE_GUIDED") {
                item { ResultLine("实测电流", "${session.measuredMilliamp.format(3)} mA") }
                item { ResultLine("DCS 示值", session.dcsValue.format(3)) }
                item { ResultLine("对应工程量", session.expectedProcessValue?.format(3) ?: "—") }
                item { ResultLine("偏差", session.deviation?.format(3) ?: "—") }
            }
            if (measurements.isNotEmpty()) {
                item { SectionTitle("实测值") }
                items(measurements) { measurement ->
                    Text(
                        "• ${if (measurement.selected) "当前｜" else "历史｜"}${measurementLocationName(measurement.location)}" +
                            (measurement.locationDetail.takeIf(String::isNotBlank)?.let { "（$it）" } ?: "") + "｜${measurement.displayName}：" +
                            (measurement.contactState?.let(::contactStateName) ?: "${measurement.value?.format(4) ?: "—"} ${measurement.unit}") +
                            (measurement.note.takeIf(String::isNotBlank)?.let { "｜$it" } ?: ""),
                    )
                }
            }
            if (session.facts.isNotBlank()) { item { SectionTitle("计算事实") }; items(session.facts.lines()) { Text("• $it") } }
            if (session.missingInformation.isNotBlank()) { item { SectionTitle("缺少信息") }; items(session.missingInformation.lines()) { Text("• $it") } }
            if (session.evidenceSummary.isNotBlank()) { item { SectionTitle("证据") }; items(session.evidenceSummary.lines()) { Text("• $it") } }
            if (session.contradictions.isNotBlank()) { item { SectionTitle("矛盾点") }; items(session.contradictions.lines()) { Text("• $it") } }
            if (session.candidateCauses.isNotBlank()) { item { SectionTitle("候选原因") }; items(session.candidateCauses.lines()) { Text("• $it") } }
            if (session.nextSteps.isNotBlank()) { item { SectionTitle("下一步") }; items(session.nextSteps.lines()) { Text("• ${it.replace('｜', '\n')}") } }
            if (session.userConclusion.isNotBlank()) { item { SectionTitle("现场结论") }; item { Text(session.userConclusion) } }
            if (session.sessionNote.isNotBlank()) { item { SectionTitle("现场备注") }; item { Text(session.sessionNote) } }
            item {
                OutlinedButton(
                    onClick = { copyHistoryRecord(context, session, measurements.map { "${measurementLocationName(it.location)} ${it.locationDetail} ${it.displayName} ${it.value ?: it.contactState.orEmpty()} ${it.unit}" }) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("copy_record"),
                ) { Text("复制记录摘要") }
            }
            item { OutlinedButton(onClick = { showDelete = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_record")) { Text("删除这条本地记录") } }
        }
    }
}

@Composable
fun SettingsScreen(nav: NavController, model: MainViewModel) {
    val context = LocalContext.current
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    val versionCode = if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
    val settings by model.settings.collectAsState()
    val contentState by model.contentState.collectAsState()
    val updateStatus by model.updateStatus.collectAsState()
    var updateMessage by rememberSaveable { mutableStateOf("") }
    var selectionDialog by rememberSaveable { mutableStateOf<String?>(null) }
    val statusText = when (val status = updateStatus) {
        ContentUpdateStatus.Idle -> "尚未检查"
        ContentUpdateStatus.Checking -> "正在检查并验证资料包…"
        is ContentUpdateStatus.Success -> "已更新到 ${status.version}"
        is ContentUpdateStatus.Failure -> status.message
    }
    val statusTag = if (updateStatus is ContentUpdateStatus.Failure) "update_failure" else "update_status"
    AppScaffold("设置", nav, showBottomBar = true) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                FieldSection("隐私：离线与连接边界") {
                    Text("无账号、无广告、无遥测。网络仅在您点击检查更新时使用；应用不连接或控制 DCS/PLC。")
                }
            }
            item {
                FieldSection("显示", "适配现场光线与读数习惯。") {
                    OutlinedButton(
                        onClick = { selectionDialog = "theme" },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("setting_theme"),
                    ) { Text("主题：${themeLabel(settings.theme)}") }
                    SettingSwitch("大字号现场模式", settings.largeText, "setting_large_text") { model.updateSettings { s -> s.copy(largeText = it) } }
                    SettingSwitch("高对比度", settings.highContrast, "setting_high_contrast") { model.updateSettings { s -> s.copy(highContrast = it) } }
                    OutlinedButton(
                        onClick = { selectionDialog = "decimals" },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("setting_decimals"),
                    ) { Text("显示小数位：${settings.decimals}") }
                }
            }
            item {
                Text(
                    "版本 ${packageInfo.versionName} · 构建 $versionCode",
                    modifier = Modifier.testTag("app_version"),
                )
            }
            item {
                FieldSection("离线资料", "资料包更新仅在主动点击时联网。") {
                    Text("当前版本：${contentState?.activeVersion ?: "正在载入…"}\n上一版本：${contentState?.previousVersion ?: "无"}\n内置版本：${contentState?.builtinVersion ?: "builtin-1"}")
                    Button(
                        onClick = model::checkForContentUpdate,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("check_update"),
                    ) { Text("主动检查资料更新") }
                    OutlinedButton(
                        onClick = { model.rollbackContent { updateMessage = if (it) "已切换到上一资料版本" else "没有可回退的资料版本" } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("rollback_content"),
                    ) { Text("手动回退资料版本") }
                    if (updateMessage.isNotBlank()) Text(updateMessage, modifier = Modifier.testTag("update_message"))
                }
            }
            item {
                StatusBadge(
                    if (updateStatus is ContentUpdateStatus.Failure) FieldStatus.ERROR else FieldStatus.INFO,
                    statusText,
                    Modifier.testTag(statusTag),
                )
            }

        }
    }
    when (selectionDialog) {
        "theme" -> SettingsChoiceDialog(
            title = "选择主题",
            choices = ThemePreference.entries.map { preference ->
                FieldChoice(preference, themeLabel(preference), preference.name)
            },
            selected = settings.theme,
            onSelect = { preference ->
                model.updateSettings { it.copy(theme = preference) }
                selectionDialog = null
            },
            onDismiss = { selectionDialog = null },
            choiceTagPrefix = "setting_choice_theme_",
        )
        "decimals" -> SettingsChoiceDialog(
            title = "选择显示小数位",
            choices = (0..6).map { digits -> FieldChoice(digits, "$digits 位", digits.toString()) },
            selected = settings.decimals,
            onSelect = { digits ->
                model.updateSettings { it.copy(decimals = digits) }
                selectionDialog = null
            },
            onDismiss = { selectionDialog = null },
            choiceTagPrefix = "setting_choice_decimals_",
        )
        else -> Unit
    }
}

@Composable
private fun <T> SettingsChoiceDialog(
    title: String,
    choices: List<FieldChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    choiceTagPrefix: String = "choice_",
) {
    FieldChoiceDialog(title, choices, selected, onSelect, onDismiss, choiceTagPrefix = choiceTagPrefix)
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}

private fun themeLabel(theme: ThemePreference) = when (theme) { ThemePreference.SYSTEM -> "跟随系统"; ThemePreference.LIGHT -> "浅色"; ThemePreference.DARK -> "深色" }
private fun loopName(value: String) = runCatching { loopLabel(cn.xzh.thermalassistant.diagnostic.TemperatureLoopType.valueOf(value)) }.getOrDefault(value)
private fun symptomName(value: String) = runCatching { symptomLabel(cn.xzh.thermalassistant.diagnostic.TemperatureSymptom.valueOf(value)) }.getOrDefault(value)

private fun measurementLocationName(value: String): String = when (value) {
    "SENSOR_TERMINAL" -> "传感器端"
    "JUNCTION_BOX" -> "接线盒"
    "TRANSMITTER_INPUT" -> "变送器输入"
    "TRANSMITTER_OUTPUT" -> "变送器输出"
    "DCS_INPUT" -> "DCS 输入端"
    "LOCAL_DISPLAY" -> "就地显示"
    "PROCESS_REFERENCE" -> "工艺参考"
    else -> "自定义位置"
}

private fun contactStateName(value: String): String = when (value) {
    "OPEN" -> "断开"
    "CLOSED" -> "导通"
    "INTERMITTENT" -> "间歇"
    else -> "未知"
}

private fun copyHistoryRecord(
    context: Context,
    session: DiagnosticSessionEntity,
    measurements: List<String>,
) {
    val text = buildString {
        appendLine("热控助手排查记录")
        if (session.pointName.isNotBlank()) appendLine("测点：${session.pointName}")
        if (session.deviceName.isNotBlank()) appendLine("设备：${session.deviceName}")
        appendLine("回路：${loopName(session.loopType)}")
        appendLine("现象：${symptomName(session.symptom)}")
        appendLine("结论：${session.summary}")
        if (measurements.isNotEmpty()) {
            appendLine("实测值：")
            measurements.forEach { appendLine("- $it") }
        }
        if (session.facts.isNotBlank()) appendLine("计算事实：\n${session.facts}")
        if (session.contradictions.isNotBlank()) appendLine("矛盾点：\n${session.contradictions}")
        if (session.nextSteps.isNotBlank()) appendLine("下一步：\n${session.nextSteps}")
        append("提示：本记录为现场辅助，不替代安全规程。")
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("热控排查记录", text))
}
