package com.mobile.skwirl.feature.journey

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.core.domain.journey.CheckpointError
import com.mobile.skwirl.core.domain.journey.JourneyPlanError
import com.mobile.skwirl.core.domain.route.RouteProviderError
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.journey.planner.InputProblem
import com.mobile.skwirl.feature.journey.planner.MaxStopMinutes

@Composable
internal fun validationMessage(problem: InputProblem): String =
    when (problem) {
        InputProblem.MISSING_PLACE -> stringResource(R.string.journey_missing_place)
        InputProblem.INVALID_DURATION -> stringResource(R.string.journey_invalid_duration, MaxStopMinutes)
        InputProblem.SAME_ENDPOINTS -> stringResource(R.string.journey_same_endpoints)
        InputProblem.ADJACENT_PLACES -> stringResource(R.string.journey_adjacent_places)
    }

@StringRes
internal fun JourneyPlanError.messageRes(): Int =
    when (this) {
        JourneyPlanError.InvalidWaypoints -> R.string.journey_invalid_waypoints
        JourneyPlanError.ForecastCountMismatch -> R.string.journey_forecast_error
        is JourneyPlanError.Checkpoints -> error.messageRes()
        is JourneyPlanError.Routing -> error.messageRes()
    }

@StringRes
private fun CheckpointError.messageRes(): Int =
    when (this) {
        is CheckpointError.InvalidStop -> R.string.journey_route_duration_error
        CheckpointError.TooManyCheckpoints -> R.string.journey_route_too_long
        CheckpointError.NoProgress -> R.string.journey_no_route
        CheckpointError.TimeOutOfRange -> R.string.journey_departure_range
    }

@StringRes
private fun RouteProviderError.messageRes(): Int =
    when (this) {
        RouteProviderError.RoutingUnavailable, RouteProviderError.Unauthorized -> R.string.journey_routing_unavailable
        RouteProviderError.InvalidRequest -> R.string.journey_invalid_waypoints
        RouteProviderError.NoRoute -> R.string.journey_no_route
        is RouteProviderError.RateLimited -> R.string.journey_routing_rate_limited
        RouteProviderError.Timeout -> R.string.journey_routing_timeout
        RouteProviderError.Connection -> R.string.journey_routing_connection
        RouteProviderError.InvalidResponse, is RouteProviderError.Http -> R.string.journey_routing_error
    }

@StringRes
internal fun WeatherError.searchMessageRes(): Int =
    when (this) {
        is WeatherError.Network -> {
            when (kind) {
                NetworkFailureKind.OFFLINE, NetworkFailureKind.CONNECTION -> R.string.journey_search_connection
                NetworkFailureKind.TIMEOUT -> R.string.journey_search_timeout
            }
        }

        is WeatherError.RateLimited -> {
            R.string.journey_search_rate_limited
        }

        is WeatherError.NotFound, is WeatherError.Parse, is WeatherError.Http, is WeatherError.Unknown -> {
            R.string.journey_search_error
        }
    }
