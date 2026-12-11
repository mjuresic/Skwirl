package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardEvaluator
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.util.Collections

/**
 * In-memory plan. Re-evaluation shifts the sampled ETAs by the departure delta, retaining the
 * driving and dwell assumptions from planning. The captured forecast entries sample offline.
 */
class JourneyPlan internal constructor(
    val inputs: JourneyInputs,
    val providedRoute: ProvidedRoute,
    checkpoints: List<TimedCheckpoint>,
    forecasts: List<CheckpointForecast>,
    evaluatedAt: Instant,
) {
    private val checkpoints = checkpoints.toList()
    private val forecasts = forecasts.toList()
    private val evaluator = HazardEvaluator()

    val initialEvaluation: JourneyEvaluation = evaluateCheckpoints(inputs.departure, evaluatedAt, this.checkpoints)

    /** [evaluatedAt] is the current observation time used to report freshness. */
    fun evaluate(
        departure: Instant,
        evaluatedAt: Instant,
    ): DomainResult<JourneyEvaluation, CheckpointError> =
        try {
            DomainResult.Success(evaluateCheckpoints(departure, evaluatedAt, shiftCheckpoints(departure)))
        } catch (_: DateTimeException) {
            DomainResult.Failure(CheckpointError.TimeOutOfRange)
        } catch (_: ArithmeticException) {
            DomainResult.Failure(CheckpointError.TimeOutOfRange)
        }

    private fun shiftCheckpoints(departure: Instant): List<TimedCheckpoint> {
        val delta = Duration.between(inputs.departure, departure)
        return checkpoints.map {
            it.copy(arrival = it.arrival.plus(delta), departure = it.departure.plus(delta)).also { shifted ->
                shifted.localArrival
                shifted.localDeparture
            }
        }
    }

    private fun evaluateCheckpoints(
        departure: Instant,
        evaluatedAt: Instant,
        checkpoints: List<TimedCheckpoint>,
    ): JourneyEvaluation {
        val assessed =
            buildList {
                checkpoints.forEachIndexed { index, checkpoint ->
                    add(evaluateCheckpoint(checkpoint, forecasts[index], evaluator))
                }
            }
        val zones = mergeHazardZones(assessed.map { it.assessed })
        val immutableZones =
            buildList {
                zones.forEach { zone ->
                    add(
                        zone.copy(
                            reasons = Collections.unmodifiableList(zone.reasons),
                            missingFields = Collections.unmodifiableSet(zone.missingFields),
                            evidence = Collections.unmodifiableList(zone.evidence),
                        ),
                    )
                }
            }
        return JourneyEvaluation(departure, evaluatedAt, assessed, immutableZones)
    }
}
