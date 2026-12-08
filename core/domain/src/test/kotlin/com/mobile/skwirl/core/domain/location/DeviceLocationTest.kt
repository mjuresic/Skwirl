package com.mobile.skwirl.core.domain.location

import com.mobile.skwirl.core.domain.place.Coordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    private val at = Instant.parse("2026-12-08T13:00:00Z")
    private val newYork = ZoneId.of("America/New_York")
    private val chicago = ZoneId.of("America/Chicago")
    private val losAngeles = ZoneId.of("America/Los_Angeles")
    private val berlin = ZoneId.of("Europe/Berlin")
    private val busingen = ZoneId.of("Europe/Busingen")

    @Test
    fun withoutACountryTheDeviceZoneIsUsed() {
        assertEquals(utc, fallbackTimeZone(utc, emptyList(), at))
    }

    @Test
    fun aDeviceZoneOfTheCountryIsKept() {
        assertEquals(zagreb, fallbackTimeZone(zagreb, listOf(zagreb), at))
        assertEquals(chicago, fallbackTimeZone(chicago, listOf(newYork, chicago, losAngeles), at))
        // An alias of one of the country's zones, as ids differ between time zone databases.
        val kolkata = ZoneId.of("Asia/Kolkata")
        assertEquals(kolkata, fallbackTimeZone(kolkata, listOf(ZoneId.of("Asia/Calcutta")), at))
    }

    @Test
    fun aForeignDeviceZoneYieldsToTheCountrysOneClockEvenUnderSeveralIds() {
        assertEquals(zagreb, fallbackTimeZone(utc, listOf(zagreb), at))
        assertEquals(berlin, fallbackTimeZone(losAngeles, listOf(berlin, busingen), at))
    }

    @Test
    fun aForeignDeviceZoneInACountryWithSeveralClocksIsNotGuessed() {
        assertNull(fallbackTimeZone(berlin, listOf(newYork, chicago, losAngeles), at))
    }
}
