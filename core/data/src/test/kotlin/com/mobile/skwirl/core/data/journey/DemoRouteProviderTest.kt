package com.mobile.skwirl.core.data.journey

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.domain.journey.RouteProviderError
import com.mobile.skwirl.core.domain.journey.RouteSource
import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock

@RunWith(RobolectricTestRunner::class)
class DemoRouteProviderTest {
    @Test
    fun `blank token selects packaged deterministic demo routes`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val provider = RouteProviders.create("  ", context.assets, Dispatchers.IO, Clock.systemUTC())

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
    fun `empty token never constructs the network provider and arbitrary trips stay unavailable`() =
        runBlocking {
            val provider =
                RouteProviders.select("", Dispatchers.IO, { error("No matching demo") }) {
                    error("Mapbox provider must not be constructed")
                }
            val zagreb = DemoRoute.ZAGREB_SPLIT.points.first()
            val differentOrigin = Coordinates.of(45.813, 15.98)

            assertEquals(
                RouteProviderError.RoutingUnavailable,
                provider.route(listOf(differentOrigin, zagreb)).errorOrNull(),
            )
            assertEquals(
                RouteProviderError.RoutingUnavailable,
                provider.route(DemoRoute.ZAGREB_SPLIT.points.reversed()).errorOrNull(),
            )
        }
}
