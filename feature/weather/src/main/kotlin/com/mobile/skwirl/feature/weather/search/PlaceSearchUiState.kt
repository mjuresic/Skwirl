package com.mobile.skwirl.feature.weather.search

import androidx.compose.runtime.Immutable
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.WeatherError

private const val LABEL_SEPARATOR = " · "
private const val KEY_FIELD_SEPARATOR = ';'
private const val KEY_LENGTH_SEPARATOR = ':'
private const val KEY_NULL_TOKEN = "-"
private const val KEY_DUPLICATE_SEPARATOR = '#'

/**
 * Snapshot of the city search screen (docs/design/SCREENS.md §2).
 *
 * @property query exact text currently in the search field (untrimmed so typing is never fought).
 * @property content current state of the results area (idle, recent, loading, results, empty, offline, or error).
 * @property savedPlaces saved places available for display even when offline.
 * @property recentSearches recent places available for display even when the results area is [PlaceSearchContent.Offline].
 * @property isOffline `true` when the connectivity monitor reports no validated internet connection.
 */
@Immutable
data class PlaceSearchUiState(
    val query: String,
    val content: PlaceSearchContent,
    val savedPlaces: List<PlaceSearchItemUi> = emptyList(),
    val recentSearches: List<PlaceSearchItemUi> = emptyList(),
    val isOffline: Boolean = false,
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
     * A search for [query] (trimmed, NFC-normalized) is pending debounce or in flight.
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
 * [id] is a stable, collision-free key derived from raw place identity (name, region, country, time zone, and
 * coordinates) so reordering results preserves row identity even when two items share identical display labels.
 * [disambiguationLabel] joins trimmed non-blank [region] and [country] with `" · "`, or is `null` when neither is
 * present.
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

internal fun List<Place>.toSearchItems(): List<PlaceSearchItemUi> {
    val occurrences = HashMap<String, Int>(size)
    return map { place ->
        val baseKey = encodePlaceKey(place)
        val duplicateIndex = occurrences.getOrDefault(baseKey, 0)
        occurrences[baseKey] = duplicateIndex + 1
        val id = if (duplicateIndex == 0) baseKey else "$baseKey$KEY_DUPLICATE_SEPARATOR$duplicateIndex"
        val displayRegion = place.region?.trim()?.takeIf { it.isNotEmpty() }
        val displayCountry = place.country?.trim()?.takeIf { it.isNotEmpty() }
        PlaceSearchItemUi(
            id = id,
            place = place,
            name = place.name,
            region = displayRegion,
            country = displayCountry,
            disambiguationLabel =
                listOfNotNull(displayRegion, displayCountry)
                    .joinToString(LABEL_SEPARATOR)
                    .takeIf { it.isNotEmpty() },
        )
    }
}

/**
 * Length-prefixed encoding of raw place identity fields (`null` vs `""` vs padded strings stay distinct) plus
 * canonical IEEE-754 coordinate bit patterns (Coordinates already normalizes `-0.0` to `+0.0`). Injective for
 * arbitrary strings containing any delimiter characters.
 */
private fun encodePlaceKey(place: Place): String =
    buildString {
        appendEncodedField(place.name)
        append(KEY_FIELD_SEPARATOR)
        appendEncodedField(place.region)
        append(KEY_FIELD_SEPARATOR)
        appendEncodedField(place.country)
        append(KEY_FIELD_SEPARATOR)
        appendEncodedField(place.timeZone.id)
        append(KEY_FIELD_SEPARATOR)
        append(place.coordinates.latitude.toRawBits())
        append(KEY_FIELD_SEPARATOR)
        append(place.coordinates.longitude.toRawBits())
    }

private fun StringBuilder.appendEncodedField(value: String?) {
    if (value == null) {
        append(KEY_NULL_TOKEN)
    } else {
        append(value.length)
        append(KEY_LENGTH_SEPARATOR)
        append(value)
    }
}
