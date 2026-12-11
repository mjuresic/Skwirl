package com.mobile.skwirl.feature.journey.route

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.feature.journey.JOURNEY_LIST_TAG
import com.mobile.skwirl.feature.journey.JOURNEY_SUMMARY_KEY
import com.mobile.skwirl.feature.journey.JourneyActions
import com.mobile.skwirl.feature.journey.JourneyPlanner
import com.mobile.skwirl.feature.journey.JourneyUiState
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.checkpoints.ALONG_THE_WAY_KEY
import com.mobile.skwirl.feature.journey.checkpoints.ALONG_THE_WAY_TAG
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDraft
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JourneySchematicUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun denseRouteMarkersAndSelectionKeepTheHazardStripeVisible() {
        val checkpointCount = 100
        val schematic =
            RouteSchematic(
                segments = listOf(SchematicSegment(0f, 1f, Severity.LOW)),
                checkpoints =
                    List(
                        checkpointCount,
                    ) { index -> SchematicCheckpoint(index.toLong(), index.toFloat() / (checkpointCount - 1)) },
            )
        var stripeColor = Color.Unspecified
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                val low = SkwirlTheme.colors.hazardLow.accent
                SideEffect { stripeColor = low }
                JourneyRouteSchematic(schematic, selectedCheckpointId = checkpointCount.toLong() / 2)
            }
        }

        val pixels = rule.onNodeWithTag(JOURNEY_SCHEMATIC_TAG, useUnmergedTree = true).captureToImage().toPixelMap()
        val widestStripe = (0 until pixels.height).maxOf { y -> (0 until pixels.width).count { x -> pixels[x, y] == stripeColor } }
        assertTrue("The hazard stripe should span the canvas", widestStripe > pixels.width * 4 / 5)
    }

    @Test
    fun demoRendersSchematicAndTimelineOperatesSelection() {
        val plan = runBlocking { timelineSamplePlan() }
        var state by mutableStateOf(JourneyUiState(TimelineSampleDraft, PlanningState.Ready(plan)))
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                JourneyPlanner(state, JourneyActions(selectCheckpoint = { state = state.selectCheckpoint(it) }))
            }
        }

        val list = rule.onNodeWithTag(JOURNEY_LIST_TAG)
        list.performScrollToKey(JOURNEY_SUMMARY_KEY)
        val schematic = rule.onNodeWithTag(JOURNEY_SCHEMATIC_TAG, useUnmergedTree = true)
        schematic.performScrollTo().assertIsDisplayed().assertHasNoClickAction()

        val origin = plan.initialEvaluation.checkpoints.first()
        list.performScrollToKey(ALONG_THE_WAY_KEY)
        rule.onNodeWithTag(ALONG_THE_WAY_TAG).performScrollToKey(origin.checkpointId)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val title = context.getString(R.string.journey_named_checkpoint, context.getString(R.string.journey_origin), "Krk")
        rule.onNode(hasContentDescription(title, substring = true)).performClick().assertIsSelected()
        list.performScrollToKey(JOURNEY_SUMMARY_KEY)
        schematic.performScrollTo().assertIsDisplayed().assertHasNoClickAction()
    }
}
