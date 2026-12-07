package com.mobile.skwirl.core.data.weather.openmeteo

import com.mobile.skwirl.core.domain.weather.CurrentConditions
import com.mobile.skwirl.core.domain.weather.DailyForecast
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.Percent
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import java.time.Instant
import kotlin.math.roundToInt

// Conversions of single provider values. Anything that cannot be read faithfully becomes `null`.

internal const val SECONDS_PER_DAY = 86_400L

/** 9999-12-31T23:59:59Z; anything later (or before 1970) is not a forecast timestamp. */
private const val MAX_EPOCH_SECONDS = 253_402_300_799L

internal val validEpochSeconds = 0L..MAX_EPOCH_SECONDS

private val PERCENT_RANGE = Percent.MIN_PERCENT.toDouble()..Percent.MAX_PERCENT.toDouble()

// "Has a weather value" means "differs from the same entry with every measurement missing".

internal fun CurrentConditions.hasWeatherValue(): Boolean = this != CurrentConditions(validAt, null, null, null, null, null, null, null)

internal fun HourlyForecast.hasWeatherValue(): Boolean = this != HourlyForecast(time, null, null, null, null, null, null, null, null, null)

/** Sunrise and sunset are astronomy, not weather. */
internal fun DailyForecast.hasWeatherValue(): Boolean =
    copy(sunrise = null, sunset = null) != DailyForecast(date, null, null, null, null, null, null)

/** Zero is treated as "no value", not as 1970. */
internal fun instantOrNull(epochSeconds: Long?): Instant? =
    epochSeconds?.takeIf { it > 0 && it in validEpochSeconds }?.let(Instant::ofEpochSecond)

/** The raw value is range checked, so that rounding cannot turn `-0.4` or `100.4` into a valid percentage. */
internal fun percentOrNull(value: Double?): Percent? = Percent.orNull(value?.takeIf { it in PERCENT_RANGE }?.roundToInt())

/** Unrecognised codes are kept as [WeatherCondition.Unknown]; a fractional number is not a code. */
internal fun conditionOrNull(code: Double?): WeatherCondition? =
    WeatherCondition.fromWmoCodeOrNull(code?.takeIf { it.isFinite() && it % 1.0 == 0.0 }?.toInt())

/**
 * Where the sun does not rise or set that day, Open-Meteo sends the day's start as sunrise and either the same instant
 * (polar night) or the next day's start (polar day) as sunset. Neither is a real event.
 */
internal fun isSunPlaceholder(
    dayStart: Long,
    sunrise: Long?,
    sunset: Long?,
): Boolean =
    (sunrise == null || sunrise == dayStart) &&
        (sunset == null || sunset == dayStart || sunset == dayStart + SECONDS_PER_DAY)
