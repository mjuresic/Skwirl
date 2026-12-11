package com.mobile.skwirl.journey

import com.mobile.skwirl.core.data.di.DefaultDispatcher
import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsAttribute
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsOutcome
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsSource
import com.mobile.skwirl.core.data.diagnostics.DiagnosticsTraceName
import com.mobile.skwirl.core.data.diagnostics.trace
import com.mobile.skwirl.core.domain.journey.PlanningRouteRepository
import com.mobile.skwirl.core.domain.journey.RouteForecastRepository
import com.mobile.skwirl.core.domain.journey.RouteRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.RouteProvider
import com.mobile.skwirl.feature.journey.route.JourneyMapTiming
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object JourneyPlanningModule {
    @Provides
    @Singleton
    fun provideRouteRepository(
        routeProvider: RouteProvider,
        forecastRepository: RouteForecastRepository,
        clock: Clock,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
        diagnostics: Diagnostics,
    ): RouteRepository {
        val planner =
            PlanningRouteRepository(routeProvider, forecastRepository, clock, dispatcher) { evaluate ->
                diagnostics.traceJourneyOperation(
                    DiagnosticsTraceName.ROUTE_WEATHER_EVALUATION,
                    source = DiagnosticsSource.LOCAL,
                    block = evaluate,
                )
            }
        return RouteRepository { inputs ->
            diagnostics.traceJourneyOperation(
                DiagnosticsTraceName.ROUTE_PLAN_LOAD,
                succeeded = { it is DomainResult.Success },
            ) {
                planner.plan(inputs)
            }
        }
    }

    @Provides
    fun provideJourneyMapTiming(diagnostics: Diagnostics): JourneyMapTiming =
        JourneyMapTiming { awaitDraw ->
            diagnostics.traceJourneyOperation(DiagnosticsTraceName.MAP_READY, source = DiagnosticsSource.LOCAL) {
                awaitDraw()
            }
        }
}

private inline fun <T> Diagnostics.traceJourneyOperation(
    name: DiagnosticsTraceName,
    source: DiagnosticsSource? = null,
    succeeded: (T) -> Boolean = { true },
    block: () -> T,
): T =
    trace(name) { trace ->
        var outcome = DiagnosticsOutcome.ERROR
        source?.let { trace.putAttribute(DiagnosticsAttribute.Source(it)) }
        try {
            block().also { if (succeeded(it)) outcome = DiagnosticsOutcome.SUCCESS }
        } catch (cancelled: CancellationException) {
            outcome = DiagnosticsOutcome.CANCELLED
            throw cancelled
        } finally {
            trace.putAttribute(DiagnosticsAttribute.Outcome(outcome))
        }
    }
