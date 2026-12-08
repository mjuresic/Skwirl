package com.mobile.skwirl.feature.weather.places

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.feature.weather.dashboard.AgeUi
import com.mobile.skwirl.feature.weather.dashboard.AgeUnit
import com.mobile.skwirl.feature.weather.dashboard.Retrieved
import com.mobile.skwirl.feature.weather.dashboard.Zagreb
import com.mobile.skwirl.feature.weather.dashboard.forecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneId
import java.util.Locale

/** Rows pair each place with its own cached forecast; "now", staleness and age follow the dashboard's rules. */
class SavedRowsMappingTest {
    private val split =
        Place("Split", ZoneId.of("Europe/Zagreb"), Coordinates.of(43.508, 16.44), "Split-Dalmatia", "Croatia")
    private val locale = Locale.UK

    @Test
    fun rowShowsItsOwnForecastAndNeverAnotherPlaces() {
        val rows = savedRows(listOf(Zagreb, split), split, listOf(forecast(Zagreb), forecast(Zagreb)), Retrieved, locale)

        assertEquals("Zagreb", rows[0].name)
        assertEquals("18°C", rows[0].forecast?.temperature?.text)
        // Split was handed Zagreb's forecast: it must say "No forecast saved", not show Zagreb's values.
        assertNull(rows[1].forecast)
        assertTrue(rows[1].isSelected)
        assertFalse(rows[0].isSelected)
    }

    @Test
    fun endsOmitTheMoveThatCannotHappen() {
        val third = split.copy(name = "Krk", coordinates = Coordinates.of(45.027, 14.575))
        val rows = savedRows(listOf(Zagreb, split, third), null, listOf(null, null, null), Retrieved, locale)

        assertEquals(listOf(false, true, true), rows.map { it.canMoveUp })
        assertEquals(listOf(true, true, false), rows.map { it.canMoveDown })
        assertEquals(rows.map { it.key }.toSet().size, 3)
    }

    @Test
    fun subtitleJoinsRegionAndCountry() {
        val rows = savedRows(listOf(split, Zagreb), null, listOf(null, null), Retrieved, locale)

        assertEquals("Split-Dalmatia · Croatia", rows[0].subtitle)
        assertEquals("Croatia", rows[1].subtitle)
    }

    @Test
    fun freshForecastUsesCurrentBlockAndIsNotStale() {
        val now = Retrieved.plus(Duration.ofMinutes(5))
        val summary = savedForecast(forecast(Zagreb), now, locale)

        assertEquals("14:05", summary.localTime)
        assertEquals(WeatherCondition.Known.PARTLY_CLOUDY, summary.condition)
        assertEquals("18°", summary.temperature?.shortText)
        assertEquals("21°", summary.high?.shortText)
        assertEquals("12°", summary.low?.shortText)
        assertEquals(AgeUi(AgeUnit.MINUTES, 5), summary.age)
        assertFalse(summary.isStale)
    }

    @Test
    fun oldForecastIsStaleWithRelativeAgeAndCurrentHourValues() {
        val now = Retrieved.plus(Duration.ofHours(3))
        val summary = savedForecast(forecast(Zagreb), now, locale)

        assertEquals("17:00", summary.localTime)
        // The 14:00 current block is not shown at 17:00; the 17:00 hourly entry is.
        assertEquals(WeatherCondition.Known.OVERCAST, summary.condition)
        assertEquals("20°", summary.temperature?.shortText)
        assertEquals(AgeUi(AgeUnit.HOURS, 3), summary.age)
        assertTrue(summary.isStale)
    }

    @Test
    fun beyondCoverageShowsNoCurrentValue() {
        val now = Retrieved.plus(Duration.ofHours(5))
        val summary = savedForecast(forecast(Zagreb, hours = 2), now, locale)

        assertNull(summary.temperature)
        assertNull(summary.condition)
        assertTrue(summary.isStale)
    }
}
