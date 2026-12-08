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

    suspend fun clearRecent()

    suspend fun setSaved(
        place: Place,
        saved: Boolean,
    )

    suspend fun move(
        place: Place,
        up: Boolean,
    )
}

/** Reads the local forecast for a visible saved row without scheduling a provider request. */
fun interface SavedForecastReader {
    fun observe(place: Place): Flow<Forecast?>
}

/** Stable across alternate geocoder disambiguation labels. */
fun Place.libraryKey(): String = "${coordinates.latitude}|${coordinates.longitude}|${timeZone.id}|$name"
