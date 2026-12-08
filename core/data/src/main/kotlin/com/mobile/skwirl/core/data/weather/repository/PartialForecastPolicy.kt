package com.mobile.skwirl.core.data.weather.repository

import com.mobile.skwirl.core.domain.weather.CurrentConditions
import com.mobile.skwirl.core.domain.weather.DailyForecast
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset

/**
 * Whether a partial remote forecast (non-empty mapping warnings) may replace the cached one (ADR-0011). Complete
 * responses never come here. Forecasts are replaced whole; series from different retrievals are never merged.
 */
internal object PartialForecastPolicy {
    private const val MAX_PROTECTED_AGE_HOURS = 6L

    /** Beyond this age, newer incomplete data is worth more than older complete data. */
    val MAX_PROTECTED_AGE: Duration = Duration.ofHours(MAX_PROTECTED_AGE_HOURS)

    /**
     * Returns `true` when [cached] must be kept: it covers the current hour and [partial] does not, or it is younger
     * than [MAX_PROTECTED_AGE] and offers a series, or reaches an hour or date, that [partial] lacks.
     *
     * @param cached the forecast as the cache serves it now (past hours and dates already removed).
     */
    fun keepCached(
        cached: Forecast,
        partial: Forecast,
        clock: Clock,
    ): Boolean {
        val now = clock.instant()
        val at = Clock.fixed(now, ZoneOffset.UTC)
        val cachedCoversNow = cached.currentHourForecast(at) != null
        val partialCoversNow = partial.currentHourForecast(at) != null
        return when {
            cachedCoversNow && !partialCoversNow -> true
            partialCoversNow && !cachedCoversNow -> false
            Duration.between(cached.retrievedAt, now) >= MAX_PROTECTED_AGE -> false
            else -> losesData(cached, partial, at)
        }
    }

    private fun losesData(
        cached: Forecast,
        partial: Forecast,
        at: Clock,
    ): Boolean {
        val endsEarlier =
            isBefore(partial.hourly.lastOrNull()?.time, cached.hourly.lastOrNull()?.time) ||
                isBefore(
                    partial.daily
                        .lastOrNull()
                        ?.date
                        ?.toEpochDay(),
                    cached.daily
                        .lastOrNull()
                        ?.date
                        ?.toEpochDay(),
                )
        return endsEarlier || !availableSeries(partial, at).containsAll(availableSeries(cached, at))
    }

    private fun <T : Comparable<T>> isBefore(
        candidate: T?,
        reference: T?,
    ): Boolean = reference != null && (candidate == null || candidate < reference)

    /** Names of the series holding at least one value that is still readable at [at]. */
    private fun availableSeries(
        forecast: Forecast,
        at: Clock,
    ): Set<String> {
        val now = at.instant()
        val firstHour = forecast.currentHourForecast(at)?.time ?: now
        val today = now.atZone(forecast.place.timeZone).toLocalDate()
        // The cache serves current conditions only while an hourly row covers now.
        val current = forecast.current?.takeIf { forecast.currentHourForecast(at) != null }
        val hourly = forecast.hourly.filter { !it.time.isBefore(firstHour) }
        val daily = forecast.daily.filter { !it.date.isBefore(today) }
        return buildSet {
            current?.let { addAll(present("current", listOf(it), currentSeries)) }
            addAll(present("hourly", hourly, hourlySeries))
            addAll(present("daily", daily, dailySeries))
        }
    }

    private fun <T> present(
        block: String,
        rows: List<T>,
        series: Map<String, (T) -> Any?>,
    ): List<String> = series.filter { (_, value) -> rows.any { value(it) != null } }.map { "$block.${it.key}" }

    private val currentSeries: Map<String, (CurrentConditions) -> Any?> =
        mapOf(
            "temperature" to { it.temperature },
            "apparentTemperature" to { it.apparentTemperature },
            "relativeHumidity" to { it.relativeHumidity },
            "precipitation" to { it.precipitation },
            "condition" to { it.condition },
            "windSpeed" to { it.windSpeed },
            "windGusts" to { it.windGusts },
            "visibility" to { it.visibility },
        )

    private val hourlySeries: Map<String, (HourlyForecast) -> Any?> =
        mapOf(
            "temperature" to { it.temperature },
            "apparentTemperature" to { it.apparentTemperature },
            "relativeHumidity" to { it.relativeHumidity },
            "precipitationProbability" to { it.precipitationProbability },
            "precipitation" to { it.precipitation },
            "rain" to { it.rain },
            "snowfall" to { it.snowfall },
            "visibility" to { it.visibility },
            "windSpeed" to { it.windSpeed },
            "windGusts" to { it.windGusts },
            "condition" to { it.condition },
        )

    private val dailySeries: Map<String, (DailyForecast) -> Any?> =
        mapOf(
            "temperatureMax" to { it.temperatureMax },
            "temperatureMin" to { it.temperatureMin },
            "precipitationProbabilityMax" to { it.precipitationProbabilityMax },
            "condition" to { it.condition },
            "sunrise" to { it.sunrise },
            "sunset" to { it.sunset },
        )
}
