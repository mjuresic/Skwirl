package com.mobile.skwirl.journey

import com.mobile.skwirl.core.data.di.DefaultDispatcher
import com.mobile.skwirl.core.domain.journey.PlanningRouteRepository
import com.mobile.skwirl.core.domain.journey.RouteForecastRepository
import com.mobile.skwirl.core.domain.journey.RouteProvider
import com.mobile.skwirl.core.domain.journey.RouteRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object JourneyPlanningModule {
    @Provides
    @Singleton
    fun provideRouteRepository(
        routeProvider: RouteProvider,
        forecastRepository: RouteForecastRepository,
        clock: Clock,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ): RouteRepository = PlanningRouteRepository(routeProvider, forecastRepository, clock, dispatcher)
}
