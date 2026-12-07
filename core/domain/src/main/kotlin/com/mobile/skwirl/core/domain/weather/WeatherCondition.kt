package com.mobile.skwirl.core.domain.weather

/**
 * Day/night-agnostic semantic weather grouping for icons, labels and hazard rules.
 */
enum class WeatherCategory {
    CLEAR,
    PARTLY_CLOUDY,
    OVERCAST,
    FOG,
    DRIZZLE,
    FREEZING_DRIZZLE,
    RAIN,
    FREEZING_RAIN,
    SNOW,
    RAIN_SHOWERS,
    SNOW_SHOWERS,
    THUNDERSTORM,
    UNKNOWN,
}

/**
 * Precipitation type inferred from a WMO weather code for display and downstream route hazard evaluation.
 */
enum class PrecipitationKind {
    NONE,
    DRIZZLE,
    FREEZING_DRIZZLE,
    RAIN,
    FREEZING_RAIN,
    SNOW,
    HAIL,
    UNKNOWN,
    ;

    val isFreezing: Boolean
        get() = this == FREEZING_DRIZZLE || this == FREEZING_RAIN
}

/**
 * Qualitative precipitation intensity encoded in the WMO code table.
 */
enum class PrecipitationIntensity {
    NONE,
    LIGHT,
    MODERATE,
    HEAVY,
    UNKNOWN,
}

/**
 * Weather interpretation mapped from Open-Meteo WMO codes (0..99) with an explicit [Unknown] fallback so
 * unrecognised codes are preserved without crashing or substituting clear sky (SPEC §5.1).
 */
sealed interface WeatherCondition {
    val wmoCode: Int
    val category: WeatherCategory
    val precipitationKind: PrecipitationKind
    val intensity: PrecipitationIntensity

    enum class Known(
        override val wmoCode: Int,
        override val category: WeatherCategory,
        override val precipitationKind: PrecipitationKind,
        override val intensity: PrecipitationIntensity,
    ) : WeatherCondition {
        CLEAR_SKY(WMO_CLEAR_SKY, WeatherCategory.CLEAR, PrecipitationKind.NONE, PrecipitationIntensity.NONE),
        MAINLY_CLEAR(WMO_MAINLY_CLEAR, WeatherCategory.PARTLY_CLOUDY, PrecipitationKind.NONE, PrecipitationIntensity.NONE),
        PARTLY_CLOUDY(WMO_PARTLY_CLOUDY, WeatherCategory.PARTLY_CLOUDY, PrecipitationKind.NONE, PrecipitationIntensity.NONE),
        OVERCAST(WMO_OVERCAST, WeatherCategory.OVERCAST, PrecipitationKind.NONE, PrecipitationIntensity.NONE),
        FOG(WMO_FOG, WeatherCategory.FOG, PrecipitationKind.NONE, PrecipitationIntensity.NONE),
        DEPOSITING_RIME_FOG(WMO_DEPOSITING_RIME_FOG, WeatherCategory.FOG, PrecipitationKind.NONE, PrecipitationIntensity.NONE),
        LIGHT_DRIZZLE(WMO_LIGHT_DRIZZLE, WeatherCategory.DRIZZLE, PrecipitationKind.DRIZZLE, PrecipitationIntensity.LIGHT),
        MODERATE_DRIZZLE(WMO_MODERATE_DRIZZLE, WeatherCategory.DRIZZLE, PrecipitationKind.DRIZZLE, PrecipitationIntensity.MODERATE),
        DENSE_DRIZZLE(WMO_DENSE_DRIZZLE, WeatherCategory.DRIZZLE, PrecipitationKind.DRIZZLE, PrecipitationIntensity.HEAVY),
        LIGHT_FREEZING_DRIZZLE(
            WMO_LIGHT_FREEZING_DRIZZLE,
            WeatherCategory.FREEZING_DRIZZLE,
            PrecipitationKind.FREEZING_DRIZZLE,
            PrecipitationIntensity.LIGHT,
        ),
        DENSE_FREEZING_DRIZZLE(
            WMO_DENSE_FREEZING_DRIZZLE,
            WeatherCategory.FREEZING_DRIZZLE,
            PrecipitationKind.FREEZING_DRIZZLE,
            PrecipitationIntensity.HEAVY,
        ),
        SLIGHT_RAIN(WMO_SLIGHT_RAIN, WeatherCategory.RAIN, PrecipitationKind.RAIN, PrecipitationIntensity.LIGHT),
        MODERATE_RAIN(WMO_MODERATE_RAIN, WeatherCategory.RAIN, PrecipitationKind.RAIN, PrecipitationIntensity.MODERATE),
        HEAVY_RAIN(WMO_HEAVY_RAIN, WeatherCategory.RAIN, PrecipitationKind.RAIN, PrecipitationIntensity.HEAVY),
        LIGHT_FREEZING_RAIN(
            WMO_LIGHT_FREEZING_RAIN,
            WeatherCategory.FREEZING_RAIN,
            PrecipitationKind.FREEZING_RAIN,
            PrecipitationIntensity.LIGHT,
        ),
        HEAVY_FREEZING_RAIN(
            WMO_HEAVY_FREEZING_RAIN,
            WeatherCategory.FREEZING_RAIN,
            PrecipitationKind.FREEZING_RAIN,
            PrecipitationIntensity.HEAVY,
        ),
        SLIGHT_SNOW_FALL(WMO_SLIGHT_SNOW_FALL, WeatherCategory.SNOW, PrecipitationKind.SNOW, PrecipitationIntensity.LIGHT),
        MODERATE_SNOW_FALL(WMO_MODERATE_SNOW_FALL, WeatherCategory.SNOW, PrecipitationKind.SNOW, PrecipitationIntensity.MODERATE),
        HEAVY_SNOW_FALL(WMO_HEAVY_SNOW_FALL, WeatherCategory.SNOW, PrecipitationKind.SNOW, PrecipitationIntensity.HEAVY),
        SNOW_GRAINS(WMO_SNOW_GRAINS, WeatherCategory.SNOW, PrecipitationKind.SNOW, PrecipitationIntensity.LIGHT),
        SLIGHT_RAIN_SHOWERS(
            WMO_SLIGHT_RAIN_SHOWERS,
            WeatherCategory.RAIN_SHOWERS,
            PrecipitationKind.RAIN,
            PrecipitationIntensity.LIGHT,
        ),
        MODERATE_RAIN_SHOWERS(
            WMO_MODERATE_RAIN_SHOWERS,
            WeatherCategory.RAIN_SHOWERS,
            PrecipitationKind.RAIN,
            PrecipitationIntensity.MODERATE,
        ),
        VIOLENT_RAIN_SHOWERS(
            WMO_VIOLENT_RAIN_SHOWERS,
            WeatherCategory.RAIN_SHOWERS,
            PrecipitationKind.RAIN,
            PrecipitationIntensity.HEAVY,
        ),
        SLIGHT_SNOW_SHOWERS(
            WMO_SLIGHT_SNOW_SHOWERS,
            WeatherCategory.SNOW_SHOWERS,
            PrecipitationKind.SNOW,
            PrecipitationIntensity.LIGHT,
        ),
        HEAVY_SNOW_SHOWERS(
            WMO_HEAVY_SNOW_SHOWERS,
            WeatherCategory.SNOW_SHOWERS,
            PrecipitationKind.SNOW,
            PrecipitationIntensity.HEAVY,
        ),
        THUNDERSTORM(
            WMO_THUNDERSTORM,
            WeatherCategory.THUNDERSTORM,
            PrecipitationKind.UNKNOWN,
            PrecipitationIntensity.UNKNOWN,
        ),
        THUNDERSTORM_WITH_SLIGHT_HAIL(
            WMO_THUNDERSTORM_SLIGHT_HAIL,
            WeatherCategory.THUNDERSTORM,
            PrecipitationKind.HAIL,
            PrecipitationIntensity.LIGHT,
        ),
        HEAVY_THUNDERSTORM(
            WMO_HEAVY_THUNDERSTORM,
            WeatherCategory.THUNDERSTORM,
            PrecipitationKind.UNKNOWN,
            // Open-Meteo gives storm severity only; precipitation intensity is unspecified.
            PrecipitationIntensity.UNKNOWN,
        ),
        THUNDERSTORM_WITH_HEAVY_HAIL(
            WMO_THUNDERSTORM_HEAVY_HAIL,
            WeatherCategory.THUNDERSTORM,
            PrecipitationKind.HAIL,
            PrecipitationIntensity.HEAVY,
        ),
    }

    data class Unknown(
        override val wmoCode: Int,
    ) : WeatherCondition {
        override val category: WeatherCategory = WeatherCategory.UNKNOWN
        override val precipitationKind: PrecipitationKind = PrecipitationKind.UNKNOWN
        override val intensity: PrecipitationIntensity = PrecipitationIntensity.UNKNOWN
    }

    companion object {
        private const val WMO_CLEAR_SKY = 0
        private const val WMO_MAINLY_CLEAR = 1
        private const val WMO_PARTLY_CLOUDY = 2
        private const val WMO_OVERCAST = 3
        private const val WMO_FOG = 45
        private const val WMO_DEPOSITING_RIME_FOG = 48
        private const val WMO_LIGHT_DRIZZLE = 51
        private const val WMO_MODERATE_DRIZZLE = 53
        private const val WMO_DENSE_DRIZZLE = 55
        private const val WMO_LIGHT_FREEZING_DRIZZLE = 56
        private const val WMO_DENSE_FREEZING_DRIZZLE = 57
        private const val WMO_SLIGHT_RAIN = 61
        private const val WMO_MODERATE_RAIN = 63
        private const val WMO_HEAVY_RAIN = 65
        private const val WMO_LIGHT_FREEZING_RAIN = 66
        private const val WMO_HEAVY_FREEZING_RAIN = 67
        private const val WMO_SLIGHT_SNOW_FALL = 71
        private const val WMO_MODERATE_SNOW_FALL = 73
        private const val WMO_HEAVY_SNOW_FALL = 75
        private const val WMO_SNOW_GRAINS = 77
        private const val WMO_SLIGHT_RAIN_SHOWERS = 80
        private const val WMO_MODERATE_RAIN_SHOWERS = 81
        private const val WMO_VIOLENT_RAIN_SHOWERS = 82
        private const val WMO_SLIGHT_SNOW_SHOWERS = 85
        private const val WMO_HEAVY_SNOW_SHOWERS = 86
        private const val WMO_THUNDERSTORM = 95
        private const val WMO_THUNDERSTORM_SLIGHT_HAIL = 96
        private const val WMO_HEAVY_THUNDERSTORM = 97
        private const val WMO_THUNDERSTORM_HEAVY_HAIL = 99

        private val byCode: Map<Int, Known> = Known.entries.associateBy { it.wmoCode }

        fun fromWmoCode(code: Int): WeatherCondition = byCode[code] ?: Unknown(code)

        fun fromWmoCodeOrNull(code: Int?): WeatherCondition? = code?.let(::fromWmoCode)
    }
}
