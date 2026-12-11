package com.mobile.skwirl.feature.weather.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.testing.place.FakePlaceSearchRepository
import com.mobile.skwirl.core.testing.place.PlaceSearchRequest
import com.mobile.skwirl.feature.weather.dashboard.FakeNetworkMonitor
import com.mobile.skwirl.feature.weather.diagnostics.FakeWeatherTraces
import com.mobile.skwirl.feature.weather.diagnostics.WeatherTraces
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import java.time.ZoneId

internal val Zagreb =
    Place(
        name = "Zagreb",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 45.815, longitude = 15.982),
        region = "City of Zagreb",
        country = "Croatia",
    )

internal val Split =
    Place(
        name = "Split",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 43.508, longitude = 16.440),
        region = "Split-Dalmatia",
        country = "Croatia",
    )

internal val Rijeka =
    Place(
        name = "Rijeka",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 45.327, longitude = 14.442),
        region = "Primorje-Gorski Kotar",
        country = "Croatia",
    )

internal val Cakovec =
    Place(
        name = "Čakovec",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 46.384, longitude = 16.434),
        region = "Međimurje",
        country = "Croatia",
    )

internal val Zurich =
    Place(
        name = "Zürich",
        timeZone = ZoneId.of("Europe/Zurich"),
        coordinates = Coordinates.of(latitude = 47.377, longitude = 8.542),
        region = "Zurich",
        country = "Switzerland",
    )

internal val KrkTown =
    Place(
        name = "Krk",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 45.027, longitude = 14.575),
        region = "Primorje-Gorski Kotar",
        country = "Croatia",
    )

internal val KrkSettlement =
    Place(
        name = "Krk",
        timeZone = ZoneId.of("Europe/Zagreb"),
        coordinates = Coordinates.of(latitude = 45.080, longitude = 14.610),
        region = "Primorje-Gorski Kotar",
        country = "Croatia",
    )

internal val Ub =
    Place(
        name = "Ub",
        timeZone = ZoneId.of("Europe/Belgrade"),
        coordinates = Coordinates.of(latitude = 44.455, longitude = 20.074),
        region = "Kolubara",
        country = "Serbia",
    )

/** [RecentSearches] decorator that tracks active collectors. */
internal class ObservedRecentSearches(
    private val delegate: RecentSearches = InMemoryRecentSearches(),
) : RecentSearches by delegate {
    var observers = 0
        private set

    /** The saved places search lists above recents. */
    val saved = MutableStateFlow<List<Place>>(emptyList())

    override val savedPlaces: Flow<List<Place>> = saved

    /** The place the app shows, which search ranks near. */
    val selected = MutableStateFlow<Place?>(null)

    override val selectedPlace: Flow<Place?> = selected

    override val recentPlaces: Flow<List<Place>> =
        delegate.recentPlaces.onStart { observers++ }.onCompletion { observers-- }
}

internal class PlaceSearchHarness(
    private val dispatcher: CoroutineDispatcher,
    initialLanguage: String? = "en",
    maxRecents: Int = InMemoryRecentSearches.DEFAULT_MAX_ENTRIES,
    initialOnline: Boolean = true,
    handler: suspend (PlaceSearchRequest) -> DomainResult<List<Place>, WeatherError> = {
        DomainResult.Success(emptyList())
    },
) {
    val repository = FakePlaceSearchRepository(handler)
    val recentSearches = ObservedRecentSearches(InMemoryRecentSearches(maxEntries = maxRecents))
    val network = FakeNetworkMonitor(initialOnline)
    val traces = FakeWeatherTraces()
    var language: String? = initialLanguage
    val store = ViewModelStore()

    fun viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        presentationDispatcher: CoroutineDispatcher = dispatcher,
        key: String = "search",
        recents: RecentSearches = recentSearches,
        weatherTraces: WeatherTraces = traces,
    ): PlaceSearchViewModel =
        PlaceSearchViewModel(
            savedState = savedState,
            repository = repository,
            recentSearches = recents,
            networkMonitor = network,
            languageProvider = { language },
            presentationDispatcher = presentationDispatcher,
            traces = weatherTraces,
        ).also { store.put(key, it) }
}

/** Keeps [PlaceSearchViewModel.uiState] collected, as a visible screen would. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.observe(viewModel: PlaceSearchViewModel) =
    backgroundScope.launch { viewModel.uiState.collect {} }.also { runCurrent() }
