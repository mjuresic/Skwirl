package com.mobile.skwirl.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.mobile.skwirl.core.designsystem.theme.DarkSkwirlColors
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
    fun everyArrivalSettlesItsGlowEvenUnderTheSameSky() {
        var place by mutableStateOf<Any?>("split")
        val state = AtmosphereMotionState(colors(Atmosphere.CLEAR))
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = false, colors = { colors(Atmosphere.CLEAR) }, arrivalKey = { place })
        rule.mainClock.advanceTimeBy(4_500)
        assertEquals(1f, state.settle.value)

        // Another clear place: a new arrival, so the glow settles again.
        place = "zagreb"
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue("settle ${state.settle.value}", state.settle.value in 0.1f..0.4f)
    }

    @Test
    fun anArrivalWithoutAGlowStillCountsSoReturningSettlesAgain() {
        var place by mutableStateOf<Any?>("split")
        var sky by mutableStateOf(colors(Atmosphere.CLEAR))
        val state = AtmosphereMotionState(sky)
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = false, colors = { sky }, arrivalKey = { place })
        rule.mainClock.advanceTimeBy(4_500)
        assertEquals(1f, state.settle.value)

        // A cloudy place has no glow, but it is still an arrival.
        place = "zagreb"
        sky = colors(Atmosphere.CLOUDY)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1_000)

        // Back to the clear place: a new arrival again, so its glow settles from the start.
        place = "split"
        sky = colors(Atmosphere.CLEAR)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue("settle ${state.settle.value}", state.settle.value in 0.1f..0.4f)
    }

    @Test
    fun anInterruptedSettleOfTheSameArrivalContinuesWhereItWas() {
        var sky by mutableStateOf(colors(Atmosphere.CLEAR))
        val state = AtmosphereMotionState(sky)
        rule.mainClock.autoAdvance = false
        setAtmosphere(state, reduceMotion = false, colors = { sky }, arrivalKey = { "split" })
        rule.mainClock.advanceTimeBy(2_000)
        val paused = state.settle.value

        // The settle effect is cancelled and relaunched for the same arrival, as when the hero leaves and re-enters view.
        sky = colors(Atmosphere.CLOUDY)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(paused, state.settle.value, 0.02f)
        sky = colors(Atmosphere.CLEAR)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
        assertTrue("continued ${state.settle.value} from $paused", state.settle.value > paused)
    }

    @Test
    fun switchingOnReducedMotionMidFadeFinishesTheFadeAtOnce() {
        var sky by mutableStateOf(colors(Atmosphere.CLOUDY))
        var reduced by mutableStateOf(false)
        val state = AtmosphereMotionState(sky)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = reduced) {
                AtmosphereBackground(colors = sky, state = state) { Text("18°") }
            }
        }
        rule.mainClock.advanceTimeByFrame()

        sky = colors(Atmosphere.RAIN)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(100)
        assertEquals(colors(Atmosphere.CLOUDY), state.previous)

        reduced = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        assertNull(state.previous)
        assertEquals(colors(Atmosphere.RAIN), state.current)
        assertEquals(1f, state.crossfade.value)
    }

    @Test
    fun aThemeSwitchChangesTheSkyInTheSameFrameAsTheHeroText() {
        var dark by mutableStateOf(false)
        val state = AtmosphereMotionState(colors(Atmosphere.CLEAR))
        var heroText = Color.Unspecified
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SkwirlTheme(darkTheme = dark, reduceMotion = false) {
                val palette = SkwirlTheme.colors.atmospheres
                heroText = SkwirlTheme.colors.heroOn
                AtmosphereBackground(colors = palette[Atmosphere.CLEAR, Daypart.DAY], state = state, paletteKey = palette) {
                    Text("18°", color = SkwirlTheme.colors.heroOn)
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()

        dark = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(DarkSkwirlColors.heroOn, heroText)
        assertNull(state.previous)
        assertEquals(DarkSkwirlColors.atmospheres[Atmosphere.CLEAR, Daypart.DAY], state.current)
    }

    @Test
    fun aWeatherChangeWithinTheThemeStillCrossfades() {
        var sky by mutableStateOf(Atmosphere.CLOUDY)
        val state = AtmosphereMotionState(colors(Atmosphere.CLOUDY))
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SkwirlTheme(darkTheme = false, reduceMotion = false) {
                val palette = SkwirlTheme.colors.atmospheres
                AtmosphereBackground(colors = palette[sky, Daypart.DAY], state = state, paletteKey = palette) { Text("18°") }
            }
        }
        rule.mainClock.advanceTimeByFrame()

        sky = Atmosphere.SNOW
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(100)
        assertEquals(colors(Atmosphere.CLOUDY), state.previous)
    }
}
