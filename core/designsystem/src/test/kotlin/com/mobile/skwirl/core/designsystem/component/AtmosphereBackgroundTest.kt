package com.mobile.skwirl.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.AtmosphereColors
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.LightSkwirlColors
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AtmosphereBackgroundTest {
    @get:Rule
    val rule = createComposeRule()

    private fun colors(
        atmosphere: Atmosphere,
        daypart: Daypart = Daypart.DAY,
    ): AtmosphereColors = LightSkwirlColors.atmospheres[atmosphere, daypart]

    private fun setAtmosphere(
        state: AtmosphereMotionState,
        reduceMotion: Boolean,
        colors: () -> AtmosphereColors,
        arrivalKey: () -> Any? = { Unit },
    ) = rule.setContent {
        SkwirlTheme(darkTheme = false, reduceMotion = reduceMotion) {
            AtmosphereBackground(colors = colors(), state = state, arrivalKey = arrivalKey()) { Text("18°") }
        }
    }

    @Test
    fun isDecorativeAndKeepsItsContentAccessible() {
        rule.setContent {
            SkwirlTheme(darkTheme = false) {
                AtmosphereBackground(Atmosphere.CLEAR, Daypart.NIGHT, Modifier.testTag("sky")) { Text("Clear") }
            }
        }

        rule.onNodeWithText("Clear").assertIsDisplayed()
        rule
            .onNodeWithTag("sky")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
    }

    @Test
    fun reducedMotionShowsTheGlowAtRestOnTheFirstFrame() {
        val state = AtmosphereMotionState(colors(Atmosphere.CLEAR))
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = true, colors = { colors(Atmosphere.CLEAR) })
        rule.mainClock.advanceTimeByFrame()

        assertEquals(1f, state.settle.value)
    }

    @Test
    fun glowSettlesOnceOverFourSecondsThenHolds() {
        val state = AtmosphereMotionState(colors(Atmosphere.CLEAR))
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = false, colors = { colors(Atmosphere.CLEAR) })

        rule.mainClock.advanceTimeBy(2_000)
        val halfway = state.settle.value
        assertTrue("halfway $halfway", halfway in 0.4f..0.6f)

        rule.mainClock.advanceTimeBy(2_500)
        assertEquals(1f, state.settle.value)
    }

    @Test
    fun aSkyWithoutGlowDoesNotUseUpTheArrival() {
        var sky by mutableStateOf(colors(Atmosphere.UNKNOWN))
        val state = AtmosphereMotionState(sky)
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = false, colors = { sky })
        rule.mainClock.advanceTimeBy(5_000)
        assertEquals(0f, state.settle.value)

        sky = colors(Atmosphere.CLEAR)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue("settle ${state.settle.value}", state.settle.value in 0.1f..0.4f)
    }

    @Test
    fun conditionChangeCrossfadesOverMotionStandard() {
        var sky by mutableStateOf(colors(Atmosphere.CLOUDY))
        val state = AtmosphereMotionState(sky)
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = false, colors = { sky })
        rule.mainClock.advanceTimeByFrame()

        sky = colors(Atmosphere.RAIN, Daypart.NIGHT)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(100)
        assertEquals(colors(Atmosphere.CLOUDY), state.previous)
        assertTrue("crossfade ${state.crossfade.value}", state.crossfade.value in 0.05f..0.99f)

        rule.mainClock.advanceTimeBy(300)
        assertNull(state.previous)
        assertEquals(colors(Atmosphere.RAIN, Daypart.NIGHT), state.current)
        assertEquals(1f, state.crossfade.value)
    }

    @Test
    fun reducedMotionCrossfadeIsInstant() {
        var sky by mutableStateOf(colors(Atmosphere.CLOUDY))
        val state = AtmosphereMotionState(sky)
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = true, colors = { sky })
        rule.mainClock.advanceTimeByFrame()

        sky = colors(Atmosphere.SNOW)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()

        assertNull(state.previous)
        assertEquals(colors(Atmosphere.SNOW), state.current)
    }

    @Test
    fun aNewArrivalRestartsTheSettleOnlyWhenNoGlowIsOnScreen() {
        var sky by mutableStateOf(colors(Atmosphere.CLEAR))
        var place by mutableStateOf<Any?>("split")
        val state = AtmosphereMotionState(sky)
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = false, colors = { sky }, arrivalKey = { place })
        rule.mainClock.advanceTimeBy(4_500)
        assertEquals(1f, state.settle.value)

        // Same clear sky at the next place: the glow stays where it is.
        place = "zagreb"
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        assertEquals(1f, state.settle.value)

        // Through a loading sky to a new clear place: the glow settles again.
        sky = colors(Atmosphere.UNKNOWN)
        place = "rijeka"
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        sky = colors(Atmosphere.PARTLY_CLOUDY)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue("settle ${state.settle.value}", state.settle.value < 0.5f)
    }
}
