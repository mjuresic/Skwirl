package com.mobile.skwirl.core.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ForecastCacheDao {
    @Transaction
    @Query("SELECT * FROM cached_places WHERE place_key = :placeKey")
    fun observeSnapshot(placeKey: String): Flow<CachedPlaceWithForecast?>

    @Transaction
    @Query("SELECT * FROM cached_places WHERE place_key = :placeKey")
    suspend fun getSnapshot(placeKey: String): CachedPlaceWithForecast?

    @Query("UPDATE cached_places SET last_accessed_at_epoch_ms = :accessedAtEpochMs WHERE place_key = :placeKey")
    suspend fun touchPlace(
        placeKey: String,
        accessedAtEpochMs: Long,
    ): Int

    @Upsert
    suspend fun upsertPlace(place: PlaceEntity)

    @Query("DELETE FROM forecast_snapshots WHERE place_key = :placeKey")
    suspend fun deleteSnapshot(placeKey: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSnapshot(snapshot: ForecastSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertHourly(rows: List<HourlyForecastEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDaily(rows: List<DailyForecastEntity>)

    @Query("DELETE FROM cached_places WHERE place_key = :placeKey")
    suspend fun deletePlace(placeKey: String): Int

    @Transaction
    suspend fun replaceForecast(batch: ForecastWriteBatch) {
        upsertPlace(batch.place)
        // Cascades to hourly_forecasts and daily_forecasts so no stale rows can leak into the replacement.
        deleteSnapshot(batch.place.placeKey)
        insertSnapshot(batch.snapshot)
        if (batch.hourly.isNotEmpty()) insertHourly(batch.hourly)
        if (batch.daily.isNotEmpty()) insertDaily(batch.daily)
    }
}

@Dao
internal interface ForecastRetentionDao {
    @Query(
        """
        DELETE FROM cached_places
        WHERE place_key != :excludePlaceKey
          AND place_key IN (
              SELECT place_key FROM forecast_snapshots
              WHERE retrieved_at_epoch_ms <= :ageCutoffEpochMs
          )
        """,
    )
    suspend fun deleteExpiredPlaces(
        ageCutoffEpochMs: Long,
        excludePlaceKey: String = NO_EXCLUDED_PLACE_KEY,
    ): Int

    @Query(
        """
        DELETE FROM cached_places
        WHERE place_key NOT IN (
            SELECT place_key FROM cached_places
            ORDER BY last_accessed_at_epoch_ms DESC, place_key ASC
            LIMIT :maxPlaces
        )
        """,
    )
    suspend fun deleteOverflowPlaces(maxPlaces: Int): Int

    @Query("SELECT COUNT(*) FROM cached_places")
    suspend fun countPlaces(): Int

    @Transaction
    suspend fun evictBeyondRetention(
        ageCutoffEpochMs: Long,
        maxPlaces: Int,
        excludePlaceKey: String = NO_EXCLUDED_PLACE_KEY,
    ): Int {
        val expired = deleteExpiredPlaces(ageCutoffEpochMs, excludePlaceKey)
        val overflow = deleteOverflowPlaces(maxPlaces)
        return expired + overflow
    }

    companion object {
        /** Sentinel key that can never match a valid non-blank [PlaceKey]. */
        const val NO_EXCLUDED_PLACE_KEY: String = ""
    }
}
