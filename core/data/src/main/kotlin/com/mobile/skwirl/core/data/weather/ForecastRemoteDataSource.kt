package com.mobile.skwirl.core.data.weather

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.WeatherError

/**
 * Remote forecast provider as seen by the repository. No caching: every call may go to the network.
 */
interface ForecastRemoteDataSource {
    /**
     * Fetches a forecast for [place]. Expected failures are returned as [WeatherError]; coroutine cancellation is
     * always propagated.
     */
    suspend fun fetchForecast(place: Place): DomainResult<RemoteForecast, WeatherError>
}

/**
 * A usable forecast plus what the provider payload was missing. A non-empty [warnings] list means the forecast is
 * partial: the affected values are `null` (or the block is empty), never guessed.
 */
data class RemoteForecast(
    val forecast: Forecast,
    val warnings: List<MappingWarning> = emptyList(),
)

enum class ForecastBlock {
    CURRENT,
    HOURLY,
    DAILY,
}

enum class MappingIssue {
    /** The provider sent no such block. */
    BLOCK_MISSING,

    /** Timestamps (or the offset needed to read them) were absent or inconsistent, so the block was dropped. */
    INVALID_TIME_AXIS,

    /** A requested variable was absent; its values are `null`. */
    SERIES_MISSING,

    /** A variable's array length differed from the time array; the whole variable was dropped, not truncated. */
    SERIES_LENGTH_MISMATCH,
}

/** [field] is a provider variable name, never a value, so warnings are safe to log. */
data class MappingWarning(
    val block: ForecastBlock,
    val issue: MappingIssue,
    val field: String? = null,
)
