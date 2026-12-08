package com.mobile.skwirl.core.data.weather.repository

import app.cash.turbine.test
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.city
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

/** Deduplication, cancellation and the 429 hold (ADR-0011, "Repository policy"). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WeatherRefreshCoordinationTest {
    private val split = city("Split", 43.5081, 16.4402)
    private val twoMinutes = Duration.ofMinutes(2)

    @Test
    fun `concurrent refreshes of one place send one request`() =
        repositoryTest {
            val gate = remote.hold()

            repository.observeForecast(zagreb).test {
                assertTrue(awaitItem().isRefreshing)
                val first = scope.async { repository.refresh(zagreb) }
                val second = scope.async { repository.refresh(zagreb) }
                scope.runCurrent()
                assertEquals(1, remote.requests.size)

                val fetched = forecast()
                gate.complete(success(fetched))

                assertEquals(fetched, first.await().getOrNull())
                assertEquals(fetched, second.await().getOrNull())
                assertEquals(fetched, awaitSettled().forecast)
            }
            assertEquals(1, remote.requests.size)
        }

    @Test
    fun `different places are refreshed side by side`() =
        repositoryTest {
            val gate = remote.hold()

            val first = scope.async { repository.refresh(zagreb) }
            val second = scope.async { repository.refresh(split) }
            scope.runCurrent()

            assertEquals(listOf(zagreb, split), remote.requests)
            gate.complete(DomainResult.Failure(WeatherError.Unknown()))
            assertTrue(first.await().isFailure)
            assertTrue(second.await().isFailure)
        }

    @Test
    fun `places sharing a cache key share the request and keep their own labels`() =
        repositoryTest {
            val nearby = zagreb.copy(name = "Zagreb Center", coordinates = Coordinates.of(45.81501, 15.98191))
            val gate = remote.hold()

            val first = scope.async { repository.refresh(zagreb) }
            val second = scope.async { repository.refresh(nearby) }
            scope.runCurrent()
            gate.complete(success(forecast(zagreb)))

            assertEquals(zagreb, first.await().getOrNull()!!.place)
            assertEquals(nearby, second.await().getOrNull()!!.place)
            repository.observeForecast(nearby).test {
                val snapshot = awaitItem()
                assertEquals(nearby, snapshot.place)
                assertEquals(nearby, snapshot.forecast!!.place)
            }
            assertEquals(1, remote.requests.size)
        }

    @Test
    fun `cancelling the only collector lets the refresh finish into the cache`() =
        repositoryTest {
            val gate = remote.hold()
            val requested = CompletableDeferred<Unit>()
            remote.respond = {
                requested.complete(Unit)
                gate.await()
            }
            val collector = scope.launch { repository.observeForecast(zagreb).collect {} }
            requested.await()

            collector.cancelAndJoin()
            val fetched = forecast()
            gate.complete(success(fetched))

            assertEquals(
                fetched,
                cache
                    .observe(zagreb)
                    .filterNotNull()
                    .first()
                    .forecast,
            )
            assertEquals(1, remote.requests.size)
        }

    @Test
    fun `cancelling one waiter does not cancel the shared refresh`() =
        repositoryTest {
            val gate = remote.hold()
            val leaving = scope.async { repository.refresh(zagreb) }
            val staying = scope.async { repository.refresh(zagreb) }
            scope.runCurrent()

            leaving.cancelAndJoin()
            val fetched = forecast()
            gate.complete(success(fetched))

            assertEquals(fetched, staying.await().getOrNull())
            assertEquals(1, remote.requests.size)
        }

    @Test
    fun `cancellation inside a refresh is rethrown and not remembered`() =
        repositoryTest {
            remote.respond = { throw CancellationException("cancelled") }

            val thrown = runCatching { repository.refresh(zagreb) }.exceptionOrNull()
            assertTrue(thrown is CancellationException)

            succeed()
            assertTrue(repository.refresh(zagreb).isSuccess)
            assertEquals(2, remote.requests.size)
        }

    @Test
    fun `retry-after blocks automatic and explicit requests until it elapses`() =
        repositoryTest {
            remote.fail(WeatherError.RateLimited(twoMinutes, "HTTP 429"))
            assertTrue(repository.refresh(zagreb).isFailure)

            clock.advanceBy(Duration.ofSeconds(30))
            val held = repository.refresh(zagreb).errorOrNull() as WeatherError.RateLimited
            assertEquals(Duration.ofSeconds(90), held.retryAfter)
            repository.observeForecast(zagreb).test {
                val snapshot = awaitItem()
                assertEquals(WeatherError.RateLimited(twoMinutes, "HTTP 429"), snapshot.lastError)
                assertFalse(snapshot.isRefreshing)
            }
            assertEquals(1, remote.requests.size)

            clock.advanceBy(Duration.ofSeconds(90))
            succeed()
            assertTrue(repository.refresh(zagreb).isSuccess)
            assertEquals(2, remote.requests.size)
        }

    @Test
    fun `retry-after holds only the place that was limited`() =
        repositoryTest {
            remote.fail(WeatherError.RateLimited(twoMinutes))
            repository.refresh(zagreb)
            succeed()

            assertTrue(repository.refresh(split).isSuccess)
            assertEquals(listOf(zagreb, split), remote.requests)
        }

    @Test
    fun `429 without retry-after pauses automatic refreshes for a minute but not explicit ones`() =
        repositoryTest {
            remote.fail(WeatherError.RateLimited())
            repository.refresh(zagreb)

            repository.observeForecast(zagreb).test { assertEquals(WeatherError.RateLimited(), awaitItem().lastError) }
            scope.runCurrent()
            assertEquals(1, remote.requests.size)

            repository.refresh(zagreb)
            assertEquals(2, remote.requests.size)

            clock.advanceBy(Duration.ofMinutes(1))
            succeed()
            repository.observeForecast(zagreb).test { assertNotNull(awaitSettled().forecast) }
            assertEquals(3, remote.requests.size)
        }

    @Test
    fun `refreshAutomatically respects 429 cooldown without retry-after until it elapses`() =
        repositoryTest {
            remote.fail(WeatherError.RateLimited())
            repository.refresh(zagreb)
            assertEquals(1, remote.requests.size)

            val held = repository.refreshAutomatically(zagreb).errorOrNull() as WeatherError.RateLimited
            assertEquals(Duration.ofMinutes(1), held.retryAfter)
            assertEquals(1, remote.requests.size)

            clock.advanceBy(Duration.ofMinutes(1))
            succeed()
            assertTrue(repository.refreshAutomatically(zagreb).isSuccess)
            assertEquals(2, remote.requests.size)
        }

    @Test
    fun `re-observing a stored 429 keeps the original retry-after deadline`() =
        repositoryTest {
            remote.fail(WeatherError.RateLimited(Duration.ofSeconds(60)))
            repository.refresh(zagreb)
            assertEquals(1, remote.requests.size)

            // Leave and return at 50 s: the snapshot still carries the 429 error, but the deadline stays at 60 s.
            clock.advanceBy(Duration.ofSeconds(50))
            repository.observeForecast(zagreb).test {
                assertEquals(WeatherError.RateLimited(Duration.ofSeconds(60)), awaitItem().lastError)
                cancelAndIgnoreRemainingEvents()
            }

            // At 55 s: still inside the original 60 s window -> held without hitting remote.
            clock.advanceBy(Duration.ofSeconds(5))
            val held = repository.refreshAutomatically(zagreb).errorOrNull() as WeatherError.RateLimited
            assertEquals(Duration.ofSeconds(5), held.retryAfter)
            assertEquals(1, remote.requests.size)

            // At 65 s: past the original 60 s deadline (not restarted at 50 s) -> allowed and succeeds.
            clock.advanceBy(Duration.ofSeconds(10))
            succeed()
            assertTrue(repository.refreshAutomatically(zagreb).isSuccess)
            assertEquals(2, remote.requests.size)
        }

    @Test
    fun `absurd retry-after is capped at a day`() =
        repositoryTest {
            remote.fail(WeatherError.RateLimited(Duration.ofSeconds(Long.MAX_VALUE)))
            repository.refresh(zagreb)

            val held = repository.refresh(zagreb).errorOrNull() as WeatherError.RateLimited

            assertEquals(Duration.ofDays(1), held.retryAfter)
        }

    @Test
    fun `clock set back ends the hold instead of stretching it`() =
        repositoryTest {
            remote.fail(WeatherError.RateLimited(twoMinutes))
            repository.refresh(zagreb)

            clock.advanceBy(Duration.ofHours(-1))
            repository.refresh(zagreb)

            assertEquals(2, remote.requests.size)
        }
}
