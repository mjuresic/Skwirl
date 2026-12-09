package com.mobile.skwirl.feature.weather.dashboard

import androidx.annotation.StringRes
import com.mobile.skwirl.core.designsystem.component.MascotPose
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.domain.weather.WeatherCategory
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.feature.weather.R

/** Gusts from this speed (km/h) make the mascot hold on to its cap; the lower bound of "strong breeze" gusts. */
internal const val MASCOT_WINDY_GUST_KMH = 50.0

/** Mean wind from this speed (km/h), Beaufort 5 ("fresh breeze"), when gusts are not known or lower. */
internal const val MASCOT_WINDY_WIND_KMH = 30.0

/** At or above this felt temperature (°C), by day, the mascot gets its sunglasses. */
internal const val MASCOT_HOT_CELSIUS = 28.0

/** At or below this felt temperature (°C), without precipitation, the mascot wraps itself in its tail. */
internal const val MASCOT_COLD_CELSIUS = 3.0

/** Rain or drizzle at or below this temperature (°C) is shown as ice: it may freeze on contact. */
internal const val MASCOT_ICE_CELSIUS = 0.0

/**
 * The mascot pose for the current conditions. Deterministic and total: the same inputs always give the same pose, and
 * missing values fall through to the next rule. Precipitation decides first (it is what people act on), then wind,
 * then felt temperature, then the sky:
 *
 * 1. freezing drizzle or freezing rain → [MascotPose.ICE];
 * 2. snow or snow showers → [MascotPose.SNOW];
 * 3. drizzle, rain, showers or thunderstorm → [MascotPose.ICE] at or below 0 °C, else [MascotPose.RAIN];
 * 4. gusts ≥ 50 km/h or wind ≥ 30 km/h → [MascotPose.WINDY];
 * 5. feels like ≥ 28 °C by day → [MascotPose.HOT];
 * 6. feels like ≤ 3 °C → [MascotPose.COLD];
 * 7. clear or partly cloudy by day → [MascotPose.SUNNY];
 * 8. overcast or fog → [MascotPose.CLOUDY];
 * 9. anything else (a clear night, an unknown code, no current forecast) → [MascotPose.WELCOME].
 *
 * The temperature is the felt one where known ([MascotWeather.feelsLikeCelsius]), else the air temperature.
 */
internal fun mascotPoseFor(
    weather: MascotWeather,
    daypart: Daypart,
): MascotPose = weather.precipitationPose() ?: weather.dryPose(day = daypart == Daypart.DAY)

/** What the mascot and the sky scene react to: current conditions, temperatures in °C and wind speeds in km/h. Null when unknown. */
internal data class MascotWeather(
    val condition: WeatherCondition?,
    val temperatureCelsius: Double? = null,
    val feelsLikeCelsius: Double? = null,
    val windKmh: Double? = null,
    val gustKmh: Double? = null,
)

/** Gusts ≥ 50 km/h or mean wind ≥ 30 km/h; unknown speeds count as calm. Shared with the sky scene. */
internal val MascotWeather.isWindy: Boolean
    get() = (gustKmh ?: 0.0) >= MASCOT_WINDY_GUST_KMH || (windKmh ?: 0.0) >= MASCOT_WINDY_WIND_KMH

/** Rules 1–3; null without precipitation. */
private fun MascotWeather.precipitationPose(): MascotPose? {
    val category = condition?.category
    val belowFreezing = temperatureCelsius != null && temperatureCelsius <= MASCOT_ICE_CELSIUS
    return when {
        category in FREEZING -> MascotPose.ICE
        category in SNOWING -> MascotPose.SNOW
        category in WET -> if (belowFreezing) MascotPose.ICE else MascotPose.RAIN
        else -> null
    }
}

/** Rules 4–9. */
private fun MascotWeather.dryPose(day: Boolean): MascotPose {
    val category = condition?.category
    // NaN compares false either way, so an unknown felt temperature matches neither hot nor cold.
    val felt = feelsLikeCelsius ?: temperatureCelsius ?: Double.NaN
    return when {
        isWindy -> MascotPose.WINDY
        day && felt >= MASCOT_HOT_CELSIUS -> MascotPose.HOT
        felt <= MASCOT_COLD_CELSIUS -> MascotPose.COLD
        day && category in SUNLIT -> MascotPose.SUNNY
        category in GREY -> MascotPose.CLOUDY
        else -> MascotPose.WELCOME
    }
}

/** The pose for a forecast on screen: current conditions, wind and gusts, and whether it is day at the place. */
internal fun WeatherUiState.Content.mascotPose(daypart: Daypart): MascotPose = mascotPoseFor(nowWeather(), daypart)

/** Current conditions, wind and gusts of a forecast on screen, as the mascot and the sky scene read them. */
internal fun WeatherUiState.Content.nowWeather(): MascotWeather {
    val now = hero.conditions
    return MascotWeather(
        condition = now?.condition,
        temperatureCelsius = now?.temperature?.celsius,
        feelsLikeCelsius = now?.feelsLike?.celsius,
        windKmh = details.wind?.kilometresPerHour,
        gustKmh = details.gusts?.kilometresPerHour,
    )
}

/** The mascot's one-line remark for [pose]: warm, short, and useful on its own (it is read by TalkBack). */
@StringRes
internal fun mascotLineRes(pose: MascotPose): Int =
    when (pose) {
        MascotPose.WELCOME -> R.string.weather_mascot_calm
        MascotPose.SUNNY -> R.string.weather_mascot_sunny
        MascotPose.WINDY -> R.string.weather_mascot_windy
        MascotPose.SNOW -> R.string.weather_mascot_snow
        MascotPose.ICE -> R.string.weather_mascot_ice
        MascotPose.CLOUDY -> R.string.weather_mascot_cloudy
        MascotPose.RAIN -> R.string.weather_mascot_rain
        MascotPose.HOT -> R.string.weather_mascot_hot
        MascotPose.COLD -> R.string.weather_mascot_cold
    }

private val FREEZING = setOf(WeatherCategory.FREEZING_DRIZZLE, WeatherCategory.FREEZING_RAIN)
private val SNOWING = setOf(WeatherCategory.SNOW, WeatherCategory.SNOW_SHOWERS)
private val WET = setOf(WeatherCategory.DRIZZLE, WeatherCategory.RAIN, WeatherCategory.RAIN_SHOWERS, WeatherCategory.THUNDERSTORM)
private val SUNLIT = setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)
private val GREY = setOf(WeatherCategory.OVERCAST, WeatherCategory.FOG)
