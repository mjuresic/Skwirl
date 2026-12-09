package com.mobile.skwirl.core.data.cache

import app.cash.turbine.test
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.UNKNOWN_WMO_CODE
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.allNullsForecast
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.baseInstant
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.city
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.createInMemoryDatabase
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.dailyRow
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.hourlyRow
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.rawRowCount
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.sampleForecast
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagrebZone
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import com.mobile.skwirl.core.testing.time.MutableClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class RoomForecastCacheTest {
    private lateinit var database: SkwirlWeatherDatabase
    private lateinit var clock: MutableClock
    private lateinit var cache: RoomForecastCache

    @Before
    fun setUp() {
        database = createInMemoryDatabase()
        clock = MutableClock(initialInstant = baseInstant)
        cache = RoomForecastCache(database = database, clock = clock, ioDispatcher = Dispatchers.IO)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `round trips full forecast including unknown WMO code and attribution`() =
        runBlocking {
            val expected = sampleForecast(place = zagreb, retrievedAt = baseInstant, hours = 6, days = 3)

            cache.replace(zagreb, expected)
            val cached = cache.get(zagreb)

            assertNotNull(cached)
            assertEquals(PlaceKey.from(zagreb), cached!!.placeKey)
            assertEquals(CacheStatus.FRESH, cached.status)
            assertTrue(cached.isWithinCoverage)
            assertEquals(expected, cached.forecast)
            assertEquals(expected.coverage, cached.storedCoverage)
            assertEquals(WeatherSource.OpenMeteo, cached.forecast.source)
            assertEquals(WeatherCondition.Unknown(UNKNOWN_WMO_CODE), cached.forecast.hourly[1].condition)
        }

    @Test
    fun `preserves nulls across current, hourly, daily, and place metadata without fabricating zeros`() =
        runBlocking {
            val minimalPlace =
                Place(
                    name = "Svalbard",
                    timeZone = ZoneId.of("Arctic/Longyearbyen"),
                    coordinates = Coordinates.of(78.2232, 15.6267),
                    region = null,
                    country = null,
                )
            val nullFieldsForecast = allNullsForecast(minimalPlace)

            cache.replace(minimalPlace, nullFieldsForecast)
            val cached = cache.get(minimalPlace)!!
            val persistedPlace = database.forecastCacheDao().getSnapshot(PlaceKey.from(minimalPlace).value)!!.place

            assertEquals(nullFieldsForecast, cached.forecast)
            assertNotNull(cached.forecast.current)
            assertNull(cached.forecast.current!!.temperature)
            assertNull(cached.forecast.current!!.visibility)
            assertNull(
                cached.forecast.hourly
                    .single()
                    .temperature,
            )
            assertNull(
                cached.forecast.daily
                    .single()
                    .sunrise,
            )
            assertNull(
                cached.forecast.daily
                    .single()
                    .sunset,
            )
            assertNull(persistedPlace.region)
            assertNull(persistedPlace.country)

            cache.replace(minimalPlace, nullFieldsForecast.copy(current = null))
            assertNull(cache.get(minimalPlace)!!.forecast.current)
        }

    @Test
    fun `round trips spring-forward 23h DST day and surrounding daily dates accurately`() =
        runBlocking {
            val springDay = LocalDate.of(2026, 3, 29)
            val springStart = springDay.atStartOfDay(zagrebZone).toInstant()
            clock.setInstant(springStart)
            val hourly = (0 until 23).map { offset -> hourlyRow(springStart.plus(offset.toLong(), ChronoUnit.HOURS), 10.0 + offset) }
            val daily = listOf(dailyRow(springDay), dailyRow(springDay.plusDays(1)))
            val forecast = Forecast.create(zagreb, WeatherSource.OpenMeteo, springStart, hourly = hourly, daily = daily)

            cache.replace(zagreb, forecast)
            val cached = cache.get(zagreb)!!

            assertEquals(23, cached.forecast.hourlyByLocalDate()[springDay]?.size)
            assertEquals(listOf(springDay, springDay.plusDays(1)), cached.forecast.daily.map { it.date })
        }

    @Test
    fun `round trips fall-back 25h DST day preserving both 02h occurrences and daily dates`() =
        runBlocking {
            val fallDay = LocalDate.of(2026, 10, 25)
            val fallStart = fallDay.atStartOfDay(zagrebZone).toInstant()
            clock.setInstant(fallStart)
            val hourly = (0 until 25).map { offset -> hourlyRow(fallStart.plus(offset.toLong(), ChronoUnit.HOURS), 5.0 + offset) }
            val daily = listOf(dailyRow(fallDay), dailyRow(fallDay.plusDays(1)))
            val forecast = Forecast.create(zagreb, WeatherSource.OpenMeteo, fallStart, hourly = hourly, daily = daily)

            cache.replace(zagreb, forecast)
            val cached = cache.get(zagreb)!!
            val fallDayHours = cached.forecast.hourlyByLocalDate()[fallDay].orEmpty()
            val repeatedTwoAm = fallDayHours.filter { it.time.atZone(zagrebZone).hour == 2 }

            assertEquals(25, fallDayHours.size)
            assertEquals(2, repeatedTwoAm.size)
            assertEquals(ZonedDateTime.parse("2026-10-25T02:00+02:00[Europe/Zagreb]").toInstant(), repeatedTwoAm[0].time)
            assertEquals(ZonedDateTime.parse("2026-10-25T02:00+01:00[Europe/Zagreb]").toInstant(), repeatedTwoAm[1].time)
            assertEquals(listOf(fallDay, fallDay.plusDays(1)), cached.forecast.daily.map { it.date })
        }

    @Test
    fun `aligns current hour bucket in non-whole-hour timezone and clamps backward clock skew`() =
        runBlocking {
            val kolkataZone = ZoneId.of("Asia/Kolkata")
            val bengaluru = city("Bengaluru", 12.9716, 77.5946, kolkataZone)
            val tenAm = ZonedDateTime.parse("2026-06-15T10:00+05:30[Asia/Kolkata]").toInstant()
            val elevenAm = tenAm.plus(1, ChronoUnit.HOURS)
            val retrievedAt = tenAm.plus(Duration.ofMinutes(45))
            clock.setInstant(retrievedAt)

            val forecast =
                Forecast.create(
                    place = bengaluru,
                    source = WeatherSource.OpenMeteo,
                    retrievedAt = retrievedAt,
                    hourly = listOf(hourlyRow(tenAm, 28.0), hourlyRow(elevenAm, 29.0)),
                    daily = listOf(dailyRow(LocalDate.of(2026, 6, 15))),
                )
            cache.replace(bengaluru, forecast)

            val atTenFortyFive = cache.get(bengaluru)!!
            assertEquals(CacheStatus.FRESH, atTenFortyFive.status)
            assertEquals(listOf(tenAm, elevenAm), atTenFortyFive.forecast.hourly.map { it.time })

            clock.setInstant(tenAm.plus(Duration.ofMinutes(15)))
            val skewed = cache.get(bengaluru)!!
            assertEquals(Duration.ZERO, skewed.freshness.age)
            assertEquals(CacheStatus.FRESH, skewed.status)
        }

    @Test
    fun `observe emits updates atomically on replace and delete with zero orphan rows`() =
        runBlocking {
            val v1 = sampleForecast(place = zagreb, retrievedAt = baseInstant, hours = 4, days = 2, baseTemp = 15.0)
            val v2 =
                sampleForecast(
                    place = zagreb,
                    retrievedAt = baseInstant.plus(Duration.ofMinutes(5)),
                    hours = 6,
                    days = 3,
                    baseTemp = 25.0,
                )

            cache.observe(zagreb).test {
                assertNull(awaitItem())

                cache.replace(zagreb, v1)
                val first = awaitItem()!!
                assertEquals(v1.retrievedAt, first.forecast.retrievedAt)
                assertEquals(4, first.forecast.hourly.size)
                assertEquals(Celsius(15.0), first.forecast.current?.temperature)

                // Touching access recency via get() must not emit a duplicate item to active collectors.
                clock.advanceBy(Duration.ofMinutes(1))
                assertNotNull(cache.get(zagreb))
                expectNoEvents()

                clock.setInstant(v2.retrievedAt)
                cache.replace(zagreb, v2)
                val second = awaitItem()!!
                assertEquals(v2.retrievedAt, second.forecast.retrievedAt)
                assertEquals(6, second.forecast.hourly.size)
                assertEquals(Celsius(25.0), second.forecast.current?.temperature)
                assertEquals(6, rawRowCount(database, "hourly_forecasts"))
                assertEquals(3, rawRowCount(database, "daily_forecasts"))

                cache.delete(zagreb)
                assertNull(awaitItem())
                assertEquals(0, rawRowCount(database, "cached_places"))
                assertEquals(0, rawRowCount(database, "forecast_snapshots"))
                assertEquals(0, rawRowCount(database, "hourly_forecasts"))
                assertEquals(0, rawRowCount(database, "daily_forecasts"))

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `concurrent readers never observe null, partial, or mixed forecast during atomic replaces`() =
        runBlocking {
            val genA = sampleForecast(zagreb, baseInstant, hours = 24, days = 5, baseTemp = 10.0)
            val genB = sampleForecast(zagreb, baseInstant.plus(Duration.ofMinutes(1)), hours = 36, days = 7, baseTemp = 30.0)
            cache.replace(zagreb, genA)

            val writingDone = AtomicBoolean(false)
            val initialSeedObserved = CompletableDeferred<Unit>()
            val sawReplacementInFlow = CompletableDeferred<Unit>()
            val flowEmissions = AtomicInteger(0)
            val pollingReads = AtomicInteger(0)

            coroutineScope {
                val flowCollector =
                    launch(Dispatchers.IO) {
                        cache.observe(zagreb).collect { cached ->
                            assertNotNull("Flow must never emit null after seeding during atomic replace", cached)
                            val forecast = cached!!.forecast
                            assertConsistentGeneration(forecast, genA, genB)
                            flowEmissions.incrementAndGet()
                            if (forecast.retrievedAt == genA.retrievedAt) {
                                initialSeedObserved.complete(Unit)
                            } else if (forecast.retrievedAt == genB.retrievedAt) {
                                sawReplacementInFlow.complete(Unit)
                            }
                        }
                    }

                withTimeout(CONCURRENT_TIMEOUT_MS) { initialSeedObserved.await() }

                val pollingReaders =
                    List(2) {
                        async(Dispatchers.IO) {
                            while (!writingDone.get()) {
                                val cached = cache.get(zagreb)
                                assertNotNull("Polling reader must never see null mid-replace", cached)
                                assertConsistentGeneration(cached!!.forecast, genA, genB)
                                pollingReads.incrementAndGet()
                            }
                        }
                    }

                repeat(30) { iteration ->
                    cache.replace(zagreb, if (iteration % 2 == 0) genB else genA)
                }
                // End on genB so even if Room conflates intermediate writes, Flow observes a distinct replacement.
                cache.replace(zagreb, genB)
                writingDone.set(true)

                pollingReaders.forEach { it.await() }
                withTimeout(CONCURRENT_TIMEOUT_MS) { sawReplacementInFlow.await() }
                flowCollector.cancelAndJoin()
            }

            assertTrue("Expected Flow to emit seed plus replacement, saw ${flowEmissions.get()}", flowEmissions.get() >= 2)
            assertTrue("Expected polling readers to execute, saw ${pollingReads.get()}", pollingReads.get() > 0)
        }

    @Test
    fun `rounded-key hit re-labels forecast to requested place so ForecastSnapshot succeeds`() =
        runBlocking {
            val storedPlace = Place("Zagreb", zagrebZone, Coordinates.of(45.81501, 15.98191))
            val nearbyQuery = Place("Zagreb Center", zagrebZone, Coordinates.of(45.81504, 15.98194))

            cache.replace(storedPlace, sampleForecast(storedPlace, baseInstant, hours = 2, days = 1))

            val hit = cache.get(nearbyQuery)!!
            assertEquals(PlaceKey.from(storedPlace), hit.placeKey)
            assertEquals(nearbyQuery, hit.forecast.place)
            val snapshotFromGet = ForecastSnapshot(place = nearbyQuery, forecast = hit.forecast, freshness = hit.freshness)
            assertEquals(nearbyQuery, snapshotFromGet.place)

            cache.observe(nearbyQuery).test {
                val observed = awaitItem()!!
                assertEquals(nearbyQuery, observed.forecast.place)
                val snapshotFromFlow =
                    ForecastSnapshot(place = nearbyQuery, forecast = observed.forecast, freshness = observed.freshness)
                assertEquals(nearbyQuery, snapshotFromFlow.place)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test(expected = IllegalArgumentException::class)
    fun `replace rejects forecast whose place key differs from target place`() =
        runBlocking {
            val split = city("Split", 43.5081, 16.4402)
            cache.replace(zagreb, sampleForecast(split, baseInstant, hours = 2, days = 1))
        }

    private fun assertConsistentGeneration(
        observed: Forecast,
        genA: Forecast,
        genB: Forecast,
    ) {
        val expected =
            when (observed.retrievedAt) {
                genA.retrievedAt -> genA
                genB.retrievedAt -> genB
                else -> error("Unexpected retrievedAt: ${observed.retrievedAt}")
            }
        assertEquals(expected.current?.temperature, observed.current?.temperature)
        assertEquals(expected.hourly.size, observed.hourly.size)
        assertEquals(expected.daily.size, observed.daily.size)
        assertEquals(expected.hourly.first().temperature, observed.hourly.first().temperature)
        assertEquals(expected.hourly.last().temperature, observed.hourly.last().temperature)
    }

    private companion object {
        const val CONCURRENT_TIMEOUT_MS: Long = 10_000L
    }

    @Test
    fun `clear empties every forecast table and leaves the place library`() =
        runBlocking {
            val library = RoomPlaceLibrary(database, Dispatchers.IO)
            library.setSaved(zagreb, true)
            library.choose(zagreb)
            cache.replace(zagreb, sampleForecast(zagreb))

            cache.clear()

            for (table in listOf("cached_places", "forecast_snapshots", "hourly_forecasts", "daily_forecasts")) {
                assertEquals(table, 0, rawRowCount(database, table))
            }
            assertEquals(listOf(zagreb), library.saved.first())
            assertEquals(zagreb, library.selected.first())
            assertEquals(listOf(zagreb), library.recent.first())
        }
}
