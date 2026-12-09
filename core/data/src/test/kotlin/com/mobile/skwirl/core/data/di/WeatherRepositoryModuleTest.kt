package com.mobile.skwirl.core.data.di

import com.mobile.skwirl.core.data.location.LocationModule
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import dagger.Lazy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.concurrent.Executors

class WeatherRepositoryModuleTest {
    @Test
    fun `injecting the time zone lookup is lazy and its first lookup initializes HTTP off the caller thread`() =
        assertLazyHttp { io, client ->
            val lookup = LocationModule.provideTimeZoneLookup(Clock.systemUTC(), io, client)
            suspend { lookup.zoneAt(Coordinates.of(0.0, 0.0)) }
        }

    @Test
    fun `injecting place search is lazy and its first search initializes HTTP off the caller thread`() =
        assertLazyHttp { io, client ->
            val repository = SearchModule.providePlaceSearchRepository(Clock.systemUTC(), io, client)
            suspend { repository.search("Test place") }
        }

    @Test
    fun `injecting the forecast source is lazy and its first fetch initializes HTTP off the caller thread`() =
        assertLazyHttp { io, client ->
            val source = WeatherRepositoryModule.provideForecastRemoteDataSource(Clock.systemUTC(), io, client)
            val place = Place("Test place", ZoneOffset.UTC, Coordinates.of(0.0, 0.0))
            suspend { source.fetchForecast(place) }
        }

    private fun assertLazyHttp(create: (CoroutineDispatcher, Lazy<OkHttpClient>) -> suspend () -> Any?) =
        runTest {
            val caller = Thread.currentThread()
            val stopBeforeRequest = IllegalStateException("Stop before sending a request")
            var initializationThread: Thread? = null
            val client =
                Lazy<OkHttpClient> {
                    initializationThread = Thread.currentThread()
                    throw stopBeforeRequest
                }

            Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { io ->
                val request = create(io, client)
                assertNull(initializationThread)

                val failure = runCatching { request() }.exceptionOrNull()
                // Coroutine stack-trace recovery may copy the exception across the IO hop.
                assertEquals(stopBeforeRequest.message, failure?.message)
                assertTrue(failure is IllegalStateException)
                assertNotNull(initializationThread)
                assertNotSame(caller, initializationThread)
            }
        }
}
