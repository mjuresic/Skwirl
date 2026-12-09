package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.result.DomainResult
import java.time.Clock
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToLong

data class TimedCheckpoint(
    val position: RoutePosition,
    val arrival: Instant,
    val departure: Instant,
    val displayZone: ZoneId,
    val degradedEta: Boolean,
    /** Set for waypoints and the destination, including zero-duration stops. */
    val completedLegIndex: Int?,
) {
    val localArrival: ZonedDateTime get() = arrival.atZone(displayZone)
    val localDeparture: ZonedDateTime get() = departure.atZone(displayZone)
}

sealed interface CheckpointError {
    data class InvalidStop(
        val legIndex: Int,
    ) : CheckpointError

    data object TimeOutOfRange : CheckpointError
}

/**
 * Samples in travel order, resetting the drive-time and distance intervals at each checkpoint.
 * O(checkpoints × log(vertices)) time, O(checkpoints) output. Dwell never advances the drive clock.
 */
class CheckpointSampler(
    private val clock: Clock,
) {
    /** Stop keys are zero-based indices of legs ending at intermediate waypoints. */
    fun sample(
        route: Route,
        displayZone: ZoneId,
        stops: Map<Int, Duration> = emptyMap(),
        departure: Instant = clock.instant(),
    ): DomainResult<List<TimedCheckpoint>, CheckpointError> {
        for ((index, duration) in stops) {
            if (index !in 0 until route.legEndIndices.lastIndex || duration !in Duration.ZERO..MAX_STOP) {
                return DomainResult.Failure(CheckpointError.InvalidStop(index))
            }
        }
        return try {
            DomainResult.Success(buildCheckpoints(route, displayZone, stops, departure))
        } catch (_: DateTimeException) {
            DomainResult.Failure(CheckpointError.TimeOutOfRange)
        } catch (_: ArithmeticException) {
            DomainResult.Failure(CheckpointError.TimeOutOfRange)
        }
    }

    private fun buildCheckpoints(
        route: Route,
        zone: ZoneId,
        stops: Map<Int, Duration>,
        departure: Instant,
    ): List<TimedCheckpoint> =
        buildList {
            departure.atZone(zone) // Both ends must support the promised local-time projection.
            var position = route.vertices.first()
            var completedStops = Duration.ZERO
            add(TimedCheckpoint(position, departure, departure, zone, route.degradedEta, null))
            for ((leg, vertex) in route.legEndIndices.withIndex()) {
                val end = route.vertices[vertex]
                while (position != end) {
                    position = nextPosition(route, position, end)
                    val arrival = departure.plus(completedStops).plusDriveSeconds(position.driveSeconds)
                    val legEnd = leg.takeIf { position == end }
                    val dwell = stops[legEnd] ?: Duration.ZERO
                    add(TimedCheckpoint(position, arrival, arrival.plus(dwell), zone, route.degradedEta, legEnd))
                    completedStops = completedStops.plus(dwell)
                }
            }
            last().arrival.atZone(zone)
        }

    private fun nextPosition(
        route: Route,
        start: RoutePosition,
        end: RoutePosition,
    ): RoutePosition {
        val distanceLimit = start.distanceMeters + SPACING_METERS
        // Preserve the exact queried axis. Re-interpolating it at every step can accumulate
        // rounding error and produce a spurious final checkpoint just before the destination.
        val byDistance =
            if (distanceLimit >= end.distanceMeters) {
                end
            } else {
                route.atDistanceMeters(distanceLimit).copy(distanceMeters = distanceLimit)
            }
        val timeLimit = start.driveSeconds + SPACING_SECONDS
        return if (byDistance.driveSeconds <= timeLimit) {
            byDistance
        } else {
            route.atDriveSeconds(timeLimit).copy(driveSeconds = timeLimit)
        }
    }

    private fun Instant.plusDriveSeconds(seconds: Double): Instant {
        val whole = seconds.toLong()
        return plusSeconds(whole).plusNanos(((seconds - whole) * NANOS_PER_SECOND).roundToLong())
    }

    private companion object {
        const val SPACING_METERS = 25_000.0
        const val SPACING_SECONDS = 900.0
        const val NANOS_PER_SECOND = 1_000_000_000.0
        val MAX_STOP: Duration = Duration.ofHours(24)
    }
}
