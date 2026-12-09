package com.mobile.skwirl.feature.weather.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.ForecastStorage
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherRepository
import com.mobile.skwirl.core.testing.time.MutableClock
import com.mobile.skwirl.core.testing.weather.FakeWeatherRepository
import com.mobile.skwirl.feature.weather.diagnostics.FakeWeatherTraces
import com.mobile.skwirl.feature.weather.diagnostics.WeatherTraces
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.Duration
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    val dispatcher = StandardTestDispatcher()

    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)

    override fun finished(description: Description) = Dispatchers.resetMain()
}

/** Controllable [NetworkMonitor] for `:feature:weather` tests. */
internal class FakeNetworkMonitor(
    initialOnline: Boolean = true,
) : NetworkMonitor {
    val online = MutableStateFlow(initialOnline)
    override val isOnline: Flow<Boolean> = online
}

/** Controllable [ForecastStorage] for `:feature:weather` tests; [failure] makes the next [clear] calls fail. */
internal class FakeForecastStorage(
    initiallyStored: Boolean = true,
) : ForecastStorage {
    val stored = MutableStateFlow(initiallyStored)
    private val cleared = MutableStateFlow(0L)
    var failure: Exception? = null
    var clearRequests = 0
        private set

    override val hasForecasts: Flow<Boolean> = stored
    override val clears = cleared

    override suspend fun clear() {
        clearRequests++
        failure?.let { throw it }
        stored.value = false
        cleared.update { it + 1 }
    }
}

/** [FakeWeatherRepository] that also counts who is observing it and distinguishes automatic refreshes. */
internal class ObservedRepository(
    private val fake: FakeWeatherRepository,
) : WeatherRepository by fake {
    var observers = 0
        private set
    val automaticRefreshCalls = mutableListOf<Place>()

    override fun observeForecast(place: Place): Flow<ForecastSnapshot> =
        fake.observeForecast(place).onStart { observers++ }.onCompletion { observers-- }

    override suspend fun refreshAutomatically(place: Place): DomainResult<Forecast, WeatherError> {
        automaticRefreshCalls += place
        return fake.refresh(place)
    }
}

internal class DashboardHarness(
    private val dispatcher: CoroutineDispatcher,
    initialOnline: Boolean = true,
    onRefresh: suspend (Place) -> DomainResult<Forecast, WeatherError> = {
        DomainResult.Failure(WeatherError.Unknown())
    },
) {
    val fake = FakeWeatherRepository(onRefresh)
    val repository = ObservedRepository(fake)
    val network = FakeNetworkMonitor(initialOnline)
    val storage = FakeForecastStorage()
    val clock = MutableClock(Retrieved)
    val traces = FakeWeatherTraces()
    val store = ViewModelStore()

    fun viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        defaultPlace: DefaultPlaceProvider = DefaultPlaceProvider { Zagreb },
        presentationDispatcher: CoroutineDispatcher = dispatcher,
        weatherTraces: WeatherTraces = traces,
    ): WeatherDashboardViewModel =
        WeatherDashboardViewModel(
            savedState = savedState,
            repository = repository,
            storage = storage,
            networkMonitor = network,
            clock = clock,
            localeProvider = { Locale.UK },
            defaultPlaceProvider = defaultPlace,
            presentationDispatcher = presentationDispatcher,
            traces = weatherTraces,
        ).also { store.put("dashboard", it) }
}

/** Keeps [WeatherDashboardViewModel.uiState] collected, as a visible screen would. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.observe(viewModel: WeatherDashboardViewModel) =
    backgroundScope.launch { viewModel.uiState.collect {} }.also { runCurrent() }

/** Moves the wall clock and the coroutine clock together, one second at a time. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.pass(
    harness: DashboardHarness,
    duration: Duration,
) {
    repeat(duration.seconds.toInt()) {
        harness.clock.advanceBy(Duration.ofSeconds(1))
        testScheduler.advanceTimeBy(1_000)
        testScheduler.runCurrent()
    }
}

internal val WeatherDashboardViewModel.content: WeatherUiState.Content
    get() = uiState.value as WeatherUiState.Content
