package com.mobile.skwirl.core.domain.hazard

/**
 * Thresholds and boundary inclusivity are versioned together in ADR-0012. One flat row per profile version keeps every
 * threshold visible next to its ADR value, hence the long parameter list.
 */
@Suppress("LongParameterList")
enum class RiskProfile(
    val gustCautionKmh: Double,
    val gustHighAboveKmh: Double,
    val visibilityHighBelowM: Double,
    val visibilityCautionM: Double,
    val coldCelsius: Double,
    val freezingCelsius: Double,
    val rainCautionMmPerHour: Double,
    val rainHighMmPerHour: Double,
    val snowCautionCmPerHour: Double,
    val snowHighCmPerHour: Double,
) {
    V1(
        gustCautionKmh = 50.0,
        gustHighAboveKmh = 75.0,
        visibilityHighBelowM = 300.0,
        visibilityCautionM = 1000.0,
        coldCelsius = 2.0,
        freezingCelsius = 1.0,
        rainCautionMmPerHour = 2.5,
        rainHighMmPerHour = 7.5,
        snowCautionCmPerHour = 1.0,
        snowHighCmPerHour = 2.0,
    ),
}
