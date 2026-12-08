package com.mobile.skwirl.core.data.weather.repository

import app.cash.turbine.test
import com.mobile.skwirl.core.data.cache.ForecastCache
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.data.weather.ForecastBlock
import com.mobile.skwirl.core.data.weather.MappingIssue
import com.mobile.skwirl.core.data.weather.MappingWarning
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

/** Emission, failure and partial-data behaviour (SPEC §5.3, §10 W3). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OfflineFirstWeatherRepositoryTest {
    private val offline = WeatherError.Network(NetworkFailureKind.OFFLINE, "UnknownHostException")
    private val noHourly = MappingWarning(ForecastBlock.HOURLY, MappingIssue.BLOCK_MISSING)

    @Test
    fun `fresh cache is emitted without a request`() =
        repositoryTest {
            val stored = forecast()
            cache.replace(zagreb, stored)

            repository.observeForecast(zagreb).test {
                val snapshot = awaitItem()
                scope.runCurrent()

                assertEquals(stored, snapshot.forecast)
                assertEquals(zagreb, snapshot.place)
                assertFalse(snapshot.isRefreshing)
                assertFalse(snapshot.freshness!!.isStale)
                assertNull(snapshot.lastError)
                expectNoEvents()
            }
            assertTrue(remote.requests.isEmpty())
        }

    @Test
    fun `stale cache is emitted first and then the refreshed forecast`() =
        repositoryTest {
            val old = forecast(baseTemp = 10.0)
            cache.replace(zagreb, old)
            clock.advanceBy(Duration.ofMinutes(20))
            val gate = remote.hold()

            repository.observeForecast(zagreb).test {
                val cached = awaitItem()
                assertEquals(old.retrievedAt, cached.forecast!!.retrievedAt)
                assertTrue(cached.isRefreshing)
                assertTrue(cached.freshness!!.isStale)
                assertEquals(Duration.ofMinutes(20), cached.freshness!!.age)

                gate.complete(success(forecast(baseTemp = 30.0)))
                val refreshed = awaitSettled()

                assertEquals(Celsius(30.0), refreshed.forecast!!.current!!.temperature)
                assertEquals(clock.instant(), refreshed.forecast!!.retrievedAt)
                assertFalse(refreshed.freshness!!.isStale)
                assertNull(refreshed.lastError)
            }
            assertEquals(listOf(zagreb), remote.requests)
        }

    @Test
    fun `cache past its coverage is flagged and refreshed`() =
        repositoryTest {
            cache.replace(zagreb, forecast(hours = 2))
            clock.advanceBy(Duration.ofHours(3))
            val gate = remote.hold()

            repository.observeForecast(zagreb).test {
                val expired = awaitItem()
                assertTrue(expired.freshness!!.isBeyondCoverage)
                assertTrue(expired.forecast!!.hourly.isEmpty())
                assertNull(expired.forecast!!.current)
                assertTrue(expired.isRefreshing)

                gate.complete(success(forecast()))
                assertFalse(awaitSettled().freshness!!.isBeyondCoverage)
            }
        }

    @Test
    fun `cache miss emits a loading snapshot and then the fetched forecast`() =
        repositoryTest {
            val gate = remote.hold()

            repository.observeForecast(zagreb).test {
                val loading = awaitItem()
                assertNull(loading.forecast)
                assertNull(loading.freshness)
                assertNull(loading.lastError)
                assertTrue(loading.isRefreshing)

                val fetched = forecast()
                gate.complete(success(fetched))
                val loaded = awaitSettled()

                assertEquals(fetched, loaded.forecast)
                assertNull(loaded.lastError)
            }
        }

    @Test
    fun `offline with cache keeps the content, its stale flag and the error`() =
        repositoryTest {
            val stored = forecast()
            cache.replace(zagreb, stored)
            clock.advanceBy(Duration.ofMinutes(61))
            remote.fail(offline)

            repository.observeForecast(zagreb).test {
                val settled = awaitSettled()

                assertEquals(offline, settled.lastError)
                assertEquals(stored.retrievedAt, settled.forecast!!.retrievedAt)
                assertTrue(settled.freshness!!.isForecastStale)
            }
        }

    @Test
    fun `offline without cache ends in a typed error instead of loading`() =
        repositoryTest {
            remote.fail(offline)

            repository.observeForecast(zagreb).test {
                val settled = awaitSettled()

                assertNull(settled.forecast)
                assertEquals(offline, settled.lastError)
                expectNoEvents()
            }
        }

    @Test
    fun `explicit refresh fetches despite fresh cache and clears an earlier error`() =
        repositoryTest {
            cache.replace(zagreb, forecast(baseTemp = 10.0))
            remote.fail(offline)

            repository.observeForecast(zagreb).test {
                assertNull(awaitItem().lastError)

                assertEquals(DomainResult.Failure(offline), repository.refresh(zagreb))
                assertEquals(offline, awaitSettled().lastError)

                succeed()
                val result = repository.refresh(zagreb)
                val settled = awaitSettled()

                assertNull(settled.lastError)
                assertEquals(result.getOrNull(), settled.forecast)
                assertEquals(Celsius(18.5), settled.forecast!!.current!!.temperature)
            }
            assertEquals(2, remote.requests.size)
        }

    @Test
    fun `unexpected cache write failure becomes a typed error without its message`() =
        repositoryTest(decorate = ::failingWrites) {
            succeed()

            repository.observeForecast(zagreb).test {
                val settled = awaitSettled()

                assertNull(settled.forecast)
                assertEquals(WeatherError.Unknown("Storage failure: IllegalStateException"), settled.lastError)
            }
        }

    @Test
    fun `partial forecast does not replace a richer recent one`() =
        repositoryTest {
            val complete = forecast()
            cache.replace(zagreb, complete)
            val partial = forecast(baseTemp = 30.0).copy(hourly = emptyList())
            remote.respond = { success(partial, noHourly) }

            val result = repository.refresh(zagreb)

            assertEquals(WeatherError.Parse("Partial forecast discarded"), result.errorOrNull())
            assertEquals(complete, cache.get(zagreb)!!.forecast)
        }

    @Test
    fun `partial forecast is stored when there is nothing better`() =
        repositoryTest {
            val partial = forecast().copy(daily = emptyList())
            remote.respond = { success(partial, MappingWarning(ForecastBlock.DAILY, MappingIssue.BLOCK_MISSING)) }

            val result = repository.refresh(zagreb)

            assertEquals(partial, result.getOrNull())
            assertEquals(partial, cache.get(zagreb)!!.forecast)
        }

    @Test
    fun `entry removed while observed is reported instead of left blank`() =
        repositoryTest {
            cache.replace(zagreb, forecast())

            repository.observeForecast(zagreb).test {
                assertNotNull(awaitItem().forecast)

                cache.delete(zagreb)
                val removed = awaitItem()

                assertNull(removed.forecast)
                assertFalse(removed.isRefreshing)
                assertTrue(removed.lastError is WeatherError.NotFound)
            }
        }

    private fun failingWrites(delegate: ForecastCache): ForecastCache =
        object : ForecastCache by delegate {
            override suspend fun replace(
                place: Place,
                forecast: Forecast,
            ): Unit = error("disk full")
        }
}
