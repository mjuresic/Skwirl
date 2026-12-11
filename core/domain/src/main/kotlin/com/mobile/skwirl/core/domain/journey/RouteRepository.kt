package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import com.mobile.skwirl.core.domain.route.RoutePoint
import com.mobile.skwirl.core.domain.route.RouteProvider
import com.mobile.skwirl.core.domain.route.RouteProviderError
import com.mobile.skwirl.core.domain.route.sameLocation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.util.Collections

fun interface RouteRepository {
    suspend fun plan(inputs: JourneyInputs): DomainResult<JourneyPlan, JourneyPlanError>
}

sealed interface JourneyPlanError {
    data object InvalidWaypoints : JourneyPlanError

    data class Routing(
        val error: RouteProviderError,
    ) : JourneyPlanError

    data class Checkpoints(
        val error: CheckpointError,
    ) : JourneyPlanError

    data object ForecastCountMismatch : JourneyPlanError
}

class PlanningRouteRepository(
    private val routeProvider: RouteProvider,
    private val forecastRepository: RouteForecastRepository,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    private val measureInitialEvaluation: (() -> JourneyPlan) -> JourneyPlan = { evaluate -> evaluate() },
) : RouteRepository {
    private val sampler = CheckpointSampler(clock)

    override suspend fun plan(inputs: JourneyInputs): DomainResult<JourneyPlan, JourneyPlanError> =
        withContext(dispatcher) {
            val points = inputs.points()
            val invalid = validateInputs(inputs, points)
            if (invalid != null) return@withContext DomainResult.Failure(invalid)

            when (val result = routeProvider.route(points)) {
                is DomainResult.Failure -> DomainResult.Failure(JourneyPlanError.Routing(result.error))
                is DomainResult.Success -> finishPlan(inputs, result.value)
            }
        }

    private suspend fun finishPlan(
        inputs: JourneyInputs,
        provided: ProvidedRoute,
    ): DomainResult<JourneyPlan, JourneyPlanError> {
        if (provided.route.legEndIndices.size != inputs.stops.size + 1 ||
            provided.snappedWaypoints.size != inputs.stops.size + 2
        ) {
            return DomainResult.Failure(JourneyPlanError.Routing(RouteProviderError.InvalidResponse))
        }
        val route =
            ProvidedRoute(
                provided.route,
                Collections.unmodifiableList(provided.snappedWaypoints.toList()),
                provided.source,
                provided.roads,
                provided.incidents,
            )
        val stops = inputs.stops.mapIndexed { index, stop -> index to stop.dwell }.toMap()
        val sampled = sampler.sample(route.route, inputs.displayZone, stops, inputs.departure)
        return when (sampled) {
            is DomainResult.Failure -> DomainResult.Failure(JourneyPlanError.Checkpoints(sampled.error))
            is DomainResult.Success -> preload(inputs, route, sampled.value)
        }
    }

    private suspend fun preload(
        inputs: JourneyInputs,
        route: ProvidedRoute,
        checkpoints: List<TimedCheckpoint>,
    ): DomainResult<JourneyPlan, JourneyPlanError> =
        when (val loaded = forecastRepository.load(checkpoints)) {
            is DomainResult.Failure -> {
                DomainResult.Failure(JourneyPlanError.Checkpoints(loaded.error))
            }

            is DomainResult.Success -> {
                if (loaded.value.size == checkpoints.size) {
                    val evaluatedAt = clock.instant()
                    val plan =
                        measureInitialEvaluation {
                            JourneyPlan(inputs, route, checkpoints, loaded.value, evaluatedAt)
                        }
                    DomainResult.Success(plan)
                } else {
                    DomainResult.Failure(JourneyPlanError.ForecastCountMismatch)
                }
            }
        }

    private fun validateInputs(
        inputs: JourneyInputs,
        points: List<RoutePoint>,
    ): JourneyPlanError? {
        if (points.size > MAX_ROUTE_POINTS ||
            sameLocation(inputs.origin, inputs.destination) ||
            points.zipWithNext().any { (first, second) -> sameLocation(first, second) }
        ) {
            return JourneyPlanError.InvalidWaypoints
        }
        val invalidStop = inputs.stops.indexOfFirst { it.dwell !in Duration.ZERO..CheckpointSampler.MAX_STOP }
        return if (invalidStop >= 0) JourneyPlanError.Checkpoints(CheckpointError.InvalidStop(invalidStop)) else null
    }

    private companion object {
        const val MAX_ROUTE_POINTS = 25
    }
}
