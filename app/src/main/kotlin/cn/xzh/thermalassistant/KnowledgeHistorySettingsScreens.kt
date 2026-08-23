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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    val shown = if (query.isBlank()) allCards else searchResults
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
                        if (it.isBlank()) model.clearKnowledgeSearch() else model.searchKnowledge(it)
                    },
                    label = { Text("离线全文检索") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("knowledge_search"),
                )
            }
            if (allCards.isNotEmpty()) {
                item { Text("已载入 ${allCards.size} 张离线知识卡", modifier = Modifier.testTag("knowledge_loaded")) }
            }
            if (shown.isEmpty()) item { Text(if (query.isBlank()) "正在导入内置资料…" else "未找到相关资料") }
            items(shown, key = KnowledgeCardEntity::uid) { card ->
                Card(onClick = { nav.navigate(Routes.knowledge(card.cardId)) }, modifier = Modifier.fillMaxWidth().testTag("knowledge_${card.cardId}")) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(card.category, color = MaterialTheme.colorScheme.primary)
                        Text(card.title, fontWeight = FontWeight.Bold)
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
        if (history.isEmpty()) Text("还没有保存的排查记录", modifier = Modifier.padding(padding).padding(20.dp).testTag("empty_history"))
        else LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("history_list"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(history, key = DiagnosticSessionEntity::id) { session ->
                val tag = if (session.id == history.first().id) "history_first" else "history_${session.id}"
                Card(onClick = { nav.navigate(Routes.historyDetail(session.id)) }, modifier = Modifier.fillMaxWidth().testTag(tag)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(session.summary, fontWeight = FontWeight.Bold)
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
    val session = history.firstOrNull { it.id == sessionId }
    var showDelete by rememberSaveable { mutableStateOf(false) }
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
            if (session.rangeMin != session.rangeMax) item { ResultLine("量程", "${session.rangeMin.format(3)} ～ ${session.rangeMax.format(3)}") }
            if (session.classification != "RULE_GUIDED") {
                item { ResultLine("实测电流", "${session.measuredMilliamp.format(3)} mA") }
                item { ResultLine("DCS 示值", session.dcsValue.format(3)) }
                item { ResultLine("对应工程量", session.expectedProcessValue?.format(3) ?: "—") }
                item { ResultLine("偏差", session.deviation?.format(3) ?: "—") }
            }
            if (session.evidenceSummary.isNotBlank()) { item { SectionTitle("证据") }; items(session.evidenceSummary.lines()) { Text("• $it") } }
            if (session.contradictions.isNotBlank()) { item { SectionTitle("矛盾点") }; items(session.contradictions.lines()) { Text("• $it") } }
            if (session.candidateCauses.isNotBlank()) { item { SectionTitle("候选原因") }; items(session.candidateCauses.lines()) { Text("• $it") } }
            if (session.nextSteps.isNotBlank()) { item { SectionTitle("下一步") }; items(session.nextSteps.lines()) { Text("• ${it.replace('｜', '\n')}") } }
            if (session.userConclusion.isNotBlank()) { item { SectionTitle("现场结论") }; item { Text(session.userConclusion) } }
            item { OutlinedButton(onClick = { showDelete = true }, modifier = Modifier.fillMaxWidth().testTag("delete_record")) { Text("删除这条本地记录") } }
        }
    }
}

@Composable
fun SettingsScreen(nav: NavController, model: MainViewModel) {
    val settings by model.settings.collectAsState()
    val contentState by model.contentState.collectAsState()
    val updateStatus by model.updateStatus.collectAsState()
    var updateMessage by rememberSaveable { mutableStateOf("") }
    AppScaffold("设置", nav, showBottomBar = true) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { SectionTitle("显示") }
            item {
                OutlinedButton(
                    onClick = { model.updateSettings { it.copy(theme = ThemePreference.entries[(it.theme.ordinal + 1) % ThemePreference.entries.size]) } },
                    modifier = Modifier.fillMaxWidth().testTag("setting_theme"),
                ) { Text("主题：${themeLabel(settings.theme)}（点击切换）") }
            }
            item { SettingSwitch("大字号现场模式", settings.largeText, "setting_large_text") { model.updateSettings { s -> s.copy(largeText = it) } } }
            item { SettingSwitch("高对比度", settings.highContrast, "setting_high_contrast") { model.updateSettings { s -> s.copy(highContrast = it) } } }
            item {
                OutlinedButton(
                    onClick = { model.updateSettings { it.copy(decimals = if (it.decimals == 6) 0 else it.decimals + 1) } },
                    modifier = Modifier.fillMaxWidth().testTag("setting_decimals"),
                ) { Text("显示小数位：${settings.decimals}（点击调整）") }
            }
            item { SectionTitle("离线资料") }
            item { Text("当前版本：${contentState?.activeVersion ?: "正在载入…"}\n上一版本：${contentState?.previousVersion ?: "无"}\n内置版本：${contentState?.builtinVersion ?: "builtin-1"}") }
            item {
                Button(
                    onClick = model::checkForContentUpdate,
                    modifier = Modifier.fillMaxWidth().testTag("check_update"),
                ) { Text("主动检查资料更新") }
            }
            item {
                val statusText = when (val status = updateStatus) {
                    ContentUpdateStatus.Idle -> "尚未检查"
                    ContentUpdateStatus.Checking -> "正在检查并验证资料包…"
                    is ContentUpdateStatus.Success -> "已更新到 ${status.version}"
                    is ContentUpdateStatus.Failure -> status.message
                }
                val statusTag = if (updateStatus is ContentUpdateStatus.Failure) "update_failure" else "update_status"
                Text(statusText, modifier = Modifier.testTag(statusTag))
            }
            item {
                OutlinedButton(
                    onClick = { model.rollbackContent { updateMessage = if (it) "已切换到上一资料版本" else "没有可回退的资料版本" } },
                    modifier = Modifier.fillMaxWidth().testTag("rollback_content"),
                ) { Text("手动回退资料版本") }
            }
            if (updateMessage.isNotBlank()) item { Text(updateMessage, modifier = Modifier.testTag("update_message")) }
            item { Text("隐私：无账号、无广告、无遥测。网络仅在您点击检查更新时使用；应用不连接或控制 DCS/PLC。") }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}

private fun themeLabel(theme: ThemePreference) = when (theme) { ThemePreference.SYSTEM -> "跟随系统"; ThemePreference.LIGHT -> "浅色"; ThemePreference.DARK -> "深色" }
private fun loopName(value: String) = runCatching { loopLabel(cn.xzh.thermalassistant.diagnostic.TemperatureLoopType.valueOf(value)) }.getOrDefault(value)
private fun symptomName(value: String) = runCatching { symptomLabel(cn.xzh.thermalassistant.diagnostic.TemperatureSymptom.valueOf(value)) }.getOrDefault(value)
