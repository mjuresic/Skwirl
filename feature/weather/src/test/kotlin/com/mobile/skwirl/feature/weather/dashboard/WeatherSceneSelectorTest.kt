package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.designsystem.component.WeatherScene
import com.mobile.skwirl.core.designsystem.component.WeatherSceneSpec
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.domain.weather.WeatherCategory
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherSceneSelectorTest {
    private fun scene(
        condition: WeatherCondition?,
        wind: Double? = CALM,
        gusts: Double? = null,
        daypart: Daypart = Daypart.DAY,
    ) = weatherSceneFor(MascotWeather(condition, temperatureCelsius = MILD, windKmh = wind, gustKmh = gusts), daypart)

    private fun first(category: WeatherCategory) = WeatherCondition.Known.entries.first { it.category == category }

    @Test
    fun stormsAreFullIntensityByDayAndNight() {
        Daypart.entries.forEach {
            assertEquals(WeatherSceneSpec(WeatherScene.STORM, 1f), scene(first(WeatherCategory.THUNDERSTORM), gusts = 90.0, daypart = it))
        }
    }

    @Test
    fun rainAndSnowFollowTheReportedIntensity() {
        assertEquals(WeatherSceneSpec(WeatherScene.RAIN, 0.25f), scene(WeatherCondition.Known.LIGHT_DRIZZLE))
        assertEquals(WeatherSceneSpec(WeatherScene.RAIN, 1f), scene(WeatherCondition.Known.DENSE_DRIZZLE))
        listOf(WeatherCategory.RAIN, WeatherCategory.RAIN_SHOWERS, WeatherCategory.FREEZING_DRIZZLE, WeatherCategory.FREEZING_RAIN)
            .forEach { assertEquals(WeatherScene.RAIN, scene(first(it), gusts = 90.0).scene) }
        WeatherCondition.Known.entries.filter { it.category == WeatherCategory.SNOW }.forEach { snow ->
            val spec = scene(snow)
            assertEquals(WeatherScene.SNOW, spec.scene)
            assertTrue(spec.intensity in 0f..1f)
        }
        assertEquals(WeatherScene.SNOW, scene(first(WeatherCategory.SNOW_SHOWERS), gusts = 90.0).scene)
    }

    @Test
    fun windUsesTheMascotThresholdAndSpeedsUpWithGusts() {
        val clear = first(WeatherCategory.CLEAR)
        assertEquals(WeatherSceneSpec(WeatherScene.WIND, 0f), scene(clear, gusts = MASCOT_WINDY_GUST_KMH))
        assertEquals(WeatherSceneSpec(WeatherScene.WIND, 1f), scene(clear, gusts = SCENE_FULL_WIND_GUST_KMH + 20))
        assertEquals(WeatherScene.WIND, scene(clear, wind = MASCOT_WINDY_WIND_KMH, daypart = Daypart.NIGHT).scene)
        assertEquals(WeatherScene.SUN, scene(clear, gusts = MASCOT_WINDY_GUST_KMH - 0.1).scene)
        val gentle = scene(clear, gusts = 60.0).intensity
        val strong = scene(clear, gusts = 80.0).intensity
        assertTrue(gentle < strong)
    }

    @Test
    fun theSkyDecidesInCalmDryWeather() {
        assertEquals(WeatherScene.SUN, scene(first(WeatherCategory.CLEAR)).scene)
        assertEquals(WeatherScene.SUN, scene(first(WeatherCategory.PARTLY_CLOUDY)).scene)
        assertEquals(WeatherScene.STARS, scene(first(WeatherCategory.CLEAR), daypart = Daypart.NIGHT).scene)
        assertEquals(WeatherScene.CLOUDS, scene(first(WeatherCategory.PARTLY_CLOUDY), daypart = Daypart.NIGHT).scene)
        Daypart.entries.forEach {
            assertEquals(WeatherScene.CLOUDS, scene(first(WeatherCategory.OVERCAST), daypart = it).scene)
            assertEquals(WeatherScene.CLOUDS, scene(first(WeatherCategory.FOG), daypart = it).scene)
        }
    }

    @Test
    fun unknownOrMissingConditionsStayStill() {
        assertEquals(WeatherSceneSpec.None, scene(WeatherCondition.Unknown(UNMAPPED_WMO_CODE)))
        assertEquals(WeatherSceneSpec.None, scene(null, wind = null))
        // Wind alone still shows, even without a condition code.
        assertEquals(WeatherScene.WIND, scene(null, gusts = 70.0).scene)
    }

    @Test
    fun everySceneIsReachable() {
        val reached =
            (WeatherCondition.Known.entries + WeatherCondition.Unknown(UNMAPPED_WMO_CODE))
                .flatMap { c -> listOf(CALM, 45.0).flatMap { w -> Daypart.entries.map { d -> scene(c, wind = w, daypart = d).scene } } }
                .toSet()
        assertEquals(WeatherScene.entries.toSet(), reached)
    }

    private companion object {
        const val MILD = 15.0
        const val CALM = 8.0
        const val UNMAPPED_WMO_CODE = 42
    }
}
