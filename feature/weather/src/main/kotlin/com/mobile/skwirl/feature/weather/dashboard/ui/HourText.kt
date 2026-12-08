// The visible label and the spoken text of one hour, shared by the curve strip and the list.

package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.HourUi

/** The visible hour label: "Now", "Tomorrow" over "00:00" for the first hour after midnight, otherwise the time. */
@Composable
internal fun HourUi.label(): String =
    when {
        isNow -> stringResource(R.string.weather_hour_now)
        startsTomorrow -> stringResource(R.string.weather_hour_tomorrow) + "\n" + time
        else -> time
    }

/** SCREENS.md §1.5 item 5: "16:00, overcast, 17 degrees Celsius, 40 percent chance of precipitation." */
@Composable
internal fun HourUi.spoken(): String {
    val time =
        when {
            isNow -> stringResource(R.string.weather_hour_now_spoken, time)
            startsTomorrow -> stringResource(R.string.weather_hour_tomorrow_time, time)
            else -> time
        }
    return stringResource(
        R.string.weather_spoken_hour,
        time,
        stringResource(condition.labelRes()).lowercase(),
        temperature.spoken(stringResource(R.string.weather_spoken_temperature_missing)),
        precipitationProbability.spokenPrecipitation(),
    )
}
