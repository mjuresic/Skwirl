package com.mobile.skwirl.feature.journey.departure

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.RankedDeparture
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration

@RunWith(AndroidJUnit4::class)
class SmartDepartureAccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun applyCommitsTheRankedSlotAndDeadlineStatusIsAnnounced() {
        val plan = runBlocking { timelineSamplePlan() }
        val departure = departureSlotTime(plan.inputs.departure, 2)
        val arrival = departure.plusSeconds(3_600)
        val ranked = listOf(RankedDeparture(2, departure, arrival, 3, 3, Severity.LOW, Duration.ZERO, 0.0, emptyList()))
        var ready by mutableStateOf(PlanningState.Ready(plan, smartDeparture = SmartDeparture(ranked)))
        var selection: Pair<Int, Boolean>? = null
        val actions =
            DepartureControlActions(
                select = { slot, commit -> selection = slot to commit },
                deadline = { ready = ready.copy(smartDeparture = ready.smartDeparture.copy(deadline = it)) },
            )
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SmartDepartureCard(ready, actions)
                }
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val title = context.getString(R.string.journey_smart_title)
        // The sample leaves at 23:55, so slot 2 (an hour later) is tomorrow's departure.
        val applyPrefix = context.getString(R.string.journey_smart_apply_tomorrow, "").trim()
        rule.onNodeWithText(title).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        rule.onNode(hasText(applyPrefix, substring = true)).performScrollTo().performClick()
        rule.runOnIdle {
            assertEquals(2 to true, selection)
            actions.deadline(arrival.minusNanos(1))
        }
        val noFeasible = context.getString(R.string.journey_smart_no_feasible)
        rule.onNodeWithText(noFeasible).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    }
}
