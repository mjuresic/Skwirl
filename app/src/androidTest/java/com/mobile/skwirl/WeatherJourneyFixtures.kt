package com.mobile.skwirl

import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.testing.time.MutableClock
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicInteger

internal const val FIXTURE_CITY = "Split"
internal const val FIXTURE_REGION = "Split-Dalmatia County"
internal const val FIXTURE_COUNTRY = "Croatia"
internal const val INITIAL_TEMPERATURE = 18
internal const val REFRESHED_TEMPERATURE = 21
internal const val HOURLY_TEMPERATURE = 19
internal const val DAILY_HIGH = 24
internal val FIXTURE_ZONE: ZoneId = ZoneId.of("Europe/Zagreb")

/** In-process Open-Meteo responses. The interceptor handles every call without reaching a socket. */
internal class WeatherJourneyFixtures {
    val clock = MutableClock(Instant.parse("2026-01-15T12:00:00Z"))
    val online = MutableStateFlow(true)
    val monitor =
        object : NetworkMonitor {
            override val isOnline = online
        }

    private val forecastResponses = AtomicInteger()
    val successfulForecastResponses: Int get() = forecastResponses.get()

    @Volatile
    var forecastTemperature = INITIAL_TEMPERATURE

    val http: OkHttpClient =
        OkHttpClient
            .Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                if (!online.value) throw IOException("Fixture is offline")
                val body =
                    when (request.url.encodedPath) {
                        "/v1/search" -> {
                            if (request.url.queryParameter("name").equals(FIXTURE_CITY, ignoreCase = true)) SEARCH_RESPONSE else "{}"
                        }

                        "/v1/forecast" -> {
                            forecastResponses.incrementAndGet()
                            forecastResponse(forecastTemperature)
                        }

                        else -> {
                            error("Unexpected fixture API endpoint")
                        }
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

    private fun forecastResponse(currentTemperature: Int): String {
        val now = clock.instant()
        val hour = now.truncatedTo(ChronoUnit.HOURS)
        val dayStart =
            now
                .atZone(FIXTURE_ZONE)
                .toLocalDate()
                .atStartOfDay(FIXTURE_ZONE)
                .toInstant()
        return """
            {
              "utc_offset_seconds": ${FIXTURE_ZONE.rules.getOffset(now).totalSeconds},
              "current": {"time": ${now.epochSecond}, "temperature_2m": $currentTemperature, "weather_code": 0},
              "hourly": {
                "time": [${hour.epochSecond}, ${hour.plus(1, ChronoUnit.HOURS).epochSecond}],
                "temperature_2m": [$HOURLY_TEMPERATURE, 20],
                "precipitation_probability": [0, 10],
                "weather_code": [0, 1]
              },
              "daily": {
                "time": [${dayStart.epochSecond}],
                "temperature_2m_min": [12],
                "temperature_2m_max": [$DAILY_HIGH],
                "precipitation_probability_max": [10],
                "weather_code": [0]
              }
            }
            """.trimIndent()
    }
}

// Public city centre used by the search fixture.
private val SEARCH_RESPONSE =
    """
    {"results":[{
      "id": 3190261, "name": "$FIXTURE_CITY", "latitude": 43.509, "longitude": 16.439,
      "timezone": "$FIXTURE_ZONE", "country": "$FIXTURE_COUNTRY", "admin1": "$FIXTURE_REGION"
    }]}
    """.trimIndent()
