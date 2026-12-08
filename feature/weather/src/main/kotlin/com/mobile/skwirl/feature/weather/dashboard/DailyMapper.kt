package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.DailyForecast

private const val SCALE_CENTRE = 0.5f

internal fun ForecastMoment.daily(formatter: WeatherFormatter): DailyUi {
    val rows = dayRows()
    val currentTemperature = reading?.temperature
    val scale = temperatureScale(rows.flatMap { listOf(it.temperatureMin, it.temperatureMax) } + currentTemperature)
    return DailyUi(
        days =
            rows.map { day ->
                val isToday = day.date == today
                DayUi(
                    date = day.date,
                    isToday = isToday,
                    weekdayShort = formatter.weekdayShort(day.date),
                    weekdayName = formatter.weekdayName(day.date),
                    condition = day.condition,
                    precipitationProbability = formatter.percent(day.precipitationProbabilityMax),
                    low = formatter.temperature(day.temperatureMin),
                    high = formatter.temperature(day.temperatureMax),
                    rangeBar = rangeBar(scale, day.temperatureMin, day.temperatureMax),
                    currentMarker = if (isToday) currentTemperature?.let { scale?.position(it) } else null,
                )
            },
        scale = scale,
    )
}

/**
 * Local dates from today to the last one the forecast has within seven, with an empty row for a date missing in
 * between. Calendar arithmetic on dates, so DST days count once.
 */
private fun ForecastMoment.dayRows(): List<DailyForecast> {
    val known = forecast.upcomingDaily(clock).associateBy { it.date }
    val last = known.keys.maxOrNull() ?: return emptyList()
    return generateSequence(today) { it.plusDays(1) }
        .takeWhile { !it.isAfter(last) }
        .map { known[it] ?: DailyForecast(it, null, null, null, null, null, null) }
        .toList()
}

private fun temperatureScale(values: List<Celsius?>): TemperatureScaleUi? {
    val known = values.filterNotNull().map { it.value }
    return if (known.isEmpty()) null else TemperatureScaleUi(known.min(), known.max())
}

private fun TemperatureScaleUi.position(value: Celsius): Float {
    val span = maxCelsius - minCelsius
    return if (span == 0.0) SCALE_CENTRE else ((value.value - minCelsius) / span).toFloat()
}

private fun rangeBar(
    scale: TemperatureScaleUi?,
    low: Celsius?,
    high: Celsius?,
): RangeBarUi? {
    if (scale == null || low == null || high == null) return null
    return RangeBarUi(start = scale.position(minOf(low, high)), end = scale.position(maxOf(low, high)))
}
