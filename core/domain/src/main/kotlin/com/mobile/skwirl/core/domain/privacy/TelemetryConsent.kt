package com.mobile.skwirl.core.domain.privacy

import kotlinx.coroutines.flow.Flow

/** The user's choice could not be stored. */
class TelemetryConsentWriteFailure : Exception()

/**
 * The user's choice about operational telemetry (crash and performance reports, SPEC §9.1). Off until the user turns
 * it on. Implementations are main-safe and keep the telemetry SDKs in step with the choice.
 */
interface TelemetryConsent {
    /** False when this build has no telemetry backend, so there is nothing to opt in to. */
    val isAvailable: Boolean

    /** The choice now and after each change; the first value arrives once it has been read. */
    val enabled: Flow<Boolean>

    /**
     * Applies [enabled] to collection at once and stores it. Turning collection off takes effect even when storing
     * fails; turning it on takes effect only once stored.
     *
     * @throws TelemetryConsentWriteFailure when the choice was not stored.
     */
    suspend fun setEnabled(enabled: Boolean)

    /** Applies the stored choice to collection; run once when the app starts. */
    suspend fun applyStored()
}
