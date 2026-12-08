package com.mobile.skwirl.core.data.di

import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoHttpClient
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.Optional
import javax.inject.Singleton

/** HTTP clients. This module cannot see the app's `BuildConfig`, so logging is switched on by an optional binding. */
@Module
@InstallIn(SingletonComponent::class)
interface NetworkModule {
    @BindsOptionalOf
    @HttpDebugLogging
    fun optionalHttpDebugLogging(): Boolean

    companion object {
        @Provides
        @Singleton
        @OpenMeteoHttp
        fun provideOpenMeteoHttpClient(
            @HttpDebugLogging debugLogging: Optional<Boolean>,
        ): OkHttpClient = OpenMeteoHttpClient.create(enableDebugLogging = debugLogging.orElse(false))
    }
}
