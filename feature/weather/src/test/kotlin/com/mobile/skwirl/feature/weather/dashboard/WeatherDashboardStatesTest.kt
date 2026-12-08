package com.mobile.skwirl.feature.weather.dashboard

import app.cash.turbine.test
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant

private val Offline = WeatherError.Network(NetworkFailureKind.OFFLINE)

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherDashboardStatesTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val harness = DashboardHarness(main.dispatcher)

    @Test
    fun `loads, then shows content`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()

            viewModel.uiState.test {
                assertEquals(WeatherUiState.Loading(place = null), awaitItem())
                assertEquals(WeatherUiState.Loading(Zagreb.toUi()), awaitItem())

                harness.fake.emitSnapshot(snapshot(forecast()))

                val content = awaitItem() as WeatherUiState.Content
                assertEquals("Zagreb", content.place.name)
                assertEquals(
                    18,
                    content.hero.conditions
                        ?.temperature
                        ?.degrees,
                )
                assertEquals(
                    "18°C",
                    content.hero.conditions
                        ?.temperature
                        ?.text,
                )
                assertEquals(false, content.isRefreshing)
                assertEquals(StalenessLevel.NONE, content.staleness.level)
                assertNull(content.bannerMessage)
                assertEquals("Open-Meteo", content.attribution.sourceName)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `no default place shows the welcome state`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel(defaultPlace = { null })
            observe(viewModel)

            assertEquals(WeatherUiState.NoPlace, viewModel.uiState.value)
            viewModel.refresh()
            runCurrent()
            assertTrue(harness.fake.refreshCalls.isEmpty())
        }

    @Test
    fun `offline without a cache is a typed error, and retry asks again`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)

            harness.fake.emitSnapshot(emptySnapshot(lastError = Offline))
            runCurrent()

            val error = viewModel.uiState.value as WeatherUiState.Error
            assertEquals(Offline, error.error)
            assertTrue(error.isOffline)

            viewModel.retry()
            runCurrent()
            assertEquals(listOf(Zagreb), harness.fake.refreshCalls)
        }

    @Test
    fun `an idle empty snapshot without a reason is an error, not endless loading`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)

            harness.fake.emitSnapshot(emptySnapshot())
            runCurrent()

            assertEquals(WeatherError.Unknown(), (viewModel.uiState.value as WeatherUiState.Error).error)
        }

    @Test
    fun `current block turns stale at exactly fifteen minutes while it is shown`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()

            pass(harness, Duration.ofMinutes(15).minusSeconds(1))
            assertEquals(StalenessLevel.NONE, viewModel.content.staleness.level)
            assertNull(viewModel.content.bannerMessage)

            pass(harness, Duration.ofSeconds(1))
            assertEquals(StalenessLevel.CURRENT_STALE, viewModel.content.staleness.level)
            assertEquals(AgeUi(AgeUnit.MINUTES, 15), viewModel.content.staleness.age)
            assertEquals(BannerKind.OUT_OF_DATE, viewModel.content.bannerMessage?.kind)

            pass(harness, Duration.ofMinutes(1))
            assertEquals(AgeUi(AgeUnit.MINUTES, 16), viewModel.content.bannerMessage?.age)
        }

    @Test
    fun `without a current block the forecast turns stale at exactly sixty minutes`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(current = null)))
            runCurrent()

            pass(harness, Duration.ofMinutes(60).minusSeconds(1))
            assertEquals(StalenessLevel.NONE, viewModel.content.staleness.level)

            pass(harness, Duration.ofSeconds(1))
            assertEquals(StalenessLevel.FORECAST_STALE, viewModel.content.staleness.level)
            assertEquals(AgeUi(AgeUnit.HOURS, 1), viewModel.content.staleness.age)
            assertEquals(BannerKind.OUT_OF_DATE, viewModel.content.bannerMessage?.kind)
        }

    @Test
    fun `an expiry between two minute ticks is not late`() =
        runTest(main.dispatcher) {
            val retrieved = Retrieved.plusSeconds(30)
            harness.clock.setInstant(retrieved)
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(retrievedAt = retrieved)))
            runCurrent()

            pass(harness, Duration.ofMinutes(15))

            assertEquals(StalenessLevel.CURRENT_STALE, viewModel.content.staleness.level)
        }

    @Test
    fun `once the current block is an hour old the current hour stands in for it`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()

            pass(harness, Duration.ofMinutes(59))
            assertEquals(
                "14:00",
                viewModel.content.hero.conditions
                    ?.validAt
                    ?.time,
            )
            assertEquals(StalenessLevel.CURRENT_STALE, viewModel.content.staleness.level)

            pass(harness, Duration.ofMinutes(1))
            val conditions = viewModel.content.hero.conditions
            assertEquals("15:00", conditions?.validAt?.time)
            assertEquals(20, conditions?.temperature?.degrees)
            // The old block's values are not carried forward.
            assertNull(conditions?.feelsLike)
            assertNull(viewModel.content.details.humidity)
            assertEquals("15:00", viewModel.content.hero.localTime.time)
        }

    @Test
    fun `the banner follows the rule of what is displayed across an hour change`() =
        runTest(main.dispatcher) {
            val retrieved = Retrieved.plus(Duration.ofMinutes(30)) // 14:30
            harness.clock.setInstant(retrieved)
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast(retrievedAt = retrieved)))
            runCurrent()

            pass(harness, Duration.ofMinutes(15))
            assertEquals(BannerKind.OUT_OF_DATE, viewModel.content.bannerMessage?.kind)

            // From 15:00 the hero is the hourly series, which is good for an hour.
            pass(harness, Duration.ofMinutes(15))
            assertNull(viewModel.content.bannerMessage)

            pass(harness, Duration.ofMinutes(30))
            assertEquals(BannerKind.OUT_OF_DATE, viewModel.content.bannerMessage?.kind)
        }

    @Test
    fun `after the clock is set back an hour a later current block is not shown`() =
        runTest(main.dispatcher) {
            // Zagreb is UTC+2: retrieved 09:50, current block valid 11:00, clock at 11:10.
            val retrieved = Instant.parse("2026-06-15T07:50:00Z")
            val base = forecast(retrievedAt = retrieved, current = currentBlock(Instant.parse("2026-06-15T09:00:00Z")))
            val hourly =
                base.hourly.map {
                    if (it.time == Instant.parse("2026-06-15T08:00:00Z")) hourlyEntry(it.time, temperature = 15.0) else it
                }
            harness.clock.setInstant(Instant.parse("2026-06-15T09:10:00Z"))
            val viewModel = harness.viewModel()
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(base.copy(hourly = hourly)))
            runCurrent()
            assertEquals(
                18,
                viewModel.content.hero.conditions
                    ?.temperature
                    ?.degrees,
            )
            assertEquals(
                "11:00",
                viewModel.content.hero.conditions
                    ?.validAt
                    ?.time,
            )

            harness.clock.setInstant(Instant.parse("2026-06-15T08:09:00Z"))
            pass(harness, Duration.ofMinutes(1))

            val conditions = viewModel.content.hero.conditions
            assertEquals(15, conditions?.temperature?.degrees)
            assertEquals("10:00", conditions?.validAt?.time)
            assertNull(conditions?.feelsLike)
            // 20 minutes old: past the current block's threshold, within the one for the hourly series on screen.
            assertEquals(AgeUi(AgeUnit.MINUTES, 20), viewModel.content.staleness.age)
            assertEquals(StalenessLevel.NONE, viewModel.content.staleness.level)
            assertNull(viewModel.content.bannerMessage)

            pass(harness, Duration.ofMinutes(40))
            assertEquals(StalenessLevel.FORECAST_STALE, viewModel.content.staleness.level)
        }

    @Test
    fun `beyond coverage nothing is presented as current`() =
        runTest(main.dispatcher) {
            harness.clock.setInstant(Retrieved.plus(Duration.ofHours(30)))
            val viewModel = harness.viewModel()
            observe(viewModel)

            harness.fake.emitSnapshot(snapshot(forecast(hours = 24, days = 3)))
            runCurrent()

            val content = viewModel.content
            assertNull(content.hero.conditions)
            assertNull(content.details.humidity)
            assertNull(content.details.visibility)
            assertTrue(content.hourly.hours.isEmpty())
            assertEquals(
                "13:00",
                content.hourly.forecastEndsAt?.time,
            )
            assertEquals(2, content.daily.days.size)
            assertTrue(
                content.daily.days
                    .first()
                    .isToday,
            )
            assertNull(
                content.daily.days
                    .first()
                    .currentMarker,
            )
            assertEquals(StalenessLevel.FORECAST_STALE, content.staleness.level)
        }

    @Test
    fun `presentation models are built on the presentation dispatcher`() =
        runTest(main.dispatcher) {
            val elsewhere = TestCoroutineScheduler()
            val viewModel = harness.viewModel(presentationDispatcher = StandardTestDispatcher(elsewhere))
            observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()

            assertEquals(WeatherUiState.Loading(place = null), viewModel.uiState.value)

            // Connectivity bookkeeping hops to main and back, so let both schedulers take turns until idle.
            repeat(3) {
                elsewhere.runCurrent()
                runCurrent()
            }
            assertTrue(viewModel.uiState.value is WeatherUiState.Content)
        }

    @Test
    fun `stops observing five seconds after the screen stops collecting`() =
        runTest(main.dispatcher) {
            val viewModel = harness.viewModel()
            val screen = observe(viewModel)
            harness.fake.emitSnapshot(snapshot(forecast()))
            runCurrent()
            assertEquals(1, harness.repository.observers)

            screen.cancel()
            pass(harness, Duration.ofSeconds(4))
            assertEquals(1, harness.repository.observers)

            pass(harness, Duration.ofSeconds(2))
            assertEquals(0, harness.repository.observers)

            // Collecting again keeps the old content instead of flashing a loading state.
            viewModel.uiState.test {
                assertTrue(awaitItem() is WeatherUiState.Content)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
