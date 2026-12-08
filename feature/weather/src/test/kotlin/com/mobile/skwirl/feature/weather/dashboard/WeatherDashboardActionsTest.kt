package com.mobile.skwirl.feature.weather.dashboard

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration

private val Offline = WeatherError.Network(NetworkFailureKind.OFFLINE)
private val ServerError = WeatherError.Http(503)

private typealias Refreshed = DomainResult<Forecast, WeatherError>

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherDashboardActionsTest {
    @get:Rule
    val main = MainDispatcherRule()

    private var response = CompletableDeferred<Refreshed>()
    private var cancelledRefreshes = 0
    private val harness =
        DashboardHarness(main.dispatcher) {
            try {
                response.await()
            } catch (cancellation: CancellationException) {
                cancelledRefreshes++
                throw cancellation
            }
        }

    private fun fail(error: WeatherError) {
        response.complete(DomainResult.Failure(error))
    }

    @Test
    fun `a failed refresh keeps the content, shows a banner and sends one message`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()
            val before = viewModel.content

            viewModel.messages.test {
                viewModel.refresh()
                runCurrent()
                assertTrue(viewModel.content.isRefreshing)
                assertNull(viewModel.content.bannerMessage)

                fail(ServerError)
                runCurrent()

                assertEquals(WeatherMessage.RefreshFailed(ServerError), awaitItem())
                expectNoEvents()
            }
            val after = viewModel.content
            assertEquals(before.hero, after.hero)
            assertEquals(false, after.isRefreshing)
            assertEquals(BannerKind.REFRESH_FAILED, after.bannerMessage?.kind)
            assertEquals("14:00", after.bannerMessage?.retrievedAt?.time)
        }

    @Test
    fun `offline outranks refresh failed and stale`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.clock.advanceBy(Duration.ofHours(2))

            harness.fake.emitSnapshot(snapshot(forecast(), lastError = Offline))
            runCurrent()

            assertEquals(BannerKind.OFFLINE, viewModel.content.bannerMessage?.kind)
            assertEquals(StalenessLevel.FORECAST_STALE, viewModel.content.staleness.level)

            harness.fake.emitSnapshot(snapshot(forecast(), lastError = ServerError))
            runCurrent()
            assertEquals(BannerKind.REFRESH_FAILED, viewModel.content.bannerMessage?.kind)
        }

    @Test
    fun `a visible banner stays until the refresh settles, also over a newer forecast`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(), lastError = Offline))
            runCurrent()

            // The repository drops its error when the next attempt starts.
            harness.fake.emitSnapshot(snapshot(forecast(), isRefreshing = true))
            runCurrent()
            assertEquals(BannerKind.OFFLINE, viewModel.content.bannerMessage?.kind)

            // The cache publishes the new forecast before the refresh is over.
            pass(harness, Duration.ofMinutes(1))
            val newer = forecast(retrievedAt = harness.clock.instant())
            harness.fake.emitSnapshot(snapshot(newer, isRefreshing = true))
            runCurrent()
            assertTrue(viewModel.content.isRefreshing)
            assertEquals(BannerKind.OFFLINE, viewModel.content.bannerMessage?.kind)
            assertEquals(
                newer.retrievedAt,
                viewModel.content.bannerMessage
                    ?.retrievedAt
                    ?.instant,
            )

            harness.fake.emitSnapshot(snapshot(newer))
            runCurrent()
            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `a banner stays while a requested refresh is still running`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(), lastError = Offline))
            runCurrent()
            viewModel.refresh()
            runCurrent()

            pass(harness, Duration.ofMinutes(1))
            val newer = forecast(retrievedAt = harness.clock.instant())
            harness.fake.emitSnapshot(snapshot(newer))
            runCurrent()
            assertEquals(BannerKind.OFFLINE, viewModel.content.bannerMessage?.kind)

            response.complete(DomainResult.Success(newer))
            runCurrent()
            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `no banner first appears while refreshing`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(), isRefreshing = true))
            runCurrent()

            pass(harness, Duration.ofMinutes(20))
            assertNull(viewModel.content.bannerMessage)

            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()
            assertEquals(BannerKind.OUT_OF_DATE, viewModel.content.bannerMessage?.kind)
        }

    @Test
    fun `a banner that left the screen does not come back during a refresh`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(), lastError = Offline))
            runCurrent()

            harness.fake.emitSnapshot(emptySnapshot(isRefreshing = true))
            runCurrent()
            harness.fake.emitSnapshot(snapshot(forecast(), isRefreshing = true))
            runCurrent()

            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `a successful refresh says so and a newer forecast clears an earlier failure`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()

            viewModel.messages.test {
                viewModel.refresh()
                runCurrent()
                fail(ServerError)
                assertEquals(WeatherMessage.RefreshFailed(ServerError), awaitItem())

                pass(harness, Duration.ofMinutes(1))
                val newer = forecast(retrievedAt = harness.clock.instant())
                response = CompletableDeferred(DomainResult.Success(newer))
                viewModel.refresh()
                assertEquals(WeatherMessage.ForecastUpdated, awaitItem())
                harness.fake.emitSnapshot(snapshot(newer))
                runCurrent()
            }
            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `retry without data shows loading and returns to the error when it fails again`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(emptySnapshot(lastError = Offline))
            runCurrent()

            viewModel.retry()
            runCurrent()
            assertEquals(WeatherUiState.Loading(Zagreb.toUi()), viewModel.uiState.value)

            fail(Offline)
            runCurrent()
            assertEquals(WeatherUiState.Error(Zagreb.toUi(), Offline), viewModel.uiState.value)
        }

    @Test
    fun `repeated taps start one refresh`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.refresh()
            viewModel.refresh()
            runCurrent()
            viewModel.retry()
            runCurrent()

            assertEquals(listOf(Zagreb), harness.fake.refreshCalls)
        }

    @Test
    fun `clearing the view model cancels the refresh and the observation`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            viewModel.refresh()
            runCurrent()

            viewModel.messages.test {
                harness.store.clear()
                runCurrent()
                // Cancellation is not reported as a failure.
                expectNoEvents()
            }
            assertEquals(1, cancelledRefreshes)
            assertEquals(0, harness.repository.observers)
        }

    @Test
    fun `selecting another place drops the running refresh and shows the new one`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()
            viewModel.refresh()
            runCurrent()

            viewModel.selectPlace(Kathmandu)
            runCurrent()

            assertEquals(1, cancelledRefreshes)
            assertEquals(WeatherUiState.Loading(Kathmandu.toUi()), viewModel.uiState.value)
            harness.fake.emitSnapshot(snapshot(forecast(place = Kathmandu)))
            runCurrent()
            assertEquals("Kathmandu", viewModel.content.place.name)
            assertEquals(false, viewModel.content.isRefreshing)
        }

    @Test
    fun `an unseen outcome is not delivered after another place is selected`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            viewModel.refresh()
            runCurrent()
            fail(ServerError)
            runCurrent()

            viewModel.selectPlace(Kathmandu)
            runCurrent()

            viewModel.messages.test {
                runCurrent()
                expectNoEvents()
            }
        }

    @Test
    fun `returning to a place does not revive its old outcome`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            viewModel.refresh()
            runCurrent()
            fail(ServerError)
            runCurrent()

            viewModel.selectPlace(Kathmandu)
            viewModel.selectPlace(Zagreb)
            runCurrent()

            viewModel.messages.test {
                runCurrent()
                expectNoEvents()
            }
        }

    @Test
    fun `an unseen outcome reaches a later collector while its place is still selected`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            viewModel.refresh()
            runCurrent()
            fail(ServerError)
            runCurrent()

            viewModel.selectPlace(Zagreb)

            viewModel.messages.test {
                assertEquals(WeatherMessage.RefreshFailed(ServerError), awaitItem())
            }
        }

    @Test
    fun `the selected place is restored from saved state`() =
        runTest(main.dispatcher) {
            val place: Place = Kathmandu.copy(region = "Bagmati")
            val savedState = SavedStateHandle()
            harness.viewModel(savedState).selectPlace(place)
            val saved = savedState.get<ArrayList<String?>>(SELECTED_PLACE_KEY)

            // A new process gets the saved values and nothing else.
            val restored =
                harness.viewModel(
                    savedState = SavedStateHandle(mapOf(SELECTED_PLACE_KEY to saved)),
                    defaultPlace = { error("The default must not be asked for") },
                )
            assertEquals(WeatherUiState.Loading(place.toUi()), restored.uiState.value)
            observe(restored)
            harness.fake.emitSnapshot(snapshot(forecast(place = place)))
            runCurrent()

            assertEquals(place.toUi(), restored.content.place)
        }

    @Test
    fun `choosing the place already shown by default is saved too`() =
        runTest(main.dispatcher) {
            val savedState = SavedStateHandle()
            val viewModel = harness.viewModel(savedState)
            observe(viewModel)

            viewModel.selectPlace(Zagreb)

            assertEquals(Zagreb, savedState.savedPlace())
        }

    @Test
    fun `unusable saved state falls back to the default place`() =
        runTest(main.dispatcher) {
            val broken = arrayListOf("Nowhere", "Mars/Olympus", "91", "0", null, null)
            val viewModel = harness.viewModel(SavedStateHandle(mapOf(SELECTED_PLACE_KEY to broken)))
            observe(viewModel)

            assertEquals(WeatherUiState.Loading(Zagreb.toUi()), viewModel.uiState.value)
        }

    @Test
    fun `the demo place is Zagreb in its own time zone`() =
        runTest(main.dispatcher) {
            val demo = DemoPlaceProvider().defaultPlace()

            assertEquals("Zagreb", demo.name)
            assertEquals("Europe/Zagreb", demo.timeZone.id)
        }
}
