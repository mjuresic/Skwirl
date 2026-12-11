package com.mobile.skwirl.core.data.local

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.Duration
import java.time.ZoneId
import java.util.Locale

class PlaceKeyAndRetentionPolicyTest {
    @Test
    fun `placeKey rounds coordinates consistently to four decimal places`() {
        val zone = ZoneId.of("Europe/Zagreb")
        val a = Place(name = "Zagreb A", timeZone = zone, coordinates = Coordinates.of(45.81501, 15.98191))
        val b = Place(name = "Zagreb B", timeZone = zone, coordinates = Coordinates.of(45.81504, 15.98194))

        assertEquals(PlaceKey("45.8150,15.9819|Europe/Zagreb"), PlaceKey.from(a))
        assertEquals(PlaceKey.from(a), PlaceKey.from(b))
    }

    @Test
    fun `placeKey normalizes negative and positive near-zero coordinates identically`() {
        val utc = ZoneId.of("UTC")
        val negZero = PlaceKey.from(Coordinates.of(-0.00001, -0.00004), utc)
        val posZero = PlaceKey.from(Coordinates.of(0.00001, 0.00004), utc)
        val exactZero = PlaceKey.from(Coordinates.of(0.0, 0.0), utc)

        assertEquals(PlaceKey("0.0000,0.0000|UTC"), exactZero)
        assertEquals(exactZero, negZero)
        assertEquals(exactZero, posZero)
    }

    @Test
    fun `placeKey is independent of default locale decimal separator`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val key = PlaceKey.from(Coordinates.of(45.815, 15.9819), ZoneId.of("Europe/Zagreb"))
            assertEquals("45.8150,15.9819|Europe/Zagreb", key.value)
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `placeKey distinguishes different time zones at identical coordinates`() {
        val coords = Coordinates.of(45.8150, 15.9819)
        val zagreb = PlaceKey.from(coords, ZoneId.of("Europe/Zagreb"))
        val utc = PlaceKey.from(coords, ZoneId.of("UTC"))

        assertNotEquals(zagreb, utc)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `blank placeKey is rejected`() {
        PlaceKey("   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `retentionPolicy rejects zero maxPlaces`() {
        CacheRetentionPolicy(maxPlaces = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `retentionPolicy rejects zero maxAge`() {
        CacheRetentionPolicy(maxAge = Duration.ZERO)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `retentionPolicy rejects negative maxAge`() {
        CacheRetentionPolicy(maxAge = Duration.ofMinutes(-5))
    }
}
