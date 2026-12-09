package com.mobile.skwirl.feature.weather.search

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceSearchTracesTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `rapid keystrokes within debounce emit zero per-keystroke traces and one trace for settled query`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(listOf(Zagreb)) }
            val viewModel = harness.viewModel()
            observe(viewModel)

            listOf("Z", "Za", "Zag", "Zagr", "Zagre", "Zagreb").forEach { partial ->
                viewModel.onQueryChanged(partial)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS / 3)
                runCurrent()
            }
            // Still inside final debounce window: zero traces started.
            assertTrue(harness.traces.searchTraces.isEmpty())

            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(1, harness.traces.searchTraces.size)
            val trace = harness.traces.searchTraces.single()
            assertEquals("city_search_response", trace.name)
            assertEquals(1, trace.stopCount)
            assertEquals(
                mapOf("source" to "network", "result_count_bucket" to "1-5", "outcome" to "success"),
                trace.attributes,
            )
            trace.attributes.values.forEach { value ->
                assertFalse("Query leaked into attribute: $value", value.contains("Zagreb", ignoreCase = true))
            }
        }

    @Test
    fun `settled searches record result count buckets and typed error outcomes without query or coordinate leaks`() =
        runTest(main.dispatcher) {
            val sixPlaces = listOf(Zagreb, Split, Rijeka, Cakovec, Zurich, KrkTown)
            val responses =
                ArrayDeque<DomainResult<List<Place>, WeatherError>>(
                    listOf(
                        DomainResult.Success(emptyList()),
                        DomainResult.Success(sixPlaces),
                        DomainResult.Failure(WeatherError.Network(NetworkFailureKind.TIMEOUT, detail = "query=Split 43.508,16.440")),
                        DomainResult.Failure(WeatherError.Http(statusCode = 503, detail = "query=Rijeka 45.327,14.442")),
                    ),
                )
            val harness = PlaceSearchHarness(main.dispatcher) { responses.removeFirst() }
            val viewModel = harness.viewModel()
            observe(viewModel)

            // 1. 0 results -> bucket=0, outcome=success
            viewModel.onQueryChanged("Nowhere")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            // 2. 6 results -> bucket=6+, outcome=success
            viewModel.onQueryChanged("Croatia")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            // 3. Timeout error -> outcome=timeout
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            // 4. Explicit retry -> HTTP error -> outcome=http_error
            viewModel.retry()
            runCurrent()

            // 5. Offline short-circuit -> source=local, outcome=offline
            harness.network.online.value = false
            runCurrent()
            viewModel.onQueryChanged("Zagreb")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(5, harness.traces.searchTraces.size)
            assertEquals(
                mapOf("source" to "network", "result_count_bucket" to "0", "outcome" to "success"),
                harness.traces.searchTraces[0].attributes,
            )
            assertEquals(
                mapOf("source" to "network", "result_count_bucket" to "6+", "outcome" to "success"),
                harness.traces.searchTraces[1].attributes,
            )
            assertEquals(
                mapOf("source" to "network", "outcome" to "timeout"),
                harness.traces.searchTraces[2].attributes,
            )
            assertEquals(
                mapOf("source" to "network", "outcome" to "http_error"),
                harness.traces.searchTraces[3].attributes,
            )
            assertEquals(
                mapOf("source" to "local", "outcome" to "offline"),
                harness.traces.searchTraces[4].attributes,
            )
            harness.traces.searchTraces.forEach { trace ->
                assertEquals(1, trace.stopCount)
            }
        }

    @Test
    fun `in-flight search superseded by newer query or stale guard stops with cancelled and rethrows CancellationException`() =
        runTest(main.dispatcher) {
            val splitGate = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            val rijekaGate = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            var repositoryCancellations = 0
            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    try {
                        when (request.query) {
                            "Split" -> splitGate.await()
                            "Rijeka" -> rijekaGate.await()
                            else -> DomainResult.Success(listOf(Zagreb))
                        }
                    } catch (cancellation: CancellationException) {
                        repositoryCancellations++
                        throw cancellation
                    }
                }
            val viewModel = harness.viewModel(presentationDispatcher = StandardTestDispatcher(testScheduler))
            observe(viewModel)

            // 1. Start "Split" past debounce so trace #0 is active in-flight, then supersede with "Rijeka".
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(1, harness.traces.openTraces.size)

            viewModel.onQueryChanged("Rijeka")
            runCurrent()
            assertEquals(1, repositoryCancellations)
            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(1, harness.traces.searchTraces[0].stopCount)
            assertEquals(mapOf("outcome" to "cancelled"), harness.traces.searchTraces[0].attributes)

            // 2. Advance "Rijeka" past debounce so trace #1 is active, then trigger stale-guard race:
            // complete "Rijeka" right as Main switches to "Zagreb".
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(1, harness.traces.openTraces.size)

            rijekaGate.complete(DomainResult.Success(listOf(Rijeka)))
            viewModel.onQueryChanged("Zagreb")
            runCurrent()

            assertEquals(1, harness.traces.searchTraces[1].stopCount)
            assertEquals(mapOf("outcome" to "cancelled"), harness.traces.searchTraces[1].attributes)

            // 3. Let "Zagreb" settle and verify every started trace stopped exactly once.
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            assertTrue(harness.traces.openTraces.isEmpty())
            assertEquals(3, harness.traces.searchTraces.size)
            assertEquals(
                mapOf("source" to "network", "result_count_bucket" to "1-5", "outcome" to "success"),
                harness.traces.searchTraces[2].attributes,
            )
            harness.traces.searchTraces.forEach { trace ->
                assertEquals("Every search trace must stop exactly once", 1, trace.stopCount)
            }
        }
}
