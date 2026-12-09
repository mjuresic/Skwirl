package com.mobile.skwirl.core.data.location

import android.content.Context
import android.location.Geocoder
import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.data.di.OpenMeteoHttp
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoTimeZoneLookup
import com.mobile.skwirl.core.domain.location.LocationProvider
import com.mobile.skwirl.core.domain.location.ReverseGeocoder
import com.mobile.skwirl.core.domain.location.TimeZoneLookup
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.time.Clock
import java.util.Locale
import javax.inject.Singleton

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

    @Provides
    @Singleton
    fun provideTimeZoneLookup(
        clock: Clock,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        @OpenMeteoHttp httpClient: Lazy<OkHttpClient>,
    ): TimeZoneLookup {
        val delegate by lazy { OpenMeteoTimeZoneLookup.create(clock, dispatcher, httpClient.get()) }
        return TimeZoneLookup { coordinates -> withContext(dispatcher) { delegate.zoneAt(coordinates) } }
    }
}
