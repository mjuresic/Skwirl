package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.time.toLocalDateIn
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import java.time.Duration
import java.time.Instant

private val OneHour: Duration = Duration.ofHours(1)

internal fun ForecastMoment.hourly(formatter: WeatherFormatter): HourlyUi {
    val slots = hourSlots()
    val firstTomorrow = slots.indexOfFirst { (time, _) -> time.toLocalDateIn(zone).isAfter(today) }
    val hours =
        slots.mapIndexed { index, (time, entry) ->
            val tomorrow = time.toLocalDateIn(zone).isAfter(today)
            HourUi(
                instant = time,
                time = formatter.hourTime(time),
                isNow = time == hourStart,
                startsTomorrow = index == firstTomorrow,
                isTomorrow = tomorrow,
                temperature = formatter.temperature(entry?.temperature),
                condition = entry?.condition,
                precipitationProbability = formatter.percent(entry?.precipitationProbability),
            )
        }
    val lastWindowHour = hourStart.plus(OneHour.multipliedBy(Forecast.DEFAULT_HOURLY_WINDOW_HOURS - 1L))
    return HourlyUi(
        hours = hours,
        precipitationSummary = precipitationSummary(hours),
        forecastEndsAt =
            forecast.coverage
                ?.endInclusive
                ?.takeIf { it.isBefore(lastWindowHour) }
                ?.let(formatter::timestamp),
    )
}

/**
 * The next 24 hours from the current one, with an empty slot for every hour missing before a later entry
 * (SCREENS.md §1.3). Nothing is added after the last entry: that is where the forecast ends.
 */
private fun ForecastMoment.hourSlots(): List<Pair<Instant, HourlyForecast?>> =
    buildList {
        var expected = hourStart
        forecast.next24Hours(clock).forEach { entry ->
            while (Duration.between(expected, entry.time) >= OneHour) {
                add(expected to null)
                expected = expected.plus(OneHour)
            }
            add(entry.time to entry)
            expected = entry.time.plus(OneHour)
        }
    }

/** `null` unless all 24 hours are known, so the sentence never speaks for hours without data. */
private fun precipitationSummary(hours: List<HourUi>): PrecipitationSummaryUi? {
    val complete =
        hours.size == Forecast.DEFAULT_HOURLY_WINDOW_HOURS && hours.all { it.precipitationProbability != null }
    if (!complete) return null
    // maxByOrNull keeps the first of equal maxima: the earliest hour.
    val peak = hours.maxByOrNull { it.precipitationProbability?.value ?: 0 }
    val probability = peak?.precipitationProbability
    return if (probability == null || probability.value == 0) {
        PrecipitationSummaryUi.NoneExpected
    } else {
        PrecipitationSummaryUi.Peak(probability, peak)
    }
}
