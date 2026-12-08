package com.mobile.skwirl.feature.weather.dashboard

import app.cash.turbine.test
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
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
    fun `reconnecting delegates 429 holds to repository without error spam and refreshes once elapsed`() =
        runTest(main.dispatcher) {
            var holdUntil: Instant? = null
            var networkFetches = 0
            lateinit var harness: DashboardHarness
            harness =
                DashboardHarness(main.dispatcher) {
                    val now = harness.clock.instant()
                    val activeHold = holdUntil
                    when {
                        activeHold != null && now.isBefore(activeHold) -> {
                            DomainResult.Failure(WeatherError.RateLimited(retryAfter = Duration.between(now, activeHold)))
                        }

                        ++networkFetches == 1 -> {
                            holdUntil = now.plus(Duration.ofMinutes(3))
                            DomainResult.Failure(WeatherError.RateLimited(retryAfter = Duration.ofMinutes(3)))
                        }

                        networkFetches == 2 -> {
                            holdUntil = now.plus(Duration.ofMinutes(1))
                            DomainResult.Failure(WeatherError.RateLimited(retryAfter = null))
                        }

                        else -> {
                            holdUntil = null
                            val updated = forecast(retrievedAt = now)
                            harness.fake.emitSnapshot(snapshot(updated))
                            DomainResult.Success(updated)
                        }
                    }
                }
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()
            pass(harness, Duration.ofHours(2))

            viewModel.messages.test {
                viewModel.refresh()
                runCurrent()
                assertEquals(1, networkFetches)
                assertEquals(WeatherMessage.RefreshFailed(WeatherError.RateLimited(Duration.ofMinutes(3))), awaitItem())

                // Inside 3-minute hold: repository holds quietly, keeping OUT_OF_DATE with zero error spam.
                reconnectAfter(harness, Duration.ofMinutes(1))
                assertEquals(1, networkFetches)
                assertEquals(BannerKind.OUT_OF_DATE, viewModel.content.bannerMessage?.kind)
                expectNoEvents()

                // Past 3-minute hold -> hits 429 without Retry-After (1-minute cooldown).
                reconnectAfter(harness, Duration.ofMinutes(2))
                assertEquals(2, networkFetches)
                assertEquals(BannerKind.OUT_OF_DATE, viewModel.content.bannerMessage?.kind)
                expectNoEvents()

                // Inside 1-minute cooldown -> still held.
                reconnectAfter(harness, Duration.ofSeconds(30))
                assertEquals(2, networkFetches)
                expectNoEvents()

                // Cooldown elapsed -> succeeds and clears banner.
                reconnectAfter(harness, Duration.ofSeconds(31))
                assertEquals(3, networkFetches)
                assertEquals(WeatherMessage.ForecastUpdated, awaitItem())
                expectNoEvents()
            }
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

    @Test
    fun `in-flight refresh failing offline after reconnect triggers one automatic follow-up refresh`() =
        runTest(main.dispatcher) {
            val inFlightGate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            var calls = 0
            lateinit var harness: DashboardHarness
            harness =
                DashboardHarness(main.dispatcher, initialOnline = false) {
                    calls++
                    if (calls == 1) {
                        inFlightGate.await()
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

            // Start an explicit refresh while offline that stays in flight across reconnect + debounce.
            viewModel.refresh()
            runCurrent()
            assertEquals(1, calls)

            harness.network.online.value = true
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()
            // Still in flight, so no duplicate refresh has started yet.
            assertTrue(harness.repository.automaticRefreshCalls.isEmpty())

            // In-flight refresh settles with OfflineError -> pending reconnect now triggers one automatic refresh.
            viewModel.messages.test {
                inFlightGate.complete(DomainResult.Failure(OfflineError))
                runCurrent()
                assertEquals(listOf(Zagreb), harness.repository.automaticRefreshCalls)
                assertEquals(WeatherMessage.RefreshFailed(OfflineError), awaitItem())
                assertEquals(WeatherMessage.ForecastUpdated, awaitItem())
                expectNoEvents()
            }
            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `pending reconnect is discarded if connectivity drops offline again before in-flight refresh settles`() =
        runTest(main.dispatcher) {
            val inFlightGate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            val harness =
                DashboardHarness(main.dispatcher, initialOnline = false) {
                    inFlightGate.await()
                }
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()
            pass(harness, Duration.ofHours(2))

            viewModel.refresh()
            runCurrent()
            harness.network.online.value = true
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()

            // Lose connectivity again before the in-flight refresh settles.
            harness.network.online.value = false
            runCurrent()
            inFlightGate.complete(DomainResult.Failure(OfflineError))
            runCurrent()

            assertTrue(harness.repository.automaticRefreshCalls.isEmpty())
            assertEquals(BannerKind.OFFLINE, viewModel.content.bannerMessage?.kind)
        }

    @Test
    fun `offline then online queued while main is paused drops obsolete pending reconnect until new debounce`() =
        runTest(main.dispatcher) {
            val presentationScheduler = TestCoroutineScheduler()
            val inFlightGate = CompletableDeferred<DomainResult<Forecast, WeatherError>>()
            var calls = 0
            lateinit var harness: DashboardHarness
            harness =
                DashboardHarness(main.dispatcher, initialOnline = false) {
                    if (++calls == 1) {
                        inFlightGate.await()
                    } else {
                        val updated = forecast(retrievedAt = harness.clock.instant())
                        harness.fake.emitSnapshot(snapshot(updated))
                        DomainResult.Success(updated)
                    }
                }
            val viewModel = harness.viewModel(presentationDispatcher = StandardTestDispatcher(presentationScheduler))
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            presentationScheduler.runCurrent()
            runCurrent()
            harness.clock.advanceBy(Duration.ofHours(2))

            // Busy explicit refresh stays in flight across the first reconnect + debounce.
            viewModel.refresh()
            runCurrent()
            harness.network.online.value = true
            presentationScheduler.advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            presentationScheduler.runCurrent()
            runCurrent()
            assertTrue(harness.repository.automaticRefreshCalls.isEmpty())

            // Deliver offline -> online on presentationDispatcher while Main is paused, then fail the busy refresh.
            harness.network.online.value = false
            presentationScheduler.runCurrent()
            harness.network.online.value = true
            presentationScheduler.runCurrent()
            inFlightGate.complete(DomainResult.Failure(OfflineError))
            runCurrent()
            presentationScheduler.runCurrent()
            runCurrent()
            assertTrue(harness.repository.automaticRefreshCalls.isEmpty())

            // Still no automatic refresh just before the new debounce elapses; exactly one once it expires.
            presentationScheduler.advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS - 1L)
            presentationScheduler.runCurrent()
            runCurrent()
            assertTrue(harness.repository.automaticRefreshCalls.isEmpty())
            presentationScheduler.advanceTimeBy(1L)
            presentationScheduler.runCurrent()
            runCurrent()
            presentationScheduler.runCurrent()
            runCurrent()
            assertEquals(listOf(Zagreb), harness.repository.automaticRefreshCalls)
            assertNull(viewModel.content.bannerMessage)
        }

    @Test
    fun `re-observing a stored 429 does not restart the hold from observation time`() =
        runTest(main.dispatcher) {
            val sixtySeconds = Duration.ofSeconds(60)
            var holdUntil: Instant? = null
            lateinit var harness: DashboardHarness
            harness =
                DashboardHarness(main.dispatcher) {
                    val now = harness.clock.instant()
                    val activeHold = holdUntil
                    when {
                        activeHold == null -> {
                            holdUntil = now.plus(sixtySeconds)
                            val error = WeatherError.RateLimited(retryAfter = sixtySeconds)
                            harness.fake.emitSnapshot(snapshot(forecast(), lastError = error))
                            DomainResult.Failure(error)
                        }

                        now.isBefore(activeHold) -> {
                            DomainResult.Failure(WeatherError.RateLimited(retryAfter = Duration.between(now, activeHold)))
                        }

                        else -> {
                            val updated = forecast(retrievedAt = now)
                            harness.fake.emitSnapshot(snapshot(updated))
                            DomainResult.Success(updated)
                        }
                    }
                }
            val viewModel = harness.viewModel()
            val firstVisit = observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()
            pass(harness, Duration.ofHours(2))

            // Hit 429 with Retry-After 60 s at t = 0 (relative to hold start).
            viewModel.refresh()
            runCurrent()

            // Leave screen for 50 s (> WhileSubscribed timeout), then return and re-observe the stored 429 snapshot.
            firstVisit.cancel()
            pass(harness, Duration.ofSeconds(50))
            observe(viewModel)
            runCurrent()

            // Disconnect and reconnect at t = 65 s (5 s past original 60 s Retry-After, well before 50 + 60 = 110 s).
            harness.network.online.value = false
            runCurrent()
            pass(harness, Duration.ofSeconds(15))
            harness.network.online.value = true
            advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
            runCurrent()

            assertEquals(listOf(Zagreb), harness.repository.automaticRefreshCalls)
            assertNull(viewModel.content.bannerMessage)
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.reconnectAfter(
    harness: DashboardHarness,
    elapsed: Duration,
) {
    harness.network.online.value = false
    runCurrent()
    pass(harness, elapsed)
    harness.network.online.value = true
    advanceTimeBy(WeatherDashboardViewModel.RECONNECT_DEBOUNCE_MILLIS)
    runCurrent()
}
