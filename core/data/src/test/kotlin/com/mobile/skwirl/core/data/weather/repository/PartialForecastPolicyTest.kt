package com.mobile.skwirl.core.data.weather.repository

import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.baseInstant
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.sampleForecast
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.testing.time.MutableClock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class PartialForecastPolicyTest {
    private val clock = MutableClock(initialInstant = baseInstant)
    private val cached = sampleForecast(hours = 12, days = 3)

    private fun keeps(
        partial: Forecast,
        old: Forecast = cached,
    ) = PartialForecastPolicy.keepCached(old, partial, clock)

    private fun Forecast.withoutHourlyVisibility() = copy(hourly = hourly.map { it.copy(visibility = null) })

    @Test
    fun `partial forecast offering everything cached does replace it`() {
        assertFalse(keeps(sampleForecast(hours = 12, days = 3, baseTemp = 30.0)))
    }

    @Test
    fun `series missing from both does not protect the cache`() {
        assertFalse(keeps(cached.withoutHourlyVisibility(), old = cached.withoutHourlyVisibility()))
    }

    @Test
    fun `losing a series keeps a recent cache`() {
        assertTrue(keeps(cached.withoutHourlyVisibility()))
        assertTrue(keeps(cached.copy(daily = emptyList())))
        assertTrue(keeps(cached.copy(current = null)))
    }

    @Test
    fun `shorter horizon keeps a recent cache`() {
        assertTrue(keeps(cached.copy(hourly = cached.hourly.dropLast(1))))
        assertTrue(keeps(cached.copy(daily = cached.daily.dropLast(1))))
    }

    @Test
    fun `protection of a series ends at the age limit`() {
        val partial = cached.withoutHourlyVisibility()

        clock.advanceBy(PartialForecastPolicy.MAX_PROTECTED_AGE.minusMillis(1))
        assertTrue(keeps(partial))

        clock.advanceBy(Duration.ofMillis(1))
        assertFalse(keeps(partial))
    }

    @Test
    fun `partial forecast without the current hour never replaces one that has it`() {
        clock.advanceBy(Duration.ofHours(7))

        assertTrue(keeps(cached.copy(hourly = emptyList())))
    }

    @Test
    fun `partial forecast covering now replaces a cache that no longer does`() {
        clock.advanceBy(Duration.ofHours(3))
        val expired = cached.copy(current = null, hourly = emptyList())
        val partial = sampleForecast(retrievedAt = clock.instant(), hours = 4, days = 1)

        assertFalse(keeps(partial, old = expired))
    }
}
