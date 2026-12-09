package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.result.mapError
import java.time.DateTimeException
import java.time.Instant

private const val LAST_SLOT_INDEX = 48
val departureSlotIndices: IntRange = 0..LAST_SLOT_INDEX

private const val SECONDS_PER_SLOT = 1_800L

sealed interface DepartureSlotError {
    data class InvalidIndex(
        val index: Int,
    ) : DepartureSlotError

    data class Checkpoints(
        val error: CheckpointError,
    ) : DepartureSlotError
}

/**
 * Replays one departure from the plan's captured instant, using elapsed time across zone changes.
 * [evaluatedAt] is the observation time for freshness, independent of the selected departure.
 */
fun JourneyPlan.evaluateDepartureSlot(
    index: Int,
    evaluatedAt: Instant,
): DomainResult<JourneyEvaluation, DepartureSlotError> {
    if (index !in departureSlotIndices) return DomainResult.Failure(DepartureSlotError.InvalidIndex(index))
    return try {
        val departure = inputs.departure.plusSeconds(index * SECONDS_PER_SLOT)
        evaluate(departure, evaluatedAt).mapError(DepartureSlotError::Checkpoints)
    } catch (_: DateTimeException) {
        DomainResult.Failure(DepartureSlotError.Checkpoints(CheckpointError.TimeOutOfRange))
    }
}

/** Index-ordered offline evaluations. A time-range failure occupies only its own slot. */
fun JourneyPlan.evaluateAllDepartureSlots(evaluatedAt: Instant): List<DomainResult<JourneyEvaluation, DepartureSlotError>> =
    buildList(departureSlotIndices.count()) {
        for (index in departureSlotIndices) add(evaluateDepartureSlot(index, evaluatedAt))
    }
