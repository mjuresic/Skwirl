package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.HazardReason
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.route.Route
import kotlin.math.abs

enum class RoadStructureKind { BRIDGE, TUNNEL }

/** A long bridge or tunnel on the route, by route distance (V-012). [name] is the structure's own name when mapped. */
data class RoadStructure(
    val kind: RoadStructureKind,
    val startMeters: Double,
    val endMeters: Double,
    val name: String?,
) {
    init {
        require(startMeters.isFinite() && startMeters >= 0 && endMeters >= startMeters)
    }

    val lengthMeters: Double get() = endMeters - startMeters
}

/** Finds the bridges and tunnels along a route. Null when the lookup failed: unknown, never "none". */
fun interface RoadStructureSource {
    suspend fun structuresAlong(route: Route): List<RoadStructure>?
}

enum class RoadIncidentKind {
    /** The road is closed to all traffic. */
    CLOSED,

    /** Open with lanes closed or other restrictions. */
    RESTRICTED,
    WORKS,

    /** An accident, a hazard on the road or anything else reported live. */
    INCIDENT,
}

/** A live report from a traffic provider, placed on the route. [description] is the provider's own text. */
data class RoadIncident(
    val kind: RoadIncidentKind,
    val startMeters: Double,
    val endMeters: Double,
    val description: String?,
) {
    init {
        require(startMeters.isFinite() && startMeters >= 0 && endMeters >= startMeters)
    }
}

/** Something on the road the driver should know about, next to the weather. */
sealed interface RoadNotice {
    val startMeters: Double
    val endMeters: Double

    /** Reported live by the traffic provider. */
    data class Live(
        val incident: RoadIncident,
    ) : RoadNotice {
        override val startMeters get() = incident.startMeters
        override val endMeters get() = incident.endMeters
    }

    /** Derived from the forecast: a bridge under strong gusts or freezing conditions. Not a report of a closure. */
    data class Exposed(
        val structure: RoadStructure,
        val reason: HazardReason,
    ) : RoadNotice {
        override val startMeters get() = structure.startMeters
        override val endMeters get() = structure.endMeters
    }
}

/** Bridges close for wind and ice over before the road does; a tunnel is sheltered from both. */
private val BRIDGE_EXPOSURE = listOf(HazardKind.WIND_GUST, HazardKind.POTENTIAL_FREEZING)
private val EXPOSED_SEVERITIES = listOf(Severity.HIGH, Severity.CAUTION)

/**
 * Live incidents plus every bridge whose forecast, at the checkpoints that cover it, has gusts or freezing at caution
 * or above, in route order. A checkpoint covers the route up to halfway to its neighbours (as hazard zones do), so a
 * structure takes the checkpoints inside it, else the one nearest its middle. [incidents] null means no live source.
 */
fun roadNotices(
    structures: List<RoadStructure>,
    incidents: List<RoadIncident>?,
    checkpoints: List<AssessedCheckpoint>,
): List<RoadNotice> {
    val exposed =
        structures
            .filter { it.kind == RoadStructureKind.BRIDGE }
            .mapNotNull { bridge -> exposure(coveringCheckpoints(bridge, checkpoints))?.let { RoadNotice.Exposed(bridge, it) } }
    val live = incidents.orEmpty().map(RoadNotice::Live)
    return (live + exposed).sortedBy { it.startMeters }
}

private fun coveringCheckpoints(
    structure: RoadStructure,
    checkpoints: List<AssessedCheckpoint>,
): List<AssessedCheckpoint> {
    val inside = checkpoints.filter { it.checkpoint.position.distanceMeters in structure.startMeters..structure.endMeters }
    val middle = (structure.startMeters + structure.endMeters) / 2
    return inside.ifEmpty { listOfNotNull(checkpoints.minByOrNull { abs(it.checkpoint.position.distanceMeters - middle) }) }
}

/** The strongest wind or freezing reason; on a tie, wind first. */
private fun exposure(checkpoints: List<AssessedCheckpoint>): HazardReason? =
    checkpoints
        .flatMap { it.assessment.reasons }
        .filter { it.kind in BRIDGE_EXPOSURE && it.severity in EXPOSED_SEVERITIES }
        .minWithOrNull(compareBy({ EXPOSED_SEVERITIES.indexOf(it.severity) }, { BRIDGE_EXPOSURE.indexOf(it.kind) }))
