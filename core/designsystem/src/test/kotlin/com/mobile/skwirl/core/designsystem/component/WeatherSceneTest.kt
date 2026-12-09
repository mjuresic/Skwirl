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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeatherSceneTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun sceneIsShortEnoughToNeedNoPauseControl() {
        // WCAG 2.2.2: moving content that starts on its own and lasts under 5 s needs no pause control.
        assertTrue(WEATHER_SCENE_MILLIS < 5_000)
    }

    @Test
    fun envelopeIsInvisibleAtBothEndsAndFullInTheMiddle() {
        assertEquals(0f, weatherSceneEnvelope(-1f))
        assertEquals(0f, weatherSceneEnvelope(0f))
        assertEquals(1f, weatherSceneEnvelope(WEATHER_SCENE_SECONDS / 2), 1e-6f)
        assertEquals(0f, weatherSceneEnvelope(WEATHER_SCENE_SECONDS))
        assertEquals(0f, weatherSceneEnvelope(WEATHER_SCENE_SECONDS + 1f))
        var t = 0f
        while (t <= WEATHER_SCENE_SECONDS) {
            assertTrue(weatherSceneEnvelope(t) in 0f..1f)
            t += 0.01f
        }
    }

    @Test
    fun particlesAreFixedPerSeedAndInsideTheUnitSquare() {
        val a = WeatherParticles(seed = 3)
        val b = WeatherParticles(seed = 3)
        assertTrue(a.x.contentEquals(b.x) && a.y.contentEquals(b.y) && a.phase.contentEquals(b.phase))
        assertFalse(a.x.contentEquals(WeatherParticles(seed = 4).x))
        listOf(a.x, a.y, a.speed, a.size, a.phase).forEach { values ->
            assertEquals(MAX_PARTICLES, values.size)
            assertTrue(values.all { it in 0f..1f })
        }
    }

    @Test
    fun intensityScalesTheParticleCountWithinBounds() {
        assertEquals(40, particleCount(40, 110, 0f))
        assertEquals(110, particleCount(40, 110, 1f))
        assertEquals(40, particleCount(40, 110, -2f))
        assertEquals(MAX_PARTICLES, particleCount(40, 500, 1f))
    }

    @Test
    fun lightningFlickersTwiceAndIsCalmAtTheEdges() {
        assertEquals(0f, lightning(0f))
        assertEquals(0f, lightning(WEATHER_SCENE_SECONDS))
        val samples = (0..480).map { lightning(it / 100f) }
        assertTrue(samples.all { it in 0f..1f })
        val flickers = samples.zipWithNext().count { (before, now) -> before == 0f && now > 0f }
        assertEquals(2, flickers)
    }

    @Test
    fun playsOnceThenHoldsStill() {
        lateinit var time: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent { time = rememberWeatherSceneTime(WeatherScene.RAIN, playKey = "Zagreb", play = true) }
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(time.value in 0.5f..1.5f)

        rule.mainClock.advanceTimeBy(WEATHER_SCENE_MILLIS.toLong())
        assertEquals(WEATHER_SCENE_SECONDS, time.value)
        rule.mainClock.advanceTimeBy(10_000)
        assertEquals(WEATHER_SCENE_SECONDS, time.value)
    }

    @Test
    fun aNewPlaceOrSceneReplaysButTheSameOneDoesNot() {
        lateinit var time: State<Float>
        var scene by mutableStateOf(WeatherScene.SNOW)
        var place by mutableStateOf("Zagreb")
        rule.mainClock.autoAdvance = false
        rule.setContent { time = rememberWeatherSceneTime(scene, place, play = true) }
        rule.mainClock.advanceTimeBy(WEATHER_SCENE_MILLIS + 500L)
        assertEquals(WEATHER_SCENE_SECONDS, time.value)

        place = "Zagreb"
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        assertEquals(WEATHER_SCENE_SECONDS, time.value)

        place = "Split"
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        assertTrue(time.value < WEATHER_SCENE_SECONDS)
        rule.mainClock.advanceTimeBy(WEATHER_SCENE_MILLIS.toLong())

        scene = WeatherScene.WIND
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        assertTrue(time.value < WEATHER_SCENE_SECONDS)
    }

    @Test
    fun notPlayingOrNoSceneStaysAtRest() {
        lateinit var reduced: State<Float>
        lateinit var none: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent {
            reduced = rememberWeatherSceneTime(WeatherScene.STORM, playKey = "Zagreb", play = false)
            none = rememberWeatherSceneTime(WeatherScene.NONE, playKey = "Zagreb", play = true)
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(WEATHER_SCENE_SECONDS, reduced.value)
        assertEquals(WEATHER_SCENE_SECONDS, none.value)
    }

    @Test
    fun leavingPartWayEndsTheSceneAndItDoesNotResume() {
        lateinit var time: State<Float>
        var play by mutableStateOf(true)
        rule.mainClock.autoAdvance = false
        rule.setContent { time = rememberWeatherSceneTime(WeatherScene.WIND, playKey = "Zagreb", play = play) }
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(time.value < WEATHER_SCENE_SECONDS)

        play = false
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(WEATHER_SCENE_SECONDS, time.value)

        play = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        assertEquals(WEATHER_SCENE_SECONDS, time.value)
    }

    @Test
    fun aKeyThatArrivesWhileHiddenPlaysWhenShown() {
        lateinit var time: State<Float>
        var play by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { time = rememberWeatherSceneTime(WeatherScene.SNOW, playKey = "Zagreb", play = play) }
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(WEATHER_SCENE_SECONDS, time.value)

        play = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(time.value < WEATHER_SCENE_SECONDS)
    }

    @Test
    fun doesNotReplayAfterRecreation() {
        // Every value each composition's scene time takes, one list per composition.
        val runs = mutableListOf<MutableList<Float>>()
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            val time = rememberWeatherSceneTime(WeatherScene.RAIN, playKey = "Zagreb", play = true)
            val values = remember { mutableListOf<Float>().also { runs += it } }
            LaunchedEffect(Unit) { snapshotFlow { time.value }.collect { values += it } }
        }
        rule.waitForIdle()
        assertTrue(runs.single().any { it < WEATHER_SCENE_SECONDS })

        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        assertEquals("recreated", 2, runs.size)
        assertTrue(runs.last().isNotEmpty() && runs.last().all { it == WEATHER_SCENE_SECONDS })
    }

    @Test
    fun cloudIsOneOutlineCoveringEveryPuffAndTheBase() {
        // The union spans the left puff's edge to the right puff's edge and the middle puff's top to the base.
        val bounds = cloudPath().getBounds()
        assertEquals(8f, bounds.left, BOUNDS_TOLERANCE)
        assertEquals(-12f, bounds.top, BOUNDS_TOLERANCE)
        assertEquals(110f, bounds.right, BOUNDS_TOLERANCE)
        assertEquals(48f, bounds.bottom, BOUNDS_TOLERANCE)
        assertFalse(cloudPath().isEmpty)
    }

    @Test
    fun isDecorative() {
        rule.setContent {
            SkwirlTheme(darkTheme = false) {
                WeatherSceneLayer(WeatherSceneSpec(WeatherScene.SUN), playKey = "Zagreb", Modifier.testTag("scene"))
            }
        }
        rule
            .onNodeWithTag("scene")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
    }

    private companion object {
        const val BOUNDS_TOLERANCE = 0.5f
    }
}
