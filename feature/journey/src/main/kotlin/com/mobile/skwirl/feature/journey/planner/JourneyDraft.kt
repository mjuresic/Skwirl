package com.mobile.skwirl.feature.journey.planner

import com.mobile.skwirl.core.domain.journey.CheckpointSampler
import com.mobile.skwirl.core.domain.journey.JourneyInputs
import com.mobile.skwirl.core.domain.journey.JourneyStop
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import java.time.Duration
import java.time.Instant
import kotlin.math.abs

// J-007 and the directions provider allow 25 points, including the two endpoints.
internal const val MAX_STOPS = 23
internal const val MAX_DURATION_LENGTH = 16
internal val MaxStopMinutes = CheckpointSampler.MAX_STOP.toMinutes()

internal data class JourneyDraft(
    val origin: Place? = null,
    val stops: List<StopDraft> = emptyList(),
    val destination: Place? = null,
    val departure: Instant? = null,
) {
    fun withPlace(
        slot: PlaceSlot,
        place: Place,
    ): JourneyDraft =
        when (slot) {
            PlaceSlot.Origin -> copy(origin = place)
            PlaceSlot.Destination -> copy(destination = place)
            is PlaceSlot.Stop -> copy(stops = stops.map { if (it.id == slot.id) it.copy(place = place) else it })
        }

    // Return the first invalid field in traversal order so the form can focus it.
    @Suppress("ReturnCount")
    fun toInputs(now: Instant): DomainResult<JourneyInputs, InputIssue> {
        val start = origin ?: return missingPlace(PlaceSlot.Origin)
        val routeStops = mutableListOf<JourneyStop>()
        var previous = start.coordinates
        for (stop in stops) {
            val point = stop.place?.coordinates ?: return missingPlace(PlaceSlot.Stop(stop.id))
            if (point.sameLocation(previous)) {
                return invalidPlace(PlaceSlot.Stop(stop.id), InputProblem.ADJACENT_PLACES)
            }
            val minutes =
                stopMinutes(stop.minutes)
                    ?: return DomainResult.Failure(InputIssue(InputTarget.DurationField(stop.id), InputProblem.INVALID_DURATION))
            routeStops += JourneyStop(point, Duration.ofMinutes(minutes))
            previous = point
        }
        val end = destination ?: return missingPlace(PlaceSlot.Destination)
        if (end.coordinates.sameLocation(start.coordinates)) {
            return invalidPlace(PlaceSlot.Destination, InputProblem.SAME_ENDPOINTS)
        }
        if (end.coordinates.sameLocation(previous)) {
            return invalidPlace(PlaceSlot.Destination, InputProblem.ADJACENT_PLACES)
        }
        return DomainResult.Success(JourneyInputs(start.coordinates, end.coordinates, routeStops, departure ?: now, start.timeZone))
    }
}

internal data class StopDraft(
    val id: Int,
    val place: Place? = null,
    val minutes: String = "0",
)

internal sealed interface PlaceSlot {
    data object Origin : PlaceSlot

    data object Destination : PlaceSlot

    data class Stop(
        val id: Int,
    ) : PlaceSlot
}

internal sealed interface InputTarget {
    data class PlaceField(
        val slot: PlaceSlot,
    ) : InputTarget

    data class DurationField(
        val id: Int,
    ) : InputTarget
}

internal enum class InputProblem { MISSING_PLACE, INVALID_DURATION, SAME_ENDPOINTS, ADJACENT_PLACES }

internal data class InputIssue(
    val target: InputTarget,
    val problem: InputProblem,
)

internal fun stopMinutes(value: String): Long? {
    val digits =
        buildString {
            value.trim().forEach { append(it.digitToIntOrNull() ?: return null) }
        }
    return digits.toLongOrNull()?.takeIf { it in 0..MaxStopMinutes }
}

private fun missingPlace(slot: PlaceSlot): DomainResult.Failure<InputIssue> = invalidPlace(slot, InputProblem.MISSING_PLACE)

private fun invalidPlace(
    slot: PlaceSlot,
    problem: InputProblem,
): DomainResult.Failure<InputIssue> = DomainResult.Failure(InputIssue(InputTarget.PlaceField(slot), problem))

// Mirror the domain route's physical equality at the poles and across the antimeridian.
private fun Coordinates.sameLocation(other: Coordinates): Boolean =
    latitude == other.latitude &&
        (
            longitude == other.longitude || abs(latitude) == Coordinates.MAX_LATITUDE ||
                (abs(longitude) == Coordinates.MAX_LONGITUDE && abs(other.longitude) == Coordinates.MAX_LONGITUDE)
        )
