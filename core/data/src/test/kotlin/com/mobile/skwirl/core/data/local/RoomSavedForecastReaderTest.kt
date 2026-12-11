package com.mobile.skwirl.core.data.local

import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.baseInstant
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.city
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.createInMemoryDatabase
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.sampleForecast
import com.mobile.skwirl.core.data.local.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.domain.place.SavedForecasts
import com.mobile.skwirl.core.domain.place.libraryKey
import com.mobile.skwirl.core.testing.time.MutableClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class RoomSavedForecastReaderTest {
    private lateinit var database: SkwirlWeatherDatabase
    private lateinit var clock: MutableClock
    private val split = city("Split", 43.508, 16.44)
    private val krk = city("Krk", 45.027, 14.575)

    @Before
    fun setUp() {
        database = createInMemoryDatabase()
        clock = MutableClock(initialInstant = baseInstant)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun accessedAt(place: com.mobile.skwirl.core.domain.place.Place): Long =
        database.openHelper.readableDatabase
            .query("SELECT last_accessed_at_epoch_ms FROM cached_places WHERE place_key = ?", arrayOf(PlaceKey.from(place).value))
            .use { cursor ->
                cursor.moveToFirst()
                cursor.getLong(0)
            }

    @Test
    fun readsEveryRowInOneObservationWithoutTouchingCacheRecency() =
        runBlocking {
            val cache = RoomForecastCache(database = database, clock = clock, ioDispatcher = Dispatchers.IO)
            cache.replace(zagreb, sampleForecast(zagreb))
            cache.replace(split, sampleForecast(split))
            clock.advanceBy(Duration.ofMinutes(30))
            val reader = RoomSavedForecastReader(database, clock, Dispatchers.IO)

            val read = reader.observe(listOf(split, zagreb, krk)).first() as SavedForecasts.Read

            assertEquals(setOf(split, zagreb, krk).map { it.libraryKey() }.toSet(), read.covered)
            assertEquals(setOf(split.libraryKey(), zagreb.libraryKey()), read.forecasts.keys)
            // Each forecast belongs to the place it is listed under.
            read.forecasts.forEach { (key, forecast) -> assertEquals(key, forecast.place.libraryKey()) }
            // Listing saved places is not a use of the place: LRU recency stays at the write time.
            assertEquals(baseInstant.toEpochMilli(), accessedAt(zagreb))
            assertEquals(baseInstant.toEpochMilli(), accessedAt(split))
        }

    @Test
    fun storageFailureIsReportedNotThrown() =
        runBlocking {
            database.openHelper.writableDatabase.execSQL("DROP TABLE daily_forecasts")
            val reader = RoomSavedForecastReader(database, clock, Dispatchers.IO, retryDelayMs = 60_000L)

            assertEquals(SavedForecasts.Unavailable, reader.observe(listOf(zagreb)).first())
        }

    @Test
    fun noPlacesNeedNoQuery() =
        runBlocking {
            val reader = RoomSavedForecastReader(database, clock, Dispatchers.IO)

            assertEquals(SavedForecasts.Read(emptySet(), emptyMap()), reader.observe(emptyList()).first())
        }
}
