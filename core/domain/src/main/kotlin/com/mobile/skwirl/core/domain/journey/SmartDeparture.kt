package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardReason
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.result.DomainResult
import java.time.Duration
import java.time.Instant

data class RankedDeparture(
    val slot: Int,
    val departure: Instant,
    val arrival: Instant,
    val knownCheckpoints: Int,
    val totalCheckpoints: Int,
    val highestSeverity: Severity,
    val elevatedDuration: Duration,
    val elevatedDistanceMeters: Double,
    val reasons: List<HazardReason>,
)

sealed interface DepartureRecommendation {
    data class Available(
        val options: List<RankedDeparture>,
    ) : DepartureRecommendation

    data object NoFeasibleOption : DepartureRecommendation

    data object InsufficientForecast : DepartureRecommendation

    data object Unavailable : DepartureRecommendation
}

/**
 * Coverage compares counts because all slots of one plan share the same checkpoints.
 * Retain elevated evidence from partial or stale data without giving it coverage credit.
 * Exposure sums the estimated spans of CAUTION and HIGH zones, including stop dwell.
 */
fun rankDepartureSlots(slots: List<DomainResult<JourneyEvaluation, DepartureSlotError>>): List<RankedDeparture> =
    slots
        .mapIndexedNotNull { index, result -> result.getOrNull()?.toRankedDeparture(index) }
        .sortedWith(
            compareByDescending<RankedDeparture> { it.knownCheckpoints }
                .thenBy { it.highestSeverity }
                .thenBy { it.elevatedDuration }
                .thenBy { it.elevatedDistanceMeters }
                .thenBy { it.departure }
                .thenBy { it.slot },
        )

fun recommendDeparture(
    ranked: List<RankedDeparture>,
    arrivalDeadline: Instant?,
): DepartureRecommendation {
    val feasible = ranked.filter { arrivalDeadline == null || it.arrival <= arrivalDeadline }
    return when {
        ranked.isEmpty() -> DepartureRecommendation.Unavailable
        feasible.isEmpty() -> DepartureRecommendation.NoFeasibleOption
        feasible.first().highestSeverity == Severity.UNKNOWN -> DepartureRecommendation.InsufficientForecast
        else -> DepartureRecommendation.Available(feasible)
    }
}

private fun JourneyEvaluation.toRankedDeparture(slot: Int): RankedDeparture? {
    val arrival =
        checkpoints
            .lastOrNull()
            ?.assessed
            ?.checkpoint
            ?.arrival ?: return null
    val known =
        checkpoints.count {
            val assessment = it.assessed.assessment
            assessment.severity != Severity.UNKNOWN && !assessment.hasMissingData && !it.isStaleAt(evaluatedAt)
        }
    val elevated = zones.filter { it.severity == Severity.HIGH || it.severity == Severity.CAUTION }
    val highest = elevated.maxOfOrNull { it.severity } ?: if (known > 0) Severity.LOW else Severity.UNKNOWN
    val reasons =
        elevated
            .flatMap { it.reasons }
            .sortedWith(compareByDescending<HazardReason> { it.severity }.thenBy { it.kind })
            .distinctBy { it.kind }
    return RankedDeparture(
        slot = slot,
        departure = departure,
        arrival = arrival,
        knownCheckpoints = known,
        totalCheckpoints = checkpoints.size,
        highestSeverity = highest,
        elevatedDuration =
            elevated.fold(Duration.ZERO) { duration, zone ->
                duration.plus(Duration.between(zone.startTime, zone.endTime))
            },
        elevatedDistanceMeters = elevated.sumOf { it.endDistanceMeters - it.startDistanceMeters },
        reasons = reasons,
    )
}
