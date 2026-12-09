package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.DistanceUnit
import com.mobile.skwirl.feature.weather.dashboard.PercentUi
import com.mobile.skwirl.feature.weather.dashboard.SpeedUi
import com.mobile.skwirl.feature.weather.dashboard.TemperatureUi
import com.mobile.skwirl.feature.weather.dashboard.VisibilityUi
import kotlin.math.abs
import kotlin.math.roundToInt

/** "18 degrees Celsius" or [missingText]. */
@Composable
internal fun TemperatureUi?.spoken(missingText: String = stringResource(R.string.weather_not_available)): String =
    this?.let { pluralStringResource(R.plurals.weather_spoken_degrees_celsius, abs(it.degrees), it.degrees) } ?: missingText

/** "16" (the unit was said before) or "not available". */
@Composable
internal fun TemperatureUi?.spokenNumber(): String = this?.shortText?.removeSuffix("°") ?: stringResource(R.string.weather_not_available)

/** "40 percent chance of precipitation" or "chance of precipitation not available". */
@Composable
internal fun PercentUi?.spokenPrecipitation(): String =
    this?.let { pluralStringResource(R.plurals.weather_spoken_precipitation, it.value, it.value) }
        ?: stringResource(R.string.weather_spoken_precipitation_missing)

/** "62 percent" or "not available". */
@Composable
internal fun PercentUi?.spokenPercent(): String =
    this?.let { pluralStringResource(R.plurals.weather_spoken_percent, it.value, it.value) }
        ?: stringResource(R.string.weather_not_available)

/** "14 kilometres per hour" or "not available". */
@Composable
internal fun SpeedUi?.spoken(): String =
    this?.let { pluralStringResource(R.plurals.weather_spoken_kmh, it.rounded, it.rounded) }
        ?: stringResource(R.string.weather_not_available)

/** "10 kilometres" or "800 metres". */
@Composable
internal fun VisibilityUi.spoken(): String =
    when (unit) {
        DistanceUnit.KILOMETRES -> {
            val number = text.substringBefore(' ')
            if (amount % 1.0 == 0.0) {
                pluralStringResource(R.plurals.weather_spoken_whole_km, amount.roundToInt(), number)
            } else {
                stringResource(R.string.weather_spoken_km, number)
            }
        }

        DistanceUnit.METRES -> {
            amount.roundToInt().let { pluralStringResource(R.plurals.weather_spoken_metres, it, it) }
        }
    }
