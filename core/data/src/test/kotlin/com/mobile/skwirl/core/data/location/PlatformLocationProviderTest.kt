package com.mobile.skwirl.core.data.location

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.domain.location.LocationResult
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.testing.time.MutableClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Positions here are the public centre of Zagreb, never anyone's. */
private const val LATITUDE = 45.8131
private const val LONGITUDE = 15.9772

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlatformLocationProviderTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(LocationManager::class.java)
    private val shadow = shadowOf(manager)
    private val clock = MutableClock()

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        shadow.setLocationEnabled(true)
        shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        shadow.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
    }

    private fun TestScope.provider() = PlatformLocationProvider(app, clock, StandardTestDispatcher(testScheduler))

    private fun fix(
        provider: String,
        age: kotlin.time.Duration = 0.seconds,
    ) = Location(provider).apply {
        latitude = LATITUDE
        longitude = LONGITUDE
        accuracy = 50f
        time = System.currentTimeMillis()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() - age.inWholeNanoseconds
    }

    private fun deliver(
        provider: String,
        location: Location,
    ) {
        shadow.simulateLocation(provider, location)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun pending(provider: String) = shadow.getLocationRequests(provider).size

    @Test
    fun aFixWithApproximatePermissionIsCoarsened() =
        runTest {
            val result = async { provider().currentLocation() }
            runCurrent()
            deliver(LocationManager.NETWORK_PROVIDER, fix(LocationManager.NETWORK_PROVIDER))

            assertEquals(LocationResult.Located(Coordinates.of(45.81, 15.98), clock.instant()), result.await())
        }

    @Test
    fun theFusedProviderIsPreferredThenNetworkThenGps() =
        runTest {
            shadow.setProviderEnabled(LocationManager.FUSED_PROVIDER, true)
            val fused = async { provider().currentLocation() }
            runCurrent()
            assertEquals(1, pending(LocationManager.FUSED_PROVIDER))
            assertEquals(0, pending(LocationManager.NETWORK_PROVIDER))
            fused.cancelAndJoin()

            shadow.setProviderEnabled(LocationManager.FUSED_PROVIDER, false)
            val network = async { provider().currentLocation() }
            runCurrent()
            assertEquals(1, pending(LocationManager.NETWORK_PROVIDER))
            assertEquals(0, pending(LocationManager.GPS_PROVIDER))
            network.cancelAndJoin()

            shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
            val gps = async { provider().currentLocation() }
            runCurrent()
            assertEquals(1, pending(LocationManager.GPS_PROVIDER))
            gps.cancelAndJoin()
        }

    @Test
    fun noPermissionAsksTheSystemForNothing() =
        runTest {
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)

            assertEquals(LocationResult.PermissionDenied, provider().currentLocation())
            assertEquals(0, pending(LocationManager.NETWORK_PROVIDER))
        }

    @Test
    fun locationSwitchedOffIsReportedAsDisabled() =
        runTest {
            shadow.setLocationEnabled(false)

            assertEquals(LocationResult.Disabled, provider().currentLocation())
        }

    @Test
    fun withoutAnyEnabledProviderTheLocationIsUnavailable() =
        runTest {
            shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
            shadow.setProviderEnabled(LocationManager.GPS_PROVIDER, false)

            assertEquals(LocationResult.Unavailable, provider().currentLocation())
        }

    @Test
    fun noFixWithinTenSecondsTimesOutAndStopsThePlatformRequest() =
        runTest {
            val result = async { provider().currentLocation() }
            runCurrent()
            advanceTimeBy(DEFAULT_FIX_TIMEOUT)
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(LocationResult.Timeout, result.await())
            assertEquals(0, pending(LocationManager.NETWORK_PROVIDER))
        }

    @Test
    fun cancellationStopsThePlatformRequestAndIsNotSwallowed() =
        runTest {
            val result = async { provider().currentLocation() }
            runCurrent()
            assertEquals(1, pending(LocationManager.NETWORK_PROVIDER))

            result.cancelAndJoin()
            shadowOf(Looper.getMainLooper()).idle()

            assertTrue(result.isCancelled)
            assertEquals(0, pending(LocationManager.NETWORK_PROVIDER))
        }

    @Test
    fun anOldPositionIsNeverPresentedAsCurrent() =
        runTest {
            // Robolectric's boot clock starts near zero; give the "old" fix room to be old.
            SystemClock.setCurrentTimeMillis(System.currentTimeMillis())
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(10))
            val provider = provider()
            val result = async { provider.currentLocation() }
            runCurrent()
            deliver(LocationManager.NETWORK_PROVIDER, fix(LocationManager.NETWORK_PROVIDER, age = 5.minutes))
            advanceTimeBy(DEFAULT_FIX_TIMEOUT)

            val answer = result.await()
            assertTrue("$answer", answer == LocationResult.Unavailable || answer == LocationResult.Timeout)
        }
}
