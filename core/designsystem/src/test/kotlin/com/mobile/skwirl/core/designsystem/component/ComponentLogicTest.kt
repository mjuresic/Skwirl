package com.mobile.skwirl.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComponentLogicTest {
    private fun geometry(
        low: Float?,
        high: Float?,
        current: Float? = null,
        scale: ClosedFloatingPointRange<Float> = 0f..20f,
        width: Float = 200f,
    ) = rangeBarGeometry(low, high, current, scale, width, minFillWidth = 8f, markerRadius = 8f)

    @Test
    fun placesTheRangeAndMarkerOnTheSharedScale() {
        val result = geometry(low = 5f, high = 15f, current = 10f)

        assertEquals(50f..150f, result.fill)
        assertEquals(100f, result.markerCenter)
    }

    @Test
    fun keepsAMinimumWidthInsideTheTrack() {
        assertEquals(96f..104f, geometry(low = 10f, high = 10f).fill)
        assertEquals(0f..8f, geometry(low = 0f, high = 0f).fill)
        assertEquals(192f..200f, geometry(low = 20f, high = 20f).fill)
    }

    @Test
    fun centresWhenTheScaleHasNoSpan() {
        val result = geometry(low = 7f, high = 7f, current = 7f, scale = 7f..7f)

        assertEquals(96f..104f, result.fill)
        assertEquals(100f, result.markerCenter)
    }

    @Test
    fun keepsTheMarkerFullyInside() {
        assertEquals(8f, geometry(5f, 15f, current = -10f).markerCenter)
        assertEquals(192f, geometry(5f, 15f, current = 40f).markerCenter)
    }

    @Test
    fun drawsNoFillWithoutBothEndsAndNoMarkerWithoutCurrent() {
        assertNull(geometry(low = null, high = 15f).fill)
        assertNull(geometry(low = 5f, high = null).fill)
        assertNull(geometry(low = 5f, high = 15f).markerCenter)
    }

    @Test
    fun toleratesABarNarrowerThanItsParts() {
        val result = geometry(low = 5f, high = 5f, current = 5f, width = 4f)

        assertEquals(0f..4f, result.fill)
        assertEquals(2f, result.markerCenter)
    }

    @Test
    fun attachesPercentAndDegreeUnitsAndSpacesOthers() {
        assertEquals("62%", formatStatValue("62", "%"))
        assertEquals("18°C", formatStatValue("18", "°C"))
        assertEquals("14 km/h", formatStatValue("14", "km/h"))
        assertEquals("07:20", formatStatValue("07:20", null))
    }
}
