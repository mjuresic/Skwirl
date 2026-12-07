package com.mobile.skwirl.core.testing.weather

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory fake [WeatherRepository] for state-holder and repository consumer tests.
 */
class FakeWeatherRepository(
    private val onRefresh: suspend (Place) -> DomainResult<Forecast, WeatherError> = {
        DomainResult.Failure(WeatherError.Unknown("No refresh handler configured"))
    },
) : WeatherRepository {
    private val snapshots = MutableStateFlow<Map<Place, ForecastSnapshot>>(emptyMap())
    private val refreshedPlaces = mutableListOf<Place>()

    val refreshCalls: List<Place>
        get() = refreshedPlaces.toList()

    fun emitSnapshot(snapshot: ForecastSnapshot) {
        snapshots.value = snapshots.value + (snapshot.place to snapshot)
    }

    override fun observeForecast(place: Place): Flow<ForecastSnapshot> =
        snapshots.map { map ->
            map[place]
                ?: ForecastSnapshot(
                    place = place,
                    forecast = null,
                    freshness = null,
                    isRefreshing = true,
                    lastError = null,
                )
        }

    override suspend fun refresh(place: Place): DomainResult<Forecast, WeatherError> {
        refreshedPlaces += place
        return onRefresh(place)
    }
}
