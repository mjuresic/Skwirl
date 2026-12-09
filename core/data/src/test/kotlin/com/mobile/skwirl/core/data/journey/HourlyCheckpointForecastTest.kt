package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.domain.hazard.HazardEvaluator
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

class HourlyCheckpointForecastTest {
    // The local clock repeats 02:00, one hour apart in UTC.
    private val first = ZonedDateTime.parse("2026-10-25T02:00+02:00[Europe/Zagreb]").toInstant()
    private val second = ZonedDateTime.parse("2026-10-25T02:00+01:00[Europe/Zagreb]").toInstant()

    @Test
    fun `DST midpoint uses later categorical and accumulated values and both raw hazard hours`() {
        val earlier = row(first, 4.0, 0).copy(windGusts = KmPerHour.orNull(100.0))
        val later = row(second, 8.0, 61).copy(rain = Millimetres.orNull(2.0))
        val forecast = forecast(earlier, later)
        val sample = checkNotNull(forecast.sample(first.plus(Duration.ofMinutes(30))))
        assertEquals(second, sample.weather.time)
        assertEquals(later.condition, sample.weather.condition)
        assertEquals(later.rain, sample.weather.rain)
        assertEquals(6.0, sample.weather.temperature?.value)
        assertNull(sample.weather.windGusts)
        assertEquals(listOf(earlier, later), sample.hazardHours)
        assertEquals(Severity.HIGH, HazardEvaluator().evaluate(sample.hazardHours.first(), forecast.source).severity)
    }

    @Test
    fun `sample does not extrapolate or span an interior gap`() {
        val earlier = row(first, 4.0, 0)
        val last = row(second.plus(Duration.ofHours(1)), 8.0, 61)
        val forecast = forecast(earlier, last)
        assertEquals(earlier, forecast.sample(first)?.weather)
        assertEquals(last, forecast.sample(last.time)?.weather)
        assertNull(forecast.sample(first.minusNanos(1)))
        assertNull(forecast.sample(first.plusSeconds(1)))
        assertNull(forecast.sample(second))
        assertNull(forecast.sample(last.time.plusNanos(1)))
    }

    @Test
    fun `nearer empty bucket does not mask a valid categorical reading`() {
        val earlier = row(first, 4.0, 0)
        val empty = row(second, 0.0, 0).copy(temperature = null, condition = null)
        val forecast = forecast(earlier, empty)
        val sample = checkNotNull(forecast.sample(first.plus(Duration.ofMinutes(45))))
        assertEquals(earlier.condition, sample.weather.condition)
        assertEquals(listOf(earlier, empty), sample.hazardHours)
        assertNull(forecast.sample(second))
    }

    private fun forecast(vararg rows: HourlyForecast) = HourlyCheckpointForecast(rows.toList(), retrievedAt = first, expiresAt = second)

    private fun row(
        time: Instant,
        temperature: Double,
        code: Int,
    ) = HourlyForecast(
        time = time,
        temperature = Celsius.orNull(temperature),
        precipitationProbability = null,
        precipitation = null,
        rain = null,
        snowfall = null,
        visibility = null,
        windSpeed = null,
        windGusts = null,
        condition = WeatherCondition.fromWmoCode(code),
    )
}
