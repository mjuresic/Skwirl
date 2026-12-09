package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.designsystem.component.MascotPose
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.domain.weather.WeatherCategory
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Test

class MascotPoseSelectorTest {
    private fun conditionOf(category: WeatherCategory): WeatherCondition =
        WeatherCondition.Known.entries.firstOrNull { it.category == category } ?: WeatherCondition.Unknown(UNMAPPED_WMO_CODE)

    private fun pose(
        category: WeatherCategory? = WeatherCategory.OVERCAST,
        temperature: Double? = MILD,
        feelsLike: Double? = null,
        wind: Double? = CALM,
        gusts: Double? = null,
        daypart: Daypart = Daypart.DAY,
    ) = mascotPoseFor(MascotWeather(category?.let(::conditionOf), temperature, feelsLike, wind, gusts), daypart)

    @Test
    fun freezingPrecipitationIsIceWhateverTheTemperature() {
        listOf(WeatherCategory.FREEZING_DRIZZLE, WeatherCategory.FREEZING_RAIN).forEach {
            assertEquals(MascotPose.ICE, pose(it, temperature = 4.0))
            assertEquals(MascotPose.ICE, pose(it, temperature = null, wind = 80.0))
        }
    }

    @Test
    fun snowWinsOverWindAndCold() {
        listOf(WeatherCategory.SNOW, WeatherCategory.SNOW_SHOWERS).forEach {
            assertEquals(MascotPose.SNOW, pose(it, temperature = -8.0, gusts = 90.0))
        }
    }

    @Test
    fun rainIsRainAboveZeroAndIceAtOrBelowIt() {
        val wet = listOf(WeatherCategory.DRIZZLE, WeatherCategory.RAIN, WeatherCategory.RAIN_SHOWERS, WeatherCategory.THUNDERSTORM)
        wet.forEach {
            assertEquals(MascotPose.RAIN, pose(it, temperature = 0.1))
            assertEquals(MascotPose.ICE, pose(it, temperature = MASCOT_ICE_CELSIUS))
            assertEquals(MascotPose.ICE, pose(it, temperature = -3.0))
            // The air decides freezing, not the felt temperature; an unknown temperature is plain rain.
            assertEquals(MascotPose.RAIN, pose(it, temperature = 2.0, feelsLike = -4.0))
            assertEquals(MascotPose.RAIN, pose(it, temperature = null))
            assertEquals(MascotPose.RAIN, pose(it, gusts = 90.0, daypart = Daypart.NIGHT))
        }
    }

    @Test
    fun windFromGustsOrMeanWindAtTheThresholds() {
        assertEquals(MascotPose.WINDY, pose(gusts = MASCOT_WINDY_GUST_KMH))
        assertEquals(MascotPose.CLOUDY, pose(gusts = MASCOT_WINDY_GUST_KMH - 0.1))
        assertEquals(MascotPose.WINDY, pose(wind = MASCOT_WINDY_WIND_KMH))
        assertEquals(MascotPose.CLOUDY, pose(wind = MASCOT_WINDY_WIND_KMH - 0.1, gusts = null))
        // Wind outranks temperature and sky, by night too.
        assertEquals(MascotPose.WINDY, pose(WeatherCategory.CLEAR, temperature = 34.0, wind = 40.0))
        assertEquals(MascotPose.WINDY, pose(WeatherCategory.CLEAR, temperature = -5.0, gusts = 60.0, daypart = Daypart.NIGHT))
    }

    @Test
    fun hotOnlyByDayFromTheFeltTemperature() {
        assertEquals(MascotPose.HOT, pose(WeatherCategory.CLEAR, temperature = MASCOT_HOT_CELSIUS))
        assertEquals(MascotPose.SUNNY, pose(WeatherCategory.CLEAR, temperature = MASCOT_HOT_CELSIUS - 0.1))
        assertEquals(MascotPose.HOT, pose(WeatherCategory.OVERCAST, temperature = 26.0, feelsLike = 31.0))
        assertEquals(MascotPose.SUNNY, pose(WeatherCategory.CLEAR, temperature = 30.0, feelsLike = 27.0))
        assertEquals(MascotPose.WELCOME, pose(WeatherCategory.CLEAR, temperature = 30.0, daypart = Daypart.NIGHT))
    }

    @Test
    fun coldAtOrBelowThreeDegreesFeltByDayOrNight() {
        assertEquals(MascotPose.COLD, pose(WeatherCategory.CLEAR, temperature = MASCOT_COLD_CELSIUS))
        assertEquals(MascotPose.SUNNY, pose(WeatherCategory.CLEAR, temperature = MASCOT_COLD_CELSIUS + 0.1))
        assertEquals(MascotPose.COLD, pose(WeatherCategory.OVERCAST, temperature = 6.0, feelsLike = 1.0))
        assertEquals(MascotPose.COLD, pose(WeatherCategory.FOG, temperature = -2.0, daypart = Daypart.NIGHT))
    }

    @Test
    fun theSkyDecidesInMildCalmWeather() {
        assertEquals(MascotPose.SUNNY, pose(WeatherCategory.CLEAR))
        assertEquals(MascotPose.SUNNY, pose(WeatherCategory.PARTLY_CLOUDY))
        assertEquals(MascotPose.CLOUDY, pose(WeatherCategory.OVERCAST))
        assertEquals(MascotPose.CLOUDY, pose(WeatherCategory.FOG))
        assertEquals(MascotPose.CLOUDY, pose(WeatherCategory.OVERCAST, daypart = Daypart.NIGHT))
        // No sunglasses at night: a clear night waves hello.
        assertEquals(MascotPose.WELCOME, pose(WeatherCategory.CLEAR, daypart = Daypart.NIGHT))
        assertEquals(MascotPose.WELCOME, pose(WeatherCategory.PARTLY_CLOUDY, daypart = Daypart.NIGHT))
    }

    @Test
    fun unknownOrMissingDataFallsBackToWelcome() {
        assertEquals(MascotPose.WELCOME, pose(WeatherCategory.UNKNOWN))
        assertEquals(MascotPose.WELCOME, pose(category = null, temperature = null, wind = null))
        // Missing values skip their rule instead of matching it.
        assertEquals(MascotPose.SUNNY, pose(WeatherCategory.CLEAR, temperature = null, wind = null))
    }

    @Test
    fun everyPoseIsReachableAndHasItsOwnLine() {
        val reached =
            WeatherCategory.entries
                .flatMap { category ->
                    listOf(-5.0, MILD, 32.0).flatMap { t ->
                        listOf(CALM, 45.0).flatMap { w ->
                            Daypart.entries.map { d -> pose(category, temperature = t, wind = w, daypart = d) }
                        }
                    }
                }.toSet()
        assertEquals(MascotPose.entries.toSet(), reached)
        assertEquals(
            MascotPose.entries.size,
            MascotPose.entries
                .map(::mascotLineRes)
                .toSet()
                .size,
        )
    }

    private companion object {
        const val MILD = 15.0
        const val CALM = 8.0
        const val UNMAPPED_WMO_CODE = 42
    }
}
