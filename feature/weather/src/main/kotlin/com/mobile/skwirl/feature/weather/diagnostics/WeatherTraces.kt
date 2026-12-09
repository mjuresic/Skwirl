package com.mobile.skwirl.feature.weather.diagnostics

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError

/**
 * Minimal performance trace seam for Weather state holders (SPEC §9.1, ADR-0002, ADR-0006, W-017).
 *
 * `:feature:weather` depends only on `:core:domain` and `:core:designsystem`, never on `:core:data`. `:app` binds
 * [NoOpWeatherTraces] in credential-free builds and delegates to `:core:data`'s `Diagnostics` boundary
 * (`weather_dashboard_load` and `city_search_response`) in Firebase-configured builds.
 *
 * Raw strings, coordinates, query text, place names and identifiers cannot be passed through this contract.
 */
interface WeatherTraces {
    fun startDashboardLoad(): DashboardLoadTrace

    fun startCitySearch(): CitySearchTrace
}

/** Active `weather_dashboard_load` trace handle. Callers must invoke [stop] in `finally`. */
interface DashboardLoadTrace {
    fun onSuccess(fromCache: Boolean)

    fun onFailure(
        error: WeatherError,
        hadCachedForecast: Boolean = false,
    )

    fun onCancelled()

    fun stop()
}

/** Active `city_search_response` trace handle. Callers must invoke [stop] in `finally`. */
interface CitySearchTrace {
    fun onResult(
        result: DomainResult<List<Place>, WeatherError>,
        fromNetwork: Boolean = true,
    )

    fun onCancelled()

    fun stop()
}

/** Zero-allocation no-op implementation used in credential-free builds and tests that do not inspect traces. */
object NoOpWeatherTraces : WeatherTraces {
    override fun startDashboardLoad(): DashboardLoadTrace = NoOpDashboardLoadTrace

    override fun startCitySearch(): CitySearchTrace = NoOpCitySearchTrace

    private object NoOpDashboardLoadTrace : DashboardLoadTrace {
        override fun onSuccess(fromCache: Boolean) = Unit

        override fun onFailure(
            error: WeatherError,
            hadCachedForecast: Boolean,
        ) = Unit

        override fun onCancelled() = Unit

        override fun stop() = Unit
    }

    private object NoOpCitySearchTrace : CitySearchTrace {
        override fun onResult(
            result: DomainResult<List<Place>, WeatherError>,
            fromNetwork: Boolean,
        ) = Unit

        override fun onCancelled() = Unit

        override fun stop() = Unit
    }
}
