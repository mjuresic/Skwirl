package com.mobile.skwirl.core.domain.place

import com.mobile.skwirl.core.domain.result.DomainResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class CoordinatesAndPlaceTest {
    @Test
    fun createAcceptsInclusiveLatitudeAndLongitudeBounds() {
        val cases =
            listOf(
                0.0 to 0.0,
                -90.0 to -180.0,
                90.0 to 180.0,
                45.8150 to 15.9819,
            )

        for ((lat, lon) in cases) {
            val result = Coordinates.create(lat, lon)
            assertTrue("Expected valid coordinates for ($lat, $lon)", result.isSuccess)
            val coords = result.getOrNull()!!
            assertEquals(lat, coords.latitude, 0.0)
            assertEquals(lon, coords.longitude, 0.0)
        }
    }

    @Test
    fun createNormalisesNegativeZeroForValueEquality() {
        val negZero = Coordinates.of(-0.0, -0.0)
        val posZero = Coordinates.of(0.0, 0.0)

        assertEquals(posZero, negZero)
        assertEquals(posZero.hashCode(), negZero.hashCode())
    }

    @Test
    fun createRejectsOutOfRangeAndNonFiniteLatitude() {
        val invalidLatitudes =
            listOf(
                -90.0001,
                90.0001,
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY,
            )

        for (lat in invalidLatitudes) {
            val result = Coordinates.create(lat, 0.0)
            assertTrue("Expected InvalidLatitude for $lat", result is DomainResult.Failure)
            val error = (result as DomainResult.Failure).error
            assertTrue(error is CoordinatesError.InvalidLatitude)
        }
    }

    @Test
    fun createRejectsOutOfRangeAndNonFiniteLongitude() {
        val invalidLongitudes =
            listOf(
                -180.0001,
                180.0001,
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY,
            )

        for (lon in invalidLongitudes) {
            val result = Coordinates.create(0.0, lon)
            assertTrue("Expected InvalidLongitude for $lon", result is DomainResult.Failure)
            val error = (result as DomainResult.Failure).error
            assertTrue(error is CoordinatesError.InvalidLongitude)
        }
    }

    @Test
    fun createValidatesLatitudeBeforeLongitudeWhenBothInvalid() {
        val result = Coordinates.create(91.0, 181.0)
        assertEquals(DomainResult.Failure(CoordinatesError.InvalidLatitude(91.0)), result)
    }

    @Test
    fun ofThrowsIllegalArgumentExceptionOnInvalidInput() {
        assertThrows(IllegalArgumentException::class.java) {
            Coordinates.of(91.0, 0.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Coordinates.of(0.0, -181.0)
        }
    }

    @Test
    fun placeSupportsUnicodeNamesAndDisambiguationFields() {
        val cakovec =
            Place(
                name = "Čakovec",
                region = "Međimurje",
                country = "Croatia",
                timeZone = ZoneId.of("Europe/Zagreb"),
                coordinates = Coordinates.of(46.3844, 16.4339),
            )

        assertEquals("Čakovec", cakovec.name)
        assertEquals("Međimurje", cakovec.region)
        assertEquals("Croatia", cakovec.country)
    }

    @Test
    fun placeRejectsBlankName() {
        assertThrows(IllegalArgumentException::class.java) {
            Place(
                name = "   ",
                timeZone = ZoneId.of("Europe/Zagreb"),
                coordinates = Coordinates.of(45.8150, 15.9819),
            )
        }
    }
}
