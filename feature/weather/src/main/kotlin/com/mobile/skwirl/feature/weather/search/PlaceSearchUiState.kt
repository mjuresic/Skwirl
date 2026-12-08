package com.mobile.skwirl.feature.weather.search

import androidx.compose.runtime.Immutable
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.WeatherError

private const val LABEL_SEPARATOR = " · "

/**
 * Snapshot of the city search screen (docs/design/SCREENS.md §2).
 *
 * @property query exact text currently in the search field (untrimmed so typing is never fought).
 * @property content current state of the results area (idle, recent, loading, results, empty, offline, or error).
 * @property recentSearches recent places available for display even when the results area is [PlaceSearchContent.Offline].
 */
@Immutable
data class PlaceSearchUiState(
    val query: String,
    val content: PlaceSearchContent,
    val recentSearches: List<PlaceSearchItemUi> = emptyList(),
) {
    val canClear: Boolean
        get() = query.isNotEmpty()
}

/**
 * Exactly one of these describes the body of the search screen at any moment.
 */
@Immutable
sealed interface PlaceSearchContent {
    /** Query is below the minimum searchable length and there are no recent searches. */
    data object Idle : PlaceSearchContent

    /** Query is below the minimum searchable length and [items] holds recent selections, most-recent first. */
    @Immutable
    data class Recent(
        val items: List<PlaceSearchItemUi>,
    ) : PlaceSearchContent

    /**
     * A search for [query] (trimmed, NFC-normalized) is in flight.
     *
     * [previousResults] carries the last settled results for the current search session so the UI can keep them on
     * screen beneath a progress indicator until replaced (SCREENS.md §2).
     */
    @Immutable
    data class Loading(
        val query: String,
        val previousResults: List<PlaceSearchItemUi> = emptyList(),
    ) : PlaceSearchContent

    /** Non-empty settled results for [query], preserved in provider order. */
    @Immutable
    data class Results(
        val query: String,
        val items: List<PlaceSearchItemUi>,
    ) : PlaceSearchContent

    /** Search for [query] completed with no matching places. */
    @Immutable
    data class Empty(
        val query: String,
    ) : PlaceSearchContent

    /**
     * Search for [query] failed because the device is offline. Offer [PlaceSearchViewModel.retry]; saved and recent
     * places remain selectable.
     */
    @Immutable
    data class Offline(
        val query: String,
        val error: WeatherError.Network,
    ) : PlaceSearchContent

    /**
     * Search for [query] failed with a non-offline typed [error]. Offer [PlaceSearchViewModel.retry].
     */
    @Immutable
    data class Error(
        val query: String,
        val error: WeatherError,
    ) : PlaceSearchContent {
        val isRateLimited: Boolean
            get() = error is WeatherError.RateLimited
    }
}

/**
 * Presentation row for a place in search results or recent searches.
 *
 * [id] is unique within its list even when two results carry identical [name], [region], and [country] labels.
 * [disambiguationLabel] joins non-blank [region] and [country] with `" · "`, or is `null` when neither is present.
 */
@Immutable
data class PlaceSearchItemUi(
    val id: String,
    val place: Place,
    val name: String,
    val region: String?,
    val country: String?,
    val disambiguationLabel: String?,
)

/**
 * One-off events emitted by [PlaceSearchViewModel.events] in response to explicit user actions.
 */
@Immutable
sealed interface PlaceSearchEvent {
    /** Emitted only when the user explicitly selects [place] via [PlaceSearchViewModel.select]. */
    @Immutable
    data class PlaceSelected(
        val place: Place,
    ) : PlaceSearchEvent
}

private data class PlaceLabelKey(
    val name: String,
    val region: String?,
    val country: String?,
    val timeZoneId: String,
)

internal fun List<Place>.toSearchItems(): List<PlaceSearchItemUi> {
    val occurrences = HashMap<PlaceLabelKey, Int>(size)
    return map { place ->
        val region = place.region?.trim()?.takeIf { it.isNotEmpty() }
        val country = place.country?.trim()?.takeIf { it.isNotEmpty() }
        val key = PlaceLabelKey(place.name, region, country, place.timeZone.id)
        val index = occurrences.getOrDefault(key, 0)
        occurrences[key] = index + 1
        PlaceSearchItemUi(
            id = "${place.name}|${region.orEmpty()}|${country.orEmpty()}|${place.timeZone.id}|$index",
            place = place,
            name = place.name,
            region = region,
            country = country,
            disambiguationLabel = listOfNotNull(region, country).joinToString(LABEL_SEPARATOR).takeIf { it.isNotEmpty() },
        )
    }
}
