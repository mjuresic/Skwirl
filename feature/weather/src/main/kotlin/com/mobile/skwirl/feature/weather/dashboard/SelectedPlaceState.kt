package com.mobile.skwirl.feature.weather.dashboard

import androidx.lifecycle.SavedStateHandle
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import java.time.DateTimeException
import java.time.ZoneId

internal const val SELECTED_PLACE_KEY = "weather.selectedPlace"

private const val NAME = 0
private const val ZONE = 1
private const val LATITUDE = 2
private const val LONGITUDE = 3
private const val REGION = 4
private const val COUNTRY = 5
private const val FIELD_COUNT = 6

// The domain Place is not Parcelable (pure Kotlin), so it is saved as its fields. Saved instance state stays on the
// device; the values must not be logged.

internal fun SavedStateHandle.savePlace(place: Place) {
    this[SELECTED_PLACE_KEY] =
        arrayListOf(
            place.name,
            place.timeZone.id,
            place.coordinates.latitude.toString(),
            place.coordinates.longitude.toString(),
            place.region,
            place.country,
        )
}

/** `null` when nothing was saved or the saved value is unusable, so the default applies. */
internal fun SavedStateHandle.savedPlace(): Place? {
    val fields = get<ArrayList<String?>>(SELECTED_PLACE_KEY)?.takeIf { it.size == FIELD_COUNT } ?: return null
    val name = fields[NAME]?.takeIf { it.isNotBlank() }
    val zone = fields[ZONE]?.let(::zoneOrNull)
    val coordinates =
        Coordinates
            .create(
                latitude = fields[LATITUDE]?.toDoubleOrNull() ?: Double.NaN,
                longitude = fields[LONGITUDE]?.toDoubleOrNull() ?: Double.NaN,
            ).getOrNull()
    return if (name == null || zone == null || coordinates == null) {
        null
    } else {
        Place(name = name, timeZone = zone, coordinates = coordinates, region = fields[REGION], country = fields[COUNTRY])
    }
}

private fun zoneOrNull(id: String): ZoneId? =
    try {
        ZoneId.of(id)
    } catch (_: DateTimeException) {
        null
    }
