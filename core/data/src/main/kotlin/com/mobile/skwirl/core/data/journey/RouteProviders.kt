package com.mobile.skwirl.core.data.journey

import android.content.res.AssetManager
import com.mobile.skwirl.core.domain.journey.ProvidedRoute
import com.mobile.skwirl.core.domain.journey.RoutePoint
import com.mobile.skwirl.core.domain.journey.RouteProvider
import com.mobile.skwirl.core.domain.journey.RouteProviderError
import com.mobile.skwirl.core.domain.journey.RouteSource
import com.mobile.skwirl.core.domain.result.DomainResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Clock
import java.util.Collections
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val ZAGREB_LATITUDE = 45.815
private const val ZAGREB_LONGITUDE = 15.9819
private val zagreb = RoutePoint.of(ZAGREB_LATITUDE, ZAGREB_LONGITUDE)

/** Ordered public presets for the offline demo, backed by synthetic fixtures. */
@Suppress("MagicNumber") // Each preset declares its public city-center coordinates.
enum class DemoRoute(
    internal val fixtureName: String,
    origin: RoutePoint,
    destination: RoutePoint,
) {
    KRK_ZAGREB("krk-zagreb.json", RoutePoint.of(45.0256, 14.5753), zagreb),
    ZAGREB_SPLIT("zagreb-split.json", zagreb, RoutePoint.of(43.5081, 16.4402)),
    ZAGREB_RIJEKA("zagreb-rijeka.json", zagreb, RoutePoint.of(45.3271, 14.4422)),
    ;

    val points: List<RoutePoint> = Collections.unmodifiableList(listOf(origin, destination))
}

object RouteProviders {
    /**
     * A Mapbox token selects Mapbox Directions. Without one, routes come from the keyless OSRM demo server. Either way the
     * bundled presets answer when the network is down, so the demo trip always plans offline (ADR-0014).
     */
    fun create(
        accessToken: String,
        assets: AssetManager,
        ioDispatcher: CoroutineDispatcher,
        clock: Clock,
    ): RouteProvider =
        select(
            accessToken = accessToken,
            ioDispatcher = ioDispatcher,
            readFixture = assets.fixtureReader(),
            mapbox = { token -> MapboxRouteProvider.create(token, ioDispatcher, clock) },
            keyless = { OsrmRouteProvider.create(ioDispatcher, clock) },
        )

    /** Bundled presets only, with no network. For deterministic tests and screenshots. */
    fun demo(
        assets: AssetManager,
        ioDispatcher: CoroutineDispatcher,
    ): RouteProvider = DemoRouteProvider(assets.fixtureReader(), ioDispatcher)

    internal fun select(
        accessToken: String,
        ioDispatcher: CoroutineDispatcher,
        readFixture: (String) -> String,
        mapbox: (String) -> RouteProvider,
        keyless: () -> RouteProvider,
    ): RouteProvider {
        val live = if (accessToken.isBlank()) keyless() else mapbox(accessToken.trim())
        return OfflineFallbackRouteProvider(live, DemoRouteProvider(readFixture, ioDispatcher))
    }

    private fun AssetManager.fixtureReader(): (String) -> String = { name -> open("journey/$name").bufferedReader().use { it.readText() } }
}

/** Uses the live route when it can, and a nearby preset only when the network or the server is unavailable. */
private class OfflineFallbackRouteProvider(
    private val live: RouteProvider,
    private val demo: RouteProvider,
) : RouteProvider {
    override suspend fun route(points: List<RoutePoint>): DomainResult<ProvidedRoute, RouteProviderError> {
        val result = live.route(points)
        val shouldFallBack = result.errorOrNull()?.isTransient() == true
        return if (shouldFallBack) demo.route(points).takeIf { it.errorOrNull() == null } ?: result else result
    }

    private fun RouteProviderError.isTransient(): Boolean =
        when (this) {
            RouteProviderError.Connection, RouteProviderError.Timeout, is RouteProviderError.RateLimited -> true
            is RouteProviderError.Http -> status >= HTTP_SERVER_ERROR
            else -> false
        }
}

/** Matches a two-point request to the preset whose endpoints are both within [DEMO_SNAP_METERS]. */
private class DemoRouteProvider(
    private val readFixture: (String) -> String,
    private val ioDispatcher: CoroutineDispatcher,
) : RouteProvider {
    override suspend fun route(points: List<RoutePoint>): DomainResult<ProvidedRoute, RouteProviderError> {
        val demo =
            DemoRoute.entries.firstOrNull { preset ->
                points.size == preset.points.size && points.zip(preset.points).all { (a, b) -> metersBetween(a, b) <= DEMO_SNAP_METERS }
            } ?: return DomainResult.Failure(RouteProviderError.RoutingUnavailable)

        return withContext(ioDispatcher) {
            try {
                DirectionsParser.parse(readFixture(demo.fixtureName), demo.points.size, RouteSource.DEMO_FIXTURE)
            } catch (_: IOException) {
                DomainResult.Failure(RouteProviderError.InvalidResponse)
            }
        }
    }
}

private const val HTTP_SERVER_ERROR = 500
private const val DEMO_SNAP_METERS = 25_000.0
private const val EARTH_RADIUS_METERS = 6_371_000.0

/** Great-circle distance, used only to recognise a preset's endpoints, never as a route length (SPEC §6.2). */
internal fun metersBetween(
    a: RoutePoint,
    b: RoutePoint,
): Double {
    val halfLat = Math.toRadians(b.latitude - a.latitude) / 2
    val halfLon = Math.toRadians(b.longitude - a.longitude) / 2
    val h = sin(halfLat).pow(2) + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(halfLon).pow(2)
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(h).coerceAtMost(1.0))
}
