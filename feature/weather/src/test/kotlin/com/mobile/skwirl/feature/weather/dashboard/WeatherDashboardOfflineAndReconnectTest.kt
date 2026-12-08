package com.mobile.skwirl.feature.weather.dashboard

import app.cash.turbine.test
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant

private val OfflineError = WeatherError.Network(NetworkFailureKind.OFFLINE)
private val ServerFailure = WeatherError.Http(503)

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherDashboardOfflineAndReconnectTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `going offline with cached forecast keeps content, ticks age accurately, and clears banner on reconnect when fresh`() =
        runTest(main.dispatcher) {
            val retrieved = Retrieved.plusSeconds(30) // 14:00:30
            val harness = DashboardHarness(main.dispatcher)
            harness.clock.setInstant(retrieved)
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(retrievedAt = retrieved)))
            runCurrent()

            assertNull(viewModel.content.bannerMessage)

            // Go offline while forecast is fresh: content stays, OFFLINE banner appears immediately.
            harness.network.online.value = false
            runCurrent()
            val offlineContent = viewModel.content
            assertEquals("Zagreb", offlineContent.place.name)
            assertEquals(
                18,
                offlineContent.hero.conditions
                    ?.temperature
                    ?.degrees,
            )
            assertEquals(BannerKind.OFFLINE, offlineContent.bannerMessage?.kind)
            assertEquals(AgeUi(AgeUnit.JUST_NOW, 0), offlineContent.bannerMessage?.age)

            // Non-whole-minute retrieval ticks age on time at 14:01:30.
            pass(harness, Duration.ofMinutes(1))
            assertEquals(AgeUi(AgeUnit.MINUTES, 1), viewModel.content.bannerMessage?.age)

            // Reconnect while still fresh (< 15 min): banner clears and no unnecessary auto-refresh runs.
            harness.network.online.value = true
            runCurrent()
            assertNull(viewModel.content.bannerMessage)
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS + 100L)
            runCurrent()
            assertTrue(harness.repository.automaticRefreshCalls.isEmpty())
            assertTrue(harness.fake.refreshCalls.isEmpty())
        }

    @Test
    fun `reconnecting after tapping refresh while offline clears stale offline failure on fresh cache`() =
        runTest(main.dispatcher) {
            val harness =
                DashboardHarness(main.dispatcher, initialOnline = false) {
                    DomainResult.Failure(OfflineError)
                }
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()

            viewModel.refresh()
            runCurrent()
            assertEquals(BannerKind.OFFLINE, viewModel.content.bannerMessage?.kind)
            assertEquals("Zagreb", viewModel.content.place.name)

            harness.network.online.value = true
            runCurrent()
            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `reconnecting with stale cache debounces flapping networks, auto-refreshes once, and announces completion`() =
        runTest(main.dispatcher) {
            var refreshResponse: () -> DomainResult<Forecast, WeatherError> = {
                DomainResult.Success(forecast(retrievedAt = Instant.parse("2026-06-15T14:00:00Z")))
            }
            val harness =
                DashboardHarness(main.dispatcher, initialOnline = false) {
                    refreshResponse()
                }
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()

            // Make cached data stale (2 hours old) while offline.
            pass(harness, Duration.ofHours(2))
            assertEquals(BannerKind.OFFLINE, viewModel.content.bannerMessage?.kind)
            assertEquals(AgeUi(AgeUnit.HOURS, 2), viewModel.content.bannerMessage?.age)

            val updatedForecast = forecast(retrievedAt = harness.clock.instant())
            refreshResponse = {
                harness.fake.emitSnapshot(snapshot(updatedForecast))
                DomainResult.Success(updatedForecast)
            }

            viewModel.messages.test {
                // Flapping connectivity within the debounce window must NOT start a refresh storm.
                harness.network.online.value = true
                runCurrent()
                assertEquals(BannerKind.OUT_OF_DATE, viewModel.content.bannerMessage?.kind)
                advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS - 200L)
                runCurrent()
                assertTrue(harness.repository.automaticRefreshCalls.isEmpty())

                harness.network.online.value = false
                runCurrent()
                advanceTimeBy(500L)
                runCurrent()
                harness.network.online.value = true
                runCurrent()

                // Still waiting for the debounce window after the second online transition.
                advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS - 1L)
                runCurrent()
                assertTrue(harness.repository.automaticRefreshCalls.isEmpty())

                // Debounce elapses: exactly one automatic refresh runs and announces once.
                advanceTimeBy(1L)
                runCurrent()
                assertEquals(listOf(Zagreb), harness.repository.automaticRefreshCalls)
                assertEquals(WeatherMessage.ForecastUpdated, awaitItem())
                expectNoEvents()
            }
            assertNull(viewModel.content.bannerMessage)
            assertEquals(AgeUi(AgeUnit.JUST_NOW, 0), viewModel.content.staleness.age)
        }

    @Test
    fun `reconnecting respects 429 retry-after and 1-minute cooldown holds and refreshes once elapsed`() =
        runTest(main.dispatcher) {
            val responses =
                ArrayDeque<DomainResult<Forecast, WeatherError>>(
                    listOf(
                        DomainResult.Failure(WeatherError.RateLimited(retryAfter = Duration.ofMinutes(3))),
                        DomainResult.Failure(WeatherError.RateLimited(retryAfter = null)),
                    ),
                )
            lateinit var harness: DashboardHarness
            harness =
                DashboardHarness(main.dispatcher) {
                    if (responses.isNotEmpty()) {
                        responses.removeFirst()
                    } else {
                        val updated = forecast(retrievedAt = harness.clock.instant())
                        harness.fake.emitSnapshot(snapshot(updated))
                        DomainResult.Success(updated)
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()

            pass(harness, Duration.ofHours(2))

            // 1) Explicit refresh hits 429 with 3-minute Retry-After.
            viewModel.refresh()
            runCurrent()
            assertEquals(1, harness.fake.refreshCalls.size)

            // Disconnect + reconnect 1 minute later (still inside 3-min hold): must NOT auto-refresh.
            harness.network.online.value = false
            runCurrent()
            pass(harness, Duration.ofMinutes(1))
            harness.network.online.value = true
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()
            assertTrue(harness.repository.automaticRefreshCalls.isEmpty())

            // Advance past the 3-minute Retry-After hold and reconnect -> auto-refresh runs (hits 429 without Retry-After).
            harness.network.online.value = false
            runCurrent()
            pass(harness, Duration.ofMinutes(2))
            harness.network.online.value = true
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(1, harness.repository.automaticRefreshCalls.size)

            // Disconnect + reconnect 30 s later (inside 1-minute cooldown without Retry-After): blocked!
            harness.network.online.value = false
            runCurrent()
            pass(harness, Duration.ofSeconds(30))
            harness.network.online.value = true
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(1, harness.repository.automaticRefreshCalls.size)

            // After 1-minute cooldown elapses, reconnect triggers auto-refresh and succeeds.
            harness.network.online.value = false
            runCurrent()
            pass(harness, Duration.ofSeconds(31))
            harness.network.online.value = true
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()
            assertEquals(2, harness.repository.automaticRefreshCalls.size)
            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `reconnecting without cache recovers from offline error automatically`() =
        runTest(main.dispatcher) {
            lateinit var harness: DashboardHarness
            harness =
                DashboardHarness(main.dispatcher, initialOnline = false) {
                    val fetched = forecast(retrievedAt = harness.clock.instant())
                    harness.fake.emitSnapshot(snapshot(fetched))
                    DomainResult.Success(fetched)
                }
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(emptySnapshot(lastError = null))
            runCurrent()

            val error = viewModel.uiState.value as WeatherUiState.Error
            assertTrue(error.isOffline)

            harness.network.online.value = true
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()

            assertEquals(listOf(Zagreb), harness.repository.automaticRefreshCalls)
            assertEquals("Zagreb", viewModel.content.place.name)
            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `expired coverage triggers stale banner even before 60 minutes and hides past hours`() =
        runTest(main.dispatcher) {
            val harness = DashboardHarness(main.dispatcher)
            val viewModel = harness.viewModel()
            observe(viewModel)

            // Retrieved 10 minutes ago, but hourly coverage ended 2 hours before retrievedAt (no current hour).
            val tenMinutesAgo = Retrieved.minus(Duration.ofMinutes(10))
            val expiredForecast = forecast(retrievedAt = tenMinutesAgo, hours = 0, days = 0)
            harness.fake.emitSnapshot(snapshot(expiredForecast))
            runCurrent()

            val content = viewModel.content
            assertNull(content.hero.conditions)
            assertTrue(content.hourly.hours.isEmpty())
            assertTrue(content.daily.days.isEmpty())
            assertEquals(StalenessLevel.FORECAST_STALE, content.staleness.level)
            assertEquals(BannerKind.OUT_OF_DATE, content.bannerMessage?.kind)
        }

    @Test
    fun `racing refresh completion against a place change never leaks previous places data, error or announcement`() =
        runTest(main.dispatcher) {
            val gate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            val harness =
                DashboardHarness(main.dispatcher) { requested: Place ->
                    if (requested == Zagreb) gate.await() else DomainResult.Success(forecast(place = requested))
                }
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(place = Zagreb)))
            runCurrent()

            viewModel.messages.test {
                viewModel.refresh()
                runCurrent()
                assertTrue(viewModel.content.isRefreshing)

                // User switches to Kathmandu while Zagreb's refresh is still in flight.
                viewModel.selectPlace(Kathmandu)
                runCurrent()

                // Zagreb's refresh finishes late with a failure and a late snapshot emission.
                gate.complete(DomainResult.Failure(ServerFailure))
                harness.fake.emitSnapshot(snapshot(forecast(place = Zagreb), lastError = ServerFailure))
                runCurrent()

                assertEquals(WeatherUiState.Loading(Kathmandu.toUi()), viewModel.uiState.value)

                harness.fake.emitSnapshot(snapshot(forecast(place = Kathmandu)))
                runCurrent()
                val content = viewModel.content
                assertEquals("Kathmandu", content.place.name)
                assertFalse(content.isRefreshing)
                assertNull(content.bannerMessage)
                expectNoEvents()
            }
        }

    @Test
    fun `background repository stale refresh completion announces forecast updated once`() =
        runTest(main.dispatcher) {
            val harness = DashboardHarness(main.dispatcher)
            val viewModel = harness.viewModel()
            observe(viewModel)

            viewModel.messages.test {
                val old = forecast(retrievedAt = Retrieved)
                harness.fake.emitSnapshot(snapshot(old, isRefreshing = true))
                runCurrent()
                expectNoEvents()

                pass(harness, Duration.ofMinutes(2))
                val fresh = forecast(retrievedAt = harness.clock.instant())
                // Repository publishes cached write before settling isRefreshing -> false.
                harness.fake.emitSnapshot(snapshot(fresh, isRefreshing = true))
                runCurrent()
                expectNoEvents()

                harness.fake.emitSnapshot(snapshot(fresh, isRefreshing = false))
                runCurrent()
                assertEquals(WeatherMessage.ForecastUpdated, awaitItem())

                // Subsequent minute ticks never re-announce.
                pass(harness, Duration.ofMinutes(5))
                expectNoEvents()
            }
        }
}
