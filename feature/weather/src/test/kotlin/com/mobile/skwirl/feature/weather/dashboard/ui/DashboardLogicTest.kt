package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.icon.WeatherIconType
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.feature.weather.dashboard.AttributionUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Pure presentation rules of the dashboard UI: daypart, curve geometry, layout decisions and motion progress. */
class DashboardLogicTest {
    private val sunrise = Instant.parse("2026-12-07T06:02:00Z")
    private val sunset = Instant.parse("2026-12-07T15:16:00Z")

    @Test
    fun daypartIsDayFromSunriseAndNightFromSunset() {
        assertEquals(Daypart.DAY, daypartAt(sunrise, sunrise, sunset))
        assertEquals(Daypart.NIGHT, daypartAt(sunrise.minusSeconds(1), sunrise, sunset))
        assertEquals(Daypart.DAY, daypartAt(sunset.minusSeconds(1), sunrise, sunset))
        assertEquals(Daypart.NIGHT, daypartAt(sunset, sunrise, sunset))
    }

    @Test
    fun daypartCarriesTodaysSunTimesToTomorrowsHours() {
        val tomorrowMorning = Instant.parse("2026-12-08T07:00:00Z")
        val tomorrowNight = Instant.parse("2026-12-08T03:00:00Z")
        assertEquals(Daypart.DAY, daypartAt(tomorrowMorning, sunrise, sunset))
        assertEquals(Daypart.NIGHT, daypartAt(tomorrowNight, sunrise, sunset))
    }

    @Test
    fun daypartIsDayWithoutSunTimesOrWithInvertedOnes() {
        val midnight = Instant.parse("2026-12-07T23:00:00Z")
        assertEquals(Daypart.DAY, daypartAt(midnight, null, sunset))
        assertEquals(Daypart.DAY, daypartAt(midnight, sunrise, null))
        assertEquals(Daypart.DAY, daypartAt(midnight, sunset, sunrise))
    }

    @Test
    fun monotoneCurveNeverOvershootsItsValues() {
        val values = listOf(18.4f, 18.0f, 17.1f, 15.6f, 14.4f, 14.4f, 16f, 22f, 21.9f, 10f)
        val run = curveRuns(values).single()
        run.segments.forEach { segment ->
            val low = minOf(segment.y0, segment.y1)
            val high = maxOf(segment.y0, segment.y1)
            for (step in 0..20) {
                val t = step / 20f
                val u = 1 - t
                val y =
                    u * u * u * segment.y0 + 3 * u * u * t * segment.control1 + 3 * u * t * t * segment.control2 + t * t * t * segment.y1
                assertTrue("segment ${segment.startIndex} at $t: $y outside $low..$high", y in (low - 1e-4f)..(high + 1e-4f))
            }
        }
    }

    @Test
    fun flatNeighboursStayFlat() {
        val tangents = monotoneTangents(listOf(10f, 12f, 12f, 11f))
        assertEquals(0f, tangents[1])
        assertEquals(0f, tangents[2])
    }

    @Test
    fun curveBreaksAtMissingHours() {
        val runs = curveRuns(listOf(1f, 2f, null, 3f, null, null, 4f, 5f, 6f))
        assertEquals(listOf(0 to 1, 3 to 3, 6 to 8), runs.map { it.firstIndex to it.lastIndex })
        assertEquals(listOf(1, 0, 2), runs.map { it.segments.size })
    }

    @Test
    fun curveScaleIsWidenedToFourDegreesAroundTheMiddle() {
        assertEquals(10.0..14.0, curveScale(listOf(11.0, null, 13.0)))
        assertEquals(2.0..18.0, curveScale(listOf(2.0, 18.0)))
        assertNull(curveScale(listOf(null, null)))
        assertEquals(0.5f, (10.0..14.0).fraction(12.0))
    }

    @Test
    fun precipitationBarsHaveAMinimumAndNoneForZero() {
        assertEquals(0f, precipitationBarHeight(0, 28f, 2f))
        assertEquals(2f, precipitationBarHeight(3, 28f, 2f))
        assertEquals(14f, precipitationBarHeight(50, 28f, 2f))
        assertEquals(28f, precipitationBarHeight(100, 28f, 2f))
    }

    @Test
    fun dayRowsTightenThenTakeTwoLines() {
        assertEquals(DayRowLayout.REGULAR, dayRowLayout(361.dp, 1f, 80.dp, 24.dp))
        assertEquals(DayRowLayout.TIGHT, dayRowLayout(328.dp, 1f, 80.dp, 24.dp))
        assertEquals(DayRowLayout.TWO_LINE, dayRowLayout(300.dp, 1f, 80.dp, 24.dp))
        assertEquals(DayRowLayout.TWO_LINE, dayRowLayout(600.dp, 1.3f, 80.dp, 24.dp))
    }

    @Test
    fun revealAndEntranceAreStaggered() {
        assertEquals(0f, rowRevealProgress(index = 2, elapsedMillis = 80f, enterMillis = 300))
        assertEquals(0.5f, rowRevealProgress(index = 1, elapsedMillis = 190f, enterMillis = 300))
        assertEquals(1f, rowRevealProgress(index = 6, elapsedMillis = 540f, enterMillis = 300))
        assertEquals(1f, rowRevealProgress(index = 6, elapsedMillis = 0f, enterMillis = 0))
        assertEquals(0f, entranceProgress(index = 2, elapsedMillis = 100f, enterMillis = 300))
        assertEquals(1f, entranceProgress(index = 2, elapsedMillis = 400f, enterMillis = 300))
        assertEquals(1f, entranceProgress(index = 0, elapsedMillis = 0f, enterMillis = 0))
    }

    @Test
    fun widthClassesFollowTheBreakpoints() {
        assertEquals(WidthClass.COMPACT, widthClass(599.dp, 600.dp, 840.dp))
        assertEquals(WidthClass.MEDIUM, widthClass(600.dp, 600.dp, 840.dp))
        assertEquals(WidthClass.EXPANDED, widthClass(840.dp, 600.dp, 840.dp))
    }

    @Test
    fun everyConditionHasArtworkAndALabel() {
        WeatherCondition.Known.entries.forEach { condition ->
            assertTrue(condition.name, condition.iconType() != WeatherIconType.UNKNOWN)
            condition.labelRes()
        }
        assertEquals(WeatherIconType.UNKNOWN, WeatherCondition.Unknown(42).iconType())
        assertEquals(WeatherIconType.UNKNOWN, null.iconType())
        assertEquals(WeatherIconType.SNOW, WeatherCondition.Known.HEAVY_SNOW_SHOWERS.iconType())
        assertEquals(WeatherIconType.FREEZING_RAIN, WeatherCondition.Known.LIGHT_FREEZING_DRIZZLE.iconType())
    }

    @Test
    fun attributionHostIsSpelledLikeTheSource() {
        assertEquals("Open-Meteo.com", AttributionUi("Open-Meteo", "https://open-meteo.com/").displayHost())
        assertEquals("example.org", AttributionUi("Other", "https://www.example.org/terms").displayHost())
    }

    @Test
    fun negativeTemperaturesUseTheMinusSign() {
        assertEquals("−3°", "-3°".withMinusSign())
        assertEquals("14 km/h" to "km/h".let { it }, "14 km/h".valueAndUnit().let { it.first + " " + it.second to it.second })
        assertEquals("62%" to null, "62%".valueAndUnit())
    }
}
