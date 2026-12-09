package com.mobile.skwirl.core.data.di

import com.mobile.skwirl.core.data.weather.ForecastRemoteDataSource
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoForecastClient
import com.mobile.skwirl.core.data.weather.repository.OfflineFirstWeatherRepository
import com.mobile.skwirl.core.domain.weather.ForecastStorage
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.OkHttpClient
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal interface WeatherRepositoryModule {
    @Binds
    fun bindWeatherRepository(repository: OfflineFirstWeatherRepository): WeatherRepository

    @Binds
    fun bindForecastStorage(repository: OfflineFirstWeatherRepository): ForecastStorage

    companion object {
        @Provides
        @Singleton
        fun provideForecastRemoteDataSource(
            clock: Clock,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
            @OpenMeteoHttp httpClient: OkHttpClient,
        ): ForecastRemoteDataSource = OpenMeteoForecastClient.create(clock, ioDispatcher, httpClient)
    }
}
