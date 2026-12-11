package com.mobile.skwirl.core.data.local

import android.database.sqlite.SQLiteException
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction
import com.mobile.skwirl.core.domain.journey.SavedJourney
import com.mobile.skwirl.core.domain.journey.SavedJourneyLibrary
import com.mobile.skwirl.core.domain.journey.SavedJourneyStop
import com.mobile.skwirl.core.domain.journey.SavedJourneyToggle
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.DateTimeException
import java.time.Duration
import java.time.ZoneId

/** One saved trip. [places] is the ordered origin, stops and destination as JSON: always read and written whole. */
@Entity(tableName = "saved_journeys")
internal data class SavedJourneyRow(
    @PrimaryKey val id: String,
    val places: String,
    val savedOrder: Long,
)

@Dao
internal interface SavedJourneyDao {
    @Query("SELECT * FROM saved_journeys ORDER BY savedOrder DESC")
    fun saved(): Flow<List<SavedJourneyRow>>

    @Query("SELECT * FROM saved_journeys ORDER BY savedOrder DESC")
    suspend fun rows(): List<SavedJourneyRow>

    @Query("SELECT * FROM saved_journeys WHERE id = :id")
    suspend fun find(id: String): SavedJourneyRow?

    @Query("SELECT COALESCE(MAX(savedOrder), 0) + 1 FROM saved_journeys")
    suspend fun nextOrder(): Long

    @Query("DELETE FROM saved_journeys WHERE id = :id")
    suspend fun delete(id: String)

    @Upsert
    suspend fun write(row: SavedJourneyRow)
}

private const val READ_RETRY_MS = 1_000L
private const val MAX_READ_RETRY_STEPS = 30L

/**
 * Saved trips are a convenience: a failed read keeps the last list on screen and observes again after a growing pause
 * (1 s, 2 s, … up to 30 s), instead of completing with an empty list that would look like every trip was deleted.
 */
internal fun <T> Flow<T>.retryFailedReads(): Flow<T> =
    retryWhen { cause, attempt ->
        (cause is SQLiteException).also { retry ->
            if (retry) delay(READ_RETRY_MS * (attempt + 1).coerceAtMost(MAX_READ_RETRY_STEPS))
        }
    }

@Serializable
internal data class StoredJourneyPlace(
    val name: String,
    val zone: String,
    val latitude: Double,
    val longitude: Double,
    val region: String? = null,
    val country: String? = null,
    val dwellMinutes: Long = 0,
)

/** [rows] is the table as observed; tests replace it to make reads fail. */
internal class RoomSavedJourneyLibrary(
    private val database: SkwirlWeatherDatabase,
    private val dispatcher: CoroutineDispatcher,
    rows: Flow<List<SavedJourneyRow>> = database.savedJourneyDao().saved(),
) : SavedJourneyLibrary {
    private val dao = database.savedJourneyDao()
    private val writes = Mutex()

    override val saved: Flow<List<SavedJourney>> =
        rows
            .map { rows -> rows.mapNotNull(::decode) }
            .retryFailedReads()
            .distinctUntilChanged()
            .flowOn(dispatcher)

    override suspend fun save(journey: SavedJourney) =
        mutate {
            val order = dao.find(journey.key)?.savedOrder ?: dao.nextOrder()
            dao.write(SavedJourneyRow(journey.key, encode(journey), order))
        }

    override suspend fun remove(journey: SavedJourney): SavedJourneyToggle.Removed? = mutate { delete(journey.key) }

    override suspend fun toggle(journey: SavedJourney): SavedJourneyToggle =
        mutate {
            if (dao.find(journey.key)?.let(::decode) == journey) {
                checkNotNull(delete(journey.key))
            } else {
                // Same places with other stop times: saving again updates that trip in place.
                val order = dao.find(journey.key)?.savedOrder ?: dao.nextOrder()
                dao.write(SavedJourneyRow(journey.key, encode(journey), order))
                SavedJourneyToggle.Saved
            }
        }

    override suspend fun restore(
        journey: SavedJourney,
        index: Int,
    ) = mutate {
        val others = dao.rows().filterNot { it.id == journey.key }
        // [index] counts trips as observers see them, without undecodable rows: go in before the trip now at [index].
        val position = others.withIndex().filter { decode(it.value) != null }.getOrNull(index.coerceAtLeast(0))
        val ordered = others.toMutableList<SavedJourneyRow?>().apply { add(position?.index ?: others.size, null) }
        // Newest first, so the first row gets the highest order. Renumbered in one transaction: one change to observers.
        ordered.forEachIndexed { at, existing ->
            val order = (ordered.size - at).toLong()
            val row = existing ?: SavedJourneyRow(journey.key, encode(journey), order)
            if (existing == null || existing.savedOrder != order) dao.write(row.copy(savedOrder = order))
        }
    }

    /**
     * Deletes the row [key]; when it decodes, returns that trip with its index among the trips observers see (where
     * undecodable rows are skipped). Call inside [mutate].
     */
    private suspend fun delete(key: String): SavedJourneyToggle.Removed? {
        val trips = dao.rows().mapNotNull { row -> decode(row)?.let { row.id to it } }
        dao.delete(key)
        val index = trips.indexOfFirst { it.first == key }
        return if (index >= 0) SavedJourneyToggle.Removed(trips[index].second, index) else null
    }

    /** One writer at a time, in call order, each in a transaction (see [RoomPlaceLibrary]). */
    private suspend fun <T> mutate(action: suspend () -> T): T =
        writes.withLock {
            withContext(dispatcher) {
                try {
                    database.withTransaction { action() }
                } catch (_: SQLiteException) {
                    throw PlaceWriteFailure()
                }
            }
        }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }

        fun encode(journey: SavedJourney): String {
            val places =
                buildList {
                    add(journey.origin.stored(Duration.ZERO))
                    journey.stops.forEach { add(it.place.stored(it.dwell)) }
                    add(journey.destination.stored(Duration.ZERO))
                }
            return json.encodeToString(places)
        }

        /** A row that no longer decodes (a corrupt value or an unknown time zone) is skipped, not fatal. */
        fun decode(row: SavedJourneyRow): SavedJourney? =
            try {
                val places = json.decodeFromString<List<StoredJourneyPlace>>(row.places)
                if (places.size < 2) {
                    null
                } else {
                    SavedJourney(
                        origin = places.first().place(),
                        stops =
                            places
                                .subList(
                                    1,
                                    places.lastIndex,
                                ).map { SavedJourneyStop(it.place(), Duration.ofMinutes(it.dwellMinutes)) },
                        destination = places.last().place(),
                    )
                }
            } catch (_: DateTimeException) {
                null
            } catch (_: IllegalArgumentException) {
                // Includes SerializationException and invalid coordinates or names.
                null
            }

        fun Place.stored(dwell: Duration) =
            StoredJourneyPlace(
                name,
                timeZone.id,
                coordinates.latitude,
                coordinates.longitude,
                region,
                country,
                dwell.toMinutes(),
            )

        fun StoredJourneyPlace.place() = Place(name, ZoneId.of(zone), Coordinates.of(latitude, longitude), region, country)
    }
}
