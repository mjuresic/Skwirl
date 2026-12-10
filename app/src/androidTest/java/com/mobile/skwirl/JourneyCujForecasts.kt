package com.mobile.skwirl

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicInteger

/** Socket-free Open-Meteo batch responses. All locations change from clear to high gusts after two hours. */
internal class JourneyCujForecasts {
    val clock: Clock = Clock.fixed(Instant.parse("2026-01-15T12:00:00Z"), ZoneOffset.UTC)

    private val forecastRequests = AtomicInteger()
    val requests: Int get() = forecastRequests.get()

    val http: OkHttpClient =
        OkHttpClient
            .Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val body =
                    if (request.url.encodedPath == "/v1/forecast" && request.url.queryParameter("daily") == null) {
                        forecastRequests.incrementAndGet()
                        val locations = checkNotNull(request.url.queryParameter("latitude")).split(',').size
                        response(locations)
                    } else {
                        // The app opens on Weather; these tests exercise route-only forecasts.
                        "{}"
                    }
                Response
                    .Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }.build()

    private fun response(locations: Int): String {
        val times = hours { clock.instant().plus(it.toLong(), ChronoUnit.HOURS).epochSecond }
        val gusts = hours { if (it < HIGH_GUST_START_HOUR) 20 else 100 }
        val dry = hours { 0 }
        val temperature = hours { 15 }
        val visibility = hours { 10_000 }
        return (0 until locations).joinToString(prefix = "[", postfix = "]") { index ->
            """
            {"location_id": $index, "hourly": {
              "time": $times,
              "temperature_2m": $temperature,
              "precipitation_probability": $dry,
              "precipitation": $dry,
              "rain": $dry,
              "snowfall": $dry,
              "visibility": $visibility,
              "wind_gusts_10m": $gusts,
              "weather_code": $dry
            }}
            """.trimIndent()
        }
    }

    private fun hours(value: (Int) -> Number): String =
        (0 until FORECAST_HOURS).joinToString(prefix = "[", postfix = "]") { value(it).toString() }

    private companion object {
        const val FORECAST_HOURS = 48
        const val HIGH_GUST_START_HOUR = 2
    }
}
