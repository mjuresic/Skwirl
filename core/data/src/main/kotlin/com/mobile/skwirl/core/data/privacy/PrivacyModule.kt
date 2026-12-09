package com.mobile.skwirl.core.data.privacy

import android.content.Context
import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Singleton

/** Name of the preferences file; `:app`'s backup rules exclude `<name>.xml`. */
internal const val PRIVACY_PREFERENCES = "skwirl_privacy"

/** [Diagnostics] is bound by `:app`, which knows whether this build has a telemetry backend (ADR-0006). */
@Module
@InstallIn(SingletonComponent::class)
internal object PrivacyModule {
    @Provides
    @Singleton
    fun provideTelemetryConsent(
        @ApplicationContext context: Context,
        diagnostics: Diagnostics,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): TelemetryConsent =
        SharedPreferencesTelemetryConsent(
            openPreferences = { context.getSharedPreferences(PRIVACY_PREFERENCES, Context.MODE_PRIVATE) },
            diagnostics = diagnostics,
            ioDispatcher = ioDispatcher,
        )
}
