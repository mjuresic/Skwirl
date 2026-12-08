package com.mobile.skwirl.feature.weather

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.feature.weather.dashboard.WeatherFormatter
import com.mobile.skwirl.feature.weather.dashboard.ui.labelRes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val MINUTE_MS = 60_000L

internal fun minuteTicks(clock: Clock) =
    flow {
        while (true) {
            val now = clock.instant()
            emit(now)
            delay(MINUTE_MS - Math.floorMod(now.toEpochMilli(), MINUTE_MS))
        }
    }

data class SavedSummary(
    val time: String,
    val condition: Int?,
    val temperature: String?,
    val high: String?,
    val low: String?,
    val retrieved: String?,
)

internal fun savedSummary(
    place: Place,
    forecast: Forecast?,
    now: Instant,
): SavedSummary {
    val clock = Clock.fixed(now, place.timeZone)
    val today = now.atZone(place.timeZone).toLocalDate()
    val format = WeatherFormatter(Locale.getDefault(Locale.Category.FORMAT), place.timeZone, today)
    val hour = forecast?.currentHourForecast(clock)
    val day = forecast?.daily?.firstOrNull { it.date == today }
    val observed = forecast?.current?.takeIf { hour != null && !now.isAfter(forecast.currentExpiresAt) }
    return SavedSummary(
        format.time(now),
        (observed?.condition ?: hour?.condition)?.labelRes(),
        format.temperature(observed?.temperature ?: hour?.temperature)?.text,
        format.temperature(day?.temperatureMax)?.text,
        format.temperature(day?.temperatureMin)?.text,
        forecast?.let {
            DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.SHORT)
                .withLocale(Locale.getDefault(Locale.Category.FORMAT))
                .format(it.retrievedAt.atZone(place.timeZone))
        },
    )
}

@Composable
internal fun SavedSummaryText(
    summary: Flow<SavedSummary>,
    modifier: Modifier = Modifier,
) {
    val row by summary.collectAsStateWithLifecycle(null)
    Column(modifier) {
        row?.let {
            Text(stringResource(R.string.places_local_time, it.time))
            it.condition?.let { condition -> Text(stringResource(condition)) }
            it.temperature?.let { temperature -> Text(temperature) }
            it.high?.let { high -> Text(stringResource(R.string.places_high, high)) }
            it.low?.let { low -> Text(stringResource(R.string.places_low, low)) }
            Text(it.retrieved?.let { time -> stringResource(R.string.places_retrieved, time) } ?: stringResource(R.string.places_uncached))
        }
    }
}
