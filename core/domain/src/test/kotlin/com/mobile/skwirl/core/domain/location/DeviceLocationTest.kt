package com.mobile.skwirl.core.domain.location

import com.mobile.skwirl.core.domain.place.Coordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class DeviceLocationTest {
    private val zagreb = ZoneId.of("Europe/Zagreb")
    private val utc = ZoneId.of("UTC")

    @Test
    fun devicePositionsKeepTwoDecimals() {
        assertEquals(Coordinates.of(45.81, 15.98), Coordinates.of(45.8131, 15.9772).coarsened())
        assertEquals(Coordinates.of(-33.87, -151.21), Coordinates.of(-33.8688, -151.2093).coarsened())
        assertEquals(Coordinates.of(90.0, -180.0), Coordinates.of(89.999, -179.999).coarsened())
        assertEquals(Coordinates.of(0.0, 0.0), Coordinates.of(-0.001, -0.0).coarsened())
    }

    @Test
    fun aLocatedResultNeverPrintsThePosition() {
        val text = LocationResult.Located(Coordinates.of(45.81, 15.98), Instant.EPOCH).toString()

        assertFalse(text, text.contains("45") || text.contains("15.98"))
    }

    @Test
    fun theDeviceZoneIsKeptWhenItBelongsToTheCountryOrNothingBetterIsKnown() {
        val newYork = ZoneId.of("America/New_York")
        val chicago = ZoneId.of("America/Chicago")
        assertEquals(zagreb, timeZoneAt(zagreb, listOf(zagreb)))
        assertEquals(chicago, timeZoneAt(chicago, listOf(newYork, chicago)))
        assertEquals(utc, timeZoneAt(utc, emptyList()))
        // Several candidates and none is the device's: no guess.
        assertEquals(utc, timeZoneAt(utc, listOf(newYork, chicago)))
    }

    @Test
    fun aDeviceZoneFromElsewhereYieldsToTheCountrysOnlyZone() {
        assertEquals(zagreb, timeZoneAt(utc, listOf(zagreb)))
    }
}
