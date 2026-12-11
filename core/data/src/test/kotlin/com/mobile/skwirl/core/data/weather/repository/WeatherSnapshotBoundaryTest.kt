package com.mobile.skwirl.core.data.weather.repository

import app.cash.turbine.test
import com.mobile.skwirl.core.data.local.ForecastCache
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.sampleForecast
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.withIndex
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

/** The first emission, what counts as success, and storage failures. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WeatherSnapshotBoundaryTest {
    private val storageFailure = WeatherError.Unknown("Storage failure: IllegalStateException")
    private val broken = MutableStateFlow(false)

    @Test
    fun `stale hit is emitted before a refresh that finishes ahead of the first cache observation`() =
        repositoryTest(decorate = ::observableOnlyAfterAWrite) {
            val old = forecast(baseTemp = 10.0)
            cache.replace(zagreb, old)
            clock.advanceBy(Duration.ofMinutes(20))
            remote.respond = { success(forecast(baseTemp = 30.0)) }

            val (initial, refreshed) = firstTwoSnapshotsAwaitingRefreshAfterTheFirst()

            assertEquals(old.retrievedAt, initial.forecast!!.retrievedAt)
            assertTrue(initial.isRefreshing)
            assertTrue(initial.freshness!!.isStale)
            assertEquals(Celsius(30.0), refreshed.forecast!!.current!!.temperature)
            assertFalse(refreshed.isRefreshing)
            assertNull(refreshed.lastError)
            assertEquals(1, remote.requests.size)
        }

    @Test
    fun `cache miss is emitted as loading before a refresh that finishes ahead of the first cache observation`() =
        repositoryTest(decorate = ::observableOnlyAfterAWrite) {
            succeed()

            val (initial, refreshed) = firstTwoSnapshotsAwaitingRefreshAfterTheFirst()

            assertNull(initial.forecast)
            assertTrue(initial.isRefreshing)
            assertNull(initial.lastError)
            assertNotNull(refreshed.forecast)
            assertFalse(refreshed.isRefreshing)
            assertEquals(1, remote.requests.size)
        }

    @Test
    fun `forecast evicted by its own write is a failure for refresh and observers alike`() =
        repositoryTest {
            val tooOld = sampleForecast(zagreb, clock.instant().minus(Duration.ofDays(8)))
            remote.respond = { success(tooOld) }
            val notCached = WeatherError.NotFound("Fetched forecast not cached")

            repository.observeForecast(zagreb).test {
                val settled = awaitSettled()
                assertNull(settled.forecast)
                assertEquals(notCached, settled.lastError)

                assertEquals(DomainResult.Failure(notCached), repository.refresh(zagreb))
                scope.runCurrent()
                assertNull(cache.get(zagreb))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `failing cache stream keeps the shown content and recovers on the next refresh`() =
        repositoryTest(decorate = ::breakable) {
            val stored = forecast(baseTemp = 10.0)
            cache.replace(zagreb, stored)

            repository.observeForecast(zagreb).test {
                assertEquals(stored, awaitItem().forecast)
                scope.runCurrent()

                broken.value = true
                val failed = awaitItem()
                assertEquals(stored, failed.forecast)
                assertEquals(storageFailure, failed.lastError)
                assertFalse(failed.isRefreshing)

                broken.value = false
                val gate = remote.hold()
                val refresh = scope.async { repository.refresh(zagreb) }
                val retrying = awaitItem()
                assertTrue(retrying.isRefreshing)
                assertEquals(stored, retrying.forecast)
                assertNull(retrying.lastError)

                gate.complete(success(forecast(baseTemp = 30.0)))
                assertTrue(refresh.await().isSuccess)
                val recovered = awaitSettled()
                assertEquals(Celsius(30.0), recovered.forecast!!.current!!.temperature)
                assertNull(recovered.lastError)
            }
        }

    @Test
    fun `unreadable cache reports a storage error and the flow stays alive`() =
        repositoryTest(decorate = ::breakable) {
            broken.value = true
            remote.fail(WeatherError.Network(NetworkFailureKind.OFFLINE))

            repository.observeForecast(zagreb).test {
                val first = awaitItem()
                assertNull(first.forecast)
                assertEquals(storageFailure, first.lastError)

                val settled = if (first.isRefreshing) awaitSettled() else first
                assertEquals(storageFailure, settled.lastError)

                broken.value = false
                succeed()
                assertTrue(repository.refresh(zagreb).isSuccess)
                var latest = awaitItem()
                while (latest.forecast == null || latest.isRefreshing) latest = awaitItem()
                assertNull(latest.lastError)
            }
        }

    @Test
    fun `cancellation from the cache is not turned into a storage error`() =
        repositoryTest(decorate = ::cancellingReads) {
            val emitted = mutableListOf<ForecastSnapshot>()

            val thrown = runCatching { repository.observeForecast(zagreb).onEach { emitted += it }.collect() }

            assertTrue(thrown.exceptionOrNull() is CancellationException)
            assertTrue(emitted.isEmpty())
        }

    /** Holds the observer in its first emission until the automatic refresh, which `refresh` joins, has settled. */
    private suspend fun RepositoryHarness.firstTwoSnapshotsAwaitingRefreshAfterTheFirst(): List<ForecastSnapshot> =
        repository
            .observeForecast(zagreb)
            .withIndex()
            .onEach { (index, _) -> if (index == 0) assertTrue(repository.refresh(zagreb).isSuccess) }
            .map { it.value }
            .take(2)
            .toList()

    private fun observableOnlyAfterAWrite(delegate: ForecastCache): ForecastCache {
        val written = CompletableDeferred<Unit>()
        return object : ForecastCache by delegate {
            override fun observe(place: Place) =
                flow {
                    written.await()
                    emitAll(delegate.observe(place))
                }

            override suspend fun replace(
                place: Place,
                forecast: Forecast,
            ) {
                delegate.replace(place, forecast)
                written.complete(Unit)
            }
        }
    }

    private fun breakable(delegate: ForecastCache): ForecastCache =
        object : ForecastCache by delegate {
            override fun observe(place: Place) =
                combine(delegate.observe(place), broken) { cached, isBroken -> cached.also { check(!isBroken) } }

            override suspend fun get(place: Place) = delegate.get(place).also { check(!broken.value) }
        }

    private fun cancellingReads(delegate: ForecastCache): ForecastCache =
        object : ForecastCache by delegate {
            override suspend fun get(place: Place) = throw CancellationException("cancelled")
        }
}
