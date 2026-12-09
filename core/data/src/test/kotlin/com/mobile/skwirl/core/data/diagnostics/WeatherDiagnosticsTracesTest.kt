package com.mobile.skwirl.core.data.diagnostics

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class WeatherDiagnosticsTracesTest {
    @Test
    fun attributeBuilderNeverEmitsCoordinatesQueriesPlaceNamesOrIdsEvenForHostileInputs() {
        val hostilePlace = hostilePlace()
        val traceNames =
            listOf(
                WeatherTraceAttributes.DASHBOARD_TRACE_NAME.wireName,
                WeatherTraceAttributes.CITY_SEARCH_TRACE_NAME.wireName,
            )
        val attributeSets = buildHostileAttributeSets(hostilePlace)
        val forbiddenSubstrings =
            listOf(
                "45.815",
                "15.981",
                "Zagreb",
                "Split",
                "Croatia",
                "secret_city",
                "98765",
                "4433",
                "11223",
                "open-meteo",
                "https://",
                "latitude",
                "longitude",
                "502",
            )

        traceNames.forEach { name ->
            assertTrue("Unapproved trace name: $name", DiagnosticsSanitizer.isApprovedTraceName(name))
            forbiddenSubstrings.forEach { forbidden ->
                assertFalse("Forbidden '$forbidden' leaked into trace name '$name'", name.contains(forbidden, ignoreCase = true))
            }
        }

        attributeSets.forEach { attributes ->
            assertTrue("Exceeded Firebase 5-attribute limit: $attributes", attributes.size <= DiagnosticsSanitizer.MAX_ATTRIBUTES)
            attributes.forEach { attribute ->
                val key = attribute.key.wireKey
                val value = attribute.wireValue
                assertEquals(
                    "Attribute $key=$value must pass sanitizer allow-list",
                    key to value,
                    DiagnosticsSanitizer.sanitizeAttribute(key, value),
                )
                forbiddenSubstrings.forEach { forbidden ->
                    assertFalse("Forbidden '$forbidden' leaked into key '$key'", key.contains(forbidden, ignoreCase = true))
                    assertFalse("Forbidden '$forbidden' leaked into value '$value'", value.contains(forbidden, ignoreCase = true))
                }
            }
        }
    }

    private fun hostilePlace(): Place =
        Place(
            name = "Zagreb 45.8150,15.9819 ?query=secret_city id=place-98765",
            timeZone = ZoneId.of("Europe/Zagreb"),
            coordinates = Coordinates.of(latitude = 45.8150, longitude = 15.9819),
            region = "City of Zagreb id=adm1-4433",
            country = "Croatia https://geocoding-api.open-meteo.com/v1/search?name=Zagreb",
        )

    private fun hostileErrors(): List<WeatherError> =
        listOf(
            WeatherError.Network(
                kind = NetworkFailureKind.OFFLINE,
                detail = "Offline fetching https://api.open-meteo.com/v1/forecast?latitude=45.8150&longitude=15.9819 for Zagreb id=98765",
            ),
            WeatherError.Network(
                kind = NetworkFailureKind.TIMEOUT,
                detail = "Timeout query=Zagreb lat=45.8150 lon=15.9819 place_id=98765",
            ),
            WeatherError.Network(
                kind = NetworkFailureKind.CONNECTION,
                detail = "Connection refused https://geocoding-api.open-meteo.com/v1/search?name=Split&id=11223",
            ),
            WeatherError.Http(statusCode = 502, detail = "HTTP 502 for Zagreb (45.8150, 15.9819) query=Split id=98765"),
            WeatherError.Parse(detail = "Malformed JSON for place=Zagreb coords=45.8150,15.9819 id=98765"),
            WeatherError.RateLimited(
                retryAfter = Duration.ofSeconds(45),
                detail = "429 query=Zagreb latitude=45.8150 longitude=15.9819 id=98765",
            ),
            WeatherError.NotFound(detail = "Missing place=Zagreb 45.8150,15.9819 id=98765"),
            WeatherError.Unknown(detail = "Unexpected failure query=Zagreb Split 45.8150,15.9819 id=98765"),
        )

    private fun buildHostileAttributeSets(hostilePlace: Place): List<Set<DiagnosticsAttribute>> {
        val hostileForecast = sampleForecast(hostilePlace)
        val errors = hostileErrors()
        return buildList {
            add(WeatherTraceAttributes.forDashboardResult(DomainResult.Success(hostileForecast), fromCache = true))
            add(WeatherTraceAttributes.forDashboardResult(DomainResult.Success(hostileForecast), fromCache = false))
            errors.forEach { error ->
                add(WeatherTraceAttributes.forDashboardResult(DomainResult.Failure(error), fromCache = false))
                add(WeatherTraceAttributes.forDashboardError(error, hadCachedForecast = true))
                add(WeatherTraceAttributes.forCitySearchResult(DomainResult.Failure(error), fromNetwork = true))
            }
            add(WeatherTraceAttributes.forCitySearchResult(DomainResult.Success(emptyList()), fromNetwork = true))
            add(WeatherTraceAttributes.forCitySearchResult(DomainResult.Success(listOf(hostilePlace)), fromNetwork = true))
            add(WeatherTraceAttributes.forCitySearchResult(DomainResult.Success(List(7) { hostilePlace }), fromNetwork = true))
            add(WeatherTraceAttributes.forCitySearchResult(DomainResult.Failure(errors.first()), fromNetwork = false))
            add(WeatherTraceAttributes.forDashboardCancelled())
            add(WeatherTraceAttributes.forCitySearchCancelled())
        }
    }

    @Test
    fun resultCountBucketsAndTypedErrorOutcomesAreLowCardinalityAndExact() {
        assertEquals(DiagnosticsResultCountBucket.ZERO, DiagnosticsResultCountBucket.fromCount(-1))
        assertEquals(DiagnosticsResultCountBucket.ZERO, DiagnosticsResultCountBucket.fromCount(0))
        assertEquals(DiagnosticsResultCountBucket.ONE_TO_FIVE, DiagnosticsResultCountBucket.fromCount(1))
        assertEquals(DiagnosticsResultCountBucket.ONE_TO_FIVE, DiagnosticsResultCountBucket.fromCount(5))
        assertEquals(DiagnosticsResultCountBucket.SIX_PLUS, DiagnosticsResultCountBucket.fromCount(6))
        assertEquals(DiagnosticsResultCountBucket.SIX_PLUS, DiagnosticsResultCountBucket.fromCount(50))

        assertEquals(DiagnosticsOutcome.OFFLINE, WeatherTraceAttributes.outcomeForError(WeatherError.Network(NetworkFailureKind.OFFLINE)))
        assertEquals(DiagnosticsOutcome.TIMEOUT, WeatherTraceAttributes.outcomeForError(WeatherError.Network(NetworkFailureKind.TIMEOUT)))
        assertEquals(
            DiagnosticsOutcome.NETWORK_ERROR,
            WeatherTraceAttributes.outcomeForError(WeatherError.Network(NetworkFailureKind.CONNECTION)),
        )
        assertEquals(DiagnosticsOutcome.HTTP_ERROR, WeatherTraceAttributes.outcomeForError(WeatherError.Http(503)))
        assertEquals(DiagnosticsOutcome.PARSE_ERROR, WeatherTraceAttributes.outcomeForError(WeatherError.Parse()))
        assertEquals(DiagnosticsOutcome.RATE_LIMITED, WeatherTraceAttributes.outcomeForError(WeatherError.RateLimited()))
        assertEquals(DiagnosticsOutcome.NOT_FOUND, WeatherTraceAttributes.outcomeForError(WeatherError.NotFound()))
        assertEquals(DiagnosticsOutcome.UNKNOWN_ERROR, WeatherTraceAttributes.outcomeForError(WeatherError.Unknown()))
    }

    @Test
    fun fakeDiagnosticsRecordsMatchedStartStopPairsForSuccessTypedErrorAndRethrownCancellation() =
        runTest {
            val fake = FakeDiagnostics()
            val place =
                Place(
                    name = "Zagreb",
                    timeZone = ZoneId.of("Europe/Zagreb"),
                    coordinates = Coordinates.of(latitude = 45.815, longitude = 15.982),
                )

            // 1. Dashboard success (cache hit)
            val dashboardTrace = fake.startWeatherDashboardTrace()
            dashboardTrace.recordSuccess(fromCache = true)
            dashboardTrace.stop()
            dashboardTrace.stop() // Idempotent

            // 2. Dashboard typed error
            val refreshResult =
                fake.traceWeatherRefresh(hadCachedForecast = true) {
                    DomainResult.Failure(WeatherError.RateLimited(Duration.ofSeconds(30)))
                }
            assertTrue(refreshResult is DomainResult.Failure<*>)

            // 3. City search success (6+ bucket)
            val searchResult =
                fake.traceCitySearch(fromNetwork = true) {
                    DomainResult.Success(List(6) { place })
                }
            assertTrue(searchResult is DomainResult.Success<*>)

            // 4. City search cancellation (must stop with outcome=cancelled and rethrow CancellationException)
            try {
                fake.traceCitySearch(fromNetwork = true) {
                    throw CancellationException("superseded by newer query")
                }
                fail("Expected CancellationException to be rethrown")
            } catch (expected: CancellationException) {
                assertEquals("superseded by newer query", expected.message)
            }

            assertEquals(0, fake.openTracesCount)
            assertEquals(4, fake.traces.size)

            assertEquals("weather_dashboard_load", fake.traces[0].name.wireName)
            assertEquals(mapOf("source" to "cache", "cache_hit" to "true", "outcome" to "success"), fake.traces[0].attributes)
            assertEquals(1, fake.traces[0].stopCount)

            assertEquals("weather_dashboard_load", fake.traces[1].name.wireName)
            assertEquals(mapOf("source" to "network", "cache_hit" to "true", "outcome" to "rate_limited"), fake.traces[1].attributes)
            assertEquals(1, fake.traces[1].stopCount)

            assertEquals("city_search_response", fake.traces[2].name.wireName)
            assertEquals(
                mapOf("source" to "network", "result_count_bucket" to "6+", "outcome" to "success"),
                fake.traces[2].attributes,
            )
            assertEquals(1, fake.traces[2].stopCount)

            assertEquals("city_search_response", fake.traces[3].name.wireName)
            assertEquals(mapOf("outcome" to "cancelled"), fake.traces[3].attributes)
            assertEquals(1, fake.traces[3].stopCount)
        }

    private fun sampleForecast(place: Place): Forecast {
        val retrieved = Instant.parse("2026-06-15T12:00:00Z")
        return Forecast(
            place = place,
            source = WeatherSource.OpenMeteo,
            retrievedAt = retrieved,
            currentExpiresAt = retrieved.plusSeconds(900),
            forecastExpiresAt = retrieved.plusSeconds(3600),
            hourly =
                listOf(
                    HourlyForecast(
                        time = retrieved,
                        temperature = Celsius(21.0),
                        precipitationProbability = null,
                        precipitation = null,
                        rain = null,
                        snowfall = null,
                        visibility = null,
                        windSpeed = null,
                        windGusts = null,
                        condition = null,
                    ),
                ),
        )
    }
}

private class FakeDiagnostics : Diagnostics {
    override val isConfigured: Boolean = true
    val traces = mutableListOf<FakeTrace>()

    val openTracesCount: Int
        get() = traces.count { it.stopCount == 0 }

    override fun recordNonFatal(
        throwable: Throwable,
        category: DiagnosticsErrorCategory,
        attributes: Set<DiagnosticsAttribute>,
    ) = Unit

    override fun startTrace(name: DiagnosticsTraceName): DiagnosticsTrace = FakeTrace(name).also(traces::add)

    override fun setCollectionEnabled(enabled: Boolean) = Unit

    class FakeTrace(
        val name: DiagnosticsTraceName,
    ) : DiagnosticsTrace {
        val attributes = linkedMapOf<String, String>()
        var stopCount: Int = 0
            private set

        override fun putAttribute(attribute: DiagnosticsAttribute) {
            if (stopCount == 0) {
                attributes[attribute.key.wireKey] = attribute.wireValue
            }
        }

        override fun stop() {
            stopCount += 1
        }
    }
}
