package com.mobile.skwirl.feature.weather.places

import androidx.compose.runtime.Immutable
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.libraryKey
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.feature.weather.dashboard.AgeUi
import com.mobile.skwirl.feature.weather.dashboard.ForecastMoment
import com.mobile.skwirl.feature.weather.dashboard.TemperatureUi
import com.mobile.skwirl.feature.weather.dashboard.WeatherFormatter
import com.mobile.skwirl.feature.weather.dashboard.ageOf
import com.mobile.skwirl.feature.weather.dashboard.ui.daypartAt
import java.time.Instant
import java.util.Locale

private const val LABEL_SEPARATOR = " · "

/** The saved places list (SCREENS.md §3 states). Empty is [Content] with no rows. */
@Immutable
sealed interface SavedPlacesUi {
    /** The local read has not answered yet (normally momentary). */
    data object Loading : SavedPlacesUi

    /** The library could not be read; search stays available. */
    data object ReadError : SavedPlacesUi

    @Immutable
    data class Content(
        val rows: List<SavedPlaceRowUi>,
    ) : SavedPlacesUi
}

/**
 * One saved place and the cached forecast of **that** place, built together in one mapping so a row can never show
 * another place's summary.
 *
 * @property key stable across reorders ([libraryKey]), for list keys and focus.
 * @property subtitle "region · country", or `null` when neither is known.
 * @property forecast `null` when nothing is cached for the place ("No forecast saved") or it could not be read.
 * @property forecastUnreadable local storage could not be read, so whether a forecast is saved is unknown ("Forecast
 *   unavailable"); never shown as "No forecast saved".
 */
@Immutable
data class SavedPlaceRowUi(
    val key: String,
    val place: Place,
    val name: String,
    val region: String?,
    val country: String?,
    val subtitle: String?,
    val isSelected: Boolean,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
    val forecast: SavedForecastUi?,
    val forecastUnreadable: Boolean = false,
)

/**
 * The row's mini forecast, read from the cache at [now][savedForecast] in the place's time zone, with the same "now"
 * and staleness rules as the dashboard ([ForecastMoment]).
 *
 * @property temperature the forecast for the current hour; `null` when nothing covers it.
 * @property isStale the dashboard would show it as out of date; the row then shows "Retrieved {age}".
 */
@Immutable
data class SavedForecastUi(
    val localTime: String,
    val condition: WeatherCondition?,
    val daypart: Daypart,
    val temperature: TemperatureUi?,
    val high: TemperatureUi?,
    val low: TemperatureUi?,
    val age: AgeUi,
    val isStale: Boolean,
)

/** Whether the selected place is saved, for the app bar toggle. */
@Immutable
data class SaveToggleUi(
    val place: Place,
    val isSaved: Boolean,
)

internal fun savedRows(
    places: List<Place>,
    selected: Place?,
    forecasts: List<Forecast?>,
    now: Instant,
    locale: Locale,
    forecastsReadable: Boolean = true,
): List<SavedPlaceRowUi> {
    val selectedKey = selected?.libraryKey()
    return places.mapIndexed { index, place ->
        // A forecast for any other place is never shown on this row.
        val forecast = forecasts.getOrNull(index)?.takeIf { it.place.libraryKey() == place.libraryKey() }
        val region = place.region?.trim()?.takeIf { it.isNotEmpty() }
        val country = place.country?.trim()?.takeIf { it.isNotEmpty() }
        val key = place.libraryKey()
        SavedPlaceRowUi(
            key = key,
            place = place,
            name = place.name,
            region = region,
            country = country,
            subtitle = listOfNotNull(region, country).joinToString(LABEL_SEPARATOR).takeIf { it.isNotEmpty() },
            isSelected = key == selectedKey,
            canMoveUp = index > 0,
            canMoveDown = index < places.lastIndex,
            forecast = forecast?.let { savedForecast(it, now, locale) },
            forecastUnreadable = !forecastsReadable,
        )
    }
}

internal fun savedForecast(
    forecast: Forecast,
    now: Instant,
    locale: Locale,
): SavedForecastUi {
    val moment = ForecastMoment(forecast, now)
    val format = WeatherFormatter(locale, moment.zone, moment.today)
    val today = forecast.dailyByLocalDate()[moment.today]
    val reading = moment.reading
    return SavedForecastUi(
        localTime = format.time(now),
        condition = reading?.condition,
        daypart = daypartAt(now, today?.sunrise, today?.sunset),
        temperature = format.temperature(reading?.temperature),
        high = format.temperature(today?.temperatureMax),
        low = format.temperature(today?.temperatureMin),
        age = ageOf(moment.freshness.age),
        isStale = moment.isStale,
    )
}
