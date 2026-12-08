package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.AgeUi
import com.mobile.skwirl.feature.weather.dashboard.AgeUnit
import com.mobile.skwirl.feature.weather.dashboard.PercentUi
import com.mobile.skwirl.feature.weather.dashboard.TemperatureUi
import com.mobile.skwirl.feature.weather.dashboard.TimestampUi

// Visible and spoken texts of the dashboard. Missing values show "—" and are spoken as "not available", never as 0.

/** "—" for a missing value. */
@Composable
internal fun missing(): String = stringResource(R.string.weather_value_missing)

/** "18°" (U+2212 for negatives) or "—". */
@Composable
internal fun TemperatureUi?.short(): String = this?.shortText?.withMinusSign() ?: missing()

/** "16°C" or "—". */
@Composable
internal fun TemperatureUi?.full(): String = this?.text?.withMinusSign() ?: missing()

/** "62%" or "—". */
@Composable
internal fun PercentUi?.display(): String = this?.text ?: missing()

/** "12:10", or "14 Jun, 12:10" when it is not today at the place. */
@Composable
internal fun TimestampUi.display(): String = date?.let { stringResource(R.string.weather_date_time, it, time) } ?: time

/** "just now", "5 min ago", "2 h ago", "3 days ago". */
@Composable
internal fun AgeUi.display(): String =
    when (unit) {
        AgeUnit.JUST_NOW -> stringResource(R.string.weather_age_just_now)
        AgeUnit.MINUTES -> pluralStringResource(R.plurals.weather_age_minutes, amount, amount)
        AgeUnit.HOURS -> pluralStringResource(R.plurals.weather_age_hours, amount, amount)
        AgeUnit.DAYS -> pluralStringResource(R.plurals.weather_age_days, amount, amount)
    }

/** Splits "14 km/h" into the number and the unit, so the unit can be set smaller. */
internal fun String.valueAndUnit(): Pair<String, String?> {
    val space = lastIndexOf(' ')
    return if (space < 0) this to null else substring(0, space) to substring(space + 1)
}
