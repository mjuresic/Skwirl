package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.time.hourBucketStart
import com.mobile.skwirl.core.domain.time.toLocalDateIn
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.CurrentConditions
import com.mobile.skwirl.core.domain.weather.DailyForecast
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Percent
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherSource
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

internal val Zagreb =
    Place(
        name = "Zagreb",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(45.815, 15.982),
        country = "Croatia",
    )

/** UTC+05:45: its local hours do not start on UTC hours. */
internal val Kathmandu =
    Place(
        name = "Kathmandu",
        timeZone = ZoneId.of("Asia/Kathmandu"),
        coordinates = Coordinates.of(27.7172, 85.324),
        country = "Nepal",
    )

/** 14:00 in Zagreb (summer time) on Monday 15 June 2026. */
internal val Retrieved: Instant = Instant.parse("2026-06-15T12:00:00Z")

internal fun hourlyEntry(
    time: Instant,
    temperature: Double? = 20.0,
    precipitationProbability: Int? = 10,
    visibility: Double? = 24_140.0,
    apparentTemperature: Double? = null,
) = HourlyForecast(
    time = time,
    temperature = Celsius.orNull(temperature),
    precipitationProbability = Percent.orNull(precipitationProbability),
    precipitation = null,
    rain = null,
    snowfall = null,
    visibility = Metres.orNull(visibility),
    windSpeed = KmPerHour(9.0),
    windGusts = KmPerHour(20.0),
    condition = WeatherCondition.Known.OVERCAST,
    apparentTemperature = Celsius.orNull(apparentTemperature),
)

internal fun currentBlock(validAt: Instant) =
    CurrentConditions(
        validAt = validAt,
        temperature = Celsius(18.4),
        apparentTemperature = Celsius(16.0),
        relativeHumidity = Percent(62),
        precipitation = null,
        condition = WeatherCondition.Known.PARTLY_CLOUDY,
        windSpeed = KmPerHour(14.0),
        windGusts = KmPerHour(31.0),
    )

/** Hourly entries and daily rows that start on the local hour and date of [retrievedAt]. */
internal fun forecast(
    place: Place = Zagreb,
    retrievedAt: Instant = Retrieved,
    current: CurrentConditions? = currentBlock(retrievedAt),
    hours: Int = 72,
    days: Int = 8,
): Forecast {
    val firstHour = retrievedAt.hourBucketStart(place.timeZone)
    val today = retrievedAt.toLocalDateIn(place.timeZone)
    return Forecast.create(
        place = place,
        source = WeatherSource.OpenMeteo,
        retrievedAt = retrievedAt,
        current = current,
        hourly = List(hours) { hourlyEntry(firstHour.plus(it.toLong(), ChronoUnit.HOURS)) },
        daily =
            List(days) {
                val date = today.plusDays(it.toLong())
                DailyForecast(
                    date = date,
                    temperatureMax = Celsius(21.0 + it),
                    temperatureMin = Celsius(12.0 + it),
                    precipitationProbabilityMax = Percent(30),
                    condition = WeatherCondition.Known.SLIGHT_RAIN,
                    sunrise = date.atTime(5, 10).atZone(place.timeZone).toInstant(),
                    sunset = date.atTime(20, 45).atZone(place.timeZone).toInstant(),
                )
            },
    )
}

internal fun snapshot(
    forecast: Forecast,
    isRefreshing: Boolean = false,
    lastError: WeatherError? = null,
) = ForecastSnapshot(
    place = forecast.place,
    forecast = forecast,
    freshness = forecast.evaluateFreshness(Clock.fixed(forecast.retrievedAt, ZoneOffset.UTC)),
    isRefreshing = isRefreshing,
    lastError = lastError,
)

internal fun emptySnapshot(
    place: Place = Zagreb,
    isRefreshing: Boolean = false,
    lastError: WeatherError? = null,
) = ForecastSnapshot(place = place, forecast = null, freshness = null, isRefreshing = isRefreshing, lastError = lastError)
