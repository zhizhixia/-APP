package cn.xzh.thermalassistant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineUiCoverageTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun conversionCatalogAndSignalToolAreUsable() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("tool_signal").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("quick_measured_ma").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_result").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_to_diagnostic").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("diagnostic_prefill").assertIsDisplayed()
        composeRule.onNodeWithTag("dcs_value").assertIsDisplayed()
    }

    @Test
    fun bundledKnowledgeIsSearchableAndShowsSource() {
        composeRule.onNodeWithTag("bottom_knowledge").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodes(hasTestTag("knowledge_loaded")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("knowledge_search").performTextInput("Pt100")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("knowledge_card.rtd")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("knowledge_card.rtd").performClick()
        composeRule.onNodeWithText("来源与版本").assertIsDisplayed()
        composeRule.onNodeWithText("IEC 60751:2022", substring = true).assertIsDisplayed()
    }

    @Test
    fun diagnosticDraftAndSettingsSurviveActivityRecreation() {
        composeRule.onNodeWithTag("home_diagnostic").performClick()
        composeRule.onNodeWithTag("dcs_value").performTextClearance()
        composeRule.onNodeWithTag("dcs_value").performTextInput("73")
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("dcs_value")).fetchSemanticsNodes().firstOrNull()?.config?.let {
                androidx.compose.ui.semantics.SemanticsProperties.EditableText in it &&
                    it[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text == "73"
            } == true
        }
        composeRule.onNodeWithTag("dcs_value").assertTextContains("73")
    }

    @Test
    fun updateCheckExplainsUnconfiguredServiceWithoutBlockingOfflineUse() {
        composeRule.onNodeWithTag("bottom_settings").performClick()
        composeRule.onNodeWithTag("check_update").performClick()
        composeRule.onNodeWithTag("update_failure").assertIsDisplayed()
        composeRule.onNodeWithText("隐私：", substring = true).assertIsDisplayed()
    }
}
