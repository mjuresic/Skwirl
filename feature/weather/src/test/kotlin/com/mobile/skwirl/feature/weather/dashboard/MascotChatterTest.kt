package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.feature.weather.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotChatterTest {
    @Test
    fun noTapsMeansTheWeatherRemark() {
        assertNull(chatterLineRes(taps = 0, step = 0))
    }

    @Test
    fun firstTapsReplyThenTheThirdStartsTheAct() {
        assertEquals(R.string.weather_mascot_tap_1, chatterLineRes(taps = 1, step = 0))
        assertEquals(R.string.weather_mascot_tap_2, chatterLineRes(taps = 2, step = 0))
        PARTY_LINES.forEachIndexed { step, line -> assertEquals(line, chatterLineRes(taps = PARTY_AT_TAP, step = step)) }
        assertNull("after the last line", chatterLineRes(taps = PARTY_AT_TAP, step = PARTY_LINES.size))
    }

    @Test
    fun tapsDuringTheActAreIgnoredAndResetStartsOver() {
        val chatter = MascotChatter(taps = 0, step = 0)
        repeat(PARTY_AT_TAP) { chatter.tap() }
        assertTrue(chatter.partying)
        chatter.tap()
        assertEquals(PARTY_AT_TAP, chatter.taps)

        chatter.step = 2
        chatter.reset()
        assertFalse(chatter.partying)
        assertNull(chatter.lineRes)
    }

    @Test
    fun theActIsShortAndEveryLineIsDistinct() {
        // The act is user-started and ends on its own after about nine seconds.
        assertTrue(PARTY_LINES.size * CHATTER_PARTY_STEP_MILLIS <= 10_000L)
        assertEquals(PARTY_LINES.size, PARTY_LINES.toSet().size)
    }
}
