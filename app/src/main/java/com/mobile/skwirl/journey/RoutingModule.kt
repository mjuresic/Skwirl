package com.mobile.skwirl.journey

import android.content.Context
import com.mobile.skwirl.BuildConfig
import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.data.journey.RouteProviders
import com.mobile.skwirl.core.domain.journey.RouteProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RoutingModule {
    @Provides
    @Singleton
    fun provideRouteProvider(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        clock: Clock,
    ): RouteProvider = RouteProviders.create(BuildConfig.MAPBOX_ACCESS_TOKEN, context.assets, ioDispatcher, clock)
}
