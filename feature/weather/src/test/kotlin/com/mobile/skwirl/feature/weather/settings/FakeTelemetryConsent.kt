package com.mobile.skwirl.feature.weather.settings

import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import com.mobile.skwirl.core.domain.privacy.TelemetryConsentWriteFailure
import kotlinx.coroutines.flow.MutableStateFlow

/** [collection] records every switch of the telemetry SDKs, as the data layer's implementation makes them. */
internal class FakeTelemetryConsent(
    override val isAvailable: Boolean = true,
) : TelemetryConsent {
    override val enabled = MutableStateFlow(false)
    val collection = mutableListOf<Boolean>()
    var failWrites = false

    /** Runs before each write, so a test can hold or fail a particular one. */
    var beforeWrite: suspend (Boolean) -> Unit = {}

    override suspend fun setEnabled(enabled: Boolean) {
        beforeWrite(enabled)
        if (failWrites) throw TelemetryConsentWriteFailure()
        collection += enabled
        this.enabled.value = enabled
    }

    override suspend fun applyStored() {
        collection += enabled.value
    }
}
