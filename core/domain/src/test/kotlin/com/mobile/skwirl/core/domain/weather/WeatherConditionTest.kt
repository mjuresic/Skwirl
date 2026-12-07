package com.mobile.skwirl.core.domain.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherConditionTest {
    private data class ExpectedWmo(
        val code: Int,
        val expected: WeatherCondition.Known,
        val category: WeatherCategory,
        val precipitationKind: PrecipitationKind,
        val intensity: PrecipitationIntensity,
    )

    @Test
    fun mapsAll29DocumentedOpenMeteoWmoCodes() {
        assertEquals(WeatherCondition.Known.entries.size, EXPECTED_WMO_TABLE.size)
        for (row in EXPECTED_WMO_TABLE) {
            val mapped = WeatherCondition.fromWmoCode(row.code)
            assertEquals("Code ${row.code}", row.expected, mapped)
            assertEquals(row.code, mapped.wmoCode)
            assertEquals(row.category, mapped.category)
            assertEquals(row.precipitationKind, mapped.precipitationKind)
            assertEquals(row.intensity, mapped.intensity)
        }
    }

    @Test
    fun unrecognisedCodesMapToUnknownPreservingRawCode() {
        val unknownCodes = listOf(-1, 4, 44, 49, 50, 58, 60, 68, 70, 78, 83, 84, 94, 98, 100, Int.MAX_VALUE)

        for (code in unknownCodes) {
            val mapped = WeatherCondition.fromWmoCode(code)
            assertEquals(WeatherCondition.Unknown(code), mapped)
            assertEquals(code, mapped.wmoCode)
            assertEquals(WeatherCategory.UNKNOWN, mapped.category)
            assertEquals(PrecipitationKind.UNKNOWN, mapped.precipitationKind)
            assertEquals(PrecipitationIntensity.UNKNOWN, mapped.intensity)
        }
    }

    @Test
    fun fromWmoCodeOrNullPreservesNullMissingness() {
        assertNull(WeatherCondition.fromWmoCodeOrNull(null))
        assertEquals(WeatherCondition.Known.OVERCAST, WeatherCondition.fromWmoCodeOrNull(3))
        assertEquals(WeatherCondition.Unknown(42), WeatherCondition.fromWmoCodeOrNull(42))
    }

    @Test
    fun freezingPrecipitationFlagDistinguishesFreezingKinds() {
        assertTrue(PrecipitationKind.FREEZING_DRIZZLE.isFreezing)
        assertTrue(PrecipitationKind.FREEZING_RAIN.isFreezing)
        assertFalse(PrecipitationKind.RAIN.isFreezing)
        assertFalse(PrecipitationKind.SNOW.isFreezing)
        assertFalse(PrecipitationKind.NONE.isFreezing)
        assertFalse(PrecipitationKind.UNKNOWN.isFreezing)
    }

    private companion object {
        val EXPECTED_WMO_TABLE =
            listOf(
                ExpectedWmo(
                    0,
                    WeatherCondition.Known.CLEAR_SKY,
                    WeatherCategory.CLEAR,
                    PrecipitationKind.NONE,
                    PrecipitationIntensity.NONE,
                ),
                ExpectedWmo(
                    1,
                    WeatherCondition.Known.MAINLY_CLEAR,
                    WeatherCategory.PARTLY_CLOUDY,
                    PrecipitationKind.NONE,
                    PrecipitationIntensity.NONE,
                ),
                ExpectedWmo(
                    2,
                    WeatherCondition.Known.PARTLY_CLOUDY,
                    WeatherCategory.PARTLY_CLOUDY,
                    PrecipitationKind.NONE,
                    PrecipitationIntensity.NONE,
                ),
                ExpectedWmo(
                    3,
                    WeatherCondition.Known.OVERCAST,
                    WeatherCategory.OVERCAST,
                    PrecipitationKind.NONE,
                    PrecipitationIntensity.NONE,
                ),
                ExpectedWmo(45, WeatherCondition.Known.FOG, WeatherCategory.FOG, PrecipitationKind.NONE, PrecipitationIntensity.NONE),
                ExpectedWmo(
                    48,
                    WeatherCondition.Known.DEPOSITING_RIME_FOG,
                    WeatherCategory.FOG,
                    PrecipitationKind.NONE,
                    PrecipitationIntensity.NONE,
                ),
                ExpectedWmo(
                    51,
                    WeatherCondition.Known.LIGHT_DRIZZLE,
                    WeatherCategory.DRIZZLE,
                    PrecipitationKind.DRIZZLE,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    53,
                    WeatherCondition.Known.MODERATE_DRIZZLE,
                    WeatherCategory.DRIZZLE,
                    PrecipitationKind.DRIZZLE,
                    PrecipitationIntensity.MODERATE,
                ),
                ExpectedWmo(
                    55,
                    WeatherCondition.Known.DENSE_DRIZZLE,
                    WeatherCategory.DRIZZLE,
                    PrecipitationKind.DRIZZLE,
                    PrecipitationIntensity.HEAVY,
                ),
                ExpectedWmo(
                    56,
                    WeatherCondition.Known.LIGHT_FREEZING_DRIZZLE,
                    WeatherCategory.FREEZING_DRIZZLE,
                    PrecipitationKind.FREEZING_DRIZZLE,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    57,
                    WeatherCondition.Known.DENSE_FREEZING_DRIZZLE,
                    WeatherCategory.FREEZING_DRIZZLE,
                    PrecipitationKind.FREEZING_DRIZZLE,
                    PrecipitationIntensity.HEAVY,
                ),
                ExpectedWmo(
                    61,
                    WeatherCondition.Known.SLIGHT_RAIN,
                    WeatherCategory.RAIN,
                    PrecipitationKind.RAIN,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    63,
                    WeatherCondition.Known.MODERATE_RAIN,
                    WeatherCategory.RAIN,
                    PrecipitationKind.RAIN,
                    PrecipitationIntensity.MODERATE,
                ),
                ExpectedWmo(
                    65,
                    WeatherCondition.Known.HEAVY_RAIN,
                    WeatherCategory.RAIN,
                    PrecipitationKind.RAIN,
                    PrecipitationIntensity.HEAVY,
                ),
                ExpectedWmo(
                    66,
                    WeatherCondition.Known.LIGHT_FREEZING_RAIN,
                    WeatherCategory.FREEZING_RAIN,
                    PrecipitationKind.FREEZING_RAIN,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    67,
                    WeatherCondition.Known.HEAVY_FREEZING_RAIN,
                    WeatherCategory.FREEZING_RAIN,
                    PrecipitationKind.FREEZING_RAIN,
                    PrecipitationIntensity.HEAVY,
                ),
                ExpectedWmo(
                    71,
                    WeatherCondition.Known.SLIGHT_SNOW_FALL,
                    WeatherCategory.SNOW,
                    PrecipitationKind.SNOW,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    73,
                    WeatherCondition.Known.MODERATE_SNOW_FALL,
                    WeatherCategory.SNOW,
                    PrecipitationKind.SNOW,
                    PrecipitationIntensity.MODERATE,
                ),
                ExpectedWmo(
                    75,
                    WeatherCondition.Known.HEAVY_SNOW_FALL,
                    WeatherCategory.SNOW,
                    PrecipitationKind.SNOW,
                    PrecipitationIntensity.HEAVY,
                ),
                ExpectedWmo(
                    77,
                    WeatherCondition.Known.SNOW_GRAINS,
                    WeatherCategory.SNOW,
                    PrecipitationKind.SNOW,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    80,
                    WeatherCondition.Known.SLIGHT_RAIN_SHOWERS,
                    WeatherCategory.RAIN_SHOWERS,
                    PrecipitationKind.RAIN,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    81,
                    WeatherCondition.Known.MODERATE_RAIN_SHOWERS,
                    WeatherCategory.RAIN_SHOWERS,
                    PrecipitationKind.RAIN,
                    PrecipitationIntensity.MODERATE,
                ),
                ExpectedWmo(
                    82,
                    WeatherCondition.Known.VIOLENT_RAIN_SHOWERS,
                    WeatherCategory.RAIN_SHOWERS,
                    PrecipitationKind.RAIN,
                    PrecipitationIntensity.HEAVY,
                ),
                ExpectedWmo(
                    85,
                    WeatherCondition.Known.SLIGHT_SNOW_SHOWERS,
                    WeatherCategory.SNOW_SHOWERS,
                    PrecipitationKind.SNOW,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    86,
                    WeatherCondition.Known.HEAVY_SNOW_SHOWERS,
                    WeatherCategory.SNOW_SHOWERS,
                    PrecipitationKind.SNOW,
                    PrecipitationIntensity.HEAVY,
                ),
                ExpectedWmo(
                    95,
                    WeatherCondition.Known.THUNDERSTORM,
                    WeatherCategory.THUNDERSTORM,
                    PrecipitationKind.UNKNOWN,
                    PrecipitationIntensity.UNKNOWN,
                ),
                ExpectedWmo(
                    96,
                    WeatherCondition.Known.THUNDERSTORM_WITH_SLIGHT_HAIL,
                    WeatherCategory.THUNDERSTORM,
                    PrecipitationKind.HAIL,
                    PrecipitationIntensity.LIGHT,
                ),
                ExpectedWmo(
                    97,
                    WeatherCondition.Known.HEAVY_THUNDERSTORM,
                    WeatherCategory.THUNDERSTORM,
                    PrecipitationKind.UNKNOWN,
                    PrecipitationIntensity.UNKNOWN,
                ),
                ExpectedWmo(
                    99,
                    WeatherCondition.Known.THUNDERSTORM_WITH_HEAVY_HAIL,
                    WeatherCategory.THUNDERSTORM,
                    PrecipitationKind.HAIL,
                    PrecipitationIntensity.HEAVY,
                ),
            )
    }
}
