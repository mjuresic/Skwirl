package com.mobile.skwirl.core.data.cache

import android.database.sqlite.SQLiteException
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.turbine.test
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.createInMemoryDatabase
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagreb
import com.mobile.skwirl.core.domain.journey.SavedJourney
import com.mobile.skwirl.core.domain.journey.SavedJourneyStop
import com.mobile.skwirl.core.domain.journey.SavedJourneyToggle
import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class RoomSavedJourneyLibraryTest {
    @get:Rule
    val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SkwirlWeatherDatabase::class.java)

    private val krk = zagreb.copy(name = "Krk", coordinates = Coordinates.of(45.03, 14.57), region = "Primorje")
    private val rijeka = zagreb.copy(name = "Rijeka", coordinates = Coordinates.of(45.33, 14.44))
    private val pula = zagreb.copy(name = "Pula", coordinates = Coordinates.of(44.87, 13.85))

    @Test
    fun migrationKeepsSavedCitiesAndStartsWithNoTrips() {
        val file = "migration-journeys.db"
        migrations.createDatabase(file, 2).use { db ->
            db.execSQL(
                "INSERT INTO library_places VALUES ('fixture', 'City', 'UTC', 0, 0, NULL, NULL, 1, NULL, 0)",
            )
        }
        migrations.runMigrationsAndValidate(file, 3, true).use { db ->
            db.query("SELECT name FROM library_places WHERE savedOrder = 1").use { cursor ->
                cursor.moveToFirst()
                assertEquals("City", cursor.getString(0))
            }
            db.query("SELECT COUNT(*) FROM saved_journeys").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun savedTripsComeBackWhole_newestFirst_andSavingAgainUpdatesInPlace() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomSavedJourneyLibrary(database, Dispatchers.IO)
                val viaRijeka = SavedJourney(krk, listOf(SavedJourneyStop(rijeka, Duration.ofMinutes(20))), zagreb)
                val toPula = SavedJourney(zagreb, emptyList(), pula)
                library.save(viaRijeka)
                library.save(toPula)
                assertEquals(listOf(toPula, viaRijeka), library.saved.first())
                assertEquals(
                    "Primorje",
                    library.saved
                        .first()[1]
                        .origin.region,
                )

                // Same places, new stop time: one trip, still in its place.
                val longerStop = SavedJourney(krk, listOf(SavedJourneyStop(rijeka, Duration.ofMinutes(45))), zagreb)
                library.save(longerStop)
                assertEquals(listOf(toPula, longerStop), library.saved.first())
            } finally {
                database.close()
            }
        }

    @Test
    fun undoPutsARemovedTripBackInOneChange() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomSavedJourneyLibrary(database, Dispatchers.IO)
                val (a, b, c) = listOf(pula, rijeka, krk).map { SavedJourney(zagreb, emptyList(), it) }
                listOf(a, b, c).forEach { library.save(it) }
                library.remove(b)
                library.saved.test {
                    assertEquals(listOf(c, a), awaitItem())
                    library.restore(b, 1)
                    assertEquals(listOf(c, b, a), awaitItem())
                    library.restore(a, 99)
                    expectNoEvents()
                }
            } finally {
                database.close()
            }
        }

    @Test
    fun aRowThatNoLongerDecodesIsSkipped() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomSavedJourneyLibrary(database, Dispatchers.IO)
                val good = SavedJourney(krk, emptyList(), zagreb)
                library.save(good)
                database.savedJourneyDao().write(SavedJourneyRow("broken", "not json", 99))
                assertEquals(listOf(good), library.saved.first())
            } finally {
                database.close()
            }
        }

    @Test
    fun removeReturnsTheTripAsStored_andUndoKeepsItsPlaceAmongUnreadableRows() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomSavedJourneyLibrary(database, Dispatchers.IO)
                val a = SavedJourney(zagreb, emptyList(), pula)
                val b = SavedJourney(krk, listOf(SavedJourneyStop(rijeka, Duration.ofMinutes(45))), zagreb)
                library.save(b)
                library.save(a)
                // Stored newest first: [unreadable, A, B]; observers see [A, B].
                database.savedJourneyDao().write(SavedJourneyRow("broken", "not json", 99))

                // Removed with other stop times than stored: the stored trip comes back, for Undo.
                val onScreen = SavedJourney(krk, listOf(SavedJourneyStop(rijeka, Duration.ofMinutes(20))), zagreb)
                assertEquals(SavedJourneyToggle.Removed(b, 1), library.remove(onScreen))
                assertEquals(null, library.remove(onScreen))
                library.restore(b, 1)
                assertEquals(listOf(a, b), library.saved.first())

                assertEquals(SavedJourneyToggle.Removed(a, 0), library.toggle(a))
                library.restore(a, 0)
                assertEquals(listOf(a, b), library.saved.first())
                assertEquals(listOf("broken", a.key, b.key), database.savedJourneyDao().rows().map { it.id })
            } finally {
                database.close()
            }
        }

    @Test
    fun twoQuickTogglesAlternate_andAnotherStopTimeSavesInPlace() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomSavedJourneyLibrary(database, Dispatchers.IO)
                val trip = SavedJourney(krk, listOf(SavedJourneyStop(rijeka, Duration.ofMinutes(20))), zagreb)
                val other = SavedJourney(zagreb, emptyList(), pula)
                library.save(other)

                val results = List(2) { async(Dispatchers.IO) { library.toggle(trip) } }.awaitAll()
                assertEquals(setOf(SavedJourneyToggle.Saved, SavedJourneyToggle.Removed(trip, 0)), results.toSet())
                assertEquals(listOf(other), library.saved.first())

                assertEquals(SavedJourneyToggle.Saved, library.toggle(trip))
                val longerStop = SavedJourney(krk, listOf(SavedJourneyStop(rijeka, Duration.ofMinutes(45))), zagreb)
                assertEquals(SavedJourneyToggle.Saved, library.toggle(longerStop))
                assertEquals(listOf(longerStop, other), library.saved.first())
                assertEquals(SavedJourneyToggle.Removed(longerStop, 0), library.toggle(longerStop))
            } finally {
                database.close()
            }
        }

    @Test
    fun aFailedReadKeepsTheLastListAndReadsAgain() =
        runTest {
            val database = createInMemoryDatabase()
            try {
                val a = SavedJourney(zagreb, emptyList(), pula)
                val b = SavedJourney(krk, emptyList(), zagreb)
                val writer = RoomSavedJourneyLibrary(database, Dispatchers.IO)
                writer.save(a)
                val first = database.savedJourneyDao().rows()
                writer.save(b)
                val second = database.savedJourneyDao().rows()

                var reads = 0
                val failingOnce =
                    flow {
                        reads++
                        emit(first)
                        if (reads == 1) throw SQLiteException("disk I/O error")
                        emit(second)
                    }
                val library = RoomSavedJourneyLibrary(database, StandardTestDispatcher(testScheduler), failingOnce)
                library.saved.test {
                    assertEquals(listOf(a), awaitItem())
                    // Nothing in between: an empty list would look like every trip was deleted, and the list read
                    // again after the retry is not repeated.
                    assertEquals(listOf(b, a), awaitItem())
                    awaitComplete()
                }
                assertEquals(2, reads)
            } finally {
                database.close()
            }
        }

    @Test
    fun otherFailuresAreNotHidden() =
        runTest {
            flow<List<String>> { throw IllegalStateException("bug") }.retryFailedReads().test {
                assertEquals("bug", awaitError().message)
            }
        }
}
