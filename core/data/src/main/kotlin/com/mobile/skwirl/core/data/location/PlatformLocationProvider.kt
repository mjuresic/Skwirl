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

/** In order of preference: the fused provider combines the others and answers fastest. */
private val PROVIDERS = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)

internal val DEFAULT_FIX_TIMEOUT: Duration = 10.seconds

/** The platform may answer with a recent cached position; anything older than this is not "where you are". */
internal val MAX_FIX_AGE: Duration = 2.minutes

/**
 * [LocationProvider] on the platform [LocationManager] (no Play services): one `getCurrentLocation` request, cancelled
 * through its [CancellationSignal] after [timeout] or when the caller stops waiting. Approximate permission is enough.
 * Positions are coarsened here and never logged.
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
        listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            .any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private suspend fun locate(manager: LocationManager): LocationResult {
        val provider =
            PROVIDERS.firstOrNull { manager.hasProvider(it) && manager.isProviderEnabled(it) }
                ?: return LocationResult.Unavailable
        return try {
            // `null` is the time-out; an [Answer] without a location means the platform gave up.
            val answer = withTimeoutOrNull(timeout) { Answer(request(manager, provider)) }
            when {
                answer == null -> LocationResult.Timeout
                answer.location != null -> result(answer.location)
                manager.isLocationEnabled -> LocationResult.Unavailable
                else -> LocationResult.Disabled
            }
        } catch (_: SecurityException) {
            // Revoked between the check and the request. The message is dropped: nothing about it is logged.
            LocationResult.PermissionDenied
        }
    }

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

    private fun result(location: Location): LocationResult {
        val age = (elapsedRealtimeNanos() - location.elapsedRealtimeNanos).coerceAtLeast(0).nanoseconds
        val coordinates = Coordinates.create(location.latitude, location.longitude).getOrNull()
        return if (coordinates == null || age > MAX_FIX_AGE) {
            LocationResult.Unavailable
        } else {
            LocationResult.Located(coordinates.coarsened(), clock.instant().minus(age.toJavaDuration()))
        }
    }

    private class Answer(
        val location: Location?,
    )
}
