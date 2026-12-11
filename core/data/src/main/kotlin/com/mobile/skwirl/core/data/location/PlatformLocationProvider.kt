package com.mobile.skwirl.core.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import com.mobile.skwirl.core.domain.location.LocationProvider
import com.mobile.skwirl.core.domain.location.LocationResult
import com.mobile.skwirl.core.domain.location.coarsened
import com.mobile.skwirl.core.domain.place.Coordinates
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Clock
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/**
 * All asked at once; the first usable answer wins. With approximate permission the fused provider runs at low power and
 * relies on Wi-Fi and cell positioning, which may be off (as on the emulator), while GPS still answers.
 */
private val PROVIDERS = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)

/**
 * The platform's own limit for one `getCurrentLocation` (`MAX_GET_CURRENT_LOCATION_TIMEOUT_MS` in AOSP). With
 * approximate permission the request runs at low power and a cold device can need most of it; the screen shows progress
 * and Cancel meanwhile (SPEC §3: no short response timeouts).
 */
internal val DEFAULT_FIX_TIMEOUT: Duration = 30.seconds

/**
 * Anything older than this is not "where you are". The platform refreshes the position it gives approximate-only apps
 * at most every 10 minutes (`MIN_COARSE_INTERVAL_MS`), so a stricter limit would often reject the only position it has.
 * The trade-off: someone who stayed put gets the right town, while someone driving may get a town up to a quarter of an
 * hour behind them, which they can see and change. The fix is dated when it was taken.
 */
internal val MAX_FIX_AGE: Duration = 15.minutes

/**
 * [LocationProvider] on the platform [LocationManager] (no Play services): one `getCurrentLocation` request per enabled
 * provider, all at once. The first usable position wins and the other requests are cancelled through their
 * [CancellationSignal]s, as all are after [timeout] or when the caller stops waiting. When none brings a usable position,
 * the newest last known position of the enabled providers is used if it is recent enough. Approximate permission is
 * enough. Positions are coarsened here and never logged.
 */
internal class PlatformLocationProvider(
    private val context: Context,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    private val timeout: Duration = DEFAULT_FIX_TIMEOUT,
    private val elapsedRealtimeNanos: () -> Long = SystemClock::elapsedRealtimeNanos,
) : LocationProvider {
    override suspend fun currentLocation(): LocationResult =
        // The permission, setting and provider checks are binder calls, so none of this runs on the main thread.
        withContext(dispatcher) {
            val manager = context.getSystemService(LocationManager::class.java)
            when {
                !hasPermission() -> LocationResult.PermissionDenied
                manager == null -> LocationResult.Unavailable
                !manager.isLocationEnabled -> LocationResult.Disabled
                else -> locate(manager)
            }
        }

    private fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private suspend fun locate(manager: LocationManager): LocationResult {
        val providers = PROVIDERS.filter { manager.hasProvider(it) && manager.isProviderEnabled(it) }
        if (providers.isEmpty()) return LocationResult.Unavailable
        return try {
            // `null` is the time-out; an [Answer] without a location means every provider gave up.
            val answer = withTimeoutOrNull(timeout) { Answer(firstFix(manager, providers)) }
            answer?.location
                ?: lastKnown(manager, providers)
                ?: when {
                    // Switched off while waiting: the settings, not a retry, are the way out.
                    !manager.isLocationEnabled -> LocationResult.Disabled

                    answer == null -> LocationResult.Timeout

                    else -> LocationResult.Unavailable
                }
        } catch (_: SecurityException) {
            // Revoked between the check and the request. The message is dropped: nothing about it is logged.
            LocationResult.PermissionDenied
        }
    }

    /** The first usable position any of [providers] gives; null when all of them give up without one. */
    private suspend fun firstFix(
        manager: LocationManager,
        providers: List<String>,
    ): LocationResult.Located? =
        channelFlow { providers.forEach { provider -> launch { send(request(manager, provider)) } } }
            .mapNotNull { location -> location?.let(::located) }
            // Taking the first cancels the remaining requests; a SecurityException from any of them reaches the caller.
            .firstOrNull()

    // The permission is checked by the caller; a revocation in between surfaces as SecurityException, handled there.
    @SuppressLint("MissingPermission")
    private suspend fun request(
        manager: LocationManager,
        provider: String,
    ): Location? =
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            manager.getCurrentLocation(provider, signal, Executor(Runnable::run)) { location ->
                if (continuation.isActive) continuation.resume(location)
            }
        }

    /** The newest position the enabled providers already hold, when it is recent enough. */
    @SuppressLint("MissingPermission")
    private fun lastKnown(
        manager: LocationManager,
        providers: List<String>,
    ): LocationResult.Located? =
        providers
            .mapNotNull { manager.getLastKnownLocation(it) }
            .maxByOrNull { it.elapsedRealtimeNanos }
            ?.let(::located)

    /** @return null for a position that is invalid or too old to be "where you are". */
    private fun located(location: Location): LocationResult.Located? {
        val age = (elapsedRealtimeNanos() - location.elapsedRealtimeNanos).coerceAtLeast(0).nanoseconds
        val coordinates = Coordinates.create(location.latitude, location.longitude).getOrNull()
        return if (coordinates == null || age > MAX_FIX_AGE) {
            null
        } else {
            LocationResult.Located(coordinates.coarsened(), clock.instant().minus(age.toJavaDuration()))
        }
    }

    private class Answer(
        val location: LocationResult.Located?,
    )
}
