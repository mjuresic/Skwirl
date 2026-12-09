package com.mobile.skwirl.core.data.weather.repository

import android.database.sqlite.SQLiteException
import app.cash.turbine.test
import com.mobile.skwirl.core.data.cache.ForecastCache
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.city
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.ForecastClearFailure
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

/** The user's "Clear cached forecasts" (W-018): nothing read or fetched before it survives it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ForecastStorageTest {
    private val split = city("Split", 43.5081, 16.4402)

    @Test
    fun `clearing removes every forecast, says so and counts it`() =
        repositoryTest {
            cache.replace(zagreb, forecast())
            cache.replace(split, forecast(split))
            assertTrue(repository.hasForecasts.first())
            assertEquals(0L, repository.clears.value)

            repository.clear()

            assertNull(cache.get(zagreb))
            assertNull(cache.get(split))
            assertEquals(0, cache.cachedPlaceCount())
            assertFalse(repository.hasForecasts.first())
            assertEquals(1L, repository.clears.value)
        }

    @Test
    fun `has forecasts follows writes and clears`() =
        repositoryTest {
            repository.hasForecasts.test {
                assertFalse(awaitItem())
                cache.replace(zagreb, forecast())
                assertTrue(awaitItem())
                repository.clear()
                assertFalse(awaitItem())
            }
        }

    @Test
    fun `a refresh asked for before the clear does not store its answer`() =
        repositoryTest {
            val gate = remote.hold()
            val running = scope.async { repository.refresh(zagreb) }
            scope.runCurrent()

            repository.clear()
            gate.complete(success(forecast()))

            val result = running.await()
            assertTrue((result as DomainResult.Failure).error is WeatherError.NotFound)
            assertNull(cache.get(zagreb))
            assertFalse(repository.hasForecasts.first())
        }

    @Test
    fun `after a clear a new request is sent instead of joining the one from before`() =
        repositoryTest {
            val old = remote.hold()
            val before = scope.async { repository.refresh(zagreb) }
            scope.runCurrent()
            repository.clear()
            val new = remote.hold()

            val after = scope.async { repository.refresh(zagreb) }
            scope.runCurrent()
            assertEquals(2, remote.requests.size)

            // The old answer arrives last and must neither store nor disturb the new request.
            val fresh = forecast(baseTemp = 25.0)
            new.complete(success(fresh))
            assertEquals(fresh, after.await().getOrNull())
            old.complete(success(forecast(baseTemp = 1.0)))
            before.await()

            assertEquals(fresh, cache.get(zagreb)!!.forecast)
        }

    @Test
    fun `observing again after a clear fetches anew`() =
        repositoryTest {
            succeed()
            repository.observeForecast(zagreb).test {
                assertNotNull(awaitSettled().forecast)
                cancelAndIgnoreRemainingEvents()
            }
            repository.clear()
            val gate = remote.hold()

            repository.observeForecast(zagreb).test {
                val first = awaitItem()
                assertNull(first.forecast)
                assertTrue(first.isRefreshing)

                gate.complete(success(forecast()))
                assertNotNull(awaitSettled().forecast)
            }
            assertEquals(2, remote.requests.size)
        }

    @Test
    fun `a rate limit hold survives a clear`() =
        repositoryTest {
            remote.fail(WeatherError.RateLimited(Duration.ofMinutes(2)))
            repository.refresh(zagreb)

            repository.clear()
            val result = repository.refresh(zagreb)

            assertTrue((result as DomainResult.Failure).error is WeatherError.RateLimited)
            assertEquals(1, remote.requests.size)
        }

    @Test
    fun `a rate limit answered after the clear is still honoured`() =
        repositoryTest {
            val gate = remote.hold()
            val running = scope.async { repository.refresh(zagreb) }
            scope.runCurrent()
            repository.clear()
            gate.complete(DomainResult.Failure(WeatherError.RateLimited(Duration.ofMinutes(2))))
            running.await()

            val result = repository.refresh(zagreb)

            assertTrue((result as DomainResult.Failure).error is WeatherError.RateLimited)
            assertEquals(1, remote.requests.size)
        }

    @Test
    fun `a failed clear is reported and changes nothing`() =
        repositoryTest(decorate = ::unclearable) {
            cache.replace(zagreb, forecast())

            assertThrows(ForecastClearFailure::class.java) { kotlinx.coroutines.runBlocking { repository.clear() } }

            assertNotNull(cache.get(zagreb))
            assertEquals(0L, repository.clears.value)
        }

    @Test
    fun `unreadable storage still offers to clear`() =
        repositoryTest(decorate = ::uncountable) {
            assertTrue(repository.hasForecasts.first())
        }

    private fun unclearable(delegate: ForecastCache): ForecastCache =
        object : ForecastCache by delegate {
            override suspend fun clear(): Unit = throw SQLiteException("disk")
        }

    private fun uncountable(delegate: ForecastCache): ForecastCache =
        object : ForecastCache by delegate {
            override fun observeHasForecasts() = flow<Boolean> { throw SQLiteException("disk") }
        }
}
