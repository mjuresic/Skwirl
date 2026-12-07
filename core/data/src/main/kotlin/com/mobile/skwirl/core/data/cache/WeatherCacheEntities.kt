package com.mobile.skwirl.core.data.cache

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "cached_places",
    indices = [
        Index(value = ["last_accessed_at_epoch_ms"]),
    ],
)
internal data class PlaceEntity(
    @PrimaryKey
    @ColumnInfo(name = "place_key")
    val placeKey: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "region")
    val region: String?,
    @ColumnInfo(name = "country")
    val country: String?,
    @ColumnInfo(name = "time_zone_id")
    val timeZoneId: String,
    @ColumnInfo(name = "latitude")
    val latitude: Double,
    @ColumnInfo(name = "longitude")
    val longitude: Double,
    @ColumnInfo(name = "last_accessed_at_epoch_ms")
    val lastAccessedAtEpochMs: Long,
) {
    /** Compares place metadata while ignoring LRU access timestamp so touch updates do not trigger duplicate emissions. */
    fun hasSameMetadataAs(other: PlaceEntity): Boolean =
        placeKey == other.placeKey &&
            name == other.name &&
            region == other.region &&
            country == other.country &&
            timeZoneId == other.timeZoneId &&
            latitude == other.latitude &&
            longitude == other.longitude
}

internal data class CurrentConditionsEmbedded(
    @ColumnInfo(name = "valid_at_epoch_ms")
    val validAtEpochMs: Long,
    @ColumnInfo(name = "temperature_c")
    val temperatureC: Double?,
    @ColumnInfo(name = "apparent_temperature_c")
    val apparentTemperatureC: Double?,
    @ColumnInfo(name = "relative_humidity_pct")
    val relativeHumidityPct: Int?,
    @ColumnInfo(name = "precipitation_mm")
    val precipitationMm: Double?,
    @ColumnInfo(name = "wmo_code")
    val wmoCode: Int?,
    @ColumnInfo(name = "wind_speed_kmh")
    val windSpeedKmh: Double?,
    @ColumnInfo(name = "wind_gusts_kmh")
    val windGustsKmh: Double?,
    @ColumnInfo(name = "visibility_m")
    val visibilityM: Double?,
)

@Entity(
    tableName = "forecast_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = PlaceEntity::class,
            parentColumns = ["place_key"],
            childColumns = ["place_key"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["retrieved_at_epoch_ms"]),
    ],
)
internal data class ForecastSnapshotEntity(
    @PrimaryKey
    @ColumnInfo(name = "place_key")
    val placeKey: String,
    @ColumnInfo(name = "source_id")
    val sourceId: String,
    @ColumnInfo(name = "source_display_name")
    val sourceDisplayName: String,
    @ColumnInfo(name = "source_attribution_url")
    val sourceAttributionUrl: String,
    @ColumnInfo(name = "retrieved_at_epoch_ms")
    val retrievedAtEpochMs: Long,
    @ColumnInfo(name = "current_expires_at_epoch_ms")
    val currentExpiresAtEpochMs: Long,
    @ColumnInfo(name = "forecast_expires_at_epoch_ms")
    val forecastExpiresAtEpochMs: Long,
    @ColumnInfo(name = "coverage_start_epoch_ms")
    val coverageStartEpochMs: Long?,
    @ColumnInfo(name = "coverage_end_epoch_ms")
    val coverageEndEpochMs: Long?,
    @Embedded(prefix = "current_")
    val current: CurrentConditionsEmbedded?,
)

@Entity(
    tableName = "hourly_forecasts",
    primaryKeys = ["place_key", "time_epoch_ms"],
    foreignKeys = [
        ForeignKey(
            entity = ForecastSnapshotEntity::class,
            parentColumns = ["place_key"],
            childColumns = ["place_key"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class HourlyForecastEntity(
    @ColumnInfo(name = "place_key")
    val placeKey: String,
    @ColumnInfo(name = "time_epoch_ms")
    val timeEpochMs: Long,
    @ColumnInfo(name = "temperature_c")
    val temperatureC: Double?,
    @ColumnInfo(name = "apparent_temperature_c")
    val apparentTemperatureC: Double?,
    @ColumnInfo(name = "relative_humidity_pct")
    val relativeHumidityPct: Int?,
    @ColumnInfo(name = "precipitation_probability_pct")
    val precipitationProbabilityPct: Int?,
    @ColumnInfo(name = "precipitation_mm")
    val precipitationMm: Double?,
    @ColumnInfo(name = "rain_mm")
    val rainMm: Double?,
    @ColumnInfo(name = "snowfall_cm")
    val snowfallCm: Double?,
    @ColumnInfo(name = "visibility_m")
    val visibilityM: Double?,
    @ColumnInfo(name = "wind_speed_kmh")
    val windSpeedKmh: Double?,
    @ColumnInfo(name = "wind_gusts_kmh")
    val windGustsKmh: Double?,
    @ColumnInfo(name = "wmo_code")
    val wmoCode: Int?,
)

@Entity(
    tableName = "daily_forecasts",
    primaryKeys = ["place_key", "date_iso"],
    foreignKeys = [
        ForeignKey(
            entity = ForecastSnapshotEntity::class,
            parentColumns = ["place_key"],
            childColumns = ["place_key"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class DailyForecastEntity(
    @ColumnInfo(name = "place_key")
    val placeKey: String,
    @ColumnInfo(name = "date_iso")
    val dateIso: String,
    @ColumnInfo(name = "temperature_max_c")
    val temperatureMaxC: Double?,
    @ColumnInfo(name = "temperature_min_c")
    val temperatureMinC: Double?,
    @ColumnInfo(name = "precipitation_probability_max_pct")
    val precipitationProbabilityMaxPct: Int?,
    @ColumnInfo(name = "wmo_code")
    val wmoCode: Int?,
    @ColumnInfo(name = "sunrise_epoch_ms")
    val sunriseEpochMs: Long?,
    @ColumnInfo(name = "sunset_epoch_ms")
    val sunsetEpochMs: Long?,
)

internal data class ForecastSnapshotWithSeries(
    @Embedded
    val snapshot: ForecastSnapshotEntity,
    @Relation(
        parentColumn = "place_key",
        entityColumn = "place_key",
    )
    val hourly: List<HourlyForecastEntity>,
    @Relation(
        parentColumn = "place_key",
        entityColumn = "place_key",
    )
    val daily: List<DailyForecastEntity>,
)

internal data class CachedPlaceWithForecast(
    @Embedded
    val place: PlaceEntity,
    @Relation(
        parentColumn = "place_key",
        entityColumn = "place_key",
        entity = ForecastSnapshotEntity::class,
    )
    val snapshot: ForecastSnapshotWithSeries?,
) {
    fun hasSameContentAs(other: CachedPlaceWithForecast?): Boolean =
        other != null &&
            place.hasSameMetadataAs(other.place) &&
            snapshot == other.snapshot
}

internal data class ForecastWriteBatch(
    val place: PlaceEntity,
    val snapshot: ForecastSnapshotEntity,
    val hourly: List<HourlyForecastEntity>,
    val daily: List<DailyForecastEntity>,
)
