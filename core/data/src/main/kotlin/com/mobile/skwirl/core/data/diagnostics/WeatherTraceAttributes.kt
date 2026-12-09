package com.mobile.skwirl.core.data.diagnostics

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError

/**
 * Pure, low-cardinality attribute builder for `weather_dashboard_load` and `city_search_response` (SPEC §9.1, W-017).
 *
 * Inspects only structural outcomes, data source flags and result list sizes — never reading coordinates, place names,
 * query strings, identifiers, HTTP status numbers or free-form `WeatherError.detail` strings.
 */
object WeatherTraceAttributes {
    val DASHBOARD_TRACE_NAME: DiagnosticsTraceName = DiagnosticsTraceName.WEATHER_DASHBOARD_LOAD
    val CITY_SEARCH_TRACE_NAME: DiagnosticsTraceName = DiagnosticsTraceName.CITY_SEARCH_RESPONSE

    fun outcomeForError(error: WeatherError): DiagnosticsOutcome =
        when (error) {
            is WeatherError.Network -> {
                when (error.kind) {
                    NetworkFailureKind.OFFLINE -> DiagnosticsOutcome.OFFLINE
                    NetworkFailureKind.TIMEOUT -> DiagnosticsOutcome.TIMEOUT
                    NetworkFailureKind.CONNECTION -> DiagnosticsOutcome.NETWORK_ERROR
                }
            }

            is WeatherError.Http -> {
                DiagnosticsOutcome.HTTP_ERROR
            }

            is WeatherError.Parse -> {
                DiagnosticsOutcome.PARSE_ERROR
            }

            is WeatherError.RateLimited -> {
                DiagnosticsOutcome.RATE_LIMITED
            }

            is WeatherError.NotFound -> {
                DiagnosticsOutcome.NOT_FOUND
            }

            is WeatherError.Unknown -> {
                DiagnosticsOutcome.UNKNOWN_ERROR
            }
        }

    fun forDashboardSuccess(fromCache: Boolean): Set<DiagnosticsAttribute> =
        linkedSetOf(
            DiagnosticsAttribute.Source(if (fromCache) DiagnosticsSource.CACHE else DiagnosticsSource.NETWORK),
            DiagnosticsAttribute.CacheHit(fromCache),
            DiagnosticsAttribute.Outcome(DiagnosticsOutcome.SUCCESS),
        )

    fun forDashboardError(
        error: WeatherError,
        hadCachedForecast: Boolean = false,
    ): Set<DiagnosticsAttribute> =
        linkedSetOf(
            DiagnosticsAttribute.Source(DiagnosticsSource.NETWORK),
            DiagnosticsAttribute.CacheHit(hadCachedForecast),
            DiagnosticsAttribute.Outcome(outcomeForError(error)),
        )

    fun forDashboardResult(
        result: DomainResult<Forecast, WeatherError>,
        fromCache: Boolean,
    ): Set<DiagnosticsAttribute> =
        when (result) {
            is DomainResult.Success -> forDashboardSuccess(fromCache)
            is DomainResult.Failure -> forDashboardError(result.error, hadCachedForecast = fromCache)
        }

    fun forDashboardCancelled(): Set<DiagnosticsAttribute> =
        linkedSetOf(
            DiagnosticsAttribute.Outcome(DiagnosticsOutcome.CANCELLED),
        )

    fun forCitySearchResult(
        result: DomainResult<List<Place>, WeatherError>,
        fromNetwork: Boolean = true,
    ): Set<DiagnosticsAttribute> {
        val source = if (fromNetwork) DiagnosticsSource.NETWORK else DiagnosticsSource.LOCAL
        return when (result) {
            is DomainResult.Success -> {
                val bucket = DiagnosticsResultCountBucket.fromCount(result.value.size)
                linkedSetOf(
                    DiagnosticsAttribute.Source(source),
                    DiagnosticsAttribute.ResultCountBucket(bucket),
                    DiagnosticsAttribute.Outcome(DiagnosticsOutcome.SUCCESS),
                )
            }

            is DomainResult.Failure -> {
                linkedSetOf(
                    DiagnosticsAttribute.Source(source),
                    DiagnosticsAttribute.Outcome(outcomeForError(result.error)),
                )
            }
        }
    }

    fun forCitySearchCancelled(): Set<DiagnosticsAttribute> =
        linkedSetOf(
            DiagnosticsAttribute.Outcome(DiagnosticsOutcome.CANCELLED),
        )
}
