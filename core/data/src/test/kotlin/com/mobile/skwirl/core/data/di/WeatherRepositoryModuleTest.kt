package com.mobile.skwirl.core.data.di

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import dagger.Lazy
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.concurrent.Executors

class WeatherRepositoryModuleTest {
    @Test
    fun `injecting the forecast source is lazy and its first fetch initializes HTTP off the caller thread`() =
        runTest {
            val caller = Thread.currentThread()
            val stopBeforeRequest = IllegalStateException("Stop before sending a request")
            var initializationThread: Thread? = null
            val httpClient =
                Lazy<OkHttpClient> {
                    initializationThread = Thread.currentThread()
                    throw stopBeforeRequest
                }

            Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { io ->
                val source = WeatherRepositoryModule.provideForecastRemoteDataSource(Clock.systemUTC(), io, httpClient)
                assertNull(initializationThread)

                val place = Place("Test place", ZoneOffset.UTC, Coordinates.of(0.0, 0.0))
                val failure = runCatching { source.fetchForecast(place) }.exceptionOrNull()
                // Coroutine stack-trace recovery may copy the exception across the IO hop; compare by type and message.
                assertEquals(stopBeforeRequest.message, failure?.message)
                assertTrue(failure is IllegalStateException)
                assertNotSame(caller, initializationThread)
            }
        }
}
