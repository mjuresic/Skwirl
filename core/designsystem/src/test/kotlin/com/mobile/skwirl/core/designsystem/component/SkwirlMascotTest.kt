package com.mobile.skwirl.core.designsystem.component

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SkwirlMascotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun reducedMotionShowsTheFinalFrameImmediately() {
        lateinit var progress: () -> Float
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                progress = rememberSkwirlMascotEntrance(visible = true)
                SkwirlMascot(pose = MascotPose.WELCOME, height = 64.dp, progress = progress)
            }
        }

        rule.runOnIdle { assertEquals(1f, progress()) }
    }

    @Test
    fun enablingReducedMotionFinishesTheEntranceWithoutReplayingIt() {
        var reduced by mutableStateOf(false)
        lateinit var progress: () -> Float
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SkwirlTheme(reduceMotion = reduced) {
                progress = rememberSkwirlMascotEntrance(visible = true)
                SkwirlMascot(pose = MascotPose.WELCOME, height = 64.dp, progress = progress)
            }
        }

        rule.mainClock.advanceTimeBy(80)
        rule.runOnIdle {
            assertTrue(progress() > 0f && progress() < 1f)
            reduced = true
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle {
            assertEquals(1f, progress())
            reduced = false
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { assertEquals(1f, progress()) }
    }

    @Test
    fun illustrationContributesNoSemantics() {
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                val progress = rememberSkwirlMascotEntrance(visible = true)
                Box(Modifier.testTag("illustrationSlot")) {
                    SkwirlMascot(pose = MascotPose.WELCOME, height = 64.dp, progress = progress)
                }
            }
        }

        // Decorative: nothing in the slot may be announced or focused (no description, text, role or actions).
        fun SemanticsNode.flatten(): List<SemanticsNode> = listOf(this) + children.flatMap { it.flatten() }
        val announced =
            rule
                .onNodeWithTag("illustrationSlot", useUnmergedTree = true)
                .fetchSemanticsNode()
                .children
                .flatMap { it.flatten() }
                .filter { node ->
                    node.config.contains(SemanticsProperties.ContentDescription) ||
                        node.config.contains(SemanticsProperties.Text) ||
                        node.config.contains(SemanticsProperties.Role) ||
                        node.config.contains(SemanticsActions.OnClick)
                }
        assertTrue(announced.isEmpty())
    }

    @Test
    fun compactHeightAndLargeTextLeaveRoomForContent() {
        var fontScale by mutableFloatStateOf(1f)
        var roomAtNormalHeight = false
        var roomAtCompactHeight = true
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                roomAtNormalHeight = hasSkwirlMascotRoom(720.dp)
                roomAtCompactHeight = hasSkwirlMascotRoom(360.dp)
            }
        }

        rule.runOnIdle {
            assertTrue(roomAtNormalHeight)
            assertFalse(roomAtCompactHeight)
            fontScale = 2f
        }
        rule.runOnIdle { assertFalse(roomAtNormalHeight) }
    }

    @Test
    fun everyPoseHasItsOwnArtwork() {
        val drawables = MascotPose.entries.map { it.drawable() }
        assertEquals(MascotPose.entries.size, drawables.toSet().size)
        val context = ApplicationProvider.getApplicationContext<Context>()
        MascotPose.entries.forEach { pose ->
            val art = checkNotNull(context.getDrawable(pose.drawable())) { "$pose" }
            // Every pose shares the 460 x 600 canvas, so they swap in place without the layout moving.
            assertEquals(SKWIRL_MASCOT_ASPECT, art.intrinsicWidth.toFloat() / art.intrinsicHeight, 0.01f)
        }
    }

    @Test
    fun idleStartsAndEndsExactlyAtRest() {
        MascotPose.entries.forEach { pose ->
            listOf(0f, MASCOT_IDLE_CYCLES).forEach { t ->
                val envelope = mascotIdleEnvelope(t)
                assertEquals(0f, envelope, 1e-5f)
                assertEquals(0f, mascotIdleBob(t) * envelope, 1e-5f)
                assertEquals(0f, mascotIdleSway(pose, t) * envelope, 1e-5f)
                assertEquals(0f, mascotIdleShiver(pose, t) * envelope, 1e-5f)
            }
        }
        // Past the end it stays at rest (the phase is clamped by the envelope).
        assertEquals(0f, mascotIdleEnvelope(MASCOT_IDLE_CYCLES + 1f), 1e-5f)
    }

    @Test
    fun idleIsShortEnoughToNeedNoPauseControl() {
        // WCAG 2.2.2: auto-playing motion under 5 s needs no pause, stop or hide mechanism.
        assertTrue(MASCOT_IDLE_MILLIS < 5_000)
    }

    @Test
    fun onlyWindAndWelcomeSwayAndOnlyColdPosesShiver() {
        val t = 0.1f
        MascotPose.entries.forEach { pose ->
            val sways = mascotIdleSway(pose, 0.25f) != 0f
            val shivers = (0..30).any { mascotIdleShiver(pose, t + it / 100f) != 0f }
            assertEquals("$pose sway", pose == MascotPose.WINDY || pose == MascotPose.WELCOME, sways)
            assertEquals("$pose shiver", pose == MascotPose.COLD || pose == MascotPose.ICE, shivers)
        }
    }
}
