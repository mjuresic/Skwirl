package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.data.weather.openmeteo.hasWeatherValue
import com.mobile.skwirl.core.domain.journey.CheckpointForecast
import com.mobile.skwirl.core.domain.journey.RouteWeatherSample
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherSource
import java.time.Duration
import java.time.Instant

internal data class HourlyCheckpointForecast(
    private val hours: List<HourlyForecast> = emptyList(),
    override val retrievedAt: Instant? = null,
    override val expiresAt: Instant? = null,
    override val refreshError: WeatherError? = null,
) : CheckpointForecast {
    override val source: WeatherSource = WeatherSource.OpenMeteo

    /**
     * Round to the nearest UTC bucket, using the later bucket at a tie. Interpolate continuous
     * fields only across adjacent hours with two measurements. Precipitation depths keep their
     * provider meaning as preceding-hour totals. Codes and hourly peak gusts stay with their bucket.
     */
    override fun sample(arrival: Instant): RouteWeatherSample? {
        val index = hours.binarySearchBy(arrival) { it.time }
        if (index >= 0) {
            val exact = hours[index]
            return exact.takeIf { it.hasWeatherValue() }?.let { RouteWeatherSample(it, listOf(it)) }
        }

        val insertionPoint = index.inv()
        val before = hours.getOrNull(insertionPoint - 1)
        val after = hours.getOrNull(insertionPoint)
        return when {
            before == null || after == null -> null
            Duration.between(before.time, after.time) != HOUR -> null
            !before.hasWeatherValue() && !after.hasWeatherValue() -> null
            else -> between(before, after, arrival)
        }
    }

    private fun between(
        before: HourlyForecast,
        after: HourlyForecast,
        arrival: Instant,
    ): RouteWeatherSample {
        val fraction = Duration.between(before.time, arrival).toNanos().toDouble() / HOUR.toNanos()
        val nearest =
            when {
                !before.hasWeatherValue() -> after
                !after.hasWeatherValue() -> before
                fraction < HALF_HOUR_FRACTION -> before
                else -> after
            }

        fun interpolate(
            start: Double?,
            end: Double?,
        ): Double? = if (start != null && end != null) start * (1.0 - fraction) + end * fraction else null

        val weather =
            nearest.copy(
                temperature = Celsius.orNull(interpolate(before.temperature?.value, after.temperature?.value)),
                visibility = Metres.orNull(interpolate(before.visibility?.value, after.visibility?.value)),
                windSpeed = KmPerHour.orNull(interpolate(before.windSpeed?.value, after.windSpeed?.value)),
            )
        return RouteWeatherSample(weather, listOf(before, after))
    }

    private companion object {
        val HOUR: Duration = Duration.ofHours(1)
        const val HALF_HOUR_FRACTION = 0.5
    }
}
