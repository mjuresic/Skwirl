package com.mobile.skwirl.diagnostics

import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import com.mobile.skwirl.core.data.diagnostics.NoOpDiagnostics
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Compiled only when `app/google-services.json` is absent (ADR-0006). Binds [NoOpDiagnostics] with zero Firebase
 * classes on the classpath.
 */
@Module
@InstallIn(SingletonComponent::class)
object DiagnosticsModule {
    @Provides
    @Singleton
    fun provideDiagnostics(): Diagnostics = NoOpDiagnostics
}
