package cn.xzh.thermalassistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    "核心计算、排查步骤和常用知识均可离线使用",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                HomeEntryCard(
                    "测点排查",
                    "四类温度回路、八类异常，按证据逐步排查",
                    "home_diagnostic",
                ) { nav.navigate(Routes.DIAGNOSTIC) }
            }
            item {
                HomeEntryCard(
                    "快速换算",
                    "温度、信号、压力、流量、差压流量与静压液位",
                    "home_quick_conversion",
                ) { nav.navigate(Routes.CONVERSIONS) }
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
