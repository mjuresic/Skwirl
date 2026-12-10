package com.mobile.skwirl.splash

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** V-005: when the launch intro shows, that it leaves by itself, and that a tap or reduced motion cut it short. */
@RunWith(RobolectricTestRunner::class)
class LaunchIntroTest {
    @get:Rule
    val rule = createComposeRule()

    private val intro get() = rule.onNodeWithTag(LAUNCH_INTRO_TAG)

    @Test
    fun playsOnceThenGetsOutOfTheWay() {
        rule.mainClock.autoAdvance = false
        rule.setContent { SkwirlTheme(reduceMotion = false) { LaunchIntro(play = true) } }

        rule.mainClock.advanceTimeBy(IntroTimeline.EXIT_START.toLong())
        intro.assertExists()

        rule.mainClock.advanceTimeBy(IntroTimeline.EXIT.toLong() + SLACK_MS)
        intro.assertDoesNotExist()
    }

    @Test
    fun aTapSkipsToTheExit() {
        rule.mainClock.autoAdvance = false
        rule.setContent { SkwirlTheme(reduceMotion = false) { LaunchIntro(play = true) } }
        rule.mainClock.advanceTimeBy(SLACK_MS)

        intro.performTouchInput { click() }
        rule.mainClock.advanceTimeBy(IntroTimeline.EXIT.toLong() + SLACK_MS)

        intro.assertDoesNotExist()
    }

    @Test
    fun waitsForTheSplashToHandOver() {
        rule.mainClock.autoAdvance = false
        var handedOff by mutableStateOf(false)
        rule.setContent { SkwirlTheme(reduceMotion = false) { LaunchIntro(play = handedOff) } }
        rule.mainClock.advanceTimeBy(IntroTimeline.TOTAL.toLong())
        intro.assertDoesNotExist()

        handedOff = true
        Snapshot.sendApplyNotifications() // as MainActivity's splash listener's write would be

        rule.mainClock.advanceTimeBy(SLACK_MS)
        intro.assertExists()
    }

    @Test
    fun reducedMotionShowsNoIntro() {
        rule.setContent { SkwirlTheme(reduceMotion = true) { LaunchIntro(play = true) } }

        intro.assertDoesNotExist()
    }

    private companion object {
        /** A few frames of headroom on the test clock. */
        const val SLACK_MS = 200L
    }
}
