package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.result.DomainResult
import java.time.Duration

fun interface RouteProvider {
    /**
     * Resolve an ordered list containing the origin, any intermediate stops, and the destination.
     * Each pair of consecutive points creates one driving leg. Stop durations belong to the ETA engine.
     */
    suspend fun route(points: List<RoutePoint>): DomainResult<ProvidedRoute, RouteProviderError>
}

class ProvidedRoute(
    val route: Route,
    val snappedWaypoints: List<RoutePoint>,
    val source: RouteSource,
)

enum class RouteSource {
    MAPBOX_DIRECTIONS,

    /** Public OSRM demo server on OpenStreetMap data (ADR-0014). Callers must credit OSRM and OpenStreetMap. */
    OSRM,

    /** Synthetic demo data. Callers must identify it as such wherever it is shown. */
    DEMO_FIXTURE,
}

sealed interface RouteProviderError {
    data object RoutingUnavailable : RouteProviderError

    data object InvalidRequest : RouteProviderError

    data object NoRoute : RouteProviderError

    data object Unauthorized : RouteProviderError

    data class RateLimited(
        val retryAfter: Duration?,
    ) : RouteProviderError

    data class Http(
        val status: Int,
    ) : RouteProviderError

    data object Timeout : RouteProviderError

    data object Connection : RouteProviderError

    data object InvalidResponse : RouteProviderError
}
