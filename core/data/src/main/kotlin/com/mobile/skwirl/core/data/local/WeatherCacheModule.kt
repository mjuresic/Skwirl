package com.mobile.skwirl.core.data.local

import android.content.Context
import androidx.room.Room
import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.domain.journey.SavedJourneyLibrary
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.SavedForecastReader
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import java.time.Clock
import javax.inject.Singleton

/**
 * Provides the Room weather cache database, DAOs, retention policy and [ForecastCache] binding.
 *
 * Intentionally omits any `fallbackToDestructiveMigration*` call: production schema evolution must use explicit
 * migrations verified against exported schemas in `core/data/schemas/` (SPEC §4.1, §5.3, ADR-0011).
 */
@Module
@InstallIn(SingletonComponent::class)
object WeatherCacheModule {
    @Provides
    @Singleton
    internal fun providePlaceLibrary(
        database: SkwirlWeatherDatabase,
        @IoDispatcher dispatcher: CoroutineDispatcher,
    ): PlaceLibrary = RoomPlaceLibrary(database, dispatcher)

    @Provides
    @Singleton
    internal fun provideSavedJourneyLibrary(
        database: SkwirlWeatherDatabase,
        @IoDispatcher dispatcher: CoroutineDispatcher,
    ): SavedJourneyLibrary = RoomSavedJourneyLibrary(database, dispatcher)

    @Provides
    @Singleton
    internal fun provideSavedForecastReader(
        database: SkwirlWeatherDatabase,
        clock: Clock,
        @IoDispatcher dispatcher: CoroutineDispatcher,
    ): SavedForecastReader = RoomSavedForecastReader(database, clock, dispatcher)

    @Provides
    fun provideCacheRetentionPolicy(): CacheRetentionPolicy = CacheRetentionPolicy.Default

    @Provides
    @Singleton
    internal fun provideWeatherDatabase(
        @ApplicationContext context: Context,
    ): SkwirlWeatherDatabase =
        Room
            .databaseBuilder(
                context,
                SkwirlWeatherDatabase::class.java,
                SkwirlWeatherDatabase.DATABASE_NAME,
            ).build()

    @Provides
    @Singleton
    internal fun provideForecastCacheDao(database: SkwirlWeatherDatabase): ForecastCacheDao = database.forecastCacheDao()

    @Provides
    @Singleton
    internal fun provideForecastRetentionDao(database: SkwirlWeatherDatabase): ForecastRetentionDao = database.forecastRetentionDao()

    @Provides
    @Singleton
    internal fun provideForecastCache(
        database: SkwirlWeatherDatabase,
        clock: Clock,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        retentionPolicy: CacheRetentionPolicy,
    ): ForecastCache =
        RoomForecastCache(
            database = database,
            clock = clock,
            ioDispatcher = ioDispatcher,
            retentionPolicy = retentionPolicy,
        )
}
