package com.mobile.skwirl.diagnostics

import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import com.mobile.skwirl.core.data.diagnostics.SanitizingCrashHandler
import com.mobile.skwirl.feature.weather.diagnostics.WeatherTraces
import com.mobile.skwirl.startup.StartupTask
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

/**
 * Compiled only when `app/google-services.json` (or `-Pskwirl.googleServicesFile`) is present at build time
 * (ADR-0006). Binds a Firebase-backed [com.mobile.skwirl.core.data.diagnostics.SanitizingDiagnostics].
 */
@Module
@InstallIn(SingletonComponent::class)
object DiagnosticsModule {
    @Provides
    @Singleton
    fun provideDiagnostics(): Diagnostics = createFirebaseDiagnostics()

    @Provides
    @Singleton
    fun provideWeatherTraces(diagnostics: Diagnostics): WeatherTraces = createFirebaseWeatherTraces(diagnostics)

    /**
     * Crashlytics installs its crash handler when Firebase starts, before `Application.onCreate`. Wrapping it here means
     * fatal crashes reach Crashlytics without their messages (V-015).
     */
    @Provides
    @IntoSet
    fun provideSanitizedCrashesTask(): StartupTask = StartupTask(SanitizingCrashHandler::install)
}
