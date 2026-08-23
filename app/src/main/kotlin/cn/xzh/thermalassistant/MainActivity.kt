package cn.xzh.thermalassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cn.xzh.thermalassistant.data.local.DiagnosticSessionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ThermalAssistantApp() }
    }
}

private object Routes {
    const val HOME = "home"
    const val DIAGNOSTIC = "diagnostic"
    const val RESULT = "result"
    const val QUICK = "quick"
    const val HISTORY = "history"
    const val HISTORY_DETAIL = "history/{sessionId}"

    fun historyDetail(sessionId: Long) = "history/$sessionId"
}

@Composable
fun ThermalAssistantApp(model: MainViewModel = viewModel()) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = Routes.HOME) {
                composable(Routes.HOME) { HomeScreen(navController) }
                composable(Routes.DIAGNOSTIC) { DiagnosticScreen(navController, model) }
                composable(Routes.RESULT) { ResultScreen(navController, model) }
                composable(Routes.QUICK) { QuickConversionScreen(navController, model) }
                composable(Routes.HISTORY) { HistoryScreen(navController, model) }
                composable(
                    route = Routes.HISTORY_DETAIL,
                    arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                ) { entry ->
                    HistoryDetailScreen(
                        navController = navController,
                        model = model,
                        sessionId = entry.arguments?.getLong("sessionId") ?: -1L,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(navController: NavController) {
    ScreenScaffold(title = "热控助手") { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "核心计算、排查步骤和常用知识均可离线使用",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HomeEntryCard(
                title = "测点排查",
                description = "从回路、现象和实测值逐步定位温度测点问题",
                tag = "home_diagnostic",
                onClick = { navController.navigate(Routes.DIAGNOSTIC) },
            )
            HomeEntryCard(
                title = "快速换算",
                description = "先完成 4–20 mA 与工程量换算，再结构化带入排查",
                tag = "home_quick_conversion",
                onClick = { navController.navigate(Routes.QUICK) },
            )
            OutlinedButton(
                onClick = { navController.navigate(Routes.HISTORY) },
                modifier = Modifier.fillMaxWidth().testTag("home_history"),
            ) {
                Text("排查记录")
            }
        }
    }
}

@Composable
private fun HomeEntryCard(
    title: String,
    description: String,
    tag: String,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(tag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun DiagnosticScreen(navController: NavController, model: MainViewModel) {
    val form by model.form.collectAsState()
    ScreenScaffold(title = "温度变送器排查", onBack = navController::popBackStack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("输入同一时刻的变送器量程、实测回路电流和 DCS 示值。") }
            item {
                NumberField("量程下限", form.rangeMin, "range_min") {
                    model.updateForm { state -> state.copy(rangeMin = it) }
                }
            }
            item {
                NumberField("量程上限", form.rangeMax, "range_max") {
                    model.updateForm { state -> state.copy(rangeMax = it) }
                }
            }
            item {
                NumberField("实测电流（mA）", form.measuredMilliamp, "measured_ma") {
                    model.updateForm { state -> state.copy(measuredMilliamp = it) }
                }
            }
            item {
                NumberField("DCS 示值", form.dcsValue, "dcs_value") {
                    model.updateForm { state -> state.copy(dcsValue = it) }
                }
            }
            form.error?.let { error ->
                item { Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("form_error")) }
            }
            item {
                Button(
                    onClick = {
                        if (model.analyze()) navController.navigate(Routes.RESULT)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("analyze"),
                ) {
                    Text("开始一致性检查")
                }
            }
        }
    }
}

@Composable
private fun QuickConversionScreen(navController: NavController, model: MainViewModel) {
    val form by model.form.collectAsState()
    val expected = model.quickExpectedValue()
    ScreenScaffold(title = "4–20 mA 快速换算", onBack = navController::popBackStack) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NumberField("量程下限", form.rangeMin, "quick_range_min") {
                model.updateForm { state -> state.copy(rangeMin = it) }
            }
            NumberField("量程上限", form.rangeMax, "quick_range_max") {
                model.updateForm { state -> state.copy(rangeMax = it) }
            }
            NumberField("电流（mA）", form.measuredMilliamp, "quick_measured_ma") {
                model.updateForm { state -> state.copy(measuredMilliamp = it) }
            }
            Text(
                text = expected?.let { "对应工程量：${it.format(3)}" } ?: "请输入有效且不退化的量程",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("quick_result"),
            )
            Button(
                onClick = {
                    if (model.copyQuickConversionIntoDiagnostic()) navController.navigate(Routes.DIAGNOSTIC)
                },
                modifier = Modifier.fillMaxWidth().testTag("copy_to_diagnostic"),
            ) {
                Text("带入排查")
            }
        }
    }
}

@Composable
private fun ResultScreen(navController: NavController, model: MainViewModel) {
    val outcome by model.outcome.collectAsState()
    val saveStatus by model.saveStatus.collectAsState()
    ScreenScaffold(title = "排查结论", onBack = navController::popBackStack) { padding ->
        val current = outcome
        if (current == null) {
            Text("尚无排查结果", modifier = Modifier.padding(padding).padding(20.dp))
            return@ScreenScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    current.result.summary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("diagnostic_summary"),
                )
            }
            item { ResultLine("4–20 mA 对应工程量", current.result.expectedProcessValue?.format(3) ?: "—") }
            item { ResultLine("DCS 偏差", current.result.deviation?.format(3) ?: "—") }
            if (current.result.candidateCauses.isNotEmpty()) {
                item { Text("候选原因", fontWeight = FontWeight.Bold) }
                items(current.result.candidateCauses) { Text("• $it") }
            }
            item { Text("下一步", fontWeight = FontWeight.Bold) }
            items(current.result.nextSteps) { Text("• $it") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            model.saveCurrentOutcome {
                                navController.navigate(Routes.HISTORY)
                            }
                        },
                        enabled = saveStatus != SaveStatus.SAVING,
                        modifier = Modifier.weight(1f).testTag("save_result"),
                    ) {
                        Text(if (saveStatus == SaveStatus.SAVING) "保存中…" else "保存记录")
                    }
                    OutlinedButton(
                        onClick = { navController.navigate(Routes.HOME) },
                        modifier = Modifier.weight(1f),
                    ) { Text("返回首页") }
                }
            }
            if (saveStatus == SaveStatus.FAILED) {
                item { Text("保存失败，请重试", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun HistoryScreen(navController: NavController, model: MainViewModel) {
    val history by model.history.collectAsState()
    ScreenScaffold(title = "排查记录", onBack = navController::popBackStack) { padding ->
        if (history.isEmpty()) {
            Text("还没有保存的排查记录", modifier = Modifier.padding(padding).padding(20.dp).testTag("empty_history"))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).testTag("history_list"),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(history, key = DiagnosticSessionEntity::id) { session ->
                    Card(
                        onClick = { navController.navigate(Routes.historyDetail(session.id)) },
                        modifier = Modifier.fillMaxWidth().testTag("history_${session.id}"),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(session.summary, fontWeight = FontWeight.Bold)
                            Text("${session.measuredMilliamp.format(3)} mA → ${session.expectedProcessValue?.format(3) ?: "—"}")
                            Text(
                                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
                                    .format(Date(session.createdAtEpochMillis)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryDetailScreen(
    navController: NavController,
    model: MainViewModel,
    sessionId: Long,
) {
    val history by model.history.collectAsState()
    val session = history.firstOrNull { it.id == sessionId }
    ScreenScaffold(title = "记录详情", onBack = navController::popBackStack) { padding ->
        if (session == null) {
            Text("正在读取记录…", modifier = Modifier.padding(padding).padding(20.dp))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Text(session.summary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                item { ResultLine("量程", "${session.rangeMin.format(3)} ～ ${session.rangeMax.format(3)}") }
                item { ResultLine("实测电流", "${session.measuredMilliamp.format(3)} mA") }
                item { ResultLine("DCS 示值", session.dcsValue.format(3)) }
                item { ResultLine("对应工程量", session.expectedProcessValue?.format(3) ?: "—") }
                item { ResultLine("偏差", session.deviation?.format(3) ?: "—") }
                if (session.candidateCauses.isNotBlank()) {
                    item { Text("候选原因", fontWeight = FontWeight.Bold) }
                    items(session.candidateCauses.lines()) { Text("• $it") }
                }
                item { Text("下一步", fontWeight = FontWeight.Bold) }
                items(session.nextSteps.lines()) { Text("• $it") }
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, tag: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
private fun ResultLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (onBack != null) {
                    OutlinedButton(onClick = onBack) { Text("返回") }
                }
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        },
        content = content,
    )
}

private fun Double.format(digits: Int): String = String.format(Locale.ROOT, "%.${digits}f", this)
