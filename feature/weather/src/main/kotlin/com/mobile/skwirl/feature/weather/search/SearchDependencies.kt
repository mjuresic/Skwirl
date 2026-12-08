package com.mobile.skwirl.feature.weather.search

import com.mobile.skwirl.core.domain.place.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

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
 * W-010 provides an in-memory default ([InMemoryRecentSearches]); W-012 replaces the binding with persistent storage.
 * All operations must be main-safe and propagate [kotlinx.coroutines.CancellationException].
 */
interface RecentSearches {
    /** Recent places ordered most-recent first. */
    val recentPlaces: Flow<List<Place>>

    /** Records [place] as the most recent selection, deduplicating and bounding the stored list. */
    suspend fun record(place: Place)

    /** Removes all recorded recent searches. */
    suspend fun clear()
}

/**
 * In-memory [RecentSearches] used until W-012 wires persistent storage.
 *
 * Deduplicates by name, coordinates and time zone, ignoring [Place.region] because geocoding may qualify `region` with
 * a second administrative level depending on colliding results (ADR-0009).
 */
class InMemoryRecentSearches(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) : RecentSearches {
    @Inject
    constructor() : this(DEFAULT_MAX_ENTRIES)

    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val places = MutableStateFlow<List<Place>>(emptyList())

    override val recentPlaces: Flow<List<Place>> = places.asStateFlow()

    override suspend fun record(place: Place) {
        places.update { current ->
            buildList(capacity = minOf(current.size + 1, maxEntries)) {
                add(place)
                current
                    .asSequence()
                    .filterNot { it.isSameIdentityAs(place) }
                    .take(maxEntries - 1)
                    .forEach(::add)
            }
        }
    }

    override suspend fun clear() {
        places.value = emptyList()
    }

    private fun Place.isSameIdentityAs(other: Place): Boolean =
        name == other.name && coordinates == other.coordinates && timeZone == other.timeZone

    companion object {
        const val DEFAULT_MAX_ENTRIES: Int = 10
    }
}
