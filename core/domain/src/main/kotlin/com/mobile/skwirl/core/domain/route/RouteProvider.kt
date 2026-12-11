package com.mobile.skwirl.core.domain.route

import com.mobile.skwirl.core.domain.journey.RoadIncident
import com.mobile.skwirl.core.domain.result.DomainResult
import java.time.Duration
import java.util.Collections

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
    roads: List<RoadSpan> = emptyList(),
    incidents: List<RoadIncident>? = null,
) {
    /** The roads driven, in travel order and without overlaps; empty when the provider named none (V-011). */
    val roads: List<RoadSpan> = Collections.unmodifiableList(roads.toList())

    /** Live incidents in route order (V-012). Null when the provider has no live traffic data, empty when it reports none. */
    val incidents: List<RoadIncident>? = incidents?.let { Collections.unmodifiableList(it.toList()) }

    /** The named road at [meters] along the route, or null between or beyond the known roads. O(log roads). */
    fun roadAt(meters: Double): RoadSpan? {
        val index =
            roads.binarySearch { span ->
                if (meters < span.startMeters) {
                    1
                } else if (meters > span.endMeters) {
                    -1
                } else {
                    0
                }
            }
        return roads.getOrNull(index)
    }
}

/**
 * A stretch of one road as the routing provider names it: [ref] is the sign number ("A6", "D8"), [name] the street or
 * road name. At least one of them is set.
 */
data class RoadSpan(
    val startMeters: Double,
    val endMeters: Double,
    val ref: String?,
    val name: String?,
) {
    init {
        require(startMeters <= endMeters && (ref != null || name != null))
    }

    /** What a driver reads on the signs: the number when there is one, else the name. */
    val label: String get() = ref ?: checkNotNull(name)
}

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
