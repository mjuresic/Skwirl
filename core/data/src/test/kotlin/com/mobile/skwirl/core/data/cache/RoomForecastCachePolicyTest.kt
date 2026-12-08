package com.mobile.skwirl.core.data.cache

import app.cash.turbine.test
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.baseInstant
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.city
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.createInMemoryDatabase
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.dailyRow
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.hourlyRow
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.rawRowCount
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.sampleForecast
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagrebZone
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.CurrentConditions
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastCoverage
import com.mobile.skwirl.core.domain.weather.FreshnessPolicy
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import com.mobile.skwirl.core.testing.time.MutableClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@RunWith(RobolectricTestRunner::class)
class RoomForecastCachePolicyTest {
    private lateinit var database: SkwirlWeatherDatabase
    private lateinit var clock: MutableClock

    @Before
    fun setUp() {
        database = createInMemoryDatabase()
        clock = MutableClock(initialInstant = baseInstant)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun createCache(
        retentionPolicy: CacheRetentionPolicy = CacheRetentionPolicy.Default,
        freshnessPolicy: FreshnessPolicy? = null,
    ): RoomForecastCache =
        RoomForecastCache(
            database = database,
            clock = clock,
            ioDispatcher = Dispatchers.IO,
            retentionPolicy = retentionPolicy,
            freshnessPolicy = freshnessPolicy,
        )

    @Test
    fun `enforces exact 15 minute current and 60 minute forecast freshness boundaries`() =
        runBlocking {
            val cache = createCache()
            val forecast = sampleForecast(place = zagreb, retrievedAt = baseInstant, hours = 6, days = 2)
            cache.replace(zagreb, forecast)

            clock.setInstant(baseInstant.plus(Duration.ofMinutes(15)).minusMillis(1))
            val beforeCurrentExpiry = cache.get(zagreb)!!
            assertEquals(CacheStatus.FRESH, beforeCurrentExpiry.status)
            assertFalse(beforeCurrentExpiry.freshness.isCurrentStale)
            assertFalse(beforeCurrentExpiry.freshness.isForecastStale)

            clock.setInstant(baseInstant.plus(Duration.ofMinutes(15)))
            val atCurrentExpiry = cache.get(zagreb)!!
            assertEquals(CacheStatus.STALE, atCurrentExpiry.status)
            assertTrue(atCurrentExpiry.freshness.isCurrentStale)
            assertFalse(atCurrentExpiry.freshness.isForecastStale)
            assertTrue(atCurrentExpiry.isWithinCoverage)

            clock.setInstant(baseInstant.plus(Duration.ofMinutes(60)).minusMillis(1))
            val beforeForecastExpiry = cache.get(zagreb)!!
            assertEquals(CacheStatus.STALE, beforeForecastExpiry.status)
            assertTrue(beforeForecastExpiry.freshness.isCurrentStale)
            assertFalse(beforeForecastExpiry.freshness.isForecastStale)

            clock.setInstant(baseInstant.plus(Duration.ofMinutes(60)))
            val atForecastExpiry = cache.get(zagreb)!!
            assertEquals(CacheStatus.STALE, atForecastExpiry.status)
            assertTrue(atForecastExpiry.freshness.isCurrentStale)
            assertTrue(atForecastExpiry.freshness.isForecastStale)
            assertTrue(atForecastExpiry.isWithinCoverage)
        }

    @Test
    fun `applies configurable freshness policy and null-current fallback`() =
        runBlocking {
            val forecast = sampleForecast(place = zagreb, retrievedAt = baseInstant, hours = 6, days = 2)
            val customCache =
                createCache(
                    freshnessPolicy =
                        FreshnessPolicy(
                            currentMaxAge = Duration.ofMinutes(5),
                            forecastMaxAge = Duration.ofMinutes(20),
                        ),
                )
            customCache.replace(zagreb, forecast)

            clock.setInstant(baseInstant.plus(Duration.ofMinutes(5)))
            val atFive = customCache.get(zagreb)!!
            assertEquals(CacheStatus.STALE, atFive.status)
            assertTrue(atFive.freshness.isCurrentStale)
            assertFalse(atFive.freshness.isForecastStale)

            clock.setInstant(baseInstant.plus(Duration.ofMinutes(20)))
            assertTrue(customCache.get(zagreb)!!.freshness.isForecastStale)

            val defaultCache = createCache()
            clock.setInstant(baseInstant)
            defaultCache.replace(zagreb, forecast.copy(current = null))
            clock.setInstant(baseInstant.plus(Duration.ofMinutes(30)))
            val withoutCurrent = defaultCache.get(zagreb)!!
            assertEquals(CacheStatus.FRESH, withoutCurrent.status)
            assertFalse(withoutCurrent.freshness.isCurrentStale)
            assertFalse(withoutCurrent.freshness.isForecastStale)
        }

    @Test
    fun `filters hours and days outside coverage and distinguishes stale from expired coverage`() =
        runBlocking {
            val cache = createCache()
            val forecast = sampleForecast(place = zagreb, retrievedAt = baseInstant, hours = 4, days = 2)
            val expectedStoredCoverage = ForecastCoverage(baseInstant, baseInstant.plus(3, ChronoUnit.HOURS))
            cache.replace(zagreb, forecast)

            clock.setInstant(baseInstant.plus(Duration.ofHours(2)).plus(Duration.ofMinutes(30)))
            val staleWithinCoverage = cache.get(zagreb)!!
            assertEquals(CacheStatus.STALE, staleWithinCoverage.status)
            assertTrue(staleWithinCoverage.isWithinCoverage)
            assertEquals(
                listOf(baseInstant.plus(2, ChronoUnit.HOURS), baseInstant.plus(3, ChronoUnit.HOURS)),
                staleWithinCoverage.forecast.hourly.map { it.time },
            )
            assertNotNull(staleWithinCoverage.forecast.current)
            assertEquals(expectedStoredCoverage, staleWithinCoverage.storedCoverage)

            clock.setInstant(baseInstant.plus(Duration.ofHours(4)).minusSeconds(1))
            val lastCoveredHour = cache.get(zagreb)!!
            assertEquals(CacheStatus.STALE, lastCoveredHour.status)
            assertEquals(listOf(baseInstant.plus(3, ChronoUnit.HOURS)), lastCoveredHour.forecast.hourly.map { it.time })

            clock.setInstant(baseInstant.plus(Duration.ofHours(4)))
            val beyondCoverage = cache.get(zagreb)!!
            assertEquals(CacheStatus.EXPIRED_COVERAGE, beyondCoverage.status)
            assertFalse(beyondCoverage.isWithinCoverage)
            assertTrue(beyondCoverage.freshness.isBeyondCoverage)
            assertTrue(beyondCoverage.forecast.hourly.isEmpty())
            assertNull(beyondCoverage.forecast.current)
            assertEquals(expectedStoredCoverage, beyondCoverage.storedCoverage)

            clock.setInstant(LocalDate.of(2026, 6, 16).atStartOfDay(zagrebZone).toInstant())
            assertEquals(
                listOf(LocalDate.of(2026, 6, 16)),
                cache
                    .get(zagreb)!!
                    .forecast.daily
                    .map { it.date },
            )
        }

    @Test
    fun `interior hourly gap clears populated current, reports expired coverage, and keeps future rows`() =
        runBlocking {
            val cache = createCache()
            val populatedCurrent =
                CurrentConditions(
                    validAt = baseInstant,
                    temperature = Celsius(21.0),
                    apparentTemperature = null,
                    relativeHumidity = null,
                    precipitation = null,
                    condition = WeatherCondition.Known.CLEAR_SKY,
                    windSpeed = null,
                    windGusts = null,
                )
            val forecast =
                Forecast.create(
                    place = zagreb,
                    source = WeatherSource.OpenMeteo,
                    retrievedAt = baseInstant,
                    current = populatedCurrent,
                    hourly = listOf(hourlyRow(baseInstant, 20.0), hourlyRow(baseInstant.plus(2, ChronoUnit.HOURS), 22.0)),
                )
            cache.replace(zagreb, forecast)

            val readAt = baseInstant.plus(Duration.ofHours(1)).plus(Duration.ofMinutes(10))
            clock.setInstant(readAt)
            val atGap = cache.get(zagreb)!!

            assertEquals(CacheStatus.EXPIRED_COVERAGE, atGap.status)
            assertFalse(atGap.isWithinCoverage)
            assertNull(atGap.forecast.current)
            assertEquals(listOf(baseInstant.plus(2, ChronoUnit.HOURS)), atGap.forecast.hourly.map { it.time })
            assertEquals(
                atGap.forecast.evaluateFreshness(Clock.fixed(readAt, ZoneOffset.UTC)),
                atGap.freshness,
            )
            assertFalse(atGap.freshness.isCurrentStale)
            assertTrue(atGap.freshness.isBeyondCoverage)
        }

    @Test
    fun `empty hourly series clears populated current, reports expired coverage, and keeps valid daily rows`() =
        runBlocking {
            val cache = createCache()
            val today = baseInstant.atZone(zagrebZone).toLocalDate()
            val populatedCurrent =
                CurrentConditions(
                    validAt = baseInstant,
                    temperature = Celsius(19.0),
                    apparentTemperature = null,
                    relativeHumidity = null,
                    precipitation = null,
                    condition = WeatherCondition.Known.MAINLY_CLEAR,
                    windSpeed = null,
                    windGusts = null,
                )
            val forecast =
                Forecast.create(
                    place = zagreb,
                    source = WeatherSource.OpenMeteo,
                    retrievedAt = baseInstant,
                    current = populatedCurrent,
                    hourly = emptyList(),
                    daily = listOf(dailyRow(today), dailyRow(today.plusDays(1))),
                )
            cache.replace(zagreb, forecast)

            val readAt = baseInstant.plus(Duration.ofMinutes(20))
            clock.setInstant(readAt)
            val cached = cache.get(zagreb)!!

            assertEquals(CacheStatus.EXPIRED_COVERAGE, cached.status)
            assertFalse(cached.isWithinCoverage)
            assertNull(cached.forecast.current)
            assertTrue(cached.forecast.hourly.isEmpty())
            assertEquals(listOf(today, today.plusDays(1)), cached.forecast.daily.map { it.date })
            assertEquals(
                cached.forecast.evaluateFreshness(Clock.fixed(readAt, ZoneOffset.UTC)),
                cached.freshness,
            )
            assertFalse(cached.freshness.isCurrentStale)
            assertTrue(cached.freshness.isBeyondCoverage)
        }

    @Test
    fun `evicts least recently used place when maxPlaces bound is exceeded`() =
        runBlocking {
            val cache = createCache(retentionPolicy = CacheRetentionPolicy(maxPlaces = 3, maxAge = Duration.ofDays(7)))
            val placeA = city("City A", 45.1, 15.1)
            val placeB = city("City B", 45.2, 15.2)
            val placeC = city("City C", 45.3, 15.3)
            val placeD = city("City D", 45.4, 15.4)

            cache.replace(placeA, sampleForecast(placeA, clock.instant(), hours = 2, days = 1))
            clock.advanceBy(Duration.ofMinutes(1))
            cache.replace(placeB, sampleForecast(placeB, clock.instant(), hours = 2, days = 1))
            clock.advanceBy(Duration.ofMinutes(1))
            cache.replace(placeC, sampleForecast(placeC, clock.instant(), hours = 2, days = 1))

            clock.advanceBy(Duration.ofMinutes(1))
            assertNotNull(cache.get(placeA))

            clock.advanceBy(Duration.ofMinutes(1))
            cache.replace(placeD, sampleForecast(placeD, clock.instant(), hours = 2, days = 1))

            assertEquals(3, cache.cachedPlaceCount())
            assertNotNull(cache.get(placeA))
            assertNull(cache.get(placeB))
            assertNotNull(cache.get(placeC))
            assertNotNull(cache.get(placeD))
            assertEquals(6, rawRowCount(database, "hourly_forecasts"))
            assertEquals(3, rawRowCount(database, "daily_forecasts"))
        }

    @Test
    fun `evicts snapshots at exact maxAge boundary and cascades child rows`() =
        runBlocking {
            val maxAge = Duration.ofDays(7)
            val cache = createCache(retentionPolicy = CacheRetentionPolicy(maxPlaces = 10, maxAge = maxAge))
            val placeA = city("City A", 45.1, 15.1)
            val placeB = city("City B", 45.2, 15.2)

            clock.setInstant(baseInstant)
            cache.replace(placeA, sampleForecast(placeA, baseInstant, hours = 3, days = 2))

            val dayThree = baseInstant.plus(Duration.ofDays(3))
            clock.setInstant(dayThree)
            cache.replace(placeB, sampleForecast(placeB, dayThree, hours = 3, days = 2))

            assertEquals(0, cache.evictBeyondRetention(baseInstant.plus(maxAge).minusMillis(1)))
            assertEquals(2, cache.cachedPlaceCount())

            assertEquals(1, cache.evictBeyondRetention(baseInstant.plus(maxAge)))
            assertEquals(1, cache.cachedPlaceCount())
            assertNull(cache.get(placeA))
            assertNotNull(cache.get(placeB))
            assertEquals(3, rawRowCount(database, "hourly_forecasts"))
            assertEquals(2, rawRowCount(database, "daily_forecasts"))
        }

    @Test
    fun `replace enforces maxAge cutoff on target itself leaving miss and zero rows`() =
        runBlocking {
            val maxAge = Duration.ofDays(7)
            val cache = createCache(retentionPolicy = CacheRetentionPolicy(maxPlaces = 10, maxAge = maxAge))
            val now = baseInstant.plus(maxAge)
            clock.setInstant(now)

            // Retrieved exactly maxAge ago (half-open cutoff): evicted inside the replace transaction itself.
            val atCutoffForecast = sampleForecast(zagreb, retrievedAt = baseInstant, hours = 3, days = 2)
            cache.replace(zagreb, atCutoffForecast)

            assertNull(cache.get(zagreb))
            assertEquals(0, cache.cachedPlaceCount())
            assertEquals(0, rawRowCount(database, "cached_places"))
            assertEquals(0, rawRowCount(database, "forecast_snapshots"))
            assertEquals(0, rawRowCount(database, "hourly_forecasts"))
            assertEquals(0, rawRowCount(database, "daily_forecasts"))

            // 1 ms newer than cutoff is strictly within [retrievedAt, retrievedAt + maxAge) and retained.
            val insideWindowForecast = sampleForecast(zagreb, retrievedAt = baseInstant.plusMillis(1), hours = 3, days = 2)
            cache.replace(zagreb, insideWindowForecast)
            assertNotNull(cache.get(zagreb))
            assertEquals(1, cache.cachedPlaceCount())
        }

    @Test
    fun `replace automatically evicts other places beyond maxAge`() =
        runBlocking {
            val cache = createCache(retentionPolicy = CacheRetentionPolicy(maxPlaces = 10, maxAge = Duration.ofDays(7)))
            val oldPlace = city("Old", 45.1, 15.1)
            val freshPlace = city("Fresh", 45.2, 15.2)

            clock.setInstant(baseInstant)
            cache.replace(oldPlace, sampleForecast(oldPlace, baseInstant, hours = 2, days = 1))

            val dayEight = baseInstant.plus(Duration.ofDays(8))
            clock.setInstant(dayEight)
            cache.replace(freshPlace, sampleForecast(freshPlace, dayEight, hours = 2, days = 1))

            assertEquals(1, cache.cachedPlaceCount())
            assertNull(cache.get(oldPlace))
            assertNotNull(cache.get(freshPlace))
        }

    @Test
    fun `observe emits null when active place is evicted by evictBeyondRetention`() =
        runBlocking {
            val maxAge = Duration.ofDays(7)
            val cache = createCache(retentionPolicy = CacheRetentionPolicy(maxPlaces = 10, maxAge = maxAge))
            cache.replace(zagreb, sampleForecast(zagreb, baseInstant, hours = 2, days = 1))

            cache.observe(zagreb).test {
                assertNotNull(awaitItem())

                assertEquals(1, cache.evictBeyondRetention(baseInstant.plus(maxAge)))
                assertNull(awaitItem())

                cancelAndIgnoreRemainingEvents()
            }
        }
}
