package com.mobile.skwirl.core.data.cache

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlaceEntity::class,
        LibraryPlace::class,
        ForecastSnapshotEntity::class,
        HourlyForecastEntity::class,
        DailyForecastEntity::class,
        SavedJourneyRow::class,
    ],
    version = SkwirlWeatherDatabase.SCHEMA_VERSION,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
internal abstract class SkwirlWeatherDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    abstract fun forecastCacheDao(): ForecastCacheDao

    abstract fun forecastRetentionDao(): ForecastRetentionDao

    abstract fun savedForecastDao(): SavedForecastDao

    abstract fun savedJourneyDao(): SavedJourneyDao

    companion object {
        const val DATABASE_NAME: String = "skwirl_weather_cache.db"
        const val SCHEMA_VERSION: Int = 3
    }
}
