package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.sp
import com.mobile.skwirl.core.designsystem.component.WholeWordsAutoSize
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.benchmarkSelectorTag
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.search.ui.SearchTransition
import com.mobile.skwirl.feature.weather.search.ui.rememberSearchBarShared
import com.mobile.skwirl.feature.weather.search.ui.searchBarSharedBounds

/** Test tag of the pinned app bar. */
internal const val TOP_BAR_TAG = "dashboardTopBar"

/**
 * The app bar, pinned over the scrolling page and the status bar (VISUAL_DIRECTION.md §3.3): the place as a heading and
 * the Refresh action. At scroll 0 it is transparent over the atmosphere with `heroOn` content. Once the page scrolls, it
 * turns solid `surfaceContainer` with `onSurface` content (`motionStandard`, instant under reduced motion), so nothing
 * scrolls under the clock or the title unprotected. In both states the ink follows the theme (dark in light, light in
 * dark), so the theme-driven status-bar icons stay legible. While refreshing, a 2 dp indeterminate line runs along its
 * bottom edge; it is decorative for accessibility services.
 *
 * With a place, the title is the place selector (SCREENS.md §1.3): the name and a chevron in one heading button,
 * "Split, change place", which opens search. Its pill grows into the search field when search opens.
 *
 * "More options" is there in every state, so Settings is reachable without a place or a forecast.
 */
@Composable
internal fun DashboardTopBar(
    placeName: String?,
    content: WeatherUiState.Content?,
    scrolled: Boolean,
    width: WidthClass,
    actions: TopBarActions,
    modifier: Modifier = Modifier,
    plainHeading: Boolean = false,
    saveAction: (@Composable (ink: Color) -> Unit)? = null,
) {
    val motion = SkwirlTheme.motion
    val colors = SkwirlTheme.colors
    val scheme = SkwirlTheme.colorScheme
    val solid by animateFloatAsState(if (scrolled) 1f else 0f, motion.standard(), label = "topBarSolid")
    val container = scheme.surfaceContainer
    val ink = lerp(colors.heroOn, scheme.onSurface, solid)
    val inkDisabled = lerp(colors.heroOnVariant, scheme.onSurfaceVariant, solid)
    Column(
        modifier =
            modifier
                .testTag(TOP_BAR_TAG)
                .fillMaxWidth()
                .drawBehind { if (solid > 0f) drawRect(container, alpha = solid) }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        Row(
            modifier =
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = contentMaxWidth(width))
                    .fillMaxWidth()
                    // The selector's pill pads its name, so the name still lines up with the hero below.
                    .padding(start = margin(width) - DashboardDimens.SelectorPadding, end = margin(width))
                    .heightIn(min = DashboardDimens.TopBar),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (placeName != null && !plainHeading) {
                // The box takes the free width, so Refresh stays at the end; the selector wraps its name.
                Box(Modifier.weight(1f)) { PlaceSelector(placeName, ink, actions) }
            } else {
                Text(
                    text = placeName ?: stringResource(R.string.weather_home_title),
                    style = SkwirlTheme.typography.headlineSmall,
                    color = ink,
                    autoSize = titleSize(),
                    modifier = Modifier.weight(1f).padding(start = DashboardDimens.SelectorPadding).semantics { heading() },
                )
            }
            if (placeName != null) saveAction?.invoke(ink)
            if (content != null) RefreshButton(content.isRefreshing, ink, inkDisabled, actions.onRefresh)
            actions.menu?.let { MoreMenu(it, ink) }
        }
        // No semantics: Material's progress indicator widens its accessibility bounds to about 22 dp, so this node
        // would lie over the bottom of the Refresh button and cut its accessible target below 48 dp. The state is
        // already spoken: the button says "Refreshing…", and so do the banner's busy action or the status line.
        Box(
            Modifier
                .fillMaxWidth()
                .height(DashboardDimens.RefreshLine)
                .clearAndSetSemantics {},
        ) {
            if (content?.isRefreshing == true) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(DashboardDimens.RefreshLine),
                    color = colors.heroAccent,
                    trackColor = Color.Transparent,
                )
            }
        }
    }
}

/**
 * What the app bar does: refresh, open search from the place selector (which takes focus back when search closes), with
 * the shared transition into the search field, and the overflow [menu].
 */
@Stable
internal class TopBarActions(
    val onRefresh: () -> Unit,
    val searchOpener: SearchOpener,
    val transition: SearchTransition?,
    val menu: TopBarMenu?,
)

/** The overflow's entries; [opener] restores keyboard focus when Settings or Saved places closes. */
@Stable
internal class TopBarMenu(
    val opener: SearchOpener,
    val onSavedPlaces: (() -> Unit)?,
)

@Composable
internal fun rememberTopBarMenu(
    menu: HomeMenu?,
    savedPlacesOpen: Boolean,
): TopBarMenu? {
    val current by rememberUpdatedState(menu)
    val opener = rememberSearchOpener(onSearch = { current?.onSettings?.invoke() }, returnBlocked = savedPlacesOpen)
    val shown = menu != null
    val places = menu?.onSavedPlaces != null
    return remember(opener, shown, places) {
        if (shown) TopBarMenu(opener, if (places) ({ current?.onSavedPlaces?.invoke() }) else null) else null
    }
}

@Composable
private fun MoreMenu(
    menu: TopBarMenu,
    ink: Color,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val returnFocus = rememberReturnFocus(menu.opener)
    Box {
        IconButton(
            onClick = { open = true },
            colors = IconButtonDefaults.iconButtonColors(contentColor = ink),
            modifier = Modifier.focusRequester(returnFocus).skwirlFocusRing(SkwirlTheme.colors.heroAccent),
        ) {
            Icon(painter = painterResource(R.drawable.weather_ic_more), contentDescription = stringResource(R.string.weather_more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu.onSavedPlaces?.let { openPlaces ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.weather_menu_saved_places)) },
                    onClick = {
                        open = false
                        menu.opener.openSheet(openPlaces)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.weather_menu_settings)) },
                modifier = Modifier.benchmarkSelectorTag("benchmarkSettingsMenuItem"),
                onClick = {
                    open = false
                    menu.opener.open()
                },
            )
        }
    }
}

/** The title shares its row with up to three actions: at large text sizes it shrinks rather than split a word. */
@Composable
private fun titleSize(): WholeWordsAutoSize {
    val max = SkwirlTheme.typography.headlineSmall.fontSize
    return remember(max) { WholeWordsAutoSize(max = max, min = TITLE_MIN_SIZE) }
}

private val TITLE_MIN_SIZE = 16.sp

@Composable
private fun PlaceSelector(
    name: String,
    ink: Color,
    action: TopBarActions,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.weather_change_place, name)
    val shape = RoundedCornerShape(DashboardDimens.SelectorCorner)
    val sharedBar = rememberSearchBarShared(action.transition)
    val returnFocus = rememberReturnFocus(action.searchOpener)
    Row(
        modifier =
            modifier
                .searchBarSharedBounds(sharedBar, shape)
                .focusRequester(returnFocus)
                .skwirlFocusRing(SkwirlTheme.colors.heroAccent)
                .clip(shape)
                .clickable(role = Role.Button, onClick = action.searchOpener.open)
                // Clear the child Text so TalkBack reads the label once, not "Zagreb, change place, Zagreb".
                .clearAndSetSemantics {
                    heading()
                    contentDescription = label
                }.heightIn(min = SkwirlTheme.sizes.minTouchTarget)
                .padding(start = DashboardDimens.SelectorPadding, end = SkwirlTheme.spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = SkwirlTheme.typography.headlineSmall,
            color = ink,
            autoSize = titleSize(),
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(SkwirlTheme.spacing.space1))
        Icon(
            painter = painterResource(R.drawable.weather_ic_chevron_down),
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
        )
    }
}

@Composable
private fun RefreshButton(
    refreshing: Boolean,
    ink: Color,
    inkDisabled: Color,
    onRefresh: () -> Unit,
) {
    val refreshingText = stringResource(R.string.weather_refreshing)
    IconButton(
        onClick = onRefresh,
        enabled = !refreshing,
        colors = IconButtonDefaults.iconButtonColors(contentColor = ink, disabledContentColor = inkDisabled),
        modifier =
            Modifier
                .skwirlFocusRing(SkwirlTheme.colors.heroAccent)
                .semantics { if (refreshing) stateDescription = refreshingText },
    ) {
        Icon(painter = painterResource(R.drawable.weather_ic_refresh), contentDescription = stringResource(R.string.weather_refresh))
    }
}
