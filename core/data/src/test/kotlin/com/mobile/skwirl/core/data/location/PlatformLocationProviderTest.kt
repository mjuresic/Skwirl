package com.mobile.skwirl.core.data.location

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLocationManager
import java.util.concurrent.Executor
import java.util.function.Consumer
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Positions here are the public centres of Zagreb and Split, never anyone's. */
private const val LATITUDE = 45.8131
private const val LONGITUDE = 15.9772
private const val SPLIT_LATITUDE = 43.5081
private const val SPLIT_LONGITUDE = 16.4402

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
        ScriptedLocationManager.onLastKnown = null
    }

    private fun TestScope.provider() = PlatformLocationProvider(app, clock, StandardTestDispatcher(testScheduler))

    private fun fix(
        provider: String,
        age: kotlin.time.Duration = 0.seconds,
        latitude: Double = LATITUDE,
        longitude: Double = LONGITUDE,
    ) = Location(provider).apply {
        this.latitude = latitude
        this.longitude = longitude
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
    fun everyEnabledProviderIsAskedAtOnce() =
        runTest {
            shadow.setProviderEnabled(LocationManager.FUSED_PROVIDER, true)
            shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
            val result = async { provider().currentLocation() }
            runCurrent()

            assertEquals(1, pending(LocationManager.FUSED_PROVIDER))
            assertEquals(0, pending(LocationManager.NETWORK_PROVIDER))
            assertEquals(1, pending(LocationManager.GPS_PROVIDER))
            result.cancelAndJoin()
        }

    @Test
    fun theFirstUsableAnswerWinsAndStopsTheOtherRequests() =
        runTest {
            // With approximate permission the fused provider may never answer (no Wi-Fi or cell positioning) while GPS does.
            shadow.setProviderEnabled(LocationManager.FUSED_PROVIDER, true)
            val result = async { provider().currentLocation() }
            runCurrent()
            deliver(LocationManager.GPS_PROVIDER, fix(LocationManager.GPS_PROVIDER, latitude = SPLIT_LATITUDE, longitude = SPLIT_LONGITUDE))

            assertEquals(LocationResult.Located(Coordinates.of(43.51, 16.44), clock.instant()), result.await())
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(0, pending(LocationManager.FUSED_PROVIDER))
            assertEquals(0, pending(LocationManager.NETWORK_PROVIDER))
        }

    @Test
    fun noPermissionAsksTheSystemForNothing() =
        runTest {
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)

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
    fun noFixWithinTheTimeOutTimesOutAndStopsThePlatformRequest() =
        runTest {
            val result = async { provider().currentLocation() }
            runCurrent()
            // As long as the platform itself would wait: a cold approximate fix can take most of it.
            advanceTimeBy(29.seconds)
            runCurrent()
            assertFalse("still waiting after 29 s", result.isCompleted)
            assertEquals(1, pending(LocationManager.NETWORK_PROVIDER))
            assertEquals(1, pending(LocationManager.GPS_PROVIDER))
            advanceTimeBy(1.seconds)
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(LocationResult.Timeout, result.await())
            assertEquals(0, pending(LocationManager.NETWORK_PROVIDER))
            assertEquals(0, pending(LocationManager.GPS_PROVIDER))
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
            assertEquals(0, pending(LocationManager.GPS_PROVIDER))
        }

    /** A provider whose idea of "now" on the boot clock is [later] than the fix about to be delivered. */
    private fun TestScope.providerReadingTheFix(
        location: Location,
        later: kotlin.time.Duration,
    ) = PlatformLocationProvider(
        context = app,
        clock = clock,
        dispatcher = StandardTestDispatcher(testScheduler),
        elapsedRealtimeNanos = { location.elapsedRealtimeNanos + later.inWholeNanoseconds },
    )

    private fun TestScope.locateWithFixOfAge(age: kotlin.time.Duration): LocationResult {
        val location = fix(LocationManager.NETWORK_PROVIDER)
        val provider = providerReadingTheFix(location, later = age)
        val result = async { provider.currentLocation() }
        runCurrent()
        deliver(LocationManager.NETWORK_PROVIDER, location)
        runCurrent()
        // Delivered and answered: nothing here may pass by timing out.
        assertTrue("answered without the time-out", result.isCompleted)
        return result.getCompleted()
    }

    @Test
    fun anOldPositionIsNeverPresentedAsCurrent() =
        runTest {
            val location = fix(LocationManager.NETWORK_PROVIDER)
            val provider = providerReadingTheFix(location, later = 16.minutes)
            val result = async { provider.currentLocation() }
            runCurrent()
            deliver(LocationManager.NETWORK_PROVIDER, location)
            runCurrent()
            // Not where you are, so the other providers are still waited for.
            assertFalse("still waiting for another provider", result.isCompleted)
            advanceTimeBy(DEFAULT_FIX_TIMEOUT)
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(LocationResult.Timeout, result.await())
        }

    @Test
    fun aCachedPositionAsOldAsThePlatformsCoarseCadenceIsDatedToWhenItWasTaken() =
        runTest {
            // Approximate-only apps get a new platform position at most every 10 minutes.
            assertEquals(
                LocationResult.Located(Coordinates.of(45.81, 15.98), clock.instant().minusSeconds(600)),
                locateWithFixOfAge(10.minutes),
            )
        }

    /** Lets the request run out without an answer, the way a cold low-power request often does. */
    private fun TestScope.locateWithoutAnswer(provider: PlatformLocationProvider): LocationResult {
        val result = async { provider.currentLocation() }
        runCurrent()
        advanceTimeBy(DEFAULT_FIX_TIMEOUT)
        runCurrent()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("answered at the time-out", result.isCompleted)
        return result.getCompleted()
    }

    @Test
    fun whenNoFixComesInTimeARecentLastKnownPositionIsUsed() =
        runTest {
            // Older than the 10 s within which Robolectric's shadow answers with it at once (the platform: 30 s).
            val known = fix(LocationManager.NETWORK_PROVIDER, age = 1.minutes)
            shadow.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, known)

            val result = locateWithoutAnswer(providerReadingTheFix(known, later = 5.minutes))

            assertEquals(LocationResult.Located(Coordinates.of(45.81, 15.98), clock.instant().minusSeconds(300)), result)
            assertEquals(0, pending(LocationManager.NETWORK_PROVIDER))
        }

    @Test
    fun aLastKnownPositionTooOldToBeCurrentLeavesTheTimeOut() =
        runTest {
            val known = fix(LocationManager.NETWORK_PROVIDER, age = 1.minutes)
            shadow.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, known)

            assertEquals(LocationResult.Timeout, locateWithoutAnswer(providerReadingTheFix(known, later = 16.minutes)))
        }

    @Test
    fun theNewestLastKnownPositionOfTheEnabledProvidersWins() =
        runTest {
            val older = fix(LocationManager.NETWORK_PROVIDER, age = 8.minutes)
            val newer = fix(LocationManager.GPS_PROVIDER, age = 2.minutes, SPLIT_LATITUDE, SPLIT_LONGITUDE)
            shadow.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, older)
            shadow.setLastKnownLocation(LocationManager.GPS_PROVIDER, newer)
            // "Now" on the boot clock is when the newer fix was two minutes old.
            val provider = providerReadingTheFix(newer, later = 2.minutes)

            assertEquals(
                LocationResult.Located(Coordinates.of(43.51, 16.44), clock.instant().minusSeconds(120)),
                locateWithoutAnswer(provider),
            )
        }

    @Test
    fun aDisabledProvidersLastKnownPositionIsNotUsed() =
        runTest {
            val older = fix(LocationManager.NETWORK_PROVIDER, age = 8.minutes)
            val newer = fix(LocationManager.GPS_PROVIDER, age = 2.minutes, SPLIT_LATITUDE, SPLIT_LONGITUDE)
            shadow.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, older)
            shadow.setLastKnownLocation(LocationManager.GPS_PROVIDER, newer)
            shadow.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
            val provider = providerReadingTheFix(older, later = 8.minutes)

            assertEquals(
                LocationResult.Located(Coordinates.of(45.81, 15.98), clock.instant().minusSeconds(480)),
                locateWithoutAnswer(provider),
            )
        }

    @Test
    fun locationSwitchedOffWhileWaitingIsDisabledNotATimeOut() =
        runTest {
            val result = async { provider().currentLocation() }
            runCurrent()
            shadow.setLocationEnabled(false)
            advanceTimeBy(DEFAULT_FIX_TIMEOUT)
            runCurrent()
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(LocationResult.Disabled, result.await())
        }

    @Test
    @Config(shadows = [ScriptedLocationManager::class])
    fun aPermissionRevokedAtTheLastMomentIsADenialNotACrash() =
        runTest {
            ScriptedLocationManager.onRequest = { _, _ -> throw SecurityException("fixture") }

            assertEquals(LocationResult.PermissionDenied, provider().currentLocation())
        }

    @Test
    @Config(shadows = [ScriptedLocationManager::class])
    fun noPositionFromThePlatformIsUnavailableOrDisabled() =
        runTest {
            ScriptedLocationManager.onRequest = { _, answer -> answer.accept(null) }
            assertEquals(LocationResult.Unavailable, provider().currentLocation())

            // Switched off while the request was running.
            ScriptedLocationManager.onRequest = { _, answer ->
                shadowOf(manager).setLocationEnabled(false)
                answer.accept(null)
            }
            assertEquals(LocationResult.Disabled, provider().currentLocation())
        }

    @Test
    @Config(shadows = [ScriptedLocationManager::class])
    fun aProviderThatGivesUpDoesNotEndTheSearch() =
        runTest {
            ScriptedLocationManager.onRequest = { provider, answer ->
                answer.accept(
                    if (provider ==
                        LocationManager.GPS_PROVIDER
                    ) {
                        fix(provider, latitude = SPLIT_LATITUDE, longitude = SPLIT_LONGITUDE)
                    } else {
                        null
                    },
                )
            }

            assertEquals(LocationResult.Located(Coordinates.of(43.51, 16.44), clock.instant()), provider().currentLocation())
        }

    @Test
    @Config(shadows = [ScriptedLocationManager::class])
    fun aPermissionRevokedBeforeTheLastKnownPositionIsReadIsADenial() =
        runTest {
            ScriptedLocationManager.onRequest = { _, answer -> answer.accept(null) }
            ScriptedLocationManager.onLastKnown = { throw SecurityException("fixture") }

            assertEquals(LocationResult.PermissionDenied, provider().currentLocation())
        }

    @Test
    @Config(shadows = [ScriptedLocationManager::class])
    fun whenThePlatformGivesUpARecentLastKnownPositionIsUsed() =
        runTest {
            val known = fix(LocationManager.NETWORK_PROVIDER)
            shadowOf(manager).setLastKnownLocation(LocationManager.NETWORK_PROVIDER, known)
            ScriptedLocationManager.onRequest = { _, answer -> answer.accept(null) }

            assertEquals(
                LocationResult.Located(Coordinates.of(45.81, 15.98), clock.instant().minusSeconds(240)),
                providerReadingTheFix(known, later = 4.minutes).currentLocation(),
            )
        }
}

/** Lets a test decide what `getCurrentLocation` does, per provider. */
@Implements(LocationManager::class)
class ScriptedLocationManager : ShadowLocationManager() {
    @Implementation
    override fun getCurrentLocation(
        provider: String,
        cancellationSignal: CancellationSignal?,
        executor: Executor,
        consumer: Consumer<Location?>,
    ) = onRequest(provider, consumer)

    @Implementation
    override fun getLastKnownLocation(provider: String): Location? = onLastKnown?.invoke() ?: super.getLastKnownLocation(provider)

    companion object {
        var onRequest: (provider: String, Consumer<Location?>) -> Unit = { _, _ -> }

        /** When set, answers `getLastKnownLocation` instead of the fixture's stored positions. */
        var onLastKnown: (() -> Location?)? = null
    }
}
