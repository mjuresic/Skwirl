package com.mobile.skwirl.core.data.diagnostics

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Active `weather_dashboard_load` custom trace handle backed by [Diagnostics] (SPEC §9.1, W-017).
 *
 * Guarantees idempotent [stop] and defaults any unrecorded outcome on [stop] to `outcome=cancelled` so a trace is never
 * closed without a low-cardinality outcome.
 */
class WeatherDashboardTrace internal constructor(
    private val delegate: DiagnosticsTrace,
) {
    private val stopped = AtomicBoolean(false)

    @Volatile
    private var outcomeRecorded = false

    fun recordSuccess(fromCache: Boolean) {
        if (stopped.get()) return
        WeatherTraceAttributes.forDashboardSuccess(fromCache).forEach(delegate::putAttribute)
        outcomeRecorded = true
    }

    fun recordFailure(
        error: WeatherError,
        hadCachedForecast: Boolean = false,
    ) {
        if (stopped.get()) return
        WeatherTraceAttributes.forDashboardError(error, hadCachedForecast).forEach(delegate::putAttribute)
        outcomeRecorded = true
    }

    fun recordCancelled() {
        if (stopped.get()) return
        WeatherTraceAttributes.forDashboardCancelled().forEach(delegate::putAttribute)
        outcomeRecorded = true
    }

    fun stop() {
        if (stopped.compareAndSet(false, true)) {
            if (!outcomeRecorded) {
                WeatherTraceAttributes.forDashboardCancelled().forEach(delegate::putAttribute)
            }
            delegate.stop()
        }
    }
}

/**
 * Active `city_search_response` custom trace handle backed by [Diagnostics] (SPEC §9.1, W-017).
 *
 * Guarantees idempotent [stop] and defaults any unrecorded outcome on [stop] to `outcome=cancelled`.
 */
class CitySearchDiagnosticsTrace internal constructor(
    private val delegate: DiagnosticsTrace,
) {
    private val stopped = AtomicBoolean(false)

    @Volatile
    private var outcomeRecorded = false

    fun recordResult(
        result: DomainResult<List<Place>, WeatherError>,
        fromNetwork: Boolean = true,
    ) {
        if (stopped.get()) return
        WeatherTraceAttributes.forCitySearchResult(result, fromNetwork).forEach(delegate::putAttribute)
        outcomeRecorded = true
    }

    fun recordCancelled() {
        if (stopped.get()) return
        WeatherTraceAttributes.forCitySearchCancelled().forEach(delegate::putAttribute)
        outcomeRecorded = true
    }

    fun stop() {
        if (stopped.compareAndSet(false, true)) {
            if (!outcomeRecorded) {
                WeatherTraceAttributes.forCitySearchCancelled().forEach(delegate::putAttribute)
            }
            delegate.stop()
        }
    }
}

/** Starts a `weather_dashboard_load` custom trace through [Diagnostics]. */
fun Diagnostics.startWeatherDashboardTrace(): WeatherDashboardTrace =
    WeatherDashboardTrace(startTrace(WeatherTraceAttributes.DASHBOARD_TRACE_NAME))

/** Starts a `city_search_response` custom trace through [Diagnostics]. */
fun Diagnostics.startCitySearchTrace(): CitySearchDiagnosticsTrace =
    CitySearchDiagnosticsTrace(startTrace(WeatherTraceAttributes.CITY_SEARCH_TRACE_NAME))

/**
 * Wraps a suspending forecast load/refresh in `weather_dashboard_load`, recording `outcome=success`,
 * `outcome=<typed error kind>`, or `outcome=cancelled` before stopping and never swallowing [CancellationException].
 */
@Suppress("TooGenericExceptionCaught")
suspend fun Diagnostics.traceWeatherRefresh(
    hadCachedForecast: Boolean = false,
    block: suspend () -> DomainResult<Forecast, WeatherError>,
): DomainResult<Forecast, WeatherError> {
    val trace = startWeatherDashboardTrace()
    return try {
        val result = block()
        when (result) {
            is DomainResult.Success -> trace.recordSuccess(fromCache = false)
            is DomainResult.Failure -> trace.recordFailure(result.error, hadCachedForecast = hadCachedForecast)
        }
        result
    } catch (cancellation: CancellationException) {
        trace.recordCancelled()
        throw cancellation
    } catch (unexpected: Throwable) {
        trace.recordFailure(WeatherError.Unknown(), hadCachedForecast = hadCachedForecast)
        throw unexpected
    } finally {
        trace.stop()
    }
}

/**
 * Wraps a suspending place search in `city_search_response`, recording low-cardinality source, result count bucket,
 * and outcome (`success`, `<typed error kind>`, or `cancelled`) and never swallowing [CancellationException].
 */
@Suppress("TooGenericExceptionCaught")
suspend fun Diagnostics.traceCitySearch(
    fromNetwork: Boolean = true,
    block: suspend () -> DomainResult<List<Place>, WeatherError>,
): DomainResult<List<Place>, WeatherError> {
    val trace = startCitySearchTrace()
    return try {
        val result = block()
        trace.recordResult(result, fromNetwork = fromNetwork)
        result
    } catch (cancellation: CancellationException) {
        trace.recordCancelled()
        throw cancellation
    } catch (unexpected: Throwable) {
        trace.recordResult(DomainResult.Failure(WeatherError.Unknown()), fromNetwork = fromNetwork)
        throw unexpected
    } finally {
        trace.stop()
    }
}
