package com.mobile.skwirl.splash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The intro's choreography (V-005): the order of events and the limits the scene relies on. */
class IntroTimelineTest {
    @Test
    fun theWholeIntroStaysWellUnderFiveSeconds() {
        // WCAG 2.2.2: motion that starts automatically and lasts more than 5 s needs a pause control.
        assertTrue(IntroTimeline.TOTAL <= 2_400f)
        assertEquals(IntroTimeline.EXIT_START + IntroTimeline.EXIT, IntroTimeline.TOTAL)
    }

    @Test
    fun theSquirrelLandsUnderEachLetterInTurn() {
        val landings = (0 until IntroTimeline.LETTERS).map(IntroTimeline::landing)
        assertEquals(landings.sorted(), landings)
        landings.forEachIndexed { letter, at ->
            val hop = requireNotNull(IntroTimeline.hop(at))
            assertEquals(letter, hop.from)
            assertEquals(0f, hop.contact)
            assertEquals(1f, IntroTimeline.stamp(letter, at + IntroTimeline.STAMP))
        }
    }

    @Test
    fun theSquirrelEntersFromOffScreenAndLeavesBeforeTheExit() {
        assertNull(IntroTimeline.hop(0f))
        val entry = requireNotNull(IntroTimeline.hop(IntroTimeline.LEAD_IN))
        assertEquals(IntroTimeline.OFF_LEFT, entry.from)
        assertTrue(entry.airborne)

        val leaving = requireNotNull(IntroTimeline.hop(IntroTimeline.lastLanding + IntroTimeline.EXIT_HOP - 1f))
        assertEquals(IntroTimeline.OFF_RIGHT, leaving.to)
        assertNull(IntroTimeline.hop(IntroTimeline.lastLanding + IntroTimeline.EXIT_HOP))
        assertTrue(IntroTimeline.lastLanding + IntroTimeline.EXIT_HOP <= IntroTimeline.EXIT_START)
    }

    @Test
    fun aLetterSpringsUpOnlyAfterItsLanding() {
        repeat(IntroTimeline.LETTERS) { letter ->
            assertEquals(0f, IntroTimeline.pop(letter, IntroTimeline.landing(letter)))
            assertEquals(0f, IntroTimeline.puff(letter, IntroTimeline.landing(letter)))
        }
    }

    @Test
    fun everythingHasSettledWhenTheExitStarts() {
        // A skip jumps to SKIP_TO, so this is also what a skip shows.
        val t = IntroTimeline.SKIP_TO
        repeat(IntroTimeline.LETTERS) { letter ->
            assertEquals(1f, IntroTimeline.pop(letter, t))
            assertEquals(1f, IntroTimeline.puff(letter, t))
        }
        assertEquals(1f, IntroTimeline.swoosh(t))
        assertEquals(1f, IntroTimeline.sparkle(t))
        assertEquals(1f, IntroTimeline.wipe(1f, t), EPSILON)
        assertEquals(0f, IntroTimeline.exit(t))
        assertEquals(1f, IntroTimeline.exit(IntroTimeline.TOTAL))
    }

    @Test
    fun theSwooshWipesTheTracksFromLeftToRight() {
        val mid = IntroTimeline.swooshStart + IntroTimeline.SWOOSH / 2
        assertTrue(IntroTimeline.wipe(0f, mid) > IntroTimeline.wipe(1f, mid))
        assertEquals(0f, IntroTimeline.wipe(0f, IntroTimeline.swooshStart))
    }

    private companion object {
        const val EPSILON = 1e-4f
    }
}
