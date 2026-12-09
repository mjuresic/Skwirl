package com.mobile.skwirl.feature.weather.dashboard.ui

import android.app.Application
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.feature.weather.WeatherHomeScreen
import com.mobile.skwirl.feature.weather.dashboard.BannerKind
import com.mobile.skwirl.feature.weather.dashboard.DailyUi
import com.mobile.skwirl.feature.weather.dashboard.DashboardHarness
import com.mobile.skwirl.feature.weather.dashboard.HourlyUi
import com.mobile.skwirl.feature.weather.dashboard.PrecipitationSummaryUi
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.dashboard.forecast
import com.mobile.skwirl.feature.weather.dashboard.snapshot
import com.mobile.skwirl.feature.weather.search.PlaceSearchContent
import com.mobile.skwirl.feature.weather.search.PlaceSearchUiState
import com.mobile.skwirl.feature.weather.search.Split
import com.mobile.skwirl.feature.weather.search.toSearchItems
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearch
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearchActions
import com.mobile.skwirl.feature.weather.search.ui.SEARCH_OFFLINE_LINE_TAG
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration

private val isPoliteLiveRegion = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

/**
 * UI tests for W-014 hardening: offline/stale/expired states, tomorrow precipitation & spoken hours, busy banner labels,
 * focus & scroll preservation during refresh, focused-banner dismissal moving focus to hero, and search offline line.
 */
@RunWith(RobolectricTestRunner::class)
class DashboardOfflineAndFocusUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun offlineAndFailedBannersShowRefreshingLabelWhenBusy() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.offline.copy(isRefreshing = true))
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(state = state, onRefresh = {}, onRetry = {}, onSearch = {})
            }
        }

        rule.onNodeWithText("Offline").assert(isPoliteLiveRegion)
        rule.onAllNodesWithText("Refreshing…").assertCountEquals(1)
        rule.onNode(hasText("Refreshing…") and hasClickAction()).assertIsNotEnabled()

        state =
            DashboardSamples.stale.copy(
                isRefreshing = true,
                bannerMessage = DashboardSamples.stale.bannerMessage?.copy(kind = BannerKind.REFRESH_FAILED),
            )
        rule.waitForIdle()
        rule.onNodeWithText("Couldn’t refresh").assert(isPoliteLiveRegion)
        rule.onAllNodesWithText("Refreshing…").assertCountEquals(1)
        rule.onNode(hasText("Refreshing…") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun expiredCoverageHidesToggleAndStatesEndedHourlyAndEmptyDailyClearly() {
        val expired =
            DashboardSamples.expiredCoverage.copy(
                daily = DailyUi(days = emptyList(), scale = null),
            )
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(state = expired, onRefresh = {}, onRetry = {}, onSearch = {})
            }
        }

        rule.onNodeWithText("No forecast for the current time", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("View as list").assertDoesNotExist()
        rule.onNodeWithText("View as chart").assertDoesNotExist()
        rule.onNodeWithTag(HOURLY_CHART_TAG).assertDoesNotExist()
        rule.onNodeWithTag(HOURLY_LIST_TAG).assertDoesNotExist()
        rule.onNodeWithText("No hourly forecast available. Saved forecast ended 6 Dec, 13:00.").assertExists()
        rule.onNodeWithText("No daily forecast available.").performScrollTo().assertExists()
    }

    @Test
    fun tomorrowPeakPrecipitationSummaryAndTomorrowSpokenHoursIncludeTomorrow() {
        val hours = DashboardSamples.content.hourly.hours
        // Index 17 is 07:00 on the next local day (after index 10 = 00:00 tomorrow).
        val tomorrowMorning = hours[17]
        assertTrue(tomorrowMorning.isTomorrow)
        val tomorrowPeakContent =
            DashboardSamples.content.copy(
                hourly =
                    HourlyUi(
                        hours = hours,
                        precipitationSummary =
                            PrecipitationSummaryUi.Peak(
                                probability = requireNotNull(hours[3].precipitationProbability),
                                hour = tomorrowMorning,
                            ),
                        forecastEndsAt = null,
                    ),
            )
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(state = tomorrowPeakContent, onRefresh = {}, onRetry = {}, onSearch = {})
            }
        }

        rule.onNodeWithText("Highest chance of precipitation: 60% at 07:00 tomorrow.").assertExists()
        rule
            .onNode(
                hasContentDescription("Tomorrow 07:00, mainly clear, 11 degrees Celsius, 0 percent chance of precipitation."),
                useUnmergedTree = false,
            ).assertExists()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun focusAndScrollPositionArePreservedAcrossRefreshAndAppearingBannerDoesNotStealFocus() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.content)
        val scrollState = ScrollState(0)
        lateinit var inputMode: InputModeManager
        rule.setContent {
            inputMode = LocalInputModeManager.current
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(
                    state = state,
                    onRefresh = {},
                    onRetry = {},
                    onSearch = {},
                    scrollState = scrollState,
                )
            }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }

        val toggle = rule.onNodeWithText("View as list")
        toggle.performScrollTo()
        val scrollBefore = scrollState.value
        toggle.performSemanticsAction(SemanticsActions.RequestFocus)
        toggle.assertIsFocused()

        // Start refresh -> focus and scroll stay on toggle.
        state = DashboardSamples.content.copy(isRefreshing = true)
        rule.waitForIdle()
        toggle.assertIsFocused()
        assertEquals(scrollBefore, scrollState.value)

        // Refresh completes with updated content -> focus and scroll stay on toggle.
        state = DashboardSamples.content.copy(isRefreshing = false)
        rule.waitForIdle()
        toggle.assertIsFocused()
        assertEquals(scrollBefore, scrollState.value)

        // Banner appears (going offline) -> must NOT steal focus from toggle.
        state = DashboardSamples.offline
        rule.waitForIdle()
        toggle.assertIsFocused()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun disappearingFocusedBannerMovesFocusToHero() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.stale)
        lateinit var inputMode: InputModeManager
        rule.setContent {
            inputMode = LocalInputModeManager.current
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(state = state, onRefresh = { state = DashboardSamples.refreshing }, onRetry = {}, onSearch = {})
            }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }

        val bannerRefresh = rule.onNode(hasText("Refresh") and hasClickAction())
        bannerRefresh.performSemanticsAction(SemanticsActions.RequestFocus)
        bannerRefresh.assertIsFocused()

        // Activate Refresh via keyboard/accessibility (stays in Keyboard mode) -> banner stays busy, then disappears -> hero gets focus.
        bannerRefresh.performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        state = DashboardSamples.content
        rule.waitForIdle()

        val hero =
            rule.onNode(
                hasContentDescription(
                    "Forecast: 18 degrees Celsius, partly cloudy, feels like 16. High 19, low 11. Local time 14:20, Mon 7 Dec.",
                ),
            )
        hero.assertIsFocused()

        // Direct disappearance without refresh (e.g. offline -> online while fresh) also moves focus to hero.
        state = DashboardSamples.offline
        rule.waitForIdle()
        val offlineRefresh = rule.onNode(hasText("Refresh") and hasClickAction())
        offlineRefresh.performSemanticsAction(SemanticsActions.RequestFocus)
        offlineRefresh.assertIsFocused()

        state = DashboardSamples.content
        rule.waitForIdle()
        hero.assertIsFocused()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun movingFocusElsewhereDuringBannerRefreshKeepsFocusOnNewControlWhenBannerDisappears() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.stale)
        lateinit var inputMode: InputModeManager
        rule.setContent {
            inputMode = LocalInputModeManager.current
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(state = state, onRefresh = { state = DashboardSamples.refreshing }, onRetry = {}, onSearch = {})
            }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }

        val bannerRefresh = rule.onNode(hasText("Refresh") and hasClickAction())
        bannerRefresh.performSemanticsAction(SemanticsActions.RequestFocus)
        bannerRefresh.assertIsFocused()

        // Start refresh from the banner, then move focus to the hourly view toggle before refresh completes.
        bannerRefresh.performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        val toggle = rule.onNodeWithText("View as list")
        toggle.performScrollTo()
        toggle.performSemanticsAction(SemanticsActions.RequestFocus)
        toggle.assertIsFocused()

        // Refresh succeeds and removes the banner -> focus must stay on the hourly toggle, not jump to the hero.
        state = DashboardSamples.content
        rule.waitForIdle()
        toggle.assertIsFocused()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun movingFocusBeforeRefreshingArrivesKeepsFocusAcrossRefreshingAndCompletion() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.stale)
        lateinit var inputMode: InputModeManager
        rule.setContent {
            inputMode = LocalInputModeManager.current
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(state = state, onRefresh = {}, onRetry = {}, onSearch = {})
            }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }

        val bannerRefresh = rule.onNode(hasText("Refresh") and hasClickAction())
        bannerRefresh.performSemanticsAction(SemanticsActions.RequestFocus)
        bannerRefresh.assertIsFocused()

        // Activate banner refresh without delivering refreshing=true yet, then move focus to the hourly toggle.
        bannerRefresh.performSemanticsAction(SemanticsActions.OnClick)
        val toggle = rule.onNodeWithText("View as list")
        toggle.performScrollTo()
        toggle.performSemanticsAction(SemanticsActions.RequestFocus)
        toggle.assertIsFocused()

        // Delivering refreshing=true and then completion must keep focus on the hourly toggle.
        state = DashboardSamples.refreshing
        rule.waitForIdle()
        toggle.assertIsFocused()

        state = DashboardSamples.content
        rule.waitForIdle()
        toggle.assertIsFocused()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun movingFocusBeforeRefreshingArrivesKeepsFocusWhenCompletionArrivesDirectly() {
        var state by mutableStateOf<WeatherUiState>(DashboardSamples.stale)
        lateinit var inputMode: InputModeManager
        rule.setContent {
            inputMode = LocalInputModeManager.current
            SkwirlTheme(reduceMotion = true) {
                WeatherDashboard(state = state, onRefresh = {}, onRetry = {}, onSearch = {})
            }
        }
        rule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }

        val bannerRefresh = rule.onNode(hasText("Refresh") and hasClickAction())
        bannerRefresh.performSemanticsAction(SemanticsActions.RequestFocus)
        bannerRefresh.assertIsFocused()

        // Activate banner refresh, move focus to the hourly toggle before any refreshing frame, then complete directly.
        bannerRefresh.performSemanticsAction(SemanticsActions.OnClick)
        val toggle = rule.onNodeWithText("View as list")
        toggle.performScrollTo()
        toggle.performSemanticsAction(SemanticsActions.RequestFocus)
        toggle.assertIsFocused()

        state = DashboardSamples.content
        rule.waitForIdle()
        toggle.assertIsFocused()
    }

    @Test
    fun attributionWithoutAnInstalledBrowserShowsTheDashboardSnackbar() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)
        val harness = DashboardHarness(Dispatchers.Main.immediate)
        val viewModel = harness.viewModel()
        harness.fake.emitSnapshot(snapshot(forecast()))

        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                WeatherHomeScreen(onSearch = {}, viewModel = viewModel, welcomeLocation = {})
            }
        }

        rule
            .onNodeWithText("Weather data by Open-Meteo.com")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText("No app can open this link").assertExists()
    }

    @Test
    fun refreshCompletionAnnouncesPolitelyWhileIndefiniteUndoSnackbarIsShown() {
        lateinit var harness: DashboardHarness
        harness =
            DashboardHarness(Dispatchers.Main.immediate) {
                harness.clock.advanceBy(Duration.ofMinutes(2))
                val updated = forecast(retrievedAt = harness.clock.instant())
                harness.fake.emitSnapshot(snapshot(updated))
                DomainResult.Success(updated)
            }
        val viewModel = harness.viewModel()
        harness.fake.emitSnapshot(snapshot(forecast()))
        val snackbars = SnackbarHostState()
        lateinit var scope: CoroutineScope

        rule.setContent {
            scope = rememberCoroutineScope()
            SkwirlTheme(reduceMotion = true) {
                WeatherHomeScreen(
                    onSearch = {},
                    snackbars = snackbars,
                    viewModel = viewModel,
                    welcomeLocation = {},
                )
            }
        }
        rule.waitForIdle()

        // Show an indefinite Undo snackbar as removing a saved place does.
        rule.runOnIdle {
            scope.launch {
                snackbars.showSnackbar(
                    message = "Removed Split",
                    actionLabel = "Undo",
                    withDismissAction = true,
                    duration = SnackbarDuration.Indefinite,
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Removed Split").assertExists()

        // Completing a refresh must preserve the Undo snackbar AND still announce "Forecast updated" politely.
        rule.onNode(hasContentDescription("Refresh forecast") and hasClickAction()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Removed Split").assertExists()
        rule.onNode(hasContentDescription("Forecast updated") and isPoliteLiveRegion).assertExists()

        // Clears after the announcement window so it does not linger as an extra TalkBack stop.
        rule.mainClock.advanceTimeBy(6_000L)
        rule.waitForIdle()
        rule.onNode(hasContentDescription("Forecast updated") and isPoliteLiveRegion).assertDoesNotExist()
    }

    @Test
    fun refreshCompletionAnnouncesOnceAndDoesNotReannounceOnRecomposition() {
        lateinit var harness: DashboardHarness
        harness =
            DashboardHarness(Dispatchers.Main.immediate) {
                harness.clock.advanceBy(Duration.ofMinutes(2))
                val updated = forecast(retrievedAt = harness.clock.instant())
                harness.fake.emitSnapshot(snapshot(updated))
                DomainResult.Success(updated)
            }
        val viewModel = harness.viewModel()
        harness.fake.emitSnapshot(snapshot(forecast()))
        var recomposeTrigger by mutableIntStateOf(0)

        rule.setContent {
            @Suppress("UNUSED_VARIABLE")
            val tick = recomposeTrigger
            SkwirlTheme(reduceMotion = true) {
                WeatherHomeScreen(
                    onSearch = {},
                    viewModel = viewModel,
                    welcomeLocation = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Forecast updated").assertDoesNotExist()

        rule.onNode(hasContentDescription("Refresh forecast") and hasClickAction()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Forecast updated").assertExists()

        // After the snackbar auto-dismisses, recomposing does not re-announce "Forecast updated".
        rule.mainClock.advanceTimeBy(5_000L)
        rule.waitForIdle()
        rule.onNodeWithText("Forecast updated").assertDoesNotExist()

        recomposeTrigger++
        rule.waitForIdle()
        rule.onNodeWithText("Forecast updated").assertDoesNotExist()
    }

    @Test
    fun offlineStatesRemainReadableAt200PercentFont() {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                SkwirlTheme(darkTheme = true, reduceMotion = true) {
                    WeatherDashboard(state = DashboardSamples.offline, onRefresh = {}, onRetry = {}, onSearch = {})
                }
            }
        }

        rule.onNodeWithText("Offline").assertExists()
        rule.onNodeWithText("Showing forecast retrieved 2 h ago (12:10)").assertExists()
        rule.onNode(hasText("Refresh") and hasClickAction()).assertExists()
    }

    @Test
    fun searchShowsOfflineLineWhileKeepingSavedPlacesSelectable() {
        var selectedName: String? = null
        val savedItems = listOf(Split).toSearchItems()
        val state =
            PlaceSearchUiState(
                query = "",
                content = PlaceSearchContent.Idle,
                savedPlaces = savedItems,
                isOffline = true,
            )
        rule.setContent {
            SkwirlTheme(reduceMotion = true) {
                PlaceSearch(
                    state = state,
                    query = rememberTextFieldState(),
                    actions =
                        PlaceSearchActions(
                            onBack = {},
                            onSelect = { selectedName = it.name },
                            onRetry = {},
                            onClearRecents = {},
                        ),
                )
            }
        }

        rule.onNodeWithTag(SEARCH_OFFLINE_LINE_TAG).assert(isPoliteLiveRegion)
        rule.onNodeWithText("Offline", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Search needs a connection.", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Split", useUnmergedTree = true).performClick()
        assertEquals("Split", selectedName)
    }
}
