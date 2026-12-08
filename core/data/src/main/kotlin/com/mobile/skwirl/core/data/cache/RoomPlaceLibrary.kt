package com.mobile.skwirl.core.data.cache

import android.database.sqlite.SQLiteException
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.place.libraryKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** Separate from forecast retention. A city can remain saved after its forecast is evicted. */
@Entity(tableName = "library_places")
internal data class LibraryPlace(
    @PrimaryKey val id: String,
    val name: String,
    val zone: String,
    val latitude: Double,
    val longitude: Double,
    val region: String?,
    val country: String?,
    val savedOrder: Long?,
    val recentOrder: Long?,
    val selected: Boolean,
) {
    fun place() = Place(name, ZoneId.of(zone), Coordinates.of(latitude, longitude), region, country)
}

@Dao
internal interface LibraryDao {
    @Query("SELECT * FROM library_places WHERE selected = 1 LIMIT 1")
    fun selected(): Flow<LibraryPlace?>

    @Query("SELECT * FROM library_places WHERE savedOrder IS NOT NULL ORDER BY savedOrder")
    fun saved(): Flow<List<LibraryPlace>>

    @Query("SELECT * FROM library_places WHERE recentOrder IS NOT NULL ORDER BY recentOrder DESC")
    fun recent(): Flow<List<LibraryPlace>>

    @Query("SELECT * FROM library_places WHERE id = :id")
    suspend fun find(id: String): LibraryPlace?

    @Query("SELECT * FROM library_places WHERE savedOrder IS NOT NULL ORDER BY savedOrder")
    suspend fun savedRows(): List<LibraryPlace>

    @Query("SELECT COALESCE(MAX(recentOrder), 0) + 1 FROM library_places")
    suspend fun nextRecent(): Long

    @Query("UPDATE library_places SET selected = 0 WHERE selected = 1")
    suspend fun deselect()

    @Query(
        "UPDATE library_places SET recentOrder = NULL WHERE recentOrder IS NOT NULL AND id NOT IN (SELECT id FROM library_places WHERE recentOrder IS NOT NULL ORDER BY recentOrder DESC LIMIT :keep)",
    )
    suspend fun trimRecent(keep: Int)

    @Query("DELETE FROM library_places WHERE savedOrder IS NULL AND recentOrder IS NULL AND selected = 0")
    suspend fun prune()

    @Upsert
    suspend fun write(row: LibraryPlace)
}

internal class RoomPlaceLibrary(
    private val database: SkwirlWeatherDatabase,
    private val dispatcher: CoroutineDispatcher,
) : PlaceLibrary {
    private val writes = Mutex()
    private val failures = MutableStateFlow<PlaceLibraryProblem?>(null)
    private val retries = MutableStateFlow(0L)
    override val problem = failures.asStateFlow()

    override fun dismissProblem() {
        failures.value = null
        retries.update { it + 1 }
    }

    private fun <T> Flow<T>.recoverRead(): Flow<T> =
        retryWhen { cause, _ ->
            if (cause !is SQLiteException) return@retryWhen false
            val attempt = retries.value
            failures.value = PlaceLibraryProblem.READ
            retries.first { it != attempt }
            true
        }

    private val dao = database.libraryDao()
    override val selected =
        dao
            .selected()
            .map { it?.place() }
            .recoverRead()
            .distinctUntilChanged()
            .flowOn(dispatcher)
    override val saved =
        dao
            .saved()
            .map { rows -> rows.map(LibraryPlace::place) }
            .recoverRead()
            .distinctUntilChanged()
            .flowOn(dispatcher)
    override val recent =
        dao
            .recent()
            .map { rows -> rows.map(LibraryPlace::place) }
            .recoverRead()
            .distinctUntilChanged()
            .flowOn(dispatcher)

    override suspend fun choose(place: Place) =
        mutate {
            val row = row(place)
            dao.deselect()
            dao.write(row.copy(selected = true, recentOrder = dao.nextRecent()))
            dao.trimRecent(MAX_RECENT)
        }

    override suspend fun clearRecent() = mutate { dao.trimRecent(0) }

    override suspend fun setSaved(
        place: Place,
        saved: Boolean,
    ) = mutate {
        val row = row(place)
        val rank = if (saved) row.savedOrder ?: ((dao.savedRows().lastOrNull()?.savedOrder ?: 0) + 1) else null
        dao.write(row.copy(savedOrder = rank))
    }

    override suspend fun move(
        place: Place,
        up: Boolean,
    ) = mutate {
        val rows = dao.savedRows()
        val index = rows.indexOfFirst { it.id == place.libraryKey() }
        if (index < 0) return@mutate
        val neighbour = rows.getOrNull(index + if (up) -1 else 1) ?: return@mutate
        dao.write(rows[index].copy(savedOrder = neighbour.savedOrder))
        dao.write(neighbour.copy(savedOrder = rows[index].savedOrder))
    }

    override suspend fun restore(
        place: Place,
        index: Int,
    ) = mutate {
        val id = place.libraryKey()
        val others = dao.savedRows().filterNot { it.id == id }
        val order = others.toMutableList<LibraryPlace?>().apply { add(index.coerceIn(0, others.size), null) }
        val restored = row(place)
        // Renumbered in the same transaction, so observers see one change: the place back where it was.
        order.forEachIndexed { rank, existing ->
            val next = (rank + 1).toLong()
            val target = existing ?: restored
            if (target.savedOrder != next) dao.write(target.copy(savedOrder = next))
        }
    }

    private suspend fun row(place: Place): LibraryPlace {
        val id = place.libraryKey()
        val existing = dao.find(id)
        return LibraryPlace(
            id,
            place.name,
            place.timeZone.id,
            place.coordinates.latitude,
            place.coordinates.longitude,
            place.region,
            place.country,
            existing?.savedOrder,
            existing?.recentOrder,
            existing?.selected ?: false,
        )
    }

    /**
     * One writer at a time, in call order: the lock is taken (fairly, FIFO) on the caller's thread before the hop to
     * [dispatcher], so "select A, then B" or a double-tapped save can never be overtaken by an earlier call.
     */
    private suspend fun mutate(action: suspend () -> Unit) =
        writes.withLock {
            withContext(dispatcher) {
                try {
                    database.withTransaction {
                        action()
                        dao.prune()
                    }
                } catch (_: SQLiteException) {
                    failures.value = PlaceLibraryProblem.WRITE
                    throw PlaceWriteFailure()
                }
            }
        }

    private companion object {
        const val MAX_RECENT = 10
    }
}
