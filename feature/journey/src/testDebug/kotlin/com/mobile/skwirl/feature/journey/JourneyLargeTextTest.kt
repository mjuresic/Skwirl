package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.journey.checkpoints.AlongTheWay
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDeparture
import com.mobile.skwirl.feature.journey.checkpoints.TimelineSampleDraft
import com.mobile.skwirl.feature.journey.checkpoints.checkpointId
import com.mobile.skwirl.feature.journey.checkpoints.timelineSamplePlan
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** At 200 % text the route result reflows instead of breaking words: tiles stack, checkpoint chips widen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-rUS-w360dp-h3000dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JourneyLargeTextTest {
    private companion object {
        const val STRIP = "large-text-strip"
    }

    @get:Rule
    val compose = createComposeRule()

    private fun show(fontScale: Float) {
        val plan = runBlocking { timelineSamplePlan() }
        val evaluation = plan.initialEvaluation
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                SkwirlTheme(darkTheme = false, reduceMotion = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        JourneyPlanner(
                            state = JourneyUiState(TimelineSampleDraft, PlanningState.Ready(plan)),
                            actions = JourneyActions(now = { TimelineSampleDeparture }),
                        )
                        AlongTheWay(
                            evaluation,
                            TimelineSampleDraft,
                            evaluation.checkpoints.first().checkpointId,
                            {},
                            Modifier.testTag(STRIP),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun tile(label: String): Rect = compose.onNodeWithContentDescription("$label,", substring = true).bounds()

    private fun SemanticsNodeInteraction.bounds() =
        getBoundsInRoot().let { Rect(it.left.value, it.top.value, it.right.value, it.bottom.value) }

    private fun chipWidth(): Float =
        compose
            .onAllNodes(isSelectable() and hasAnyAncestor(hasTestTag(STRIP)))
            .onFirst()
            .getUnclippedBoundsInRoot()
            .let { (it.right - it.left).value }

    @Test
    fun atDefaultSizeTheRouteTilesSitSideBySide() {
        show(fontScale = 1f)
        val distance = tile("Distance")
        val driving = tile("Driving")
        assertEquals(distance.top, driving.top, 0.5f)
        assertTrue(driving.left >= distance.right)
        assertEquals(92f, chipWidth(), 0.5f)
    }

    @Test
    fun atLargeTextTheTilesStackAndTheChipsWidenWithTheText() {
        show(fontScale = 2f)
        val distance = tile("Distance")
        val driving = tile("Driving")
        assertTrue("driving $driving below distance $distance", driving.top >= distance.bottom)
        assertEquals(distance.width, driving.width, 0.5f)
        assertEquals(184f, chipWidth(), 0.5f)
    }
}
