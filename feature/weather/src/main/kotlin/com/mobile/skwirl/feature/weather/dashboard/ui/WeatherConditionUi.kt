package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.annotation.StringRes
import com.mobile.skwirl.core.designsystem.icon.WeatherIconType
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.domain.weather.WeatherCategory
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.feature.weather.R
import java.time.Duration
import java.time.Instant

/** The design system artwork for a forecast condition; `null` (no data) and unknown codes show the "?" glyph. */
internal fun WeatherCondition?.iconType(): WeatherIconType =
    when (this?.category) {
        WeatherCategory.CLEAR -> WeatherIconType.CLEAR
        WeatherCategory.PARTLY_CLOUDY -> WeatherIconType.PARTLY_CLOUDY
        WeatherCategory.OVERCAST -> WeatherIconType.CLOUDY
        WeatherCategory.FOG -> WeatherIconType.FOG
        WeatherCategory.DRIZZLE -> WeatherIconType.DRIZZLE
        WeatherCategory.FREEZING_DRIZZLE, WeatherCategory.FREEZING_RAIN -> WeatherIconType.FREEZING_RAIN
        WeatherCategory.RAIN -> WeatherIconType.RAIN
        WeatherCategory.RAIN_SHOWERS -> WeatherIconType.SHOWERS
        WeatherCategory.SNOW, WeatherCategory.SNOW_SHOWERS -> WeatherIconType.SNOW
        WeatherCategory.THUNDERSTORM -> WeatherIconType.THUNDERSTORM
        WeatherCategory.UNKNOWN, null -> WeatherIconType.UNKNOWN
    }

/** The written condition: one label per WMO code, "Condition unknown" for others, "Condition not available" for none. */
@StringRes
internal fun WeatherCondition?.labelRes(): Int =
    when (this) {
        null -> R.string.weather_condition_missing
        is WeatherCondition.Unknown -> R.string.weather_condition_unknown
        is WeatherCondition.Known -> knownLabels.getValue(this)
    }

private val knownLabels: Map<WeatherCondition.Known, Int> =
    mapOf(
        WeatherCondition.Known.CLEAR_SKY to R.string.weather_condition_clear,
        WeatherCondition.Known.MAINLY_CLEAR to R.string.weather_condition_mainly_clear,
        WeatherCondition.Known.PARTLY_CLOUDY to R.string.weather_condition_partly_cloudy,
        WeatherCondition.Known.OVERCAST to R.string.weather_condition_overcast,
        WeatherCondition.Known.FOG to R.string.weather_condition_fog,
        WeatherCondition.Known.DEPOSITING_RIME_FOG to R.string.weather_condition_rime_fog,
        WeatherCondition.Known.LIGHT_DRIZZLE to R.string.weather_condition_light_drizzle,
        WeatherCondition.Known.MODERATE_DRIZZLE to R.string.weather_condition_drizzle,
        WeatherCondition.Known.DENSE_DRIZZLE to R.string.weather_condition_dense_drizzle,
        WeatherCondition.Known.LIGHT_FREEZING_DRIZZLE to R.string.weather_condition_light_freezing_drizzle,
        WeatherCondition.Known.DENSE_FREEZING_DRIZZLE to R.string.weather_condition_dense_freezing_drizzle,
        WeatherCondition.Known.SLIGHT_RAIN to R.string.weather_condition_light_rain,
        WeatherCondition.Known.MODERATE_RAIN to R.string.weather_condition_rain,
        WeatherCondition.Known.HEAVY_RAIN to R.string.weather_condition_heavy_rain,
        WeatherCondition.Known.LIGHT_FREEZING_RAIN to R.string.weather_condition_light_freezing_rain,
        WeatherCondition.Known.HEAVY_FREEZING_RAIN to R.string.weather_condition_heavy_freezing_rain,
        WeatherCondition.Known.SLIGHT_SNOW_FALL to R.string.weather_condition_light_snow,
        WeatherCondition.Known.MODERATE_SNOW_FALL to R.string.weather_condition_snow,
        WeatherCondition.Known.HEAVY_SNOW_FALL to R.string.weather_condition_heavy_snow,
        WeatherCondition.Known.SNOW_GRAINS to R.string.weather_condition_snow_grains,
        WeatherCondition.Known.SLIGHT_RAIN_SHOWERS to R.string.weather_condition_light_showers,
        WeatherCondition.Known.MODERATE_RAIN_SHOWERS to R.string.weather_condition_showers,
        WeatherCondition.Known.VIOLENT_RAIN_SHOWERS to R.string.weather_condition_violent_showers,
        WeatherCondition.Known.SLIGHT_SNOW_SHOWERS to R.string.weather_condition_light_snow_showers,
        WeatherCondition.Known.HEAVY_SNOW_SHOWERS to R.string.weather_condition_heavy_snow_showers,
        WeatherCondition.Known.THUNDERSTORM to R.string.weather_condition_thunderstorm,
        WeatherCondition.Known.THUNDERSTORM_WITH_SLIGHT_HAIL to R.string.weather_condition_thunderstorm_slight_hail,
        WeatherCondition.Known.HEAVY_THUNDERSTORM to R.string.weather_condition_heavy_thunderstorm,
        WeatherCondition.Known.THUNDERSTORM_WITH_HEAVY_HAIL to R.string.weather_condition_thunderstorm_heavy_hail,
    )

private val OneDay: Duration = Duration.ofDays(1)

/**
 * Day or night at [instant] (VISUAL_DIRECTION.md §3.1): night from [sunset] until the next sunrise. Today's [sunrise] and
 * [sunset] are moved by whole days to the day of [instant], so the same pair also serves tomorrow's hours (sun times
 * move by a minute or two a day). Day when either is missing (polar day or night, partial data) or out of order.
 * The boundaries: exactly at sunrise is day, exactly at sunset is night.
 */
internal fun daypartAt(
    instant: Instant,
    sunrise: Instant?,
    sunset: Instant?,
): Daypart {
    if (sunrise == null || sunset == null || !sunset.isAfter(sunrise)) return Daypart.DAY
    val days = Math.floorDiv(Duration.between(sunrise, instant).seconds, OneDay.seconds)
    val sunsetThatDay = sunset.plus(OneDay.multipliedBy(days))
    return if (instant.isBefore(sunsetThatDay)) Daypart.DAY else Daypart.NIGHT
}

/** Shows negative temperatures with U+2212 MINUS SIGN, as the type rules ask (VISUAL_DIRECTION.md §2). */
internal fun String.withMinusSign(): String = replace('-', '−')
