package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.designsystem.component.WeatherScene
import com.mobile.skwirl.core.designsystem.component.WeatherSceneSpec
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.domain.weather.PrecipitationIntensity
import com.mobile.skwirl.core.domain.weather.WeatherCategory

/** Gusts at which the wind scene reaches full pace (km/h): the lower bound of storm-force gusts. */
internal const val SCENE_FULL_WIND_GUST_KMH = 90.0

/**
 * The brief sky animation for the current conditions. Deterministic and total, in the mascot's order (precipitation,
 * then wind, then the sky):
 *
 * 1. thunderstorm → [WeatherScene.STORM] (full intensity);
 * 2. drizzle, rain, showers, freezing drizzle or rain → [WeatherScene.RAIN], heavier with the WMO intensity;
 * 3. snow or snow showers → [WeatherScene.SNOW], heavier with the WMO intensity;
 * 4. windy, as for the mascot → [WeatherScene.WIND], faster with stronger gusts;
 * 5. clear or partly cloudy by day → [WeatherScene.SUN];
 * 6. clear at night → [WeatherScene.STARS];
 * 7. partly cloudy at night, overcast or fog → [WeatherScene.CLOUDS];
 * 8. anything else (unknown code, no current forecast) → [WeatherScene.NONE].
 */
internal fun weatherSceneFor(
    weather: MascotWeather,
    daypart: Daypart,
): WeatherSceneSpec {
    val condition = weather.condition
    val category = condition?.category
    val precipitation = condition?.intensity.sceneIntensity()
    val day = daypart == Daypart.DAY
    return when {
        category == WeatherCategory.THUNDERSTORM -> WeatherSceneSpec(WeatherScene.STORM, intensity = 1f)
        category in RAINING -> WeatherSceneSpec(WeatherScene.RAIN, precipitation)
        category in SNOWING_SCENE -> WeatherSceneSpec(WeatherScene.SNOW, precipitation)
        weather.isWindy -> WeatherSceneSpec(WeatherScene.WIND, weather.windIntensity())
        day && category in SUNLIT_SCENE -> WeatherSceneSpec(WeatherScene.SUN)
        category == WeatherCategory.CLEAR -> WeatherSceneSpec(WeatherScene.STARS)
        category in CLOUDED_SCENE -> WeatherSceneSpec(WeatherScene.CLOUDS)
        else -> WeatherSceneSpec.None
    }
}

/** The scene for a forecast on screen. */
internal fun WeatherUiState.Content.weatherScene(daypart: Daypart): WeatherSceneSpec = weatherSceneFor(nowWeather(), daypart)

private fun PrecipitationIntensity?.sceneIntensity(): Float =
    when (this) {
        PrecipitationIntensity.LIGHT -> LIGHT_INTENSITY
        PrecipitationIntensity.HEAVY -> 1f
        else -> WeatherSceneSpec.DEFAULT_INTENSITY
    }

/** 0 at the windy threshold, 1 from storm-force gusts. */
private fun MascotWeather.windIntensity(): Float {
    val gust = maxOf(gustKmh ?: 0.0, (windKmh ?: 0.0) * MASCOT_WINDY_GUST_KMH / MASCOT_WINDY_WIND_KMH)
    return ((gust - MASCOT_WINDY_GUST_KMH) / (SCENE_FULL_WIND_GUST_KMH - MASCOT_WINDY_GUST_KMH)).toFloat().coerceIn(0f, 1f)
}

private const val LIGHT_INTENSITY = 0.25f
private val RAINING =
    setOf(
        WeatherCategory.DRIZZLE,
        WeatherCategory.RAIN,
        WeatherCategory.RAIN_SHOWERS,
        WeatherCategory.FREEZING_DRIZZLE,
        WeatherCategory.FREEZING_RAIN,
    )
private val SNOWING_SCENE = setOf(WeatherCategory.SNOW, WeatherCategory.SNOW_SHOWERS)
private val SUNLIT_SCENE = setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)
private val CLOUDED_SCENE = setOf(WeatherCategory.PARTLY_CLOUDY, WeatherCategory.OVERCAST, WeatherCategory.FOG)
