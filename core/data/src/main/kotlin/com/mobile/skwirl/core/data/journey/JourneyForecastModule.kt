package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.data.di.OpenMeteoHttp
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoForecastClient
import com.mobile.skwirl.core.domain.journey.RouteForecastRepository
import com.mobile.skwirl.core.domain.journey.TimedCheckpoint
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object JourneyForecastModule {
    @Provides
    @Singleton
    fun provideRouteForecastRepository(
        clock: Clock,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        @OpenMeteoHttp httpClient: Lazy<OkHttpClient>,
    ): RouteForecastRepository =
        object : RouteForecastRepository {
            private val delegate by lazy {
                val client = OpenMeteoForecastClient.create(clock, dispatcher, httpClient.get())
                OpenMeteoRouteForecastRepository(client, clock, dispatcher)
            }

            override suspend fun load(checkpoints: List<TimedCheckpoint>) = withContext(dispatcher) { delegate.load(checkpoints) }
        }
}
