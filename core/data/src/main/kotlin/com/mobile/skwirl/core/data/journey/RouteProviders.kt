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
    fun create(
        accessToken: String,
        assets: AssetManager,
        ioDispatcher: CoroutineDispatcher,
        clock: Clock,
    ): RouteProvider =
        select(
            accessToken = accessToken,
            ioDispatcher = ioDispatcher,
            readFixture = { name -> assets.open("journey/$name").bufferedReader().use { it.readText() } },
            mapbox = { token -> MapboxRouteProvider.create(token, ioDispatcher, clock) },
        )

    internal fun select(
        accessToken: String,
        ioDispatcher: CoroutineDispatcher,
        readFixture: (String) -> String,
        mapbox: (String) -> RouteProvider,
    ): RouteProvider = if (accessToken.isBlank()) DemoRouteProvider(readFixture, ioDispatcher) else mapbox(accessToken.trim())
}

private class DemoRouteProvider(
    private val readFixture: (String) -> String,
    private val ioDispatcher: CoroutineDispatcher,
) : RouteProvider {
    override suspend fun route(points: List<RoutePoint>): DomainResult<ProvidedRoute, RouteProviderError> {
        val demo =
            DemoRoute.entries.firstOrNull { it.points == points }
                ?: return DomainResult.Failure(RouteProviderError.RoutingUnavailable)

        return withContext(ioDispatcher) {
            try {
                DirectionsParser.parse(readFixture(demo.fixtureName), demo.points.size, RouteSource.DEMO_FIXTURE)
            } catch (_: IOException) {
                DomainResult.Failure(RouteProviderError.InvalidResponse)
            }
        }
    }
}
