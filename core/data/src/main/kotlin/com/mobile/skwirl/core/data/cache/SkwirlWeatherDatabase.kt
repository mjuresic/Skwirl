package com.mobile.skwirl.core.data.cache

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlaceEntity::class,
        ForecastSnapshotEntity::class,
        HourlyForecastEntity::class,
        DailyForecastEntity::class,
    ],
    version = SkwirlWeatherDatabase.SCHEMA_VERSION,
    exportSchema = true,
)
internal abstract class SkwirlWeatherDatabase : RoomDatabase() {
    abstract fun forecastCacheDao(): ForecastCacheDao

    abstract fun forecastRetentionDao(): ForecastRetentionDao

    companion object {
        const val DATABASE_NAME: String = "skwirl_weather_cache.db"
        const val SCHEMA_VERSION: Int = 1
    }
}
