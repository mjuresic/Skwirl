package com.mobile.skwirl.core.domain.hazard

import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.PrecipitationIntensity
import com.mobile.skwirl.core.domain.weather.PrecipitationKind
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import java.time.Instant

enum class Severity {
    LOW,
    CAUTION,
    HIGH,
    UNKNOWN,
}

enum class HazardKind {
    WIND_GUST,
    LOW_VISIBILITY,
    LOW_AIR_TEMPERATURE,
    POTENTIAL_FREEZING,
    RAIN,
    SNOWFALL,
}

enum class HazardField {
    GUST,
    VISIBILITY,
    TEMPERATURE,
    PRECIPITATION,
    RAIN,
    SNOWFALL,
    CONDITION,
}

data class HazardReason(
    val kind: HazardKind,
    val severity: Severity,
)

data class HazardAssessment(
    val profile: RiskProfile,
    val source: WeatherSource,
    val hour: Instant,
    val severity: Severity,
    val reasons: List<HazardReason>,
    val missingFields: Set<HazardField>,
) {
    val hasMissingData: Boolean get() = missingFields.isNotEmpty()
}

/** Evaluates the selected hourly forecast. Retrieval age and hour selection belong to the caller. */
class HazardEvaluator(
    private val profile: RiskProfile = RiskProfile.V1,
) {
    fun evaluate(
        sample: HourlyForecast,
        source: WeatherSource,
    ): HazardAssessment {
        val missing = sample.missingFields()
        val reasons =
            buildList {
                sample.windGusts
                    ?.value
                    ?.let(::gustReason)
                    ?.let(::add)
                sample.visibility
                    ?.value
                    ?.let(::visibilityReason)
                    ?.let(::add)
                sample.temperatureReason()?.let(::add)
                sample.rainReason()?.let(::add)
                sample.snowReason()?.let(::add)
            }
        val severity =
            when {
                reasons.any { it.severity == Severity.HIGH } -> Severity.HIGH
                reasons.isNotEmpty() -> Severity.CAUTION
                missing.isNotEmpty() -> Severity.UNKNOWN
                else -> Severity.LOW
            }
        return HazardAssessment(profile, source, sample.time, severity, reasons, missing)
    }

    private fun gustReason(kmh: Double): HazardReason? =
        when {
            kmh > profile.gustHighAboveKmh -> HazardReason(HazardKind.WIND_GUST, Severity.HIGH)
            kmh >= profile.gustCautionKmh -> HazardReason(HazardKind.WIND_GUST, Severity.CAUTION)
            else -> null
        }

    private fun visibilityReason(metres: Double): HazardReason? =
        when {
            metres < profile.visibilityHighBelowM -> HazardReason(HazardKind.LOW_VISIBILITY, Severity.HIGH)
            metres <= profile.visibilityCautionM -> HazardReason(HazardKind.LOW_VISIBILITY, Severity.CAUTION)
            else -> null
        }

    private fun HourlyForecast.temperatureReason(): HazardReason? {
        val air = temperature?.value ?: return null
        return when {
            air <= profile.freezingCelsius && hasPrecipitationEvidence() -> HazardReason(HazardKind.POTENTIAL_FREEZING, Severity.HIGH)
            air <= profile.coldCelsius -> HazardReason(HazardKind.LOW_AIR_TEMPERATURE, Severity.CAUTION)
            else -> null
        }
    }

    private fun HourlyForecast.rainReason(): HazardReason? {
        val kind = condition?.precipitationKind
        val intensity = condition?.intensity?.takeIf { kind == PrecipitationKind.RAIN || kind == PrecipitationKind.FREEZING_RAIN }
        return rateSeverity(rain?.value, profile.rainCautionMmPerHour, profile.rainHighMmPerHour, intensity)
            ?.let { HazardReason(HazardKind.RAIN, it) }
    }

    private fun HourlyForecast.snowReason(): HazardReason? {
        val intensity = condition?.intensity?.takeIf { condition.precipitationKind == PrecipitationKind.SNOW }
        return rateSeverity(snowfall?.value, profile.snowCautionCmPerHour, profile.snowHighCmPerHour, intensity)
            ?.let { HazardReason(HazardKind.SNOWFALL, it) }
    }

    private fun rateSeverity(
        hourlyDepth: Double?,
        caution: Double,
        high: Double,
        intensity: PrecipitationIntensity?,
    ): Severity? =
        when {
            intensity == PrecipitationIntensity.HEAVY || (hourlyDepth != null && hourlyDepth >= high) -> Severity.HIGH
            intensity == PrecipitationIntensity.MODERATE || (hourlyDepth != null && hourlyDepth >= caution) -> Severity.CAUTION
            else -> null
        }
}

private fun HourlyForecast.hasPrecipitationEvidence(): Boolean {
    val kind = condition?.precipitationKind
    val wetCode = kind != null && kind != PrecipitationKind.NONE && kind != PrecipitationKind.UNKNOWN
    return wetCode || listOf(precipitation?.value, rain?.value, snowfall?.value).any { it != null && it > 0.0 }
}

private fun HourlyForecast.missingFields(): Set<HazardField> =
    buildSet {
        if (windGusts == null) add(HazardField.GUST)
        if (visibility == null) add(HazardField.VISIBILITY)
        if (temperature == null) add(HazardField.TEMPERATURE)
        if (precipitation == null) add(HazardField.PRECIPITATION)
        if (rain == null) add(HazardField.RAIN)
        if (snowfall == null) add(HazardField.SNOWFALL)
        if (condition !is WeatherCondition.Known) add(HazardField.CONDITION)
    }
