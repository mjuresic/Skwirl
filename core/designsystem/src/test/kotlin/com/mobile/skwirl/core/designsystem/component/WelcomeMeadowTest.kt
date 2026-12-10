package com.mobile.skwirl.core.designsystem.component

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WelcomeMeadowTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun motionIsShortEnoughToNeedNoPauseControl() {
        // WCAG 2.2.2: moving content that starts on its own and lasts under 5 s needs no pause control.
        assertTrue(WELCOME_MEADOW_MILLIS < 5_000)
        assertTrue(ACORN_REST_AT < WELCOME_MEADOW_SECONDS)
    }

    @Test
    fun everythingIsAtRestAtTheEnd() {
        listOf(WELCOME_MEADOW_SECONDS, WELCOME_MEADOW_SECONDS + 5f).forEach { t ->
            assertEquals(0f, meadowPulse(t), 1e-6f)
            assertEquals(0f, meadowDrift(t), 1e-6f)
            assertEquals(0f, meadowAcornHeight(t, fall = 200f, bounce = 10f))
            assertEquals(0f, meadowAcornSpin(t))
        }
    }

    @Test
    fun cloudsDriftInOnceWithoutOvershoot() {
        assertEquals(1f, meadowDrift(0f))
        val samples = (0..320).map { meadowDrift(it / 100f) }
        assertTrue(samples.zipWithNext().all { (before, now) -> now <= before })
        assertTrue(samples.all { it in 0f..1f })
    }

    @Test
    fun acornWaitsAboveFallsLandsBouncesOnceAndRests() {
        val fall = 200f
        val bounce = 10f
        assertEquals(fall, meadowAcornHeight(0f, fall, bounce))
        assertEquals(fall, meadowAcornHeight(ACORN_DROP_AT, fall, bounce))
        // Falling: only ever lower.
        val falling = (0..64).map { meadowAcornHeight(ACORN_DROP_AT + it / 100f, fall, bounce) }
        assertTrue(falling.zipWithNext().all { (before, now) -> now <= before })
        assertEquals(0f, meadowAcornHeight(ACORN_LAND_AT, fall, bounce), 1e-3f)
        // The bounce stays small and returns to the ground.
        val bouncing = (0..34).map { meadowAcornHeight(ACORN_LAND_AT + it / 100f, fall, bounce) }
        assertTrue(bouncing.all { it in 0f..bounce })
        assertTrue(bouncing.maxOrNull()!! > bounce / 2)
    }

    @Test
    fun theMascotStandsOnTheNearHillCrest() {
        val shapes = MeadowShapes(Size(320f, 240f), density = 1f)
        // The crest is highest in the middle, where the mascot stands; the edges are lower (larger y).
        val middle = shapes.nearHillTop(0.5f)
        assertTrue(middle < shapes.nearHillTop(0f) && middle < shapes.nearHillTop(1f))
        assertEquals(0.7375f * 240f, middle, 0.5f)
    }

    @Test
    fun playsOnceThenHoldsStill() {
        lateinit var time: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent { time = rememberWelcomeMeadowTime(play = true) }
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(time.value in 0.5f..1.5f)

        rule.mainClock.advanceTimeBy(WELCOME_MEADOW_MILLIS.toLong())
        assertEquals(WELCOME_MEADOW_SECONDS, time.value)
        rule.mainClock.advanceTimeBy(10_000)
        assertEquals(WELCOME_MEADOW_SECONDS, time.value)
    }

    @Test
    fun notPlayingStaysAtRestAndLeavingPartWayEndsIt() {
        lateinit var time: State<Float>
        var play by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { time = rememberWelcomeMeadowTime(play = play) }
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(WELCOME_MEADOW_SECONDS, time.value)

        play = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        assertTrue(time.value < WELCOME_MEADOW_SECONDS)

        play = false
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(WELCOME_MEADOW_SECONDS, time.value)

        play = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        assertEquals("does not resume", WELCOME_MEADOW_SECONDS, time.value)
    }

    @Test
    fun doesNotReplayAfterRecreation() {
        val runs = mutableListOf<MutableList<Float>>()
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            val time = rememberWelcomeMeadowTime(play = true)
            val values = remember { mutableListOf<Float>().also { runs += it } }
            LaunchedEffect(Unit) { snapshotFlow { time.value }.collect { values += it } }
        }
        rule.waitForIdle()
        assertTrue(runs.single().any { it < WELCOME_MEADOW_SECONDS })

        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        assertEquals("recreated", 2, runs.size)
        assertTrue(runs.last().isNotEmpty() && runs.last().all { it == WELCOME_MEADOW_SECONDS })
    }

    @Test
    fun meadowIsDecorative() {
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                WelcomeMeadow(mascotProgress = { 1f }, modifier = Modifier.testTag("meadow"))
            }
        }
        rule
            .onNodeWithTag("meadow", useUnmergedTree = true)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        rule.onNodeWithTag("meadow", useUnmergedTree = true).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
    }
}
