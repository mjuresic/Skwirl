package com.mobile.skwirl.core.data.weather.repository

import app.cash.turbine.test
import com.mobile.skwirl.core.data.local.CachedForecast
import com.mobile.skwirl.core.data.local.ForecastCache
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.coroutines.CoroutineContext

/** What happens to a running observation when `ForecastCache.observe` goes wrong. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WeatherCacheStreamFailureTest {
    private val storageFailure = WeatherError.Unknown("Storage failure: IllegalStateException")
    private val broken = MutableStateFlow(false)
    private val failNow = CompletableDeferred<Unit>()

    @Test
    fun `failed stream recovers from a refresh that ran entirely while the observer was not resumed`() =
        repositoryTest(decorate = ::breakable) {
            val stored = forecast(baseTemp = 10.0)
            cache.replace(zagreb, stored)
            val dispatcher = PausableDispatcher(StandardTestDispatcher(scope.testScheduler))
            val seen = Channel<ForecastSnapshot>(Channel.UNLIMITED)
            val observer = scope.launch(dispatcher) { repository.observeForecast(zagreb).collect { seen.send(it) } }
            assertEquals(stored, seen.receive().forecast)
            broken.value = true
            assertEquals(storageFailure, seen.receive().lastError)
            scope.runCurrent()

            dispatcher.pause()
            broken.value = false
            remote.respond = { success(forecast(baseTemp = 30.0)) }
            assertTrue(repository.refresh(zagreb).isSuccess)
            dispatcher.resume()

            val recovered = seen.receive()
            assertEquals(Celsius(30.0), recovered.forecast!!.current!!.temperature)
            assertNull(recovered.lastError)
            observer.cancelAndJoin()
        }

    @Test
    fun `cancellation raised by the cache stream ends the observation with it`() =
        repositoryTest(decorate = { failingStream(it, CancellationException("from the cache")) }) {
            val thrown = failureOfObservation()

            assertTrue(thrown is CancellationException)
            assertEquals("from the cache", thrown?.message)
        }

    @Test
    fun `error raised by the cache stream ends the observation with it`() =
        repositoryTest(decorate = { failingStream(it, CacheCrash()) }) {
            assertTrue(failureOfObservation() is CacheCrash)
        }

    @Test
    fun `observe throwing before it returns a flow is a storage error`() =
        repositoryTest(decorate = ::throwingObserve) {
            val stored = forecast()
            cache.replace(zagreb, stored)

            repository.observeForecast(zagreb).test {
                assertNull(awaitItem().lastError)
                val failed = awaitItem()

                assertEquals(stored, failed.forecast)
                assertEquals(storageFailure, failed.lastError)
                expectNoEvents()
            }
        }

    /** Lets the first snapshot through, then makes the stream fail and returns what the collector received. */
    private suspend fun RepositoryHarness.failureOfObservation(): Throwable? {
        cache.replace(zagreb, forecast())
        val seen = Channel<ForecastSnapshot>(Channel.UNLIMITED)
        val outcome = scope.async { runCatching { repository.observeForecast(zagreb).collect { seen.send(it) } } }
        assertNull(seen.receive().lastError)
        failNow.complete(Unit)
        return outcome.await().exceptionOrNull()
    }

    private fun breakable(delegate: ForecastCache): ForecastCache =
        object : ForecastCache by delegate {
            override fun observe(place: Place) =
                combine(delegate.observe(place), broken) { cached, isBroken -> cached.also { check(!isBroken) } }
        }

    private fun failingStream(
        delegate: ForecastCache,
        failure: Throwable,
    ): ForecastCache =
        object : ForecastCache by delegate {
            override fun observe(place: Place) =
                flow<CachedForecast?> {
                    failNow.await()
                    throw failure
                }
        }

    private fun throwingObserve(delegate: ForecastCache): ForecastCache =
        object : ForecastCache by delegate {
            override fun observe(place: Place): Flow<CachedForecast?> = error("no stream")
        }

    private class CacheCrash : Error("crash")

    /** Holds back everything dispatched while paused, so other work can finish before the observer resumes. */
    private class PausableDispatcher(
        private val delegate: CoroutineDispatcher,
    ) : CoroutineDispatcher() {
        private val held = mutableListOf<Pair<CoroutineContext, Runnable>>()
        private var paused = false

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            synchronized(held) {
                if (paused) held += context to block else delegate.dispatch(context, block)
            }
        }

        fun pause() = synchronized(held) { paused = true }

        fun resume() =
            synchronized(held) {
                paused = false
                held.forEach { (context, block) -> delegate.dispatch(context, block) }
                held.clear()
            }
    }
}
