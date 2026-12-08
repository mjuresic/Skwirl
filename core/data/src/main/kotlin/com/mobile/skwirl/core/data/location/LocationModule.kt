package com.mobile.skwirl.core.data.location

import android.content.Context
import android.location.Geocoder
import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.domain.location.LocationProvider
import com.mobile.skwirl.core.domain.location.ReverseGeocoder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import java.time.Clock
import java.util.Locale

/** The platform location adapters; no Play services. */
@Module
@InstallIn(SingletonComponent::class)
object LocationModule {
    @Provides
    fun provideLocationProvider(
        @ApplicationContext context: Context,
        clock: Clock,
        @IoDispatcher dispatcher: CoroutineDispatcher,
    ): LocationProvider = PlatformLocationProvider(context, clock, dispatcher)

    @Provides
    fun provideReverseGeocoder(
        @ApplicationContext context: Context,
        @IoDispatcher dispatcher: CoroutineDispatcher,
    ): ReverseGeocoder = PlatformReverseGeocoder(dispatcher) { Geocoder(context, Locale.getDefault()) }
}
