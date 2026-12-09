package com.mobile.skwirl.core.data.weather.repository

import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures
import com.mobile.skwirl.core.data.cache.PlaceKey
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.testing.time.MutableClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

/** Which failure statuses are kept and which are dropped. */
@OptIn(ExperimentalCoroutinesApi::class)
class RefreshCoordinatorTest {
    private val clock = MutableClock()
    private val offline = WeatherError.Network()
    private val limited = WeatherError.RateLimited(Duration.ofMinutes(2))
    private val failed = listOf(PlaceKey("a"), PlaceKey("b"), PlaceKey("c"))
    private val held = PlaceKey("held")
    private val idle = RefreshStatus()

    private fun TestScope.coordinator() = RefreshCoordinator(backgroundScope, clock)

    private suspend fun RefreshCoordinator.fail(
        key: PlaceKey,
        error: WeatherError,
    ) = refresh(key, RefreshTrigger.EXPLICIT) { DomainResult.Failure(error) }.result.await()

    @Test
    fun `a rate limit that arrives after clear still explains the hold`() =
        runTest {
            val coordinator = coordinator()
            val gate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            val running = coordinator.refresh(held, RefreshTrigger.EXPLICIT) { gate.await() }
            runCurrent()

            coordinator.forget()
            gate.complete(DomainResult.Failure(limited))
            running.result.await()

            val retained = coordinator.refresh(held, RefreshTrigger.AUTOMATIC) { error("Hold should block refresh") }
            assertEquals(limited, retained.status.lastError)
            assertEquals(false, retained.status.isRefreshing)
        }

    @Test
    fun `a late rate limit keeps the hold after a newer unobserved refresh succeeds`() =
        runTest {
            val coordinator = coordinator()
            val gate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            val older = coordinator.refresh(held, RefreshTrigger.EXPLICIT) { gate.await() }
            runCurrent()

            coordinator.forget()
            val forecast = ForecastCacheTestFixtures.sampleForecast(retrievedAt = clock.instant())
            val newer = coordinator.refresh(held, RefreshTrigger.EXPLICIT) { DomainResult.Success(forecast) }
            assertEquals(DomainResult.Success(forecast), newer.result.await())

            gate.complete(DomainResult.Failure(limited))
            older.result.await()

            val retained = coordinator.refresh(held, RefreshTrigger.EXPLICIT) { error("Hold should block refresh") }
            assertEquals(null, retained.status.lastError)
            assertEquals(false, retained.status.isRefreshing)
            assertEquals(limited.retryAfter, (retained.result.await().errorOrNull() as WeatherError.RateLimited).retryAfter)
        }

    @Test
    fun `unobserved failures are dropped while a live hold survives`() =
        runTest {
            val coordinator = coordinator()
            coordinator.fail(held, limited)

            failed.forEach { coordinator.fail(it, offline) }

            failed.forEach { assertEquals(idle, coordinator.currentStatus(it)) }
            assertEquals(limited, coordinator.currentStatus(held).lastError)

            clock.advanceBy(Duration.ofMinutes(2))
            coordinator.fail(failed.first(), offline)
            assertEquals(idle, coordinator.currentStatus(held))
        }

    @Test
    fun `observed failure is kept until the last observer leaves`() =
        runTest {
            val coordinator = coordinator()
            val key = failed.first()
            val first = launch { coordinator.observing(key) { awaitCancellation() } }
            val second = launch { coordinator.observing(key) { awaitCancellation() } }
            runCurrent()

            coordinator.fail(key, offline)
            coordinator.fail(failed.last(), offline)
            first.cancelAndJoin()
            assertEquals(offline, coordinator.currentStatus(key).lastError)

            second.cancelAndJoin()
            assertEquals(idle, coordinator.currentStatus(key))
        }

    @Test
    fun `cleanup leaves running refreshes alone`() =
        runTest {
            val coordinator = coordinator()
            val gate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            val running = coordinator.refresh(held, RefreshTrigger.EXPLICIT) { gate.await() }

            failed.forEach { coordinator.fail(it, offline) }

            assertEquals(RefreshStatus(isRefreshing = true), coordinator.currentStatus(held))
            gate.complete(DomainResult.Failure(offline))
            assertEquals(DomainResult.Failure(offline), running.result.await())
            assertEquals(idle, coordinator.currentStatus(held))
        }
}
