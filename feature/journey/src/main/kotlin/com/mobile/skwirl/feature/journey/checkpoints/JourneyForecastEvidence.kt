package com.mobile.skwirl.feature.journey.checkpoints

import com.mobile.skwirl.core.domain.hazard.HazardEvaluator
import com.mobile.skwirl.core.domain.hazard.HazardReason
import com.mobile.skwirl.core.domain.journey.JourneyCheckpointEvaluation
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import java.time.Instant

/** A checkpoint key scoped to one route, independent of forecast and departure time. */
internal val JourneyCheckpointEvaluation.checkpointId: Long
    get() =
        assessed.checkpoint.position.distanceMeters
            .toBits()

internal data class RouteForecastStatus(
    val totalCount: Int,
    val sampledCount: Int,
    val completeCount: Int,
    val oldestRetrievedAt: Instant?,
    val hasStaleData: Boolean,
    val hasRefreshError: Boolean,
)

internal fun JourneyEvaluation.forecastStatus(): RouteForecastStatus {
    val sampled = checkpoints.filter { it.weather != null }
    return RouteForecastStatus(
        totalCount = checkpoints.size,
        sampledCount = sampled.size,
        completeCount = sampled.count { !it.weather?.hazardHours.isNullOrEmpty() && !it.assessed.assessment.hasMissingData },
        oldestRetrievedAt = sampled.mapNotNull { it.retrievedAt }.minOrNull(),
        hasStaleData = sampled.any { it.isStaleAt(evaluatedAt) },
        hasRefreshError = checkpoints.any { it.refreshError != null },
    )
}

/** Mirrors the evaluator's first-in-order tie break for the winning severity of each rule. */
internal fun JourneyCheckpointEvaluation.reasonHours(): Map<HazardReason, Instant> {
    val assessment = assessed.assessment
    val evaluator = HazardEvaluator(assessment.profile)
    return buildMap {
        weather?.hazardHours.orEmpty().forEach { raw ->
            evaluator.evaluate(raw, assessment.source).reasons.forEach { reason ->
                putIfAbsent(reason, raw.time)
            }
        }
    }
}
