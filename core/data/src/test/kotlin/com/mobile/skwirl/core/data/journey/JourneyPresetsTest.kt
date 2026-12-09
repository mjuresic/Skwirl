package com.mobile.skwirl.core.data.journey

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class JourneyPresetsTest {
    @Test
    fun `Krk Zagreb preset uses the existing demo endpoints and requested departure`() {
        val departure = Instant.parse("2026-03-29T00:00:00Z")
        val inputs = JourneyPresets.krkToZagreb(departure)

        assertEquals(DemoRoute.KRK_ZAGREB.points, listOf(inputs.origin, inputs.destination))
        assertEquals(departure, inputs.departure)
        assertEquals(ZoneId.of("Europe/Zagreb"), inputs.displayZone)
        assertTrue(inputs.stops.isEmpty())
    }
}
