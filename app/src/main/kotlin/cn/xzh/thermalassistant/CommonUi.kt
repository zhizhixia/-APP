package cn.xzh.thermalassistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import java.util.Locale

val LocalDisplayDecimals = staticCompositionLocalOf { 3 }

@Composable
fun AppScaffold(
    title: String,
    navController: NavController,
    showBack: Boolean = true,
    showBottomBar: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showBack) OutlinedButton(onClick = navController::popBackStack, modifier = Modifier.testTag("app_back")) { Text("返回") }
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    listOf(
                        Triple("首页", Routes.HOME, "bottom_home"),
                        Triple("知识", Routes.KNOWLEDGE, "bottom_knowledge"),
                        Triple("记录", Routes.HISTORY, "bottom_history"),
                        Triple("设置", Routes.SETTINGS, "bottom_settings"),
                    ).forEach { (label, route, tag) ->
                        NavigationBarItem(
                            selected = false,
                            onClick = { navController.navigate(route) { launchSingleTop = true } },
                            icon = { Text(label.take(1), fontWeight = FontWeight.Bold) },
                            label = { Text(label) },
                            modifier = Modifier.testTag(tag),
                        )
                    }
                }
            }
        },
        content = content,
    )
}

@Composable
fun NumberField(label: String, value: String, tag: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
fun TextChoice(label: String, selected: Boolean, tag: String? = null, onClick: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().then(if (tag == null) Modifier else Modifier.testTag(tag))
    if (selected) Button(onClick = onClick, modifier = modifier) { Text(label) }
    else OutlinedButton(onClick = onClick, modifier = modifier) { Text(label) }
}

@Composable
fun ResultLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

fun Double.format(digits: Int): String = String.format(Locale.ROOT, "%.${digits}f", this)

@Composable
fun FormColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}
