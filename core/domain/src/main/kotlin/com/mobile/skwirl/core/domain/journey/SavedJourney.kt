package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.libraryKey
import kotlinx.coroutines.flow.Flow
import java.time.Duration
import java.util.Collections

data class SavedJourneyStop(
    val place: Place,
    val dwell: Duration,
)

/** A trip the driver kept to plan again: its places and stop times, never a departure time (V-010). */
class SavedJourney(
    val origin: Place,
    stops: List<SavedJourneyStop>,
    val destination: Place,
) {
    val stops: List<SavedJourneyStop> = Collections.unmodifiableList(stops.toList())

    /** The same places in the same order are the same trip; saving it again only updates the stop times. */
    val key: String = (listOf(origin) + this.stops.map { it.place } + destination).joinToString(KEY_SEPARATOR) { it.libraryKey() }

    override fun equals(other: Any?): Boolean =
        other is SavedJourney && origin == other.origin && stops == other.stops && destination == other.destination

    override fun hashCode(): Int = (origin.hashCode() * HASH_FACTOR + stops.hashCode()) * HASH_FACTOR + destination.hashCode()

    override fun toString(): String = "SavedJourney(${origin.name} → ${destination.name}, ${stops.size} stops)"

    private companion object {
        const val KEY_SEPARATOR = " > "
        const val HASH_FACTOR = 31
    }
}

/** Kept on the device only. Writes fail with [com.mobile.skwirl.core.domain.place.PlaceWriteFailure], rolled back. */
interface SavedJourneyLibrary {
    /**
     * Most recently saved first. When storage cannot be read, the last list read stays (empty if none was) while reading
     * is retried: planning never depends on it.
     */
    val saved: Flow<List<SavedJourney>>

    suspend fun save(journey: SavedJourney)

    /**
     * Removes [journey] when exactly this trip (same places and stop times) is saved, otherwise saves it. The check and
     * the write are one change, so two quick toggles alternate instead of both saving.
     */
    suspend fun toggle(journey: SavedJourney): SavedJourneyToggle

    /**
     * Removes the saved trip with [journey]'s places, whatever its stop times. Returns the trip as it was stored and
     * where it was, for Undo, or null when no such trip was saved.
     */
    suspend fun remove(journey: SavedJourney): SavedJourneyToggle.Removed?

    /** Saves [journey] again at [index] (clamped) of [saved] in one change, as Undo after a remove. */
    suspend fun restore(
        journey: SavedJourney,
        index: Int,
    )
}

/** What [SavedJourneyLibrary.toggle] did. */
sealed interface SavedJourneyToggle {
    data object Saved : SavedJourneyToggle

    /** [journey], as it was stored, was removed from [index] of [SavedJourneyLibrary.saved], where Undo puts it back. */
    data class Removed(
        val journey: SavedJourney,
        val index: Int,
    ) : SavedJourneyToggle
}
