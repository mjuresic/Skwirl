package com.mobile.skwirl.feature.weather.search

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Interleavings between a finishing search (presentation dispatcher) and a user edit (Main). The presentation dispatcher
 * is a separate test dispatcher so the hop back to Main is real.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlaceSearchRaceTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `a search that finishes just before an edit never overwrites the edited state`() =
        runTest(main.dispatcher) {
            val splitGate = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    if (request.query == "Split") splitGate.await() else DomainResult.Success(listOf(Zagreb))
                }
            val viewModel = harness.viewModel(presentationDispatcher = StandardTestDispatcher(testScheduler))
            observe(viewModel)

            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            // Split's response is ready but not yet published when the user types Zagreb.
            splitGate.complete(DomainResult.Success(listOf(Split)))
            viewModel.onQueryChanged("Zagreb")
            val seen = mutableListOf<PlaceSearchContent>()
            backgroundScope.launch { viewModel.uiState.collect { seen += it.content } }
            runCurrent()

            assertTrue("stale Split results published after the edit: $seen", seen.none { it is PlaceSearchContent.Results })
            assertEquals(PlaceSearchContent.Loading("Zagreb", previousResults = emptyList()), viewModel.uiState.value.content)

            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals("Zagreb", results.query)
        }

    @Test
    fun `an obsolete response never becomes the next query's previous results`() =
        runTest(main.dispatcher) {
            val splitGate = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    when (request.query) {
                        "Rijeka" -> DomainResult.Success(listOf(Rijeka))
                        "Split" -> splitGate.await()
                        else -> DomainResult.Success(listOf(Zagreb))
                    }
                }
            val viewModel = harness.viewModel(presentationDispatcher = StandardTestDispatcher(testScheduler))
            observe(viewModel)

            // X = Rijeka is visible.
            viewModel.onQueryChanged("Rijeka")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            // A = Split is loading over Rijeka's rows.
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            // Split completes after the edit to Zagreb but before its cancellation is processed.
            splitGate.complete(DomainResult.Success(listOf(Split)))
            viewModel.onQueryChanged("Zagreb")
            runCurrent()

            val loading = viewModel.uiState.value.content as PlaceSearchContent.Loading
            assertEquals("Zagreb", loading.query)
            assertEquals(listOf(Rijeka), loading.previousResults.map { it.place })
        }

    @Test
    fun `an older Results phase paired with the current request never supplies its rows`() {
        val rijekaRows = listOf(Rijeka).toSearchItems()
        val splitRows = listOf(Split).toSearchItems()
        val zagrebRequest =
            SearchRequest(normalizedQuery = "Zagreb", generation = 3L, debounced = true, previousResults = rijekaRows)
        val staleSplit = SearchPhase.Results(generation = 2L, query = "Split", items = splitRows)

        val state = reduceSearchState(query = "Zagreb", request = zagrebRequest, phase = staleSplit, recentItems = emptyList())

        val loading = state.content as PlaceSearchContent.Loading
        assertEquals("Zagreb", loading.query)
        assertEquals(listOf(Rijeka), loading.previousResults.map { it.place })
    }
}
