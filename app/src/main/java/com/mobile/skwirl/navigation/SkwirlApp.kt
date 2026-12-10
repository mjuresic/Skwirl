package com.mobile.skwirl.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPredictivePopTransitionSpec
import androidx.window.core.layout.WindowSizeClass
import com.mobile.skwirl.BuildConfig
import com.mobile.skwirl.core.data.journey.JourneyPresets
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlMotion
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.feature.journey.JourneyScreen
import com.mobile.skwirl.feature.weather.WeatherPlacesHost
import com.mobile.skwirl.feature.weather.search.ui.PlaceSearchScreen
import com.mobile.skwirl.feature.weather.search.ui.SearchTransition
import com.mobile.skwirl.feature.weather.settings.SettingsScreen

/**
 * The app shell (ADR-0010): adaptive navigation around the current destination's back stack.
 *
 * @param entryProvider maps each key to its screen; `null` uses the app's features ([skwirlEntryProvider]). Tests replace
 *   it.
 */
@Composable
fun SkwirlApp(
    destinations: List<TopLevelDestination>,
    modifier: Modifier = Modifier,
    navigationState: SkwirlNavigationState = rememberSkwirlNavigationState(destinations),
    entryProvider: ((NavKey) -> NavEntry<NavKey>)? = null,
) {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val suiteType = navigationSuiteType(windowSizeClass, destinations.size, largeFont = isLargeFont())
    NavigationSuiteScaffold(
        modifier = modifier,
        navigationSuiteType = suiteType,
        navigationItems = {
            // Skipped for None: nothing would show the items, and they must not reach the semantics tree.
            if (suiteType != NavigationSuiteType.None) {
                destinations.forEach { destination ->
                    DestinationItem(
                        destination = destination,
                        selected = destination == navigationState.selected,
                        suiteType = suiteType,
                        onClick = { navigationState.select(destination) },
                    )
                }
            }
        },
    ) {
        SkwirlNavDisplay(navigationState, entryProvider)
    }
}

/**
 * Bottom bar on compact width, rail from medium width up, whatever the height (docs/design/SCREENS.md §0). At large
 * font the rail is the expanded one, because the collapsed rail breaks labels mid-word. With a single destination there
 * is nothing to switch between, so there is no navigation at all.
 */
internal fun navigationSuiteType(
    windowSizeClass: WindowSizeClass,
    destinationCount: Int,
    largeFont: Boolean,
): NavigationSuiteType =
    when {
        destinationCount < 2 -> {
            NavigationSuiteType.None
        }

        !windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> {
            NavigationSuiteType.ShortNavigationBarCompact
        }

        largeFont -> {
            NavigationSuiteType.WideNavigationRailExpanded
        }

        else -> {
            NavigationSuiteType.WideNavigationRailCollapsed
        }
    }

@Composable
private fun DestinationItem(
    destination: TopLevelDestination,
    selected: Boolean,
    suiteType: NavigationSuiteType,
    onClick: () -> Unit,
) {
    // The focus ring is drawn outside the control; the bar and rail would clip it without this much room around it.
    val focusRingSpace = SkwirlTheme.sizes.focusRingOffset + SkwirlTheme.sizes.focusRingWidth
    NavigationSuiteItem(
        selected = selected,
        onClick = onClick,
        // Decorative: the label next to it is always shown and names the destination.
        icon = {
            Icon(
                painter = painterResource(if (selected) destination.selectedIcon else destination.icon),
                contentDescription = null,
            )
        },
        label = { Text(stringResource(destination.label)) },
        navigationSuiteType = suiteType,
        modifier = Modifier.padding(focusRingSpace).skwirlFocusRing(SkwirlTheme.colorScheme.primary),
    )
}

/**
 * The current stack's top screen. Wrapped in a [SharedTransitionLayout] so that screens can share elements across a
 * navigation (Weather's place selector grows into the search field).
 */
@Composable
private fun SkwirlNavDisplay(
    navigationState: SkwirlNavigationState,
    entryProvider: ((NavKey) -> NavEntry<NavKey>)?,
) {
    val motion = SkwirlTheme.motion
    val crossfade: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
        fadeIn(motion.standard()) togetherWith fadeOut(motion.standard())
    }
    val predictivePop = defaultPredictivePopTransitionSpec<NavKey>()
    SharedTransitionLayout {
        val entries = entryProvider ?: skwirlEntryProvider(navigationState, sharedTransitionScope = this)
        NavDisplay(
            entries = navigationState.rememberVisibleEntries(entries),
            onBack = navigationState::back,
            sharedTransitionScope = this,
            transitionSpec = crossfade,
            popTransitionSpec = crossfade,
            // Reduced motion drops the scale that the default predictive back animation adds (TOKENS.md §8).
            predictivePopTransitionSpec = { edge -> if (motion.reduced) crossfade() else predictivePop(edge) },
        )
    }
}

/** The app's features by key. */
@Composable
private fun skwirlEntryProvider(
    navigationState: SkwirlNavigationState,
    sharedTransitionScope: SharedTransitionScope,
): (NavKey) -> NavEntry<NavKey> {
    val search = rememberWeatherSearchNavigation(navigationState)
    val motion = SkwirlTheme.motion
    return remember(search, sharedTransitionScope, motion) {
        entryProvider {
            entry<WeatherKey> {
                WeatherPlacesHost(
                    onSearch = search::openSearch,
                    searchTransition = SearchTransition(sharedTransitionScope, LocalNavAnimatedContentScope.current),
                    onSettings = { navigationState.navigate(SettingsKey) },
                )
            }
            entry<SettingsKey>(metadata = fullScreenMotion(motion)) {
                SettingsScreen(
                    versionName = BuildConfig.VERSION_NAME,
                    onBack = { navigationState.close(SettingsKey) },
                )
            }
            entry<PlaceSearchKey>(metadata = fullScreenMotion(motion)) {
                PlaceSearchScreen(
                    onSelectPlace = { search.closeSearch() },
                    onBack = search::closeSearch,
                    transition = SearchTransition(sharedTransitionScope, LocalNavAnimatedContentScope.current),
                )
            }
            entry<JourneyKey> {
                JourneyScreen(
                    krkToZagreb = JourneyPresets::krkToZagreb,
                    onSettings = { navigationState.navigate(JourneySettingsKey) },
                )
            }
            entry<JourneySettingsKey>(metadata = fullScreenMotion(motion)) {
                SettingsScreen(
                    versionName = BuildConfig.VERSION_NAME,
                    onBack = { navigationState.close(JourneySettingsKey) },
                )
            }
        }
    }
}

/**
 * Search and Settings come in over `motionEnter` and leave over `motionExit` (TOKENS.md §8), so the place selector's
 * transform into the search field has the whole transition to run. Instant under reduced motion.
 */
private fun fullScreenMotion(motion: SkwirlMotion): Map<String, Any> =
    NavDisplay.transitionSpec { fadeIn(motion.enter()) togetherWith fadeOut(motion.exit()) } +
        NavDisplay.popTransitionSpec { fadeIn(motion.enter()) togetherWith fadeOut(motion.exit()) }
