package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.time.hourBucketStart
import com.mobile.skwirl.core.domain.time.toLocalDateIn
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.CurrentConditions
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Percent
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The values to present as "now", from one source so they share one valid time. */
internal data class CurrentReading(
    val validAt: Instant,
    val temperature: Celsius?,
    val feelsLike: Celsius?,
    val humidity: Percent?,
    val condition: WeatherCondition?,
    val wind: KmPerHour?,
    val gusts: KmPerHour?,
)

/**
 * A [forecast] seen at one instant, so that every section agrees on the current hour, today and freshness even when the
 * real clock moves while they are built.
 *
 * The cached current block is shown only if it is valid within the current hour; one from an earlier or a later hour
 * (a clock that was set back) gives way to the current hour's hourly entry, and values that lacks stay missing. Beyond
 * coverage nothing is presented as current.
 */
internal class ForecastMoment(
    val forecast: Forecast,
    val now: Instant,
) {
    val zone = forecast.place.timeZone

    /** Fixed at [now], for the domain queries that take a clock. */
    val clock: Clock = Clock.fixed(now, ZoneOffset.UTC)
    val today = now.toLocalDateIn(zone)
    val hourStart = now.hourBucketStart(zone)
    val freshness = forecast.evaluateFreshness(clock)
    val currentHour: HourlyForecast? = forecast.currentHourForecast(clock)

    private val shownBlock: CurrentConditions? =
        forecast.current?.takeIf { !freshness.isBeyondCoverage && it.validAt.hourBucketStart(zone) == hourStart }

    val showsCurrentBlock: Boolean = shownBlock != null

    /** The data presented as "now" is out of date: the dashboard's staleness rule (60 min forecast, 15 min shown block). */
    val isStale: Boolean = freshness.isForecastStale || (showsCurrentBlock && freshness.isCurrentStale)

    val reading: CurrentReading? = shownBlock?.toReading() ?: currentHour?.toReading()

    private fun CurrentConditions.toReading() =
        CurrentReading(validAt, temperature, apparentTemperature, relativeHumidity, condition, windSpeed, windGusts)

    private fun HourlyForecast.toReading() =
        CurrentReading(time, temperature, apparentTemperature, relativeHumidity, condition, windSpeed, windGusts)
}
