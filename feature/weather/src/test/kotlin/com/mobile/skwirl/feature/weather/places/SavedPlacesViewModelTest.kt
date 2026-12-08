package com.mobile.skwirl.feature.weather.places

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.place.SavedForecastReader
import com.mobile.skwirl.core.domain.place.SavedForecasts
import com.mobile.skwirl.core.domain.place.libraryKey
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.feature.weather.dashboard.FakeNetworkMonitor
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import com.mobile.skwirl.feature.weather.dashboard.Retrieved
import com.mobile.skwirl.feature.weather.dashboard.Zagreb
import com.mobile.skwirl.feature.weather.dashboard.forecast
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class SavedPlacesViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val split = Place("Split", Zagreb.timeZone, Coordinates.of(43.508, 16.44), "Split-Dalmatia", "Croatia")
    private val krk = Place("Krk", Zagreb.timeZone, Coordinates.of(45.027, 14.575), null, "Croatia")

    private class FakeLibrary(
        saved: List<Place>,
        selected: Place?,
    ) : PlaceLibrary {
        val savedPlaces = MutableStateFlow(saved)
        val selection = MutableStateFlow(selected)
        val problems = MutableStateFlow<PlaceLibraryProblem?>(null)
        override val problem: StateFlow<PlaceLibraryProblem?> = problems
        override val selected: Flow<Place?> = selection
        override val saved: Flow<List<Place>> = savedPlaces
        override val recent: Flow<List<Place>> = MutableStateFlow(emptyList())

        override fun dismissProblem() {
            problems.value = null
        }

        override suspend fun choose(place: Place) {
            selection.value = place
        }

        override fun selectionMark(): Long = 0

        override suspend fun chooseCurrentLocation(
            place: Place,
            mark: Long,
        ): Boolean = error("saved places never use the device location")

        override suspend fun clearRecent() = Unit

        override suspend fun setSaved(
            place: Place,
            saved: Boolean,
        ) {
            val current = savedPlaces.value
            val others = current.filterNot { it.libraryKey() == place.libraryKey() }
            savedPlaces.value =
                when {
                    !saved -> others
                    others.size < current.size -> current
                    else -> current + place
                }
        }

        override suspend fun move(
            place: Place,
            up: Boolean,
        ) {
            val list = savedPlaces.value.toMutableList()
            val index = list.indexOfFirst { it.libraryKey() == place.libraryKey() }
            val target = index + if (up) -1 else 1
            if (index < 0 || target !in list.indices) return
            list[index] = list[target].also { list[target] = list[index] }
            savedPlaces.value = list
        }

        var restores = 0

        override suspend fun restore(
            place: Place,
            index: Int,
        ) {
            restores++
            val others = savedPlaces.value.filterNot { it.libraryKey() == place.libraryKey() }
            savedPlaces.value = others.toMutableList().apply { add(index.coerceIn(0, others.size), place) }
        }
    }

    private val cache = MutableStateFlow<Map<String, Forecast>>(emptyMap())
    private val readable = MutableStateFlow(true)
    private val network = FakeNetworkMonitor(initialOnline = true)

    /** Every cache observation started, with the places it covers. */
    private val observations = mutableListOf<List<String>>()

    private fun model(library: PlaceLibrary) =
        SavedPlacesViewModel(
            library = library,
            forecasts =
                SavedForecastReader { places ->
                    val keys = places.map { it.libraryKey() }
                    combine(cache, readable) { map, ok ->
                        if (ok) SavedForecasts.Read(keys.toSet(), map.filterKeys { it in keys }) else SavedForecasts.Unavailable
                    }.onStart { observations += keys }
                },
            networkMonitor = network,
            clock = Clock.fixed(Retrieved.plus(Duration.ofHours(3)), ZoneOffset.UTC),
            locale = { Locale.UK },
            dispatcher = main.dispatcher,
        )

    private fun TestScope.observe(model: SavedPlacesViewModel) =
        backgroundScope.launch { model.state.collect {} }.also {
            backgroundScope.launch { model.saveToggle.collect {} }
            runCurrent()
        }

    private fun SavedPlacesViewModel.rows() = (state.value as SavedPlacesUi.Content).rows

    @Test
    fun rowsCarryEachPlacesOwnCachedForecast() =
        runTest(main.dispatcher) {
            cache.value = mapOf(Zagreb.libraryKey() to forecast(Zagreb))
            val model = model(FakeLibrary(listOf(split, Zagreb), Zagreb))
            observe(model)

            val rows = model.rows()
            assertEquals(listOf("Split", "Zagreb"), rows.map { it.name })
            assertNull(rows[0].forecast)
            assertEquals("20°", rows[1].forecast?.temperature?.shortText)
            assertTrue(rows[1].isSelected)

            // Split's forecast arrives: only Split's row changes.
            cache.value = cache.value + (split.libraryKey() to forecast(split))
            runCurrent()
            assertEquals(
                "20°",
                model
                    .rows()[0]
                    .forecast
                    ?.temperature
                    ?.shortText,
            )
        }

    @Test
    fun saveToggleFollowsTheSelectedPlace() =
        runTest(main.dispatcher) {
            val library = FakeLibrary(listOf(split), Zagreb)
            val model = model(library)
            observe(model)

            assertEquals(SaveToggleUi(Zagreb, isSaved = false), model.saveToggle.value)
            model.save(Zagreb)
            runCurrent()
            assertEquals(SaveToggleUi(Zagreb, isSaved = true), model.saveToggle.value)
        }

    @Test
    fun reopeningAfterTheListWasHiddenNeverShowsTheOldRowsOrSelection() =
        runTest(main.dispatcher) {
            val library = FakeLibrary(listOf(split, Zagreb), Zagreb)
            val model = model(library)
            val rows = backgroundScope.launch { model.state.collect {} }
            val toggle = backgroundScope.launch { model.saveToggle.collect {} }
            runCurrent()
            assertEquals(listOf("Split", "Zagreb"), model.rows().map { it.name })

            // Sheet closed for longer than the stop timeout: the cached rows and selection are dropped, not replayed.
            rows.cancel()
            toggle.cancel()
            advanceTimeBy(6_000)
            runCurrent()
            assertEquals(SavedPlacesUi.Loading, model.state.value)
            assertNull(model.saveToggle.value)
        }

    @Test
    fun undoPutsTheRemovedPlaceBackWhereItWas() =
        runTest(main.dispatcher) {
            val library = FakeLibrary(listOf(split, Zagreb, krk), null)
            val model = model(library)
            observe(model)

            var removedAt = -1
            model.remove(Zagreb) { removedAt = it }
            runCurrent()
            assertEquals(1, removedAt)
            assertEquals(listOf("Split", "Krk"), model.rows().map { it.name })

            model.undoRemove(Zagreb, removedAt)
            runCurrent()
            assertEquals(listOf("Split", "Zagreb", "Krk"), model.rows().map { it.name })
        }

    @Test
    fun selectingOrReorderingKeepsOneCacheObservation() =
        runTest(main.dispatcher) {
            val library = FakeLibrary(listOf(split, Zagreb, krk), Zagreb)
            val model = model(library)
            observe(model)
            assertEquals(1, observations.size)

            model.choose(split)
            runCurrent()
            assertTrue(model.rows()[0].isSelected)
            assertTrue(model.move(krk, up = true))
            runCurrent()
            assertEquals(listOf("Split", "Krk", "Zagreb"), model.rows().map { it.name })
            // Selection and order are applied over the same read; the cache is not observed again.
            assertEquals(1, observations.size)

            model.remove(krk)
            runCurrent()
            assertEquals(2, observations.size)
            assertEquals(listOf(split, Zagreb).map { it.libraryKey() }.sorted(), observations.last())
        }

    @Test
    fun unreadableCacheMarksRowsInsteadOfSayingNothingIsSaved() =
        runTest(main.dispatcher) {
            cache.value = mapOf(Zagreb.libraryKey() to forecast(Zagreb))
            val model = model(FakeLibrary(listOf(split, Zagreb), Zagreb))
            observe(model)
            assertEquals(listOf(false, false), model.rows().map { it.forecastUnreadable })

            readable.value = false
            runCurrent()
            assertEquals(listOf(true, true), model.rows().map { it.forecastUnreadable })
            assertEquals(listOf(null, null), model.rows().map { it.forecast })

            readable.value = true
            runCurrent()
            assertEquals(
                "20°",
                model
                    .rows()[1]
                    .forecast
                    ?.temperature
                    ?.shortText,
            )
        }

    @Test
    fun undoRestoresInOneLibraryChange() =
        runTest(main.dispatcher) {
            val library = FakeLibrary(listOf(split, Zagreb, krk), null)
            val model = model(library)
            observe(model)

            model.remove(split)
            runCurrent()
            model.undoRemove(split, 0)
            runCurrent()
            assertEquals(1, library.restores)
            assertEquals(listOf("Split", "Zagreb", "Krk"), model.rows().map { it.name })
        }

    @Test
    fun failedMoveReportsFailure() =
        runTest(main.dispatcher) {
            val library =
                object : PlaceLibrary by FakeLibrary(listOf(split, Zagreb), null) {
                    override suspend fun move(
                        place: Place,
                        up: Boolean,
                    ) = throw PlaceWriteFailure()
                }
            val model = model(library)
            observe(model)

            val moved = async { model.move(Zagreb, up = true) }
            runCurrent()
            assertEquals(false, moved.await())
        }

    @Test
    fun readProblemAfterRowsLoadedShowsTheErrorWithRetry() =
        runTest(main.dispatcher) {
            val library = FakeLibrary(listOf(split), null)
            val model = model(library)
            observe(model)
            assertTrue(model.state.value is SavedPlacesUi.Content)

            library.problems.value = PlaceLibraryProblem.READ
            runCurrent()
            assertEquals(SavedPlacesUi.ReadError, model.state.value)

            model.dismissProblem()
            runCurrent()
            assertEquals(listOf("Split"), model.rows().map { it.name })
        }

    @Test
    fun readProblemShowsTheErrorState() =
        runTest(main.dispatcher) {
            val library =
                object : PlaceLibrary by FakeLibrary(emptyList(), null) {
                    val problems = MutableStateFlow<PlaceLibraryProblem?>(PlaceLibraryProblem.READ)
                    override val problem: StateFlow<PlaceLibraryProblem?> = problems

                    // A failed read waits for a retry without emitting, as RoomPlaceLibrary does.
                    override val saved: Flow<List<Place>> = flow { awaitCancellation() }
                }
            val model = model(library)
            observe(model)

            assertEquals(SavedPlacesUi.ReadError, model.state.value)
        }

    @Test
    fun offlineStateFollowsNetworkMonitorDirectly() =
        runTest(main.dispatcher) {
            val model = model(FakeLibrary(listOf(split), split))
            backgroundScope.launch { model.isOffline.collect {} }
            runCurrent()
            assertEquals(false, model.isOffline.value)

            network.online.value = false
            runCurrent()
            assertEquals(true, model.isOffline.value)

            network.online.value = true
            runCurrent()
            assertEquals(false, model.isOffline.value)
        }
}
