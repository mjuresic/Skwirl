package com.mobile.skwirl.core.data.journey

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.domain.journey.RouteProvider
import com.mobile.skwirl.core.domain.journey.RouteProviderError
import com.mobile.skwirl.core.domain.journey.RouteSource
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.result.DomainResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DemoRouteProviderTest {
    @Test
    fun `demo provider returns packaged deterministic routes`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val provider = RouteProviders.demo(context.assets, Dispatchers.IO)

            val split = requireNotNull(provider.route(DemoRoute.ZAGREB_SPLIT.points).getOrNull())
            val again = requireNotNull(provider.route(DemoRoute.ZAGREB_SPLIT.points).getOrNull())
            val rijeka = requireNotNull(provider.route(DemoRoute.ZAGREB_RIJEKA.points).getOrNull())
            val krk = requireNotNull(provider.route(DemoRoute.KRK_ZAGREB.points).getOrNull())

            assertEquals(RouteSource.DEMO_FIXTURE, split.source)
            assertEquals(DemoRoute.ZAGREB_SPLIT.points, split.snappedWaypoints)
            assertEquals(split.route.vertices, again.route.vertices)
            assertNotEquals(split.route.vertices, rijeka.route.vertices)
            assertEquals(DemoRoute.KRK_ZAGREB.points, krk.snappedWaypoints)
        }

    @Test
    fun `demo provider snaps nearby endpoints to a preset and rejects other trips`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val provider = RouteProviders.demo(context.assets, Dispatchers.IO)
            val zagreb = DemoRoute.ZAGREB_SPLIT.points.first()
            val searchedZagreb = Coordinates.of(45.813, 15.977)
            val pula = Coordinates.of(44.8666, 13.8496)

            val split = requireNotNull(provider.route(listOf(searchedZagreb, DemoRoute.ZAGREB_SPLIT.points.last())).getOrNull())
            assertEquals(RouteSource.DEMO_FIXTURE, split.source)
            assertEquals(DemoRoute.ZAGREB_SPLIT.points, split.snappedWaypoints)
            assertEquals(RouteProviderError.RoutingUnavailable, provider.route(listOf(zagreb, pula)).errorOrNull())
            assertEquals(
                RouteProviderError.RoutingUnavailable,
                provider.route(DemoRoute.ZAGREB_SPLIT.points.reversed()).errorOrNull(),
            )
        }

    @Test
    fun `empty token selects keyless routing and never constructs Mapbox`() =
        runBlocking {
            val keyless = RouteProvider { DomainResult.Failure(RouteProviderError.NoRoute) }
            val provider =
                RouteProviders.select(
                    " ",
                    Dispatchers.IO,
                    readFixture = { error("NoRoute is final and must not fall back") },
                    mapbox = { error("Mapbox provider must not be constructed") },
                    keyless = { keyless },
                )

            assertEquals(RouteProviderError.NoRoute, provider.route(DemoRoute.KRK_ZAGREB.points).errorOrNull())
        }

    @Test
    fun `offline demo trip plans from the bundled route even when Mapbox is configured`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            var mapboxCalls = 0
            val offlineMapbox =
                RouteProvider {
                    mapboxCalls++
                    DomainResult.Failure(RouteProviderError.Connection)
                }
            val provider =
                RouteProviders.select(
                    "pk.synthetic-test",
                    Dispatchers.IO,
                    readFixture = { name ->
                        context.assets
                            .open("journey/$name")
                            .bufferedReader()
                            .use { it.readText() }
                    },
                    mapbox = { offlineMapbox },
                    keyless = { error("A token must never select keyless routing") },
                )

            val krk = requireNotNull(provider.route(DemoRoute.KRK_ZAGREB.points).getOrNull())
            assertEquals(RouteSource.DEMO_FIXTURE, krk.source)
            assertEquals(1, mapboxCalls)
            // Other trips still report the connection problem rather than a misleading preset.
            assertEquals(RouteProviderError.Connection, provider.route(DemoRoute.KRK_ZAGREB.points.reversed()).errorOrNull())
        }
}
