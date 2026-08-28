package cn.xzh.thermalassistant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VerticalSliceTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun diagnosticResultPersistsAcrossActivityRecreation() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("tool_signal").performClick()
        composeRule.onNodeWithTag("copy_to_diagnostic").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostic_step_CONFIGURATION").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("dcs_value"))
        composeRule.onNodeWithTag("dcs_value").performTextClearance()
        composeRule.onNodeWithTag("dcs_value").performTextInput("80")
        composeRule.onNodeWithTag("diagnostic_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("diagnostic_step_REVIEW").performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("analyze"))
        composeRule.onNodeWithTag("analyze").performClick()

        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostic_summary").assertExists()
        composeRule.onNodeWithTag("save_result").performScrollTo().performClick()
        composeRule.onNodeWithTag("history_list").assertIsDisplayed()

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithTag("history_list").assertIsDisplayed()
        composeRule.onNodeWithTag("history_first").performClick()
        composeRule.onNodeWithTag("history_detail_summary").assertIsDisplayed()
    }
}
