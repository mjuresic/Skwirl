package com.mobile.skwirl.feature.weather.search

import app.cash.turbine.test
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val GenerationServerError = WeatherError.Http(503)
private val GenerationOfflineError = WeatherError.Network(NetworkFailureKind.OFFLINE)

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceSearchGenerationTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `A settles with error then A to B to A without advancing scheduler runs final A and can be retried`() =
        runTest(main.dispatcher) {
            val responses =
                ArrayDeque<DomainResult<List<Place>, WeatherError>>(
                    listOf(
                        DomainResult.Failure(GenerationServerError),
                        DomainResult.Failure(GenerationOfflineError),
                        DomainResult.Success(listOf(Split)),
                    ),
                )
            val harness = PlaceSearchHarness(main.dispatcher) { responses.removeFirst() }
            val viewModel = harness.viewModel()
            observe(viewModel)

            // A ("Split") settles with Error.
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Error("Split", GenerationServerError), viewModel.uiState.value.content)
            assertEquals(listOf("Split"), harness.repository.requests.map { it.query })

            // Synchronous A -> B -> A without advancing scheduler must not be conflated with earlier A.
            viewModel.onQueryChanged("Zagreb")
            viewModel.onQueryChanged("Split")
            runCurrent()
            assertEquals(PlaceSearchContent.Loading("Split", previousResults = emptyList()), viewModel.uiState.value.content)

            // Before debounce expires, final A has not fired yet and retry is not eligible.
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS - 1)
            runCurrent()
            viewModel.retry()
            runCurrent()
            assertEquals(listOf("Split"), harness.repository.requests.map { it.query })

            // Final A search runs after debounce and settles with Offline.
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf("Split", "Split"), harness.repository.requests.map { it.query })
            assertEquals(PlaceSearchContent.Offline("Split", GenerationOfflineError), viewModel.uiState.value.content)

            // Final A can be retried immediately.
            viewModel.retry()
            runCurrent()
            assertEquals(listOf("Split", "Split", "Split"), harness.repository.requests.map { it.query })
            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals("Split", results.query)
            assertEquals(listOf(Split), results.items.map { it.place })
        }

    @Test
    fun `A settles then B is loading then returning to A keeps A Loading until its own request settles`() =
        runTest(main.dispatcher) {
            val bGate = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            val secondAGate = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            var splitCalls = 0

            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    when (request.query) {
                        "Split" -> {
                            splitCalls++
                            if (splitCalls == 1) DomainResult.Success(listOf(Split)) else secondAGate.await()
                        }

                        "Zagreb" -> {
                            bGate.await()
                        }

                        else -> {
                            DomainResult.Success(emptyList())
                        }
                    }
                }
            val viewModel = harness.viewModel()

            viewModel.uiState.test {
                assertEquals(PlaceSearchContent.Idle, awaitItem().content)

                // A ("Split") settles with Results.
                viewModel.onQueryChanged("Split")
                assertEquals(PlaceSearchContent.Loading("Split"), awaitItem().content)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
                runCurrent()
                val firstA = awaitItem().content as PlaceSearchContent.Results
                assertEquals(listOf(Split), firstA.items.map { it.place })

                // B ("Zagreb") starts loading with A's rows as previousResults.
                viewModel.onQueryChanged("Zagreb")
                assertEquals(PlaceSearchContent.Loading("Zagreb", previousResults = firstA.items), awaitItem().content)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
                runCurrent()
                assertEquals(listOf("Split", "Zagreb"), harness.repository.requests.map { it.query })

                // Returning to A ("Split") cancels B and keeps A in Loading until A's own new request settles.
                viewModel.onQueryChanged("Split")
                val returningToA = awaitItem()
                assertEquals("Split", returningToA.query)
                assertEquals(PlaceSearchContent.Loading("Split", previousResults = firstA.items), returningToA.content)

                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
                runCurrent()
                expectNoEvents()
                assertEquals(listOf("Split", "Zagreb", "Split"), harness.repository.requests.map { it.query })
                assertTrue(viewModel.uiState.value.content is PlaceSearchContent.Loading)

                // Settling A's new generation publishes Results.
                secondAGate.complete(DomainResult.Success(listOf(Split, Rijeka)))
                runCurrent()
                val secondA = awaitItem().content as PlaceSearchContent.Results
                assertEquals("Split", secondA.query)
                assertEquals(listOf(Split, Rijeka), secondA.items.map { it.place })
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `double retry tap sends exactly one retry request`() =
        runTest(main.dispatcher) {
            var failFirst = true
            val harness =
                PlaceSearchHarness(main.dispatcher) {
                    if (failFirst) {
                        failFirst = false
                        DomainResult.Failure(GenerationServerError)
                    } else {
                        DomainResult.Success(listOf(Zagreb))
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Zagreb")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Error("Zagreb", GenerationServerError), viewModel.uiState.value.content)

            // Synchronous double tap bumps generation on first tap; second tap sees mismatched generation and is ignored.
            viewModel.retry()
            viewModel.retry()
            runCurrent()

            assertEquals(listOf("Zagreb", "Zagreb"), harness.repository.requests.map { it.query })
            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals(listOf(Zagreb), results.items.map { it.place })
        }

    @Test
    fun `editing query while stopped after 5s timeout immediately updates uiState and preserves prior rows as Loading`() =
        runTest(main.dispatcher) {
            val zagrebGate = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    when (request.query) {
                        "Split" -> DomainResult.Success(listOf(Split))
                        "Zagreb" -> zagrebGate.await()
                        else -> DomainResult.Success(emptyList())
                    }
                }
            val viewModel = harness.viewModel()
            val screen = observe(viewModel)

            // Settle A ("Split").
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            val settledA = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals("Split", settledA.query)
            assertEquals(listOf(Split), settledA.items.map { it.place })

            // Stop collecting for more than the 5 s WhileSubscribed timeout.
            screen.cancel()
            advanceTimeBy(6_000)
            runCurrent()
            assertEquals(0, harness.recentSearches.observers)

            // Edit to B ("Zagreb") while stopped: uiState must immediately show Loading(B, previousResults = A rows).
            viewModel.onQueryChanged("Zagreb")
            assertEquals("Zagreb", viewModel.query.value)
            assertEquals("Zagreb", viewModel.uiState.value.query)
            assertEquals(
                PlaceSearchContent.Loading("Zagreb", previousResults = settledA.items),
                viewModel.uiState.value.content,
            )
            assertEquals(listOf("Split"), harness.repository.requests.map { it.query })

            // First emission after re-subscribing must also be Loading(B, previousResults = A rows) until B settles.
            viewModel.uiState.test {
                val first = awaitItem()
                assertEquals("Zagreb", first.query)
                assertEquals(PlaceSearchContent.Loading("Zagreb", previousResults = settledA.items), first.content)

                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
                runCurrent()
                expectNoEvents()
                assertEquals(listOf("Split", "Zagreb"), harness.repository.requests.map { it.query })

                zagrebGate.complete(DomainResult.Success(listOf(Zagreb)))
                runCurrent()
                val settledB = awaitItem()
                assertEquals("Zagreb", settledB.query)
                val resultsB = settledB.content as PlaceSearchContent.Results
                assertEquals("Zagreb", resultsB.query)
                assertEquals(listOf(Zagreb), resultsB.items.map { it.place })
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }
}
