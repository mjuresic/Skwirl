package com.mobile.skwirl.feature.journey

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.component.SKWIRL_MASCOT_ASPECT
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDeparture
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDraft
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The hero's actions wrap instead of running under the mascot, which stands at the bottom end of the sky. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-rUS-w393dp-h852dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JourneyHeroLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theTripActionsKeepClearOfTheMascot() {
        val plan = runBlocking { timelineSamplePlan() }
        var mascotStart = 0f
        compose.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = true) {
                val mascotWidth = SkwirlTheme.sizes.mascotHero * SKWIRL_MASCOT_ASPECT
                mascotStart = (SCREEN_WIDTH - SkwirlTheme.spacing.space4 - mascotWidth).value
                JourneyPlanner(
                    state = JourneyUiState(TimelineSampleDraft, PlanningState.Ready(plan)),
                    actions = JourneyActions(now = { TimelineSampleDeparture }),
                )
            }
        }
        compose.waitForIdle()
        listOf("Edit route", "Save trip", "New trip").forEach { label ->
            val right =
                compose
                    .onNodeWithText(label)
                    .getBoundsInRoot()
                    .right.value
            assertTrue("$label ends at $right, the mascot starts at $mascotStart", right <= mascotStart)
        }
    }

    private companion object {
        val SCREEN_WIDTH = 393.dp
    }
}
