package com.mobile.skwirl.feature.weather.search

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.testing.place.PlaceSearchRequest
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val OfflineError = WeatherError.Network(NetworkFailureKind.OFFLINE)
private val HttpServerError = WeatherError.Http(503)

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceSearchViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `initial state is idle with no recents and recent when recents exist`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher)
            val emptyViewModel = harness.viewModel(key = "empty")
            observe(emptyViewModel)

            assertEquals(PlaceSearchUiState(query = "", content = PlaceSearchContent.Idle), emptyViewModel.uiState.value)
            assertFalse(emptyViewModel.uiState.value.canClear)

            harness.recentSearches.record(Rijeka)
            runCurrent()

            val state = emptyViewModel.uiState.value
            val recent = state.content as PlaceSearchContent.Recent
            assertEquals(listOf(Rijeka), recent.items.map { it.place })
            assertEquals(recent.items, state.recentSearches)
            assertTrue(harness.repository.requests.isEmpty())
        }

    @Test
    fun `queries shorter than two characters never search and stay idle or recent`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(listOf(Ub)) }
            harness.recentSearches.record(Rijeka)
            val viewModel = harness.viewModel()
            observe(viewModel)

            // Blank, 1 ASCII char, padded 1 char, and 1 decomposed NFD character ("Č" = C + combining caron).
            for (input in listOf("", "   ", "Z", "  Z  ", "C\u030C")) {
                viewModel.onQueryChanged(input)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS * 2)
                runCurrent()
                assertTrue("Expected no request for '$input'", harness.repository.requests.isEmpty())
                assertTrue(viewModel.uiState.value.content is PlaceSearchContent.Recent)
            }

            // Two characters meet the minimum length and trigger a search after debounce.
            viewModel.onQueryChanged("Ub")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            // Ranked near the last chosen place, as nothing is shown yet.
            assertEquals(
                listOf(PlaceSearchRequest("Ub", PlaceSearchRepository.DEFAULT_LIMIT, "en", near = Rijeka.coordinates)),
                harness.repository.requests,
            )
            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals("Ub", results.query)
            assertEquals(listOf(Ub), results.items.map { it.place })
        }

    @Test
    fun `results are ranked near the shown place, else the last chosen one, else nowhere`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(listOf(Zagreb)) }
            val viewModel = harness.viewModel()
            observe(viewModel)

            fun searchAndTakeReference(query: String): Coordinates? {
                viewModel.onQueryChanged(query)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
                runCurrent()
                return harness.repository.requests
                    .last()
                    .near
            }

            assertEquals(null, searchAndTakeReference("Vrh"))
            harness.recentSearches.record(Split)
            runCurrent()
            assertEquals(Split.coordinates, searchAndTakeReference("Biograd"))
            harness.recentSearches.selected.value = KrkTown
            runCurrent()
            assertEquals(KrkTown.coordinates, searchAndTakeReference("Vrh"))
        }

    @Test
    fun `debounces typing for 300 ms and collapses rapid keystrokes into one search`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(listOf(Zagreb)) }
            val viewModel = harness.viewModel()

            viewModel.uiState.test {
                assertEquals(PlaceSearchUiState(query = "", content = PlaceSearchContent.Idle), awaitItem())

                viewModel.onQueryChanged("Za")
                assertEquals("Za", awaitItem().query)
                advanceTimeBy(150)
                runCurrent()
                assertTrue(harness.repository.requests.isEmpty())

                viewModel.onQueryChanged("Zag")
                assertEquals("Zag", awaitItem().query)
                advanceTimeBy(150)
                runCurrent()
                assertTrue(harness.repository.requests.isEmpty())

                viewModel.onQueryChanged("Zagreb")
                assertEquals("Zagreb", awaitItem().query)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS - 1)
                runCurrent()
                assertTrue(harness.repository.requests.isEmpty())

                advanceTimeBy(1)
                runCurrent()

                assertEquals(
                    listOf(PlaceSearchRequest("Zagreb", PlaceSearchRepository.DEFAULT_LIMIT, "en")),
                    harness.repository.requests,
                )
                val settled = expectMostRecentItem()
                val results = settled.content as PlaceSearchContent.Results
                assertEquals("Zagreb", results.query)
                assertEquals(listOf(Zagreb), results.items.map { it.place })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `changing query after settled results never publishes old query results during debounce`() =
        runTest(main.dispatcher) {
            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    when (request.query) {
                        "Split" -> DomainResult.Success(listOf(Split))
                        "Zagreb" -> DomainResult.Success(listOf(Zagreb))
                        else -> DomainResult.Success(emptyList())
                    }
                }
            val viewModel = harness.viewModel()

            viewModel.uiState.test {
                assertEquals(PlaceSearchUiState(query = "", content = PlaceSearchContent.Idle), awaitItem())

                viewModel.onQueryChanged("Split")
                assertEquals(PlaceSearchContent.Loading("Split", previousResults = emptyList()), awaitItem().content)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
                runCurrent()
                val settledSplit = awaitItem()
                val splitResults = settledSplit.content as PlaceSearchContent.Results
                assertEquals("Split", splitResults.query)
                assertEquals(listOf(Split), splitResults.items.map { it.place })

                // Typing "Zagreb" tags pending state with "Zagreb" and carries Split only as previousResults.
                viewModel.onQueryChanged("Zagreb")
                val pending = awaitItem()
                assertEquals("Zagreb", pending.query)
                assertEquals(
                    PlaceSearchContent.Loading("Zagreb", previousResults = splitResults.items),
                    pending.content,
                )

                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS - 1)
                runCurrent()
                expectNoEvents()
                assertEquals(listOf("Split"), harness.repository.requests.map { it.query })

                advanceTimeBy(1)
                runCurrent()
                val settledZagreb = awaitItem()
                assertEquals("Zagreb", settledZagreb.query)
                val zagrebResults = settledZagreb.content as PlaceSearchContent.Results
                assertEquals("Zagreb", zagrebResults.query)
                assertEquals(listOf(Zagreb), zagrebResults.items.map { it.place })
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `changing query after Empty, Error, or Offline never carries over the previous outcome during debounce`() =
        runTest(main.dispatcher) {
            val responses =
                ArrayDeque<DomainResult<List<Place>, WeatherError>>(
                    listOf(
                        DomainResult.Success(emptyList()),
                        DomainResult.Failure(HttpServerError),
                        DomainResult.Failure(OfflineError),
                        DomainResult.Success(listOf(Zagreb)),
                    ),
                )
            val harness = PlaceSearchHarness(main.dispatcher) { responses.removeFirst() }
            val viewModel = harness.viewModel()

            viewModel.uiState.test {
                assertEquals(PlaceSearchContent.Idle, awaitItem().content)

                viewModel.onQueryChanged("NoMatch")
                assertEquals(PlaceSearchContent.Loading("NoMatch"), awaitItem().content)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
                runCurrent()
                assertEquals(PlaceSearchContent.Empty("NoMatch"), awaitItem().content)

                viewModel.onQueryChanged("ErrorQuery")
                val pendingAfterEmpty = awaitItem()
                assertEquals("ErrorQuery", pendingAfterEmpty.query)
                assertEquals(PlaceSearchContent.Loading("ErrorQuery", previousResults = emptyList()), pendingAfterEmpty.content)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS - 1)
                runCurrent()
                expectNoEvents()

                advanceTimeBy(1)
                runCurrent()
                assertEquals(PlaceSearchContent.Error("ErrorQuery", HttpServerError), awaitItem().content)

                viewModel.onQueryChanged("OfflineQuery")
                val pendingAfterError = awaitItem()
                assertEquals("OfflineQuery", pendingAfterError.query)
                assertEquals(
                    PlaceSearchContent.Loading("OfflineQuery", previousResults = emptyList()),
                    pendingAfterError.content,
                )
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS - 1)
                runCurrent()
                expectNoEvents()

                advanceTimeBy(1)
                runCurrent()
                assertEquals(PlaceSearchContent.Offline("OfflineQuery", OfflineError), awaitItem().content)

                viewModel.onQueryChanged("Zagreb")
                val pendingAfterOffline = awaitItem()
                assertEquals("Zagreb", pendingAfterOffline.query)
                assertEquals(PlaceSearchContent.Loading("Zagreb", previousResults = emptyList()), pendingAfterOffline.content)
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS - 1)
                runCurrent()
                expectNoEvents()

                advanceTimeBy(1)
                runCurrent()
                val settled = awaitItem().content as PlaceSearchContent.Results
                assertEquals("Zagreb", settled.query)
                assertEquals(listOf(Zagreb), settled.items.map { it.place })
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `trims whitespace for the request without fighting input and ignores trailing space edits`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(listOf(Zagreb)) }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("  Zagreb  ")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            assertEquals("  Zagreb  ", viewModel.uiState.value.query)
            assertEquals(listOf("Zagreb"), harness.repository.requests.map { it.query })

            // Editing trailing whitespace keeps the same trimmed query and does not re-fetch.
            viewModel.onQueryChanged("Zagreb ")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS * 2)
            runCurrent()

            assertEquals("Zagreb ", viewModel.uiState.value.query)
            assertEquals(1, harness.repository.requests.size)
        }

    @Test
    fun `obsolete in-flight request is cancelled when query changes`() =
        runTest(main.dispatcher) {
            val splitResponse = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            val zagrebResponse = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            var cancelledSplits = 0

            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    when (request.query) {
                        "Split" -> {
                            try {
                                splitResponse.await()
                            } catch (cancellation: CancellationException) {
                                cancelledSplits++
                                throw cancellation
                            }
                        }

                        "Zagreb" -> {
                            zagrebResponse.await()
                        }

                        else -> {
                            DomainResult.Success(emptyList())
                        }
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Loading("Split"), viewModel.uiState.value.content)

            // User types a new query while "Split" is still in flight.
            viewModel.onQueryChanged("Zagreb")
            runCurrent()
            assertEquals(1, cancelledSplits)

            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Loading("Zagreb"), viewModel.uiState.value.content)

            zagrebResponse.complete(DomainResult.Success(listOf(Zagreb)))
            runCurrent()
            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals("Zagreb", results.query)
            assertEquals(listOf(Zagreb), results.items.map { it.place })

            // Completing the obsolete deferred afterwards has no effect.
            splitResponse.complete(DomainResult.Success(listOf(Split)))
            runCurrent()
            assertEquals(results, viewModel.uiState.value.content)
        }

    @Test
    fun `late response from a non-cooperative cancelled search is ignored`() =
        runTest(main.dispatcher) {
            val staleGate = CompletableDeferred<Unit>()
            val freshGate = CompletableDeferred<Unit>()

            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    if (request.query == "Split") {
                        // Simulates a late response that finishes after cancellation was requested.
                        withContext(NonCancellable) { staleGate.await() }
                        DomainResult.Success(listOf(Split))
                    } else {
                        freshGate.await()
                        DomainResult.Success(listOf(Zagreb))
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Loading("Split"), viewModel.uiState.value.content)

            viewModel.onQueryChanged("Zagreb")
            runCurrent()

            // Stale "Split" returns while "Zagreb" is waiting to start.
            staleGate.complete(Unit)
            runCurrent()
            assertFalse(
                "Late Split response must never appear in UI state",
                viewModel.uiState.value.content is PlaceSearchContent.Results,
            )

            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            val loading = viewModel.uiState.value.content as PlaceSearchContent.Loading
            assertEquals("Zagreb", loading.query)
            assertTrue("Stale Split response must not leak into previousResults", loading.previousResults.isEmpty())

            freshGate.complete(Unit)
            runCurrent()
            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals(listOf(Zagreb), results.items.map { it.place })
        }

    @Test
    fun `clearing query cancels in-flight search immediately and clears previous results`() =
        runTest(main.dispatcher) {
            val pending = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            var cancelled = 0

            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    if (request.query == "Zagreb") {
                        DomainResult.Success(listOf(Zagreb))
                    } else {
                        try {
                            pending.await()
                        } catch (cancellation: CancellationException) {
                            cancelled++
                            throw cancellation
                        }
                    }
                }
            harness.recentSearches.record(Rijeka)
            val viewModel = harness.viewModel()
            observe(viewModel)

            // First search settles with results.
            viewModel.onQueryChanged("Zagreb")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            val firstResults = (viewModel.uiState.value.content as PlaceSearchContent.Results).items

            // Follow-up search keeps previousResults while loading.
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Loading("Split", previousResults = firstResults), viewModel.uiState.value.content)

            // Clearing cancels the in-flight request immediately without waiting 300 ms.
            viewModel.clearQuery()
            runCurrent()

            assertEquals(1, cancelled)
            assertEquals("", viewModel.uiState.value.query)
            assertFalse(viewModel.uiState.value.canClear)
            assertTrue(viewModel.uiState.value.content is PlaceSearchContent.Recent)

            // A subsequent search starts with empty previousResults.
            viewModel.onQueryChanged("Zadar")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Loading("Zadar", previousResults = emptyList()), viewModel.uiState.value.content)
        }

    @Test
    fun `supports Unicode and Croatian queries and normalizes NFD input to NFC`() =
        runTest(main.dispatcher) {
            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    when (request.query) {
                        "Čakovec" -> DomainResult.Success(listOf(Cakovec))
                        "Zürich" -> DomainResult.Success(listOf(Zurich))
                        else -> DomainResult.Success(emptyList())
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Čakovec")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(
                listOf(Cakovec),
                (viewModel.uiState.value.content as PlaceSearchContent.Results).items.map { it.place },
            )

            viewModel.onQueryChanged("Zürich")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(
                listOf(Zurich),
                (viewModel.uiState.value.content as PlaceSearchContent.Results).items.map { it.place },
            )

            // NFD decomposed "Čakovec" normalizes to NFC "Čakovec".
            viewModel.onQueryChanged("C\u030Cakovec")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(listOf("Čakovec", "Zürich", "Čakovec"), harness.repository.requests.map { it.query })
            assertEquals("Čakovec", (viewModel.uiState.value.content as PlaceSearchContent.Results).query)
        }

    @Test
    fun `passes device locale language code per search and normalizes blank language to null`() =
        runTest(main.dispatcher) {
            val harness =
                PlaceSearchHarness(main.dispatcher, initialLanguage = "hr") { DomainResult.Success(listOf(Zagreb)) }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Zagreb")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            harness.language = "de"
            viewModel.onQueryChanged("Zürich")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            harness.language = "  "
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            assertEquals(listOf("hr", "de", null), harness.repository.requests.map { it.language })
        }

    @Test
    fun `query survives process recreation via SavedStateHandle and restores search`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(listOf(Cakovec)) }
            val savedState = SavedStateHandle()
            val original = harness.viewModel(savedState = savedState, key = "original")
            observe(original)

            original.onQueryChanged("Čakovec")
            assertEquals("Čakovec", savedState.get<String>(SEARCH_QUERY_KEY))

            // Simulate process death: brand new ViewModel receives only the saved query string.
            val restored =
                harness.viewModel(
                    savedState = SavedStateHandle(mapOf(SEARCH_QUERY_KEY to savedState.get<String>(SEARCH_QUERY_KEY))),
                    key = "restored",
                )
            assertEquals("Čakovec", restored.uiState.value.query)
            assertTrue(restored.uiState.value.content is PlaceSearchContent.Loading)

            observe(restored)
            val results = restored.uiState.value.content as PlaceSearchContent.Results
            assertEquals("Čakovec", results.query)
            assertEquals(listOf(Cakovec), results.items.map { it.place })

            // Short saved query does not search on restore.
            val shortHarness = PlaceSearchHarness(main.dispatcher)
            val shortRestored =
                shortHarness.viewModel(
                    savedState = SavedStateHandle(mapOf(SEARCH_QUERY_KEY to "Z")),
                    key = "short",
                )
            observe(shortRestored)
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS * 2)
            runCurrent()
            assertEquals("Z", shortRestored.uiState.value.query)
            assertEquals(PlaceSearchContent.Idle, shortRestored.uiState.value.content)
            assertTrue(shortHarness.repository.requests.isEmpty())
        }

    @Test
    fun `clearing view model cancels in-flight search without emitting events`() =
        runTest(main.dispatcher) {
            val pending = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            var cancelled = 0
            val harness =
                PlaceSearchHarness(main.dispatcher) {
                    try {
                        pending.await()
                    } catch (cancellation: CancellationException) {
                        cancelled++
                        throw cancellation
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Zagreb")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Loading("Zagreb"), viewModel.uiState.value.content)

            viewModel.events.test {
                harness.store.clear()
                runCurrent()
                expectNoEvents()
            }
            assertEquals(1, cancelled)
            assertEquals(0, harness.recentSearches.observers)
        }

    @Test
    fun `search pipeline runs on the presentation dispatcher`() =
        runTest(main.dispatcher) {
            val elsewhere = TestCoroutineScheduler()
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(listOf(Zagreb)) }
            val viewModel = harness.viewModel(presentationDispatcher = StandardTestDispatcher(elsewhere))
            observe(viewModel)

            viewModel.onQueryChanged("Zagreb")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            // Nothing ran yet on main; work is queued on presentationDispatcher.
            assertTrue(harness.repository.requests.isEmpty())

            elsewhere.advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            elsewhere.runCurrent()
            runCurrent()
            assertTrue(viewModel.uiState.value.content is PlaceSearchContent.Results)
        }

    @Test
    fun `stops observing five seconds after the screen stops collecting and re-subscribes cleanly on return`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(listOf(Zagreb)) }
            val viewModel = harness.viewModel()
            val screen = observe(viewModel)
            viewModel.onQueryChanged("Zagreb")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(1, harness.recentSearches.observers)
            assertEquals(1, harness.repository.requests.size)

            screen.cancel()
            advanceTimeBy(4_000)
            runCurrent()
            assertEquals(1, harness.recentSearches.observers)

            advanceTimeBy(2_000)
            runCurrent()
            assertEquals(0, harness.recentSearches.observers)

            // Returning after timeout re-subscribes and runs a fresh search without settled-phase reuse.
            val resumed = observe(viewModel)
            assertEquals(1, harness.recentSearches.observers)
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals("Zagreb", results.query)
            assertEquals(listOf(Zagreb), results.items.map { it.place })
            assertEquals(2, harness.repository.requests.size)
            resumed.cancel()
        }
}
