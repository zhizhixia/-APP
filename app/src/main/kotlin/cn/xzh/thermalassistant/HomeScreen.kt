package cn.xzh.thermalassistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints

import androidx.navigation.NavController

@Composable
fun HomeScreen(nav: NavController, model: MainViewModel) {
    val shortcuts by model.shortcuts.collectAsState()
    val toolShortcuts = shortcuts.filter { it.kind == "TOOL" }
    val contentState by model.contentState.collectAsState()
    val history by model.history.collectAsState()
    AppScaffold("热控助手", nav, showBack = false, showBottomBar = true) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    "核心计算、排查步骤和常用知识均可离线使用",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                BoxWithConstraints(Modifier.fillMaxWidth().testTag("home_primary_tasks")) {
                    val wide = maxWidth >= 600.dp
                    if (wide) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TaskEntryCard("查", "测点排查", "按证据逐步定位温度回路异常", "home_diagnostic", Modifier.weight(1f)) {
                            nav.navigate(Routes.DIAGNOSTIC)
                        }
                        TaskEntryCard("算", "信号换算", "快速换算信号、工程量和现场单位", "home_quick_conversion", Modifier.weight(1f)) {
                            nav.navigate(Routes.CONVERSIONS)
                        }
                    }
                    else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TaskEntryCard("查", "测点排查", "按证据逐步定位温度回路异常", "home_diagnostic", Modifier.fillMaxWidth()) {
                            nav.navigate(Routes.DIAGNOSTIC)
                        }
                        TaskEntryCard("算", "信号换算", "快速换算信号、工程量和现场单位", "home_quick_conversion", Modifier.fillMaxWidth()) {
                            nav.navigate(Routes.CONVERSIONS)
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                item { SectionTitle("最近排查") }
                item {
                    HomeEntryCard(history.first().summary, "点击查看已保存记录", "home_recent_history") {
                        nav.navigate(Routes.historyDetail(history.first().id))
                    }
                }
            }
            if (toolShortcuts.isNotEmpty()) {
                item { SectionTitle("最近工具与收藏") }
                toolShortcuts.take(3).forEach { shortcut ->
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HomeEntryCard(
                                (if (shortcut.favorite) "★ " else "") + shortcut.title,
                                "离线工具",
                                "home_shortcut_${shortcut.key}",
                            ) { nav.navigate(Routes.tool(shortcut.key)) }
                            OutlinedButton(
                                onClick = { model.deleteShortcut(shortcut.key) },
                                modifier = Modifier.fillMaxWidth().testTag("delete_shortcut_${shortcut.key}"),
                            ) { Text("从最近使用与收藏中删除") }
                        }
                    }
                }
            }
            item {
                Text(
                    "离线资料版本：${contentState?.activeVersion ?: "正在载入…"}",
                    modifier = Modifier.testTag("home_content_version"),
                )
            }
        }
    }
}

@Composable
private fun HomeEntryCard(title: String, description: String, tag: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(tag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(description)
        }
    }
}

@Composable
private fun TaskEntryCard(
    symbol: String,
    title: String,
    description: String,
    tag: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier.testTag(tag),
        colors = CardDefaults.cardColors(containerColor = ThermalTheme.colors.raised),
        border = androidx.compose.foundation.BorderStroke(1.dp, ThermalTheme.colors.border),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(symbol, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(description, color = ThermalTheme.colors.textSecondary)
            Text("进入任务 →", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
