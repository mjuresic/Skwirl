package com.mobile.skwirl.feature.journey

import android.text.format.DateFormat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.temporal.ChronoUnit

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 34)
class JourneyTimelineAccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun planInspectAndStartWithoutMap() {
        rule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.WARNING),
        )
        val plan = runBlocking { timelineSamplePlan() }
        var state by mutableStateOf(JourneyUiState(TimelineSampleDraft))
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                JourneyPlanner(
                    state = state,
                    actions =
                        JourneyActions(
                            plan = { state = state.copy(planning = PlanningState.Ready(plan)) },
                            selectCheckpoint = { state = state.selectCheckpoint(it) },
                            setStarted = { state = state.setStarted(it) },
                        ),
                )
            }
        }

        rule.onNodeWithText(text(R.string.journey_plan)).performScrollTo().performClick()
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(JOURNEY_SUMMARY_KEY)
        rule.onNodeWithText(text(R.string.journey_route_partial_coverage, 1, 3)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(text(R.string.journey_route_demo_source)).assertExists()
        rule.onNodeWithText(text(R.string.journey_route_stale_forecasts)).assertExists()

        val origin = plan.initialEvaluation.checkpoints.first()
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(origin.checkpointId)
        val title = text(R.string.journey_named_checkpoint, text(R.string.journey_origin), "Krk")
        rule
            .onNode(hasText(title) and hasText(text(R.string.journey_hazard_summary_hour, ""), substring = true))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .performClick()
            .assertIsSelected()
        assertReasonHours()

        assertUnknownDestination(plan)

        rule.onNode(hasScrollToKeyAction()).performScrollToKey(JOURNEY_SUMMARY_KEY)
        rule.onNodeWithText(text(R.string.journey_start)).performScrollTo().performClick()
        rule.onNodeWithText(text(R.string.journey_started)).performScrollTo().assertIsDisplayed()

        rule.onNode(hasScrollToKeyAction()).performScrollToKey(origin.checkpointId)
        rule.onNodeWithText(title).assertIsSelected()
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(JOURNEY_SUMMARY_KEY)
        rule.onNodeWithText(text(R.string.journey_end)).performScrollTo().performClick()
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(JOURNEY_SUMMARY_KEY)
        rule.onNodeWithText(text(R.string.journey_start)).performScrollTo().assertIsDisplayed()
    }

    private fun assertUnknownDestination(plan: JourneyPlan) {
        val format = routeFormat()
        val zone = plan.initialEvaluation.zones.last()
        val zoneLabel =
            text(
                R.string.journey_zone_distance,
                format.distance(zone.startDistanceMeters),
                format.distance(zone.endDistanceMeters),
            )
        rule.onNode(hasScrollToKeyAction()).performScrollToKey("zone-${zone.id}")
        rule
            .onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and
                    hasText(zoneLabel) and
                    hasText(text(com.mobile.skwirl.core.designsystem.R.string.ds_hazard_unknown), substring = true),
            ).assertExists()

        val destination = plan.initialEvaluation.checkpoints.last()
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(destination.checkpointId)
        rule
            .onNode(
                hasText(text(R.string.journey_named_checkpoint, text(R.string.journey_destination), "Zagreb")) and
                    hasText(text(com.mobile.skwirl.core.designsystem.R.string.ds_hazard_unknown), substring = true) and
                    hasText(text(R.string.journey_checkpoint_weather_unavailable)) and
                    hasText(text(R.string.journey_checkpoint_eta, format.localTime(destination.assessed.checkpoint.localArrival))),
            ).assertExists()
    }

    private fun assertReasonHours() {
        val format = routeFormat()
        val zone = requireNotNull(TimelineSampleDraft.origin).timeZone
        val firstHour = TimelineSampleDeparture.truncatedTo(ChronoUnit.HOURS)
        val first = format.localTime(firstHour.atZone(zone))
        val second = format.localTime(firstHour.plus(1, ChronoUnit.HOURS).atZone(zone))
        val high = text(com.mobile.skwirl.core.designsystem.R.string.ds_hazard_high)
        val caution = text(com.mobile.skwirl.core.designsystem.R.string.ds_hazard_caution)
        rule
            .onNodeWithText(text(R.string.journey_named_checkpoint, text(R.string.journey_origin), "Krk"))
            .assert(hasText(text(R.string.journey_hazard_summary_hour, first)))
            .assert(hasText(text(R.string.journey_reason_at, text(R.string.journey_reason_gust), high, first)))
            .assert(hasText(text(R.string.journey_reason_at, text(R.string.journey_reason_visibility), caution, second)))
    }

    private fun routeFormat(): JourneyRouteFormat {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return JourneyRouteFormat(supportedJourneyLocale(context.resources.configuration.locales), DateFormat.is24HourFormat(context))
    }

    private fun text(
        id: Int,
        vararg arguments: Any,
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *arguments)
}
