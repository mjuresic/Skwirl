package com.mobile.skwirl.core.domain.place

import com.mobile.skwirl.core.domain.weather.Forecast
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class PlaceLibraryProblem { READ, WRITE }

/** The operation was rolled back. The presentation layer can offer the same action again. */
class PlaceWriteFailure : Exception()

interface PlaceLibrary {
    val problem: StateFlow<PlaceLibraryProblem?>

    fun dismissProblem()

    val selected: Flow<Place?>
    val saved: Flow<List<Place>>
    val recent: Flow<List<Place>>

    suspend fun choose(place: Place)

    /** A mark that changes with every [choose] and applied [chooseCurrentLocation]; take it when asking for a fix. */
    fun selectionMark(): Long

    /**
     * Selects the device's own location as [choose] does, with two differences: it is not added to recents (device
     * positions are not collected as history, SPEC §9; the row goes away once another place is chosen, unless saved),
     * and it applies only when nothing was chosen since [mark], so a late fix never replaces a newer choice.
     *
     * @return false when a newer choice superseded it and nothing changed.
     */
    suspend fun chooseCurrentLocation(
        place: Place,
        mark: Long,
    ): Boolean

    suspend fun clearRecent()

    suspend fun setSaved(
        place: Place,
        saved: Boolean,
    )

    suspend fun move(
        place: Place,
        up: Boolean,
    )

    /** Saves [place] again at [index] (clamped) in one atomic change, as Undo after a remove. */
    suspend fun restore(
        place: Place,
        index: Int,
    )
}

/**
 * Reads the local forecasts of the visible saved rows in one observation. It never schedules a provider request and
 * never counts as a use of the place (cache recency is left alone, so listing a place does not keep it cached).
 */
fun interface SavedForecastReader {
    fun observe(places: List<Place>): Flow<SavedForecasts>
}

/** The cached forecasts of a set of saved places, or why they could not be read. */
sealed interface SavedForecasts {
    /**
     * @property covered the [libraryKey]s this read answers for; a place outside it is not known yet.
     * @property forecasts by [libraryKey]; a covered place without an entry has nothing cached.
     */
    data class Read(
        val covered: Set<String>,
        val forecasts: Map<String, Forecast>,
    ) : SavedForecasts

    /** Local storage could not be read; reading is tried again. */
    data object Unavailable : SavedForecasts
}

/** Stable across alternate geocoder disambiguation labels. */
fun Place.libraryKey(): String = "${coordinates.latitude}|${coordinates.longitude}|${timeZone.id}|$name"
