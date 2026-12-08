package com.mobile.skwirl.feature.weather.places

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.core.domain.place.SavedForecastReader
import com.mobile.skwirl.core.domain.place.libraryKey
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.feature.weather.dashboard.MainDispatcherRule
import com.mobile.skwirl.feature.weather.dashboard.Retrieved
import com.mobile.skwirl.feature.weather.dashboard.Zagreb
import com.mobile.skwirl.feature.weather.dashboard.forecast
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
    }

    private val cache = MutableStateFlow<Map<String, Forecast>>(emptyMap())

    private fun model(library: PlaceLibrary) =
        SavedPlacesViewModel(
            library = library,
            forecasts = SavedForecastReader { place -> cache.map { it[place.libraryKey()] } },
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
}
