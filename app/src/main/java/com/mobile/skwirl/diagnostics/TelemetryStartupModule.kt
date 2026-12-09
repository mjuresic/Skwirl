package com.mobile.skwirl.diagnostics

import com.mobile.skwirl.core.data.di.ApplicationScope
import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import com.mobile.skwirl.startup.StartupTask
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Brings the telemetry SDKs in line with the stored choice at every start (off by default, ADR-0006). Reads and applies
 * off the main thread, so start-up does not wait.
 */
@Module
@InstallIn(SingletonComponent::class)
object TelemetryStartupModule {
    @Provides
    @IntoSet
    fun provideTelemetryStartupTask(
        consent: TelemetryConsent,
        @ApplicationScope scope: CoroutineScope,
    ): StartupTask =
        StartupTask {
            scope.launch { consent.applyStored() }
        }
}
