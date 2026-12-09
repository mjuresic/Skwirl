package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardAssessment
import com.mobile.skwirl.core.domain.hazard.HazardField
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.HazardReason
import com.mobile.skwirl.core.domain.hazard.Severity
import java.time.Duration
import java.time.Instant

data class AssessedCheckpoint(
    val checkpoint: TimedCheckpoint,
    val assessment: HazardAssessment,
)

data class HazardZone(
    val startDistanceMeters: Double,
    val endDistanceMeters: Double,
    val startTime: Instant,
    val endTime: Instant,
    val severity: Severity,
    val reasons: List<HazardReason>,
    val missingFields: Set<HazardField>,
    val evidence: List<AssessedCheckpoint>,
) {
    /** Scoped to the route. ETA, severity and forecast updates alone do not change this key. */
    val id: String get() = "${startDistanceMeters.toBits()}-${endDistanceMeters.toBits()}"
}

/**
 * Group samples from origin through destination in travel order. Each sample represents the
 * distance up to the midpoint toward its neighbour. This join is an allocation convention,
 * not a prediction of the location of a weather front. The next zone owns the join and the
 * final zone includes the destination. Travel time is bisected after the previous stop's dwell.
 * UNKNOWN has its own run. Runtime and output space are linear in the number of checkpoints
 * for the fixed set of hazard kinds and fields.
 */
fun mergeHazardZones(samples: List<AssessedCheckpoint>): List<HazardZone> =
    buildList {
        val first = samples.firstOrNull()?.checkpoint ?: return@buildList
        var startDistance = first.position.distanceMeters
        var startTime = first.arrival
        var runStart = 0
        for ((index, sample) in samples.withIndex()) {
            val current = sample.checkpoint
            val next = samples.getOrNull(index + 1)
            val distance = current.position.distanceMeters
            require(distance.isFinite() && distance >= 0 && current.departure >= current.arrival)
            val endDistance: Double
            val endTime: Instant
            if (next == null) {
                endDistance = distance
                endTime = current.departure
            } else {
                val following = next.checkpoint
                require(following.position.distanceMeters > distance && following.arrival >= current.departure)
                if (next.assessment.severity == sample.assessment.severity) continue
                endDistance = distance + (following.position.distanceMeters - distance) / 2
                endTime = current.departure.plus(Duration.between(current.departure, following.arrival).dividedBy(2))
            }
            val evidence = samples.subList(runStart, index + 1).toList()
            add(
                HazardZone(
                    startDistance,
                    endDistance,
                    startTime,
                    endTime,
                    sample.assessment.severity,
                    evidence.zoneReasons(),
                    evidence.flatMapTo(mutableSetOf()) { it.assessment.missingFields },
                    evidence,
                ),
            )
            runStart = index + 1
            startDistance = endDistance
            startTime = endTime
        }
    }

private fun List<AssessedCheckpoint>.zoneReasons(): List<HazardReason> {
    val byKind = mutableMapOf<HazardKind, HazardReason>()
    for (sample in this) {
        for (reason in sample.assessment.reasons) {
            if (reason.kind !in byKind || reason.severity == Severity.HIGH) byKind[reason.kind] = reason
        }
    }
    return HazardKind.entries.mapNotNull(byKind::get)
}
