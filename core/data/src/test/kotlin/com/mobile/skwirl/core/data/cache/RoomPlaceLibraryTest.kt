package com.mobile.skwirl.core.data.cache

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.createInMemoryDatabase
import com.mobile.skwirl.core.data.cache.ForecastCacheTestFixtures.zagreb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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
}
