package cn.xzh.thermalassistant

import android.content.ClipboardManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertContentDescriptionContains

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue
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
        composeRule.onNodeWithTag("diagnostic_step_CONFIGURATION").performClick()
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
        composeRule.onNodeWithTag("choice_signal_preset_CUSTOM").performClick()
        composeRule.onNodeWithTag("signal_input_mode").performClick()
        composeRule.onNodeWithTag("choice_signal_input_mode_PERCENTAGE").performClick()
        composeRule.onNodeWithTag("quick_result").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_back").performClick()

        composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_flow"))
        composeRule.onNodeWithTag("tool_flow").performClick()
        composeRule.onNodeWithTag("flow_mode").performClick()
        composeRule.onNodeWithTag("choice_flow_mode_REFERENCE_CONDITIONS").performClick()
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
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("loop_TEMPERATURE_TRANSMITTER"))
        composeRule.onNodeWithTag("loop_TEMPERATURE_TRANSMITTER").performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("diagnostic_step_CONFIGURATION").performClick()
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
        composeRule.onNodeWithTag("diagnostic_step_MEASUREMENTS").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("measurement_value"))
        composeRule.onNodeWithTag("measurement_value").performTextInput("109.7347")
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("add_measurement"))
        composeRule.onNodeWithTag("add_measurement").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("measurement_row")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("diagnostic_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("diagnostic_step_REVIEW").performClick()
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
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("loop_TEMPERATURE_TRANSMITTER"))
        composeRule.onNodeWithTag("loop_TEMPERATURE_TRANSMITTER").performClick()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("diagnostic_step_CONFIGURATION").performClick()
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

    @Test
    fun bottomNavigationSettingsHasNoBackButtonAndUsesExplicitSelectors() {
        composeRule.onNodeWithTag("bottom_settings").performClick()
        assertTrue(composeRule.onAllNodes(hasTestTag("app_back")).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("setting_theme").performClick()
        composeRule.onNodeWithText("选择主题").assertIsDisplayed()
        composeRule.onNodeWithTag("setting_choice_theme_SYSTEM").assertExists()
        composeRule.onNodeWithTag("setting_choice_theme_LIGHT").assertExists()
        composeRule.onNodeWithTag("setting_choice_theme_DARK").assertExists()
    }

    @Test
    fun decimalSettingUsesAnExplicitSelector() {
        composeRule.onNodeWithTag("bottom_settings").performClick()
        composeRule.onNodeWithTag("setting_decimals").performScrollTo().performClick()

        composeRule.onNodeWithText("选择显示小数位").assertIsDisplayed()
        (0..6).forEach { digits ->
            assertTrue(composeRule.onAllNodesWithText("$digits 位", substring = true).fetchSemanticsNodes().isNotEmpty())
        }
    }

    @Test
    fun bottomNavigationHighlightsCurrentDestinationAndUsesTopLevelBackBehavior() {
        composeRule.onNodeWithTag("bottom_knowledge").performClick()
        composeRule.onNodeWithTag("bottom_knowledge").assertIsSelected()
        assertTrue(composeRule.onAllNodes(hasTestTag("app_back")).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("bottom_settings").performClick()
        composeRule.onNodeWithTag("bottom_settings").assertIsSelected()
        composeRule.onNodeWithTag("bottom_home").performClick()
        composeRule.onNodeWithTag("bottom_home").assertIsSelected()
    }

    @Test
    fun settingsExposeVersionAndTypedChoiceTags() {
        composeRule.onNodeWithTag("bottom_settings").performClick()
        composeRule.onNodeWithTag("app_version").performScrollTo().assertExists()
        composeRule.onNodeWithTag("setting_theme").performClick()
        composeRule.onNodeWithTag("setting_choice_theme_LIGHT").performClick()
        composeRule.onNodeWithTag("setting_theme").performClick()
        composeRule.onNodeWithTag("setting_choice_theme_LIGHT").assertIsSelected()
    }

    @Test
    fun signalAndFlowInputsOpenCompleteTypedChoiceLists() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("tool_signal").performClick()
        composeRule.onNodeWithTag("signal_preset").performClick()
        composeRule.onNodeWithTag("choice_signal_preset_CUSTOM").performClick()
        composeRule.onNodeWithTag("quick_signal_min").assertIsDisplayed()
        composeRule.onNodeWithTag("signal_input_mode").performClick()
        composeRule.onNodeWithTag("choice_signal_input_mode_PERCENTAGE").performClick()
        composeRule.onNodeWithTag("quick_result").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("app_back").performClick()
        composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_flow"))
        composeRule.onNodeWithTag("tool_flow").performClick()
        composeRule.onNodeWithTag("flow_mode").performClick()
        composeRule.onNodeWithTag("choice_flow_mode_REFERENCE_CONDITIONS").performClick()
        composeRule.onNodeWithTag("flow_actual_pressure").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun conversionErrorAndCopySummaryAreVisibleAtTheResultSeam() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("tool_signal").performClick()
        composeRule.onNodeWithTag("quick_measured_ma").performTextClearance()
        composeRule.onNodeWithTag("conversion_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("copy_result").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun conversionCalculatorsExposeUnifiedResultConsoleLandmarks() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        listOf("rtd", "flow", "dp_flow", "level").forEach { tool ->
            composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_$tool"))
            composeRule.onNodeWithTag("tool_$tool").performClick()
            composeRule.onNodeWithTag("quick_result").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("signal_result_status").assertIsDisplayed()
            composeRule.onNodeWithTag("copy_result").assertIsDisplayed()
            composeRule.onNodeWithTag("app_back").performClick()
        }
    }

    @Test
    fun flowAndDifferentialModesKeepUnifiedResultConsole() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()

        composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_flow"))
        composeRule.onNodeWithTag("tool_flow").performClick()
        listOf("VOLUME_UNITS", "MASS_UNITS", "VOLUME_MASS", "REFERENCE_CONDITIONS").forEach { mode ->
            composeRule.onNodeWithTag("flow_mode").performClick()
            composeRule.onNodeWithTag("choice_flow_mode_$mode").performClick()
            composeRule.onNodeWithTag("quick_result").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("copy_result").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("app_back").performClick()

        composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_dp_flow"))
        composeRule.onNodeWithTag("tool_dp_flow").performClick()
        listOf("MILLIAMP", "DIFFERENTIAL_PERCENT", "FLOW_PERCENT").forEach { mode ->
            composeRule.onNodeWithTag("dp_input_mode").performClick()
            composeRule.onNodeWithTag("choice_dp_input_mode_$mode").performClick()
            composeRule.onNodeWithTag("quick_result").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("copy_result").assertIsDisplayed()
        }
    }

    @Test
    fun resultConsoleDistinguishesErrorAndWarningSemantics() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("tool_signal").performClick()

        composeRule.onNodeWithTag("quick_measured_ma").performTextClearance()
        composeRule.onNodeWithTag("signal_result_status")
            .assertContentDescriptionContains("result_status_error")

        composeRule.onNodeWithTag("quick_measured_ma").performTextInput("25")
        composeRule.onNodeWithTag("signal_result_status")
            .assertContentDescriptionContains("result_status_warning")
    }

    @Test
    fun signalCopySummaryContainsReproducibleInputConditions() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("tool_signal").performClick()
        composeRule.onNodeWithTag("copy_result").performScrollTo().performClick()

        val clipboard = composeRule.activity.getSystemService(ClipboardManager::class.java)
        val summary = clipboard.primaryClip
            ?.getItemAt(0)
            ?.coerceToText(composeRule.activity)
            ?.toString()
            .orEmpty()
        assertTrue(summary.contains("原始输入 12 mA"))
        assertTrue(summary.contains("预置 4–20 mA"))
        assertTrue(summary.contains("输入类型 信号"))
        assertTrue(summary.contains("信号范围 4.0～20.0 mA"))
    }

    @Test
    fun levelInvalidCurrentOverridesSuccessfulRangeStatus() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_level"))
        composeRule.onNodeWithTag("tool_level").performClick()
        composeRule.onNodeWithTag("level_milliamp").performTextClearance()
        composeRule.onNodeWithTag("level_milliamp").performTextInput("25")
        composeRule.onNodeWithTag("signal_result_status").performScrollTo()
            .assertContentDescriptionContains("result_status_error")
        composeRule.onNodeWithTag("conversion_error").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun levelInvalidSinglePointOverridesSuccessfulRangeStatus() {
        composeRule.onNodeWithTag("home_quick_conversion").performClick()
        composeRule.onNodeWithTag("conversion_catalog").performScrollToNode(hasTestTag("tool_level"))
        composeRule.onNodeWithTag("tool_level").performClick()
        composeRule.onNodeWithTag("level_single_input").performTextClearance()
        composeRule.onNodeWithTag("level_single_input").performTextInput("invalid")
        composeRule.onNodeWithTag("signal_result_status").performScrollTo()
            .assertContentDescriptionContains("result_status_error")
        composeRule.onNodeWithTag("conversion_error").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun diagnosticExposesExplicitStepsAndEvidenceChoices() {
        composeRule.onNodeWithTag("home_diagnostic").performClick()
        composeRule.onNodeWithTag("diagnostic_step_OBJECT").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_step_SYMPTOM").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostic_step_SYMPTOM").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_step_CONFIGURATION").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostic_step_CONFIGURATION").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_step_EVIDENCE").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostic_step_EVIDENCE").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_list").performScrollToNode(hasTestTag("evidence_LOOP_CURRENT"))
        composeRule.onNodeWithTag("evidence_LOOP_CURRENT").performClick()
        composeRule.onNodeWithTag("choice_evidence_LOOP_CURRENT_NORMAL").performClick()
        composeRule.onNodeWithTag("evidence_LOOP_CURRENT").performClick()
        composeRule.onNodeWithTag("choice_evidence_LOOP_CURRENT_NORMAL").assertIsSelected()
    }
}
