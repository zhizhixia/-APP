package cn.xzh.thermalassistant

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

object Routes {
    const val HOME = "home"
    const val DIAGNOSTIC = "diagnostic"
    const val RESULT = "result"
    const val CONVERSIONS = "conversions"
    const val TOOL = "tool/{toolId}"
    const val KNOWLEDGE = "knowledge"
    const val KNOWLEDGE_DETAIL = "knowledge/{cardId}"
    const val HISTORY = "history"
    const val HISTORY_DETAIL = "history/{sessionId}"
    const val SETTINGS = "settings"

    val topLevelRoutes = setOf(HOME, KNOWLEDGE, HISTORY, SETTINGS)

    fun tool(id: String) = "tool/$id"
    fun knowledge(id: String) = "knowledge/$id"
    fun historyDetail(id: Long) = "history/$id"
}

@Composable
fun AppNavigation(model: MainViewModel) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) { HomeScreen(nav, model) }
        composable(Routes.DIAGNOSTIC) { DiagnosticScreen(nav, model) }
        composable(Routes.RESULT) { ResultScreen(nav, model) }
        composable(Routes.CONVERSIONS) { ConversionCatalogScreen(nav, model) }
        composable(
            Routes.TOOL,
            arguments = listOf(navArgument("toolId") { type = NavType.StringType }),
        ) { ToolScreen(nav, model, it.arguments?.getString("toolId").orEmpty()) }
        composable(Routes.KNOWLEDGE) { KnowledgeScreen(nav, model) }
        composable(
            Routes.KNOWLEDGE_DETAIL,
            arguments = listOf(navArgument("cardId") { type = NavType.StringType }),
        ) { KnowledgeDetailScreen(nav, model, it.arguments?.getString("cardId").orEmpty()) }
        composable(Routes.HISTORY) { HistoryScreen(nav, model) }
        composable(
            Routes.HISTORY_DETAIL,
            arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
        ) { HistoryDetailScreen(nav, model, it.arguments?.getLong("sessionId") ?: -1L) }
        composable(Routes.SETTINGS) { SettingsScreen(nav, model) }
    }
}
