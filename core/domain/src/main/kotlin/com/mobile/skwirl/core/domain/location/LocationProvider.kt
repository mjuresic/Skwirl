package com.mobile.skwirl.core.domain.location

import com.mobile.skwirl.core.domain.place.Coordinates
import java.time.Instant

/**
 * The device's position, asked for once and only on an explicit user action (SPEC §5.2). Never polls and never runs in
 * the background. Positions are private user data (SPEC §9): never log them.
 */
fun interface LocationProvider {
    /**
     * One fresh fix, or why there is none. Main-safe; cancelling stops the platform request.
     * [LocationResult.PermanentlyDenied] is never returned here: only a screen can tell whether the system will ask again.
     */
    suspend fun currentLocation(): LocationResult
}

/** The outcome of asking for the current location. */
sealed interface LocationResult {
    /**
     * @property coordinates already [coarsened]; nothing more precise leaves the provider.
     * @property fixedAt when the position was taken.
     */
    data class Located(
        val coordinates: Coordinates,
        val fixedAt: Instant,
    ) : LocationResult {
        /** Hides the position, so that logging an outcome can never leak it. */
        override fun toString(): String = "Located(redacted)"
    }

    /** Neither approximate nor precise location is allowed, including a permission revoked while the app runs. */
    data object PermissionDenied : LocationResult

    /** The user has to allow location in the system settings; the app cannot ask again. */
    data object PermanentlyDenied : LocationResult

    /** Location is switched off for the whole device. */
    data object Disabled : LocationResult

    /** No fix arrived in time. */
    data object Timeout : LocationResult

    /** The device could not produce a current position: no provider, or only an old one. */
    data object Unavailable : LocationResult
}
