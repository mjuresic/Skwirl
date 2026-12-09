package com.mobile.skwirl.feature.weather.search

import app.cash.turbine.test
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.ZoneId

private val Offline = WeatherError.Network(NetworkFailureKind.OFFLINE)
private val Timeout = WeatherError.Network(NetworkFailureKind.TIMEOUT)
private val Connection = WeatherError.Network(NetworkFailureKind.CONNECTION)
private val ServerError = WeatherError.Http(503)
private val RateLimited = WeatherError.RateLimited(retryAfter = Duration.ofSeconds(30))
private val ParseError = WeatherError.Parse("malformed search response")

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceSearchStateAndActionsTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `results preserve provider order, build disambiguation labels, and keep identical labels distinct`() =
        runTest(main.dispatcher) {
            val countryOnly =
                Place(
                    name = "Monaco",
                    timeZone = ZoneId.of("Europe/Monaco"),
                    coordinates = Coordinates.of(43.738, 7.425),
                    region = null,
                    country = "Monaco",
                )
            val regionOnly =
                Place(
                    name = "Testville",
                    timeZone = ZoneId.of("UTC"),
                    coordinates = Coordinates.of(10.0, 20.0),
                    region = "Central",
                    country = "   ",
                )
            val bare =
                Place(
                    name = "Nowhere",
                    timeZone = ZoneId.of("UTC"),
                    coordinates = Coordinates.of(0.0, 0.0),
                    region = null,
                    country = null,
                )
            val providerOrder = listOf(KrkTown, KrkSettlement, countryOnly, regionOnly, bare)

            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(providerOrder) }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Krk")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals(providerOrder, results.items.map { it.place })

            // Identical (name, region, country) results stay two distinct items with distinct IDs.
            val first = results.items[0]
            val second = results.items[1]
            assertEquals("Krk", first.name)
            assertEquals("Krk", second.name)
            assertEquals("Primorje-Gorski Kotar · Croatia", first.disambiguationLabel)
            assertEquals("Primorje-Gorski Kotar · Croatia", second.disambiguationLabel)
            assertNotEquals(first.id, second.id)
            assertNotEquals(first, second)

            // Disambiguation formatting for partial / absent metadata.
            assertEquals("Monaco", results.items[2].disambiguationLabel)
            assertEquals("Central", results.items[3].disambiguationLabel)
            assertNull(results.items[4].disambiguationLabel)

            // Selecting the second same-name result emits specifically the second Place.
            viewModel.events.test {
                viewModel.select(second.place)
                assertEquals(PlaceSearchEvent.PlaceSelected(KrkSettlement), awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `same-label places keep their stable ids across reordering`() =
        runTest(main.dispatcher) {
            var reversed = false
            val harness =
                PlaceSearchHarness(main.dispatcher) {
                    val places = if (reversed) listOf(KrkSettlement, KrkTown) else listOf(KrkTown, KrkSettlement)
                    DomainResult.Success(places)
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Krk")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            val forward = (viewModel.uiState.value.content as PlaceSearchContent.Results).items
            val townIdBefore = forward.first { it.place == KrkTown }.id
            val settlementIdBefore = forward.first { it.place == KrkSettlement }.id
            assertNotEquals(townIdBefore, settlementIdBefore)

            reversed = true
            viewModel.clearQuery()
            viewModel.onQueryChanged("Krk")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            val backward = (viewModel.uiState.value.content as PlaceSearchContent.Results).items
            assertEquals(listOf(KrkSettlement, KrkTown), backward.map { it.place })
            assertEquals(townIdBefore, backward.first { it.place == KrkTown }.id)
            assertEquals(settlementIdBefore, backward.first { it.place == KrkSettlement }.id)
        }

    @Test
    fun `raw region and country variants, separator characters, and exact duplicates produce stable distinct ids`() {
        val sharedCoordinates = Coordinates.of(latitude = 45.0, longitude = 15.0)
        val zone = ZoneId.of("UTC")
        val rawVariants =
            listOf(
                Place(name = "Split", timeZone = zone, coordinates = sharedCoordinates, region = null, country = null),
                Place(name = "Split", timeZone = zone, coordinates = sharedCoordinates, region = "", country = ""),
                Place(name = "Split", timeZone = zone, coordinates = sharedCoordinates, region = "  ", country = "  "),
                Place(name = "Split", timeZone = zone, coordinates = sharedCoordinates, region = "Dalmatia", country = "Croatia"),
                Place(
                    name = "Split",
                    timeZone = zone,
                    coordinates = sharedCoordinates,
                    region = " Dalmatia ",
                    country = " Croatia ",
                ),
            )
        val forwardVariants = rawVariants.toSearchItems()
        val reversedVariants = rawVariants.reversed().toSearchItems()
        assertEquals(rawVariants.size, forwardVariants.map { it.id }.toSet().size)
        for (place in rawVariants) {
            assertEquals(
                forwardVariants.first { it.place == place }.id,
                reversedVariants.first { it.place == place }.id,
            )
        }

        val trickyPlaces =
            listOf(
                Place(name = "A|B", timeZone = zone, coordinates = sharedCoordinates, region = "C", country = "D"),
                Place(name = "A", timeZone = zone, coordinates = sharedCoordinates, region = "B|C", country = "D"),
                Place(name = "A;1:B", timeZone = zone, coordinates = sharedCoordinates, region = null, country = "D"),
                Place(name = "A", timeZone = zone, coordinates = sharedCoordinates, region = "B", country = "D"),
                Place(name = "A", timeZone = zone, coordinates = sharedCoordinates, region = null, country = "D"),
                Place(name = "A", timeZone = zone, coordinates = sharedCoordinates, region = "-", country = "D"),
                Place(name = "A#1", timeZone = zone, coordinates = sharedCoordinates, region = null, country = "D"),
            )
        val ids = trickyPlaces.toSearchItems().map { it.id }
        assertEquals(trickyPlaces.size, ids.toSet().size)

        // Exact duplicate Place objects in one list still get distinct keys for LazyColumn safety.
        val duplicateIds = listOf(KrkTown, KrkTown).toSearchItems().map { it.id }
        assertEquals(2, duplicateIds.toSet().size)
    }

    @Test
    fun `empty search results transition to Empty state with trimmed query`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher) { DomainResult.Success(emptyList()) }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("  Xyzzy  ")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            assertEquals(PlaceSearchContent.Empty("Xyzzy"), viewModel.uiState.value.content)
        }

    @Test
    fun `typed errors expose Error state and retry re-runs immediately`() =
        runTest(main.dispatcher) {
            val responses =
                ArrayDeque<DomainResult<List<Place>, WeatherError>>(
                    listOf(
                        DomainResult.Failure(Timeout),
                        DomainResult.Failure(Connection),
                        DomainResult.Failure(ServerError),
                        DomainResult.Failure(RateLimited),
                        DomainResult.Failure(ParseError),
                        DomainResult.Success(listOf(Split)),
                    ),
                )
            val harness = PlaceSearchHarness(main.dispatcher) { responses.removeFirst() }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(PlaceSearchContent.Error("Split", Timeout), viewModel.uiState.value.content)

            for (expectedError in listOf(Connection, ServerError, RateLimited, ParseError)) {
                viewModel.retry()
                // Retry runs immediately without waiting for the 300 ms debounce.
                runCurrent()
                val errorState = viewModel.uiState.value.content as PlaceSearchContent.Error
                assertEquals("Split", errorState.query)
                assertEquals(expectedError, errorState.error)
                assertEquals(expectedError is WeatherError.RateLimited, errorState.isRateLimited)
            }

            viewModel.retry()
            runCurrent()
            val settled = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals(listOf(Split), settled.items.map { it.place })
            assertEquals(6, harness.repository.requests.size)
        }

    @Test
    fun `offline error surfaces Offline state while keeping recent searches available and supports retry`() =
        runTest(main.dispatcher) {
            var failOffline = true
            val harness =
                PlaceSearchHarness(main.dispatcher) {
                    if (failOffline) DomainResult.Failure(Offline) else DomainResult.Success(listOf(Split))
                }
            harness.recentSearches.record(Rijeka)
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(PlaceSearchContent.Offline("Split", Offline), state.content)
            assertEquals(listOf(Rijeka), state.recentSearches.map { it.place })

            // Recent search stays selectable while offline.
            viewModel.events.test {
                viewModel.select(state.recentSearches.first().place)
                assertEquals(PlaceSearchEvent.PlaceSelected(Rijeka), awaitItem())
            }

            failOffline = false
            viewModel.retry()
            runCurrent()
            val results = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals(listOf(Split), results.items.map { it.place })
        }

    @Test
    fun `retry is ignored unless current generation is Error or Offline`() =
        runTest(main.dispatcher) {
            val pending = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            val harness =
                PlaceSearchHarness(main.dispatcher) { request ->
                    when (request.query) {
                        "Split" -> pending.await()
                        "Zagreb" -> DomainResult.Success(listOf(Zagreb))
                        else -> DomainResult.Success(emptyList())
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            // Below min length -> no-op.
            viewModel.onQueryChanged("S")
            viewModel.retry()
            runCurrent()
            assertTrue(harness.repository.requests.isEmpty())

            // In flight -> repeated retry does not start a duplicate request.
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(1, harness.repository.requests.size)

            viewModel.retry()
            viewModel.retry()
            runCurrent()
            assertEquals(1, harness.repository.requests.size)

            // Settled Results -> retry is a no-op.
            viewModel.onQueryChanged("Zagreb")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(2, harness.repository.requests.size)
            viewModel.retry()
            runCurrent()
            assertEquals(2, harness.repository.requests.size)

            // Settled Empty -> retry is a no-op.
            viewModel.onQueryChanged("Xyzzy")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(3, harness.repository.requests.size)
            viewModel.retry()
            runCurrent()
            assertEquals(3, harness.repository.requests.size)
        }

    @Test
    fun `second retry tap before Loading is published does not cancel or restart the first retry`() =
        runTest(main.dispatcher) {
            val elsewhere = TestCoroutineScheduler()
            val retryGate = CompletableDeferred<DomainResult<List<Place>, WeatherError>>()
            var callCount = 0
            var cancelledRetries = 0
            var sawErrorWhenRetryEntered = false
            lateinit var viewModel: PlaceSearchViewModel

            val harness =
                PlaceSearchHarness(main.dispatcher) {
                    callCount++
                    if (callCount == 1) {
                        DomainResult.Failure(ServerError)
                    } else {
                        // Retry #1 has entered repository.search while combine has not yet published Loading to uiState.
                        if (callCount == 2) {
                            sawErrorWhenRetryEntered =
                                viewModel.uiState.value.content == PlaceSearchContent.Error("Split", ServerError)
                            // A second retry tap here would cancel/restart retry #1 if dedup read uiState.
                            viewModel.retry()
                        }
                        try {
                            retryGate.await()
                        } catch (cancellation: CancellationException) {
                            cancelledRetries++
                            throw cancellation
                        }
                    }
                }
            viewModel = harness.viewModel(presentationDispatcher = StandardTestDispatcher(elsewhere))
            observe(viewModel)

            // Initial search fails with ServerError.
            viewModel.onQueryChanged("Split")
            elsewhere.advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            elsewhere.runCurrent()
            runCurrent()
            assertEquals(PlaceSearchContent.Error("Split", ServerError), viewModel.uiState.value.content)
            assertEquals(1, harness.repository.requests.size)

            // Tap retry #1, then tap again immediately before Loading is published.
            viewModel.retry()
            assertEquals(PlaceSearchContent.Error("Split", ServerError), viewModel.uiState.value.content)
            viewModel.retry()

            // Run presentationDispatcher: retry #1 enters repository while uiState still reads Error and triggers another retry().
            elsewhere.runCurrent()
            runCurrent()

            assertTrue("Expected Loading publication to still be pending when retry entered repository", sawErrorWhenRetryEntered)
            assertEquals(0, cancelledRetries)
            assertEquals(2, harness.repository.requests.size)
            assertEquals(PlaceSearchContent.Loading("Split"), viewModel.uiState.value.content)

            retryGate.complete(DomainResult.Success(listOf(Split)))
            elsewhere.runCurrent()
            runCurrent()

            assertEquals(0, cancelledRetries)
            assertEquals(2, harness.repository.requests.size)
            val settled = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals("Split", settled.query)
            assertEquals(listOf(Split), settled.items.map { it.place })
        }

    @Test
    fun `never selects a result automatically and emits selection only on explicit select`() =
        runTest(main.dispatcher) {
            var failFirst = true
            val harness =
                PlaceSearchHarness(main.dispatcher) {
                    if (failFirst) {
                        failFirst = false
                        DomainResult.Failure(ServerError)
                    } else {
                        DomainResult.Success(listOf(Zagreb))
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.events.test {
                // Failed search + retry producing a single exact match must not auto-select.
                viewModel.onQueryChanged("Zagreb")
                advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
                runCurrent()
                assertTrue(viewModel.uiState.value.content is PlaceSearchContent.Error)
                expectNoEvents()

                viewModel.retry()
                runCurrent()
                assertTrue(viewModel.uiState.value.content is PlaceSearchContent.Results)
                expectNoEvents()

                // Only explicit user action emits PlaceSelected.
                viewModel.select(Zagreb)
                assertEquals(PlaceSearchEvent.PlaceSelected(Zagreb), awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `selecting records recents most-recent first, deduplicates ignoring region, bounds size, and clears`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher, maxRecents = 2)
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.select(Zagreb)
            viewModel.select(Split)
            runCurrent()
            assertEquals(
                listOf(Split, Zagreb),
                (viewModel.uiState.value.content as PlaceSearchContent.Recent).items.map { it.place },
            )

            // Same place with different disambiguation region replaces existing entry instead of duplicating.
            val zagrebDisambiguated = Zagreb.copy(region = "Grad Zagreb, City of Zagreb")
            viewModel.select(zagrebDisambiguated)
            runCurrent()
            assertEquals(
                listOf(zagrebDisambiguated, Split),
                (viewModel.uiState.value.content as PlaceSearchContent.Recent).items.map { it.place },
            )

            // Bounded to maxRecents = 2: recording Rijeka evicts Split.
            viewModel.select(Rijeka)
            runCurrent()
            assertEquals(
                listOf(Rijeka, zagrebDisambiguated),
                (viewModel.uiState.value.content as PlaceSearchContent.Recent).items.map { it.place },
            )

            // Clearing recents returns to Idle.
            viewModel.clearRecentSearches()
            runCurrent()
            assertEquals(PlaceSearchContent.Idle, viewModel.uiState.value.content)
            assertTrue(
                viewModel.uiState.value.recentSearches
                    .isEmpty(),
            )
        }

    @Test
    fun `network monitor offline fast-fails search, keeps saved and recent selectable, and auto-retries on reconnect`() =
        runTest(main.dispatcher) {
            val harness =
                PlaceSearchHarness(main.dispatcher, initialOnline = false) {
                    DomainResult.Success(listOf(Split))
                }
            harness.recentSearches.saved.value = listOf(Zagreb)
            harness.recentSearches.record(Rijeka)
            val viewModel = harness.viewModel()
            observe(viewModel)

            // Idle screen immediately knows the device is offline.
            assertTrue(viewModel.uiState.value.isOffline)

            // Typing while offline settles to Offline without hitting the network repository.
            viewModel.onQueryChanged("Split")
            advanceTimeBy(PlaceSearchViewModel.DEBOUNCE_MILLIS)
            runCurrent()
            assertTrue(viewModel.uiState.value.content is PlaceSearchContent.Offline)
            assertTrue(harness.repository.requests.isEmpty())
            assertEquals(
                listOf(Zagreb),
                viewModel.uiState.value.savedPlaces
                    .map { it.place },
            )
            assertEquals(
                listOf(Rijeka),
                viewModel.uiState.value.recentSearches
                    .map { it.place },
            )

            // Flapping connectivity within debounce window does not storm the repository.
            harness.network.online.value = true
            advanceTimeBy(PlaceSearchViewModel.RECONNECT_DEBOUNCE_MILLIS - 100L)
            runCurrent()
            assertTrue(harness.repository.requests.isEmpty())

            harness.network.online.value = false
            runCurrent()
            harness.network.online.value = true
            advanceTimeBy(PlaceSearchViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()

            assertEquals(1, harness.repository.requests.size)
            assertEquals(false, viewModel.uiState.value.isOffline)
            val settled = viewModel.uiState.value.content as PlaceSearchContent.Results
            assertEquals(listOf(Split), settled.items.map { it.place })
        }

    @Test
    fun `history cleared while hidden is never shown again`() =
        runTest(main.dispatcher) {
            val harness = PlaceSearchHarness(main.dispatcher)
            harness.recentSearches.record(KrkTown)
            val viewModel = harness.viewModel()
            val screen = observe(viewModel)
            assertTrue(viewModel.uiState.value.content is PlaceSearchContent.Recent)

            screen.cancel()
            advanceTimeBy(6_000)
            runCurrent()
            // Settings clears the history while this state holder is retained (the expanded list pane).
            harness.recentSearches.clear()

            // What a returning screen renders first.
            assertEquals(PlaceSearchContent.Idle, viewModel.uiState.value.content)
            assertTrue(
                viewModel.uiState.value.recentSearches
                    .isEmpty(),
            )
        }
}
