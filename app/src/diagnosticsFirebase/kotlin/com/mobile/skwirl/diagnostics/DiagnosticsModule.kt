package com.mobile.skwirl.diagnostics

import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Compiled only when `app/google-services.json` (or `-Pskwirl.googleServicesFile`) is present at build time
 * (ADR-0006). Binds [FirebaseDiagnostics] as the application's [Diagnostics] implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
object DiagnosticsModule {
    @Provides
    @Singleton
    fun provideDiagnostics(): Diagnostics = FirebaseDiagnostics()
}
