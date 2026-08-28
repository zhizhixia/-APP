package cn.xzh.thermalassistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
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
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    if (showBottomBar && currentRoute in Routes.topLevelRoutes && currentRoute != Routes.HOME) {
        BackHandler {
            navController.navigate(Routes.HOME) {
                popUpTo(Routes.HOME) { inclusive = false }
                launchSingleTop = true
            }
        }
    }
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().background(ThermalTheme.colors.navy).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBack && !showBottomBar) OutlinedButton(
                    onClick = navController::popBackStack,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("app_back"),
                ) { Text("返回", color = Color.White) }
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = ThermalTheme.colors.navy) {
                    listOf(
                        Triple("首页", Routes.HOME, "bottom_home"),
                        Triple("知识", Routes.KNOWLEDGE, "bottom_knowledge"),
                        Triple("记录", Routes.HISTORY, "bottom_history"),
                        Triple("设置", Routes.SETTINGS, "bottom_settings"),
                    ).forEach { (label, route, tag) ->
                        NavigationBarItem(
                            selected = currentRoute == route,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Text(label.take(1), fontWeight = FontWeight.Bold) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.White.copy(alpha = 0.78f),
                                unselectedTextColor = Color.White.copy(alpha = 0.78f),
                                indicatorColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag),
    )
}

@Composable
fun TextChoice(label: String, selected: Boolean, tag: String? = null, onClick: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (tag == null) Modifier else Modifier.testTag(tag))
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
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}
