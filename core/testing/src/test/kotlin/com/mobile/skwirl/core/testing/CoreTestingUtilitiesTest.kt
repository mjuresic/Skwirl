package com.mobile.skwirl.core.testing

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.WeatherSource
import com.mobile.skwirl.core.testing.place.FakePlaceSearchRepository
import com.mobile.skwirl.core.testing.time.MutableClock
import com.mobile.skwirl.core.testing.weather.FakeWeatherRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class CoreTestingUtilitiesTest {
    private val zagreb =
        Place(
            name = "Zagreb",
            region = "City of Zagreb",
            country = "Croatia",
            timeZone = ZoneId.of("Europe/Zagreb"),
            coordinates = Coordinates.of(45.8150, 15.9819),
        )

    @Test
    fun mutableClockAdvancesAndSharesInstantAcrossZoneViews() {
        val clock = MutableClock(Instant.parse("2026-06-15T12:00:00Z"))
        val zagrebView = clock.withZone(ZoneId.of("Europe/Zagreb"))

        clock.advanceBy(Duration.ofMinutes(15))
        assertEquals(Instant.parse("2026-06-15T12:15:00Z"), clock.instant())
        assertEquals(clock.instant(), zagrebView.instant())

        clock.setInstant(Instant.parse("2026-06-15T13:00:00Z"))
        assertEquals(Instant.parse("2026-06-15T13:00:00Z"), zagrebView.instant())
    }

    @Test
    fun fakeWeatherRepositoryEmitsSnapshotsAndTracksRefreshes() =
        runTest {
            val clock = MutableClock()
            val forecast =
                Forecast.create(
                    place = zagreb,
                    source = WeatherSource.OpenMeteo,
                    current = null,
                    hourly = emptyList(),
                    daily = emptyList(),
                    retrievedAt = clock.instant(),
                )
            val repository = FakeWeatherRepository(onRefresh = { DomainResult.Success(forecast) })

            val initial = repository.observeForecast(zagreb).first()
            assertNull(initial.forecast)
            assertTrue(initial.isRefreshing)

            val snapshot =
                ForecastSnapshot(
                    place = zagreb,
                    forecast = forecast,
                    freshness = forecast.evaluateFreshness(clock),
                )
            repository.emitSnapshot(snapshot)
            assertEquals(snapshot, repository.observeForecast(zagreb).first())

            assertEquals(DomainResult.Success(forecast), repository.refresh(zagreb))
            assertEquals(listOf(zagreb), repository.refreshCalls)
        }

    @Test
    fun fakePlaceSearchRepositoryRecordsRequestsAndReturnsConfiguredResults() =
        runTest {
            val repository = FakePlaceSearchRepository(handler = { DomainResult.Success(listOf(zagreb)) })

            val result = repository.search(query = "Zagreb", limit = 5, language = "hr")
            assertEquals(DomainResult.Success(listOf(zagreb)), result)
            assertEquals(1, repository.requests.size)
            assertEquals("Zagreb", repository.requests.single().query)
        }
}
