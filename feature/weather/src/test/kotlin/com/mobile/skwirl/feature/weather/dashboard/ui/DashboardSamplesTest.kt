package com.mobile.skwirl.feature.weather.dashboard.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The samples feed the screenshot goldens, so they must not show a state the app cannot produce. */
class DashboardSamplesTest {
    @Test
    fun expiredCoveragePresentsNothingAsCurrent() {
        val state = DashboardSamples.expiredCoverage

        assertEquals(state.bannerMessage?.retrievedAt, state.hero.retrievedAt)
        assertNull(state.hero.conditions)
        assertTrue(state.hourly.hours.isEmpty())
        assertTrue(state.daily.days.all { it.currentMarker == null })
        with(state.details) {
            assertNull(humidity)
            assertNull(wind)
            assertNull(gusts)
            assertNull(visibility)
            assertNull(visibilityAt)
            // Sunrise and sunset belong to today's daily row, not to the current hour.
            assertEquals("07:02", sunrise?.time)
            assertEquals("16:16", sunset?.time)
        }
    }
}
