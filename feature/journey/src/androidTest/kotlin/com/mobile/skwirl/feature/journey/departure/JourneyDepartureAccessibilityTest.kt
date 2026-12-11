package com.mobile.skwirl.feature.journey.departure

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 34)
class JourneyDepartureAccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun departureCanBeSelectedWithoutDragging() {
        rule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.WARNING),
        )
        val ready = PlanningState.Ready(runBlocking { timelineSamplePlan() })
        var slot by mutableIntStateOf(0)
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                JourneyDepartureControls(
                    ready = ready.copy(departure = ready.departure.copy(slot = slot)),
                    now = ready.plan.inputs.departure,
                    actions =
                        DepartureControlActions(select = { selected, commit ->
                            assertTrue(commit)
                            slot = selected
                        }),
                )
            }
        }

        val slider = rule.onNodeWithContentDescription(text(R.string.journey_adjust_departure))
        slider.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0f, 0f..48f, 47)),
        )
        slider.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
        rule.onNodeWithText(text(R.string.journey_departure_earlier)).assertIsNotEnabled()

        val later =
            slider
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single { it.label == text(R.string.journey_departure_later) }
        rule.runOnIdle { assertTrue(later.action()) }
        rule.runOnIdle { assertEquals(1, slot) }

        slider.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(12f)) }
        rule.runOnIdle { assertEquals(12, slot) }
        rule.onNodeWithText(text(R.string.journey_departure_earlier)).performClick()
        rule.runOnIdle { assertEquals(11, slot) }

        rule.onNodeWithText(text(R.string.journey_departure_pick_slot)).performClick()
        val picker = rule.onNode(hasScrollAction())
        picker.performScrollToIndex(48)
        val options =
            rule
                .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.RadioButton))
                .fetchSemanticsNodes()
        val lastOption =
            options
                .last()
                .config[SemanticsProperties.Text]
                .single()
                .text
        rule.onNodeWithText(lastOption).performClick()
        rule.runOnIdle { assertEquals(48, slot) }
        rule.onNodeWithText(text(R.string.journey_departure_later)).assertIsNotEnabled()
    }

    private fun text(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
