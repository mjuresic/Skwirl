package com.mobile.skwirl.core.designsystem.component

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.icon.WeatherIconType
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun theValueUnitIsASeparateSpanOverTheSameText() {
        val unitStyle = SpanStyle(fontWeight = FontWeight.SemiBold)

        val wind = statValueText("14", "km/h", unitStyle)
        assertEquals("14 km/h", wind.text)
        assertEquals(listOf(2 to 7), wind.spanStyles.map { it.start to it.end })
        assertEquals("62%", statValueText("62", "%", unitStyle).text)
        assertTrue(statValueText("07:20", null, unitStyle).spanStyles.isEmpty())
    }

    @Test
    fun rangeFillRevealsFromTheLowEnd() {
        assertNull(revealedFill(40f..120f, 0f))
        assertEquals(40f..80f, revealedFill(40f..120f, 0.5f))
        assertEquals(40f..120f, revealedFill(40f..120f, 1f))
        assertEquals(40f..120f, revealedFill(40f..120f, 2f))
    }

    @Test
    fun todaysMarkerScalesInOverTheLastThirdOfTheReveal() {
        assertEquals(0f, revealedMarkerScale(0f))
        assertEquals(0f, revealedMarkerScale(2f / 3f))
        assertEquals(0.5f, revealedMarkerScale(5f / 6f), 1e-4f)
        assertEquals(1f, revealedMarkerScale(1f))
    }

    @Test
    fun glowSettlesFromNinetyTwoToEightyFivePercentAndMirrorsInRtl() {
        assertEquals(92f, glowCenterX(100f, 0f, LayoutDirection.Ltr), 1e-3f)
        assertEquals(85f, glowCenterX(100f, 1f, LayoutDirection.Ltr), 1e-3f)
        assertEquals(15f, glowCenterX(100f, 1f, LayoutDirection.Rtl), 1e-3f)
        assertEquals(8f, glowCenterX(100f, 0f, LayoutDirection.Rtl), 1e-3f)
        assertEquals(85f, glowCenterX(100f, 3f, LayoutDirection.Ltr), 1e-3f)
    }

    @Test
    fun conditionsMapToTheirAtmosphere() {
        val expected =
            mapOf(
                WeatherIconType.CLEAR to Atmosphere.CLEAR,
                WeatherIconType.PARTLY_CLOUDY to Atmosphere.PARTLY_CLOUDY,
                WeatherIconType.CLOUDY to Atmosphere.CLOUDY,
                WeatherIconType.FOG to Atmosphere.FOG,
                WeatherIconType.DRIZZLE to Atmosphere.RAIN,
                WeatherIconType.RAIN to Atmosphere.RAIN,
                WeatherIconType.FREEZING_RAIN to Atmosphere.RAIN,
                WeatherIconType.SHOWERS to Atmosphere.RAIN,
                WeatherIconType.SNOW to Atmosphere.SNOW,
                WeatherIconType.THUNDERSTORM to Atmosphere.THUNDERSTORM,
                WeatherIconType.UNKNOWN to Atmosphere.UNKNOWN,
            )
        assertEquals(expected, WeatherIconType.entries.associateWith { Atmosphere.of(it) })
        assertEquals(Atmosphere.UNKNOWN, Atmosphere.of(null))
    }

    @Test
    fun onlyClearAndPartlyCloudyHaveNightArtwork() {
        val withNight = WeatherIconType.entries.filter { it.drawableFor(Daypart.NIGHT) != it.drawableFor(Daypart.DAY) }

        assertEquals(listOf(WeatherIconType.CLEAR, WeatherIconType.PARTLY_CLOUDY), withNight)
        assertEquals(R.drawable.ds_ic_weather_clear_night, WeatherIconType.CLEAR.drawableFor(Daypart.NIGHT))
    }

    @Test
    fun bannerActionIsInlineFrom360DpWindowsUnlessTheFontIsLarge() {
        assertTrue(bannerActionInline(windowWidth = 360.dp, bannerWidth = 328.dp, largeFont = false))
        assertFalse(bannerActionInline(windowWidth = 359.dp, bannerWidth = 327.dp, largeFont = false))
        assertFalse(bannerActionInline(windowWidth = 411.dp, bannerWidth = 379.dp, largeFont = true))
        assertFalse(bannerActionInline(windowWidth = 840.dp, bannerWidth = 240.dp, largeFont = false))
    }
}
