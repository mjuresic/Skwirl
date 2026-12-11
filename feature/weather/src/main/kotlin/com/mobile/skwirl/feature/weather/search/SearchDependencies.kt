package com.mobile.skwirl.feature.weather.search

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Supplies the language code passed to [com.mobile.skwirl.core.domain.place.PlaceSearchRepository.search] (for example
 * `"en"` or `"hr"`), read per search so a system language change is picked up without recreating the ViewModel.
 */
fun interface SearchLanguageProvider {
    fun language(): String?
}

/**
 * Bounded, clearable history of places the user explicitly selected from search (SPEC §5.2).
 *
 * Production selections commit to Room before navigation.
 * All operations must be main-safe and propagate [kotlinx.coroutines.CancellationException].
 */
interface RecentSearches {
    val problem: Flow<PlaceLibraryProblem?> get() = flowOf(null)

    fun dismissProblem() = Unit

    val savedPlaces: Flow<List<Place>> get() = flowOf(emptyList())

    /** The place the app shows now (possibly the device's own location), which search results are ranked near. */
    val selectedPlace: Flow<Place?> get() = flowOf(null)

    /** Recent places ordered most-recent first. */
    val recentPlaces: Flow<List<Place>>

    /** Records [place] as the most recent selection, deduplicating and bounding the stored list. */
    suspend fun record(place: Place)

    /** Removes all recorded recent searches. */
    suspend fun clear()
}
