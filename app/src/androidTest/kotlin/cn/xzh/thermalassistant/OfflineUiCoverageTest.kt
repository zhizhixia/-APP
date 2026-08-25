package cn.xzh.thermalassistant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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
        composeRule.onNodeWithTag("copy_to_diagnostic").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("diagnostic_prefill").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("dcs_value"))
        composeRule.onNodeWithTag("dcs_value").assertIsDisplayed()
    }

    @Test
    fun fieldEfficiencyVerticalSliceExposesTaskInputAndResultLandmarks() {
        composeRule.onNodeWithTag("home_primary_tasks").assertIsDisplayed()
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("tool_signal").performClick()
        composeRule.onNodeWithTag("signal_input_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_result").assertIsDisplayed()
        composeRule.onNodeWithTag("signal_result_status").assertIsDisplayed()
    }

    @Test
    fun allApprovedCalculatorScreensAreReachable() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        listOf(
            "calibration" to "cal_points",
            "rtd" to "rtd_input",
            "thermocouple" to "tc_input",
            "temperature_unit" to "temperature_unit_input",
            "pressure" to "pressure_input",
            "flow" to "flow_input",
            "dp_flow" to "dp_flow_ma",
            "level" to "level_height",
        ).forEach { (tool, primaryInput) ->
            composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_$tool"))
            composeRule.onNodeWithTag("tool_$tool").performClick()
            composeRule.onNodeWithTag(primaryInput).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("app_back").performClick()
        }
    }

    @Test
    fun extendedSignalFlowAndLevelConditionsAreAvailableOffline() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("tool_signal").performClick()
        composeRule.onNodeWithTag("signal_preset").performClick()
        composeRule.onNodeWithTag("signal_input_mode").performClick()
        composeRule.onNodeWithTag("quick_result").assertIsDisplayed()
        composeRule.onNodeWithTag("app_back").performClick()

        composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_flow"))
        composeRule.onNodeWithTag("tool_flow").performClick()
        repeat(3) { composeRule.onNodeWithTag("flow_mode").performClick() }
        composeRule.onNodeWithTag("flow_actual_pressure").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("flow_target_temperature").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_back").performClick()

        composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_level"))
        composeRule.onNodeWithTag("tool_level").performClick()
        composeRule.onNodeWithTag("level_gravity").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("level_milliamp").performScrollTo().assertIsDisplayed()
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
        composeRule.onNodeWithTag("loop_TEMPERATURE_TRANSMITTER").performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("dcs_value"))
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
    fun structuredRtdMeasurementProducesCalculatedFact() {
        composeRule.onNodeWithTag("home_diagnostic").performClick()
        composeRule.onNodeWithTag("loop_RTD_DIRECT").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("measurement_value"))
        composeRule.onNodeWithTag("measurement_value").performTextInput("109.7347")
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("add_measurement"))
        composeRule.onNodeWithTag("add_measurement").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("measurement_row")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("analyze"))
        composeRule.onNodeWithTag("analyze").performClick()
        composeRule.onNodeWithTag("result_list").performScrollToNode(hasTestTag("diagnostic_fact"))
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("diagnostic_fact")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun diagnosticDraftSurvivesRoundTripToLinkedCalculator() {
        composeRule.onNodeWithTag("home_diagnostic").performClick()
        composeRule.onNodeWithTag("loop_TEMPERATURE_TRANSMITTER").performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("point_name"))
        composeRule.onNodeWithTag("point_name").performTextClearance()
        composeRule.onNodeWithTag("point_name").performTextInput("TE101")
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("open_signal_calculator"))
        composeRule.onNodeWithTag("open_signal_calculator").performClick()
        composeRule.onNodeWithTag("quick_result").assertIsDisplayed()
        composeRule.onNodeWithTag("app_back").performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("point_name"))
        composeRule.onNodeWithTag("point_name").assertTextContains("TE101")
    }

    @Test
    fun updateCheckExplainsUnconfiguredServiceWithoutBlockingOfflineUse() {
        composeRule.onNodeWithTag("bottom_settings").performClick()
        composeRule.onNodeWithTag("check_update").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("update_failure")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("update_failure").assertExists()
        composeRule.onNodeWithText("隐私：", substring = true).assertExists()
    }
}
