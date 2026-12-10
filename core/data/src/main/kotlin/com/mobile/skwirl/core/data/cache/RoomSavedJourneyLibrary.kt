package com.mobile.skwirl.core.data.cache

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
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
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

internal class RoomSavedJourneyLibrary(
    private val database: SkwirlWeatherDatabase,
    private val dispatcher: CoroutineDispatcher,
) : SavedJourneyLibrary {
    private val dao = database.savedJourneyDao()
    private val writes = Mutex()

    override val saved: Flow<List<SavedJourney>> =
        dao
            .saved()
            .map { rows -> rows.mapNotNull(::decode) }
            // Saved trips are a convenience: an unreadable store hides them instead of blocking the planner.
            .catch { cause -> if (cause is SQLiteException) emit(emptyList()) else throw cause }
            .distinctUntilChanged()
            .flowOn(dispatcher)

    override suspend fun save(journey: SavedJourney) =
        mutate {
            val order = dao.find(journey.key)?.savedOrder ?: dao.nextOrder()
            dao.write(SavedJourneyRow(journey.key, encode(journey), order))
        }

    override suspend fun remove(journey: SavedJourney) = mutate { dao.delete(journey.key) }

    override suspend fun restore(
        journey: SavedJourney,
        index: Int,
    ) = mutate {
        val others = dao.rows().filterNot { it.id == journey.key }
        val ordered = others.toMutableList<SavedJourneyRow?>().apply { add(index.coerceIn(0, others.size), null) }
        // Newest first, so the first row gets the highest order. Renumbered in one transaction: one change to observers.
        ordered.forEachIndexed { position, existing ->
            val order = (ordered.size - position).toLong()
            val row = existing ?: SavedJourneyRow(journey.key, encode(journey), order)
            if (existing == null || existing.savedOrder != order) dao.write(row.copy(savedOrder = order))
        }
    }

    /** One writer at a time, in call order, each in a transaction (see [RoomPlaceLibrary]). */
    private suspend fun mutate(action: suspend () -> Unit) =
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
