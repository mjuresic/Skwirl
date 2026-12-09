package com.mobile.skwirl.feature.weather.diagnostics

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Thread-safe recording [WeatherTraces] fake for ViewModel unit tests.
 *
 * Records exact `start`/`stop` pairs, low-cardinality wire attributes (`source`, `cache_hit`, `result_count_bucket`,
 * `outcome`), and exposes [openTraces] to assert that no trace is ever leaked open across superseding or cancellation.
 */
internal class FakeWeatherTraces : WeatherTraces {
    data class RecordedTrace(
        val name: String,
    ) {
        private val attrs = linkedMapOf<String, String>()
        private val stops = AtomicInteger(0)

        val attributes: Map<String, String>
            @Synchronized get() = attrs.toMap()

        val stopCount: Int
            get() = stops.get()

        val isStopped: Boolean
            get() = stops.get() > 0

        @Synchronized
        fun put(
            key: String,
            value: String,
        ) {
            if (stops.get() == 0) {
                attrs[key] = value
            }
        }

        fun markStopped() {
            stops.incrementAndGet()
        }
    }

    val recorded = CopyOnWriteArrayList<RecordedTrace>()

    val dashboardTraces: List<RecordedTrace>
        get() = recorded.filter { it.name == DASHBOARD_TRACE_NAME }

    val searchTraces: List<RecordedTrace>
        get() = recorded.filter { it.name == CITY_SEARCH_TRACE_NAME }

    val openTraces: List<RecordedTrace>
        get() = recorded.filter { !it.isStopped }

    override fun startDashboardLoad(): DashboardLoadTrace {
        val entry = RecordedTrace(DASHBOARD_TRACE_NAME).also(recorded::add)
        return object : DashboardLoadTrace {
            override fun onSuccess(fromCache: Boolean) {
                entry.put("source", if (fromCache) "cache" else "network")
                entry.put("cache_hit", fromCache.toString())
                entry.put("outcome", "success")
            }

            override fun onFailure(
                error: WeatherError,
                hadCachedForecast: Boolean,
            ) {
                entry.put("source", "network")
                entry.put("cache_hit", hadCachedForecast.toString())
                entry.put("outcome", error.toWireOutcome())
            }

            override fun onCancelled() {
                entry.put("outcome", "cancelled")
            }

            override fun stop() {
                entry.markStopped()
            }
        }
    }

    override fun startCitySearch(): CitySearchTrace {
        val entry = RecordedTrace(CITY_SEARCH_TRACE_NAME).also(recorded::add)
        return object : CitySearchTrace {
            override fun onResult(
                result: DomainResult<List<Place>, WeatherError>,
                fromNetwork: Boolean,
            ) {
                entry.put("source", if (fromNetwork) "network" else "local")
                when (result) {
                    is DomainResult.Success -> {
                        val count = result.value.size
                        val bucket =
                            when {
                                count <= 0 -> "0"
                                count <= 5 -> "1-5"
                                else -> "6+"
                            }
                        entry.put("result_count_bucket", bucket)
                        entry.put("outcome", "success")
                    }

                    is DomainResult.Failure -> {
                        entry.put("outcome", result.error.toWireOutcome())
                    }
                }
            }

            override fun onCancelled() {
                entry.put("outcome", "cancelled")
            }

            override fun stop() {
                entry.markStopped()
            }
        }
    }

    companion object {
        const val DASHBOARD_TRACE_NAME = "weather_dashboard_load"
        const val CITY_SEARCH_TRACE_NAME = "city_search_response"

        private fun WeatherError.toWireOutcome(): String =
            when (this) {
                is WeatherError.Network -> {
                    when (kind) {
                        NetworkFailureKind.OFFLINE -> "offline"
                        NetworkFailureKind.TIMEOUT -> "timeout"
                        NetworkFailureKind.CONNECTION -> "network_error"
                    }
                }

                is WeatherError.Http -> {
                    "http_error"
                }

                is WeatherError.Parse -> {
                    "parse_error"
                }

                is WeatherError.RateLimited -> {
                    "rate_limited"
                }

                is WeatherError.NotFound -> {
                    "not_found"
                }

                is WeatherError.Unknown -> {
                    "unknown_error"
                }
            }
    }
}
