package com.mobile.skwirl.core.data.journey

import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.data.di.OpenMeteoHttp
import com.mobile.skwirl.core.data.weather.openmeteo.OpenMeteoForecastClient
import com.mobile.skwirl.core.domain.journey.RoadStructureSource
import com.mobile.skwirl.core.domain.journey.RouteForecastRepository
import com.mobile.skwirl.core.domain.journey.RouteTowns
import com.mobile.skwirl.core.domain.journey.TimedCheckpoint
import com.mobile.skwirl.core.domain.location.ReverseGeocoder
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
    /** One remembered set of town names for every plan (V-011). */
    @Provides
    @Singleton
    fun provideRouteTowns(geocoder: ReverseGeocoder): RouteTowns = RouteTowns(geocoder)

    /** Bridges and tunnels from OpenStreetMap via FOSSGIS Valhalla (V-012, ADR-0016); one shared request gate. */
    @Provides
    @Singleton
    fun provideRoadStructureSource(
        @IoDispatcher dispatcher: CoroutineDispatcher,
    ): RoadStructureSource {
        val source by lazy { ValhallaRoadStructures.create(dispatcher) }
        return RoadStructureSource { source.structuresAlong(it) }
    }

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
