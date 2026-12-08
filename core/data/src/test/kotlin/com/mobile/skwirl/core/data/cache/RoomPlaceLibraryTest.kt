package com.mobile.skwirl.core.data.cache

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.turbine.test
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.createInMemoryDatabase
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagreb
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val TIMEOUT_MS = 10_000L
private const val HOLD_BACK_MS = 300L

@RunWith(RobolectricTestRunner::class)
class RoomPlaceLibraryTest {
    @get:Rule
    val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SkwirlWeatherDatabase::class.java)

    @Test
    fun migrationPreservesCacheAndStartsWithEmptyLibrary() {
        val file = "migration-library.db"
        migrations.createDatabase(file, 1).use { db ->
            db.execSQL("INSERT INTO cached_places VALUES ('fixture', 'City', NULL, NULL, 'UTC', 0, 0, 0)")
        }
        migrations.runMigrationsAndValidate(file, 2, true).use { db ->
            db.query("SELECT name FROM cached_places WHERE place_key = 'fixture'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("City", cursor.getString(0))
            }
            db.query("SELECT COUNT(*) FROM library_places").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun clearingRecentsAndRemovingCurrentPlacePreserveSelection() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomPlaceLibrary(database, Dispatchers.IO)
                val cities = (1..12).map { zagreb.copy(name = "Fixture $it") }
                cities.forEach { library.choose(it) }
                assertEquals(cities.takeLast(10).reversed(), library.recent.first())
                val last = cities.last()
                library.setSaved(cities.first(), true)
                library.setSaved(last, true)
                library.move(last, up = true)
                assertEquals(listOf(last, cities.first()), library.saved.first())
                library.clearRecent()
                library.setSaved(last, false)
                assertEquals(last, library.selected.first())
                assertEquals(emptyList<Any>(), library.recent.first())
                assertEquals(listOf(cities.first()), library.saved.first())
            } finally {
                database.close()
            }
        }

    /**
     * A thread pool that holds back the first task it is given: the worst case for writes that hop threads after being
     * called, where a later call could otherwise reach the database before an earlier one.
     */
    private class FirstTaskLateExecutor : Executor {
        private val pool = Executors.newCachedThreadPool()
        private val first = AtomicBoolean(true)

        override fun execute(command: Runnable) {
            if (first.getAndSet(false)) {
                pool.execute {
                    Thread.sleep(HOLD_BACK_MS)
                    command.run()
                }
            } else {
                pool.execute(command)
            }
        }

        fun shutdown() = pool.shutdown()
    }

    @Test
    fun writesApplyInCallOrderSoTheLastChoiceWins() =
        runBlocking {
            val database = createInMemoryDatabase()
            val executor = FirstTaskLateExecutor()
            try {
                val library = RoomPlaceLibrary(database, executor.asCoroutineDispatcher())
                val first = zagreb.copy(name = "Fixture A")
                val second = zagreb.copy(name = "Fixture B")
                // Called in this order, as quick taps would: select A then B, then save B and unsave it again.
                withTimeout(TIMEOUT_MS) {
                    listOf(
                        launch(start = CoroutineStart.UNDISPATCHED) { library.choose(first) },
                        launch(start = CoroutineStart.UNDISPATCHED) { library.choose(second) },
                        launch(start = CoroutineStart.UNDISPATCHED) { library.setSaved(second, true) },
                        launch(start = CoroutineStart.UNDISPATCHED) { library.setSaved(second, false) },
                    ).joinAll()
                }
                assertEquals(second, library.selected.first())
                assertEquals(emptyList<Any>(), library.saved.first())
            } finally {
                executor.shutdown()
                database.close()
            }
        }

    @Test
    fun currentLocationIsSelectedButNeverKeptAsHistory() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomPlaceLibrary(database, Dispatchers.IO)
                val searched = zagreb.copy(name = "Fixture searched")
                val here = zagreb.copy(name = "Fixture here")
                library.choose(searched)

                assertEquals(true, library.chooseCurrentLocation(here, library.selectionMark()))
                assertEquals(here, library.selected.first())
                assertEquals(listOf(searched), library.recent.first())
                assertEquals(emptyList<Any>(), library.saved.first())

                // The next choice leaves no trace of where the device was.
                library.choose(searched)
                assertEquals(0, database.rowsNamed(here.name))
            } finally {
                database.close()
            }
        }

    @Test
    fun aSavedCurrentLocationStaysSaved() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomPlaceLibrary(database, Dispatchers.IO)
                val here = zagreb.copy(name = "Fixture here")
                library.chooseCurrentLocation(here, library.selectionMark())
                library.setSaved(here, true)
                library.choose(zagreb)
                assertEquals(listOf(here), library.saved.first())
            } finally {
                database.close()
            }
        }

    @Test
    fun aLateDeviceFixNeverReplacesANewerChoice() =
        runBlocking {
            val database = createInMemoryDatabase()
            val executor = FirstTaskLateExecutor()
            try {
                val library = RoomPlaceLibrary(database, executor.asCoroutineDispatcher())
                val here = zagreb.copy(name = "Fixture here")
                val picked = zagreb.copy(name = "Fixture picked")
                val mark = library.selectionMark()
                var applied = true
                withTimeout(TIMEOUT_MS) {
                    // The fix reaches the library first but is still waiting for its thread when the user picks.
                    listOf(
                        launch(start = CoroutineStart.UNDISPATCHED) { applied = library.chooseCurrentLocation(here, mark) },
                        launch(start = CoroutineStart.UNDISPATCHED) { library.choose(picked) },
                    ).joinAll()
                }
                assertEquals(false, applied)
                assertEquals(picked, library.selected.first())
                // And one arriving after the pick is dropped as well.
                assertEquals(false, library.chooseCurrentLocation(here, mark))
                assertEquals(picked, library.selected.first())
            } finally {
                executor.shutdown()
                database.close()
            }
        }

    @Test
    fun ofTwoDeviceFixesAskedForTogetherOnlyTheFirstApplies() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomPlaceLibrary(database, Dispatchers.IO)
                val first = zagreb.copy(name = "Fixture first")
                val slower = zagreb.copy(name = "Fixture slower")
                val mark = library.selectionMark()

                assertEquals(true, library.chooseCurrentLocation(first, mark))
                assertEquals(false, library.chooseCurrentLocation(slower, mark))
                assertEquals(first, library.selected.first())
                // A request made afterwards is a new one.
                assertEquals(true, library.chooseCurrentLocation(slower, library.selectionMark()))
            } finally {
                database.close()
            }
        }

    private fun SkwirlWeatherDatabase.rowsNamed(name: String): Int =
        query("SELECT COUNT(*) FROM library_places WHERE name = ?", arrayOf(name)).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    @Test
    fun restorePutsThePlaceBackInOneChange() =
        runBlocking {
            val database = createInMemoryDatabase()
            try {
                val library = RoomPlaceLibrary(database, Dispatchers.IO)
                val (a, b, c) = listOf("A", "B", "C").map { zagreb.copy(name = "Fixture $it") }
                listOf(a, b, c).forEach { library.setSaved(it, true) }
                library.setSaved(b, false)
                library.saved.test {
                    assertEquals(listOf(a, c), awaitItem())
                    library.restore(b, 1)
                    // No intermediate order (such as A, C, B) is ever observed.
                    assertEquals(listOf(a, b, c), awaitItem())
                    library.restore(c, 99)
                    expectNoEvents()
                    library.restore(c, 0)
                    assertEquals(listOf(c, a, b), awaitItem())
                }
            } finally {
                database.close()
            }
        }
}
