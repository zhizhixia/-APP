package cn.xzh.thermalassistant

import androidx.compose.ui.test.assertIsDisplayed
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
class VerticalSliceTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun diagnosticResultPersistsAcrossActivityRecreation() {
        composeRule.onNodeWithTag("home_diagnostic").performClick()
        composeRule.onNodeWithTag("dcs_value").performTextClearance()
        composeRule.onNodeWithTag("dcs_value").performTextInput("80")
        composeRule.onNodeWithTag("analyze").performClick()

        composeRule.onNodeWithText("实测电流与 DCS 示值不一致").assertIsDisplayed()
        composeRule.onNodeWithTag("save_result").performClick()
        composeRule.onNodeWithText("实测电流与 DCS 示值不一致").assertIsDisplayed()

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithTag("history_list").assertIsDisplayed()
        composeRule.onNodeWithText("实测电流与 DCS 示值不一致").performClick()
        composeRule.onNodeWithText("记录详情").assertIsDisplayed()
        composeRule.onNodeWithText("实测电流").assertIsDisplayed()
    }
}
