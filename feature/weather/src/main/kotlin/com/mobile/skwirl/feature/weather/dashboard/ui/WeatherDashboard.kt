package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.mobile.skwirl.core.designsystem.component.hasSkwirlMascotRoom
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.search.ui.SearchTransition
import kotlin.math.roundToInt

/** Which hourly view is shown, and the toggle between them. */
@Immutable
internal data class HourlyViewChoice(
    val showList: Boolean,
    val onToggle: () -> Unit,
)

/**
 * The app bar's overflow (SCREENS.md §0).
 *
 * @property onSavedPlaces `null` where saved places are already on screen (the expanded list pane).
 */
@Immutable
data class HomeMenu(
    val onSettings: () -> Unit,
    val onSavedPlaces: (() -> Unit)? = null,
)

/** Test tag of the scrolling column. */
internal const val DASHBOARD_SCROLL_TAG = "dashboardScroll"

/**
 * The Weather home for one [state] (SCREENS.md §1, VISUAL_DIRECTION.md §4): the condition × day/night atmosphere behind
 * the app bar, banner and hero, and one sheet rising over it with the hourly curve, 7 days, details and the source
 * attribution. Everything scrolls as one column, edge to edge, and pull-to-refresh is a shortcut for [onRefresh].
 *
 * [onSearch] opens search, from the place selector in the app bar or from the welcome block. When the screen comes back
 * after search, keyboard focus returns to the control that opened it (SCREENS.md §0).
 *
 * [menu] adds the app bar's "More options"; `null` leaves it out.
 *
 * Stateless; [com.mobile.skwirl.feature.weather.WeatherHomeScreen] connects it to the view model.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeatherDashboard(
    state: WeatherUiState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    width: WidthClass = currentWindowWidthClass(),
    searchTransition: SearchTransition? = null,
    plainHeading: Boolean = false,
    saveAction: (@Composable (ink: Color) -> Unit)? = null,
    welcomeLocation: @Composable () -> Unit = {},
    menu: HomeMenu? = null,
    savedPlacesOpen: Boolean = false,
    onAttributionError: () -> Unit = {},
) {
    val content = state as? WeatherUiState.Content
    val refreshing = content?.isRefreshing == true
    var chosenView by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val showList = chosenView ?: isLargeFont()
    val pullState = rememberPullToRefreshState()
    val entrance = rememberDashboardEntrance(state)
    val status = rememberLoadStatus(state)
    val scrolled by remember(scrollState) { derivedStateOf { scrollState.value > 0 } }
    val density = LocalDensity.current
    var barHeight by remember { mutableIntStateOf(0) }
    val topSpace = with(density) { barHeight.toDp() }
    val searchOpener = rememberSearchOpener(onSearch, returnBlocked = savedPlacesOpen)
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val barMenu = rememberTopBarMenu(menu, savedPlacesOpen)
    val barActions =
        remember(searchOpener, searchTransition, barMenu) {
            TopBarActions({ currentOnRefresh() }, searchOpener, searchTransition, barMenu)
        }
    BoxWithConstraints(modifier = modifier.fillMaxSize().background(SkwirlTheme.colorScheme.background)) {
        val viewport = maxHeight
        // First in the tree, so TalkBack and keyboard reach it first; drawn above the page.
        DashboardTopBar(
            placeName = placeOf(state)?.name,
            content = content,
            scrolled = scrolled,
            width = width,
            actions = barActions,
            plainHeading = plainHeading,
            saveAction = saveAction,
            modifier = Modifier.zIndex(1f).onSizeChanged { barHeight = it.height },
        )
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = { AcornIndicator(pullState, refreshing, Modifier.align(Alignment.TopCenter).padding(top = topSpace)) },
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(scrollState).testTag(DASHBOARD_SCROLL_TAG)) {
                AtmosphereAndSheet(
                    viewportHeight = viewport,
                    sky = { DashboardSky(state) },
                    hero = { HeroArea(state, width, entrance, HeroTop(topSpace, status), onRefresh) },
                    sheet = {
                        DashboardSheet(
                            state = state,
                            width = width,
                            entrance = entrance,
                            hourlyView = HourlyViewChoice(showList) { chosenView = !showList },
                            actions = SheetActions(onRetry, searchOpener, welcomeLocation, onAttributionError),
                        )
                    },
                )
            }
        }
    }
}

/**
 * The hero is measured first; the sheet starts 48 dp above its bottom edge (the atmosphere continues under the sheet's
 * rounded corners) and is at least tall enough to reach the bottom of the viewport. The sky behind the hero is as tall
 * as the hero, and on wide windows at least as tall as the glow's reach, so the glow never ends in a hard edge beside a
 * centred sheet.
 */
@Composable
private fun AtmosphereAndSheet(
    viewportHeight: Dp,
    sky: @Composable () -> Unit,
    hero: @Composable () -> Unit,
    sheet: @Composable () -> Unit,
) {
    Layout(contents = listOf(sky, hero, sheet)) { (skyMeasurables, heroMeasurables, sheetMeasurables), constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val heroPlaceable = heroMeasurables.first().measure(loose)
        val skyHeight = maxOf(heroPlaceable.height, (constraints.maxWidth * GLOW_REACH).roundToInt())
        val skyPlaceable = skyMeasurables.first().measure(Constraints.fixed(constraints.maxWidth, skyHeight))
        val sheetTop = heroPlaceable.height - DashboardDimens.AtmosphereUnderSheet.roundToPx()
        val minSheet = (viewportHeight.roundToPx() - sheetTop).coerceAtLeast(0)
        val page = sheetMeasurables.first().measure(loose.copy(minHeight = minSheet))
        layout(constraints.maxWidth, sheetTop + page.height) {
            skyPlaceable.place(0, 0)
            page.place(0, sheetTop)
            // Above the sheet, so the mascot can stand on its top edge; the hero is still first for TalkBack and focus.
            heroPlaceable.place(0, 0, zIndex = 1f)
        }
    }
}

/** The atmosphere's radial glow fades out at 0.7 × width from the top (VISUAL_DIRECTION.md §3.2), plus a margin. */
private const val GLOW_REACH = 0.75f

@Composable
private fun DashboardSheet(
    state: WeatherUiState,
    width: WidthClass,
    entrance: DashboardEntrance,
    hourlyView: HourlyViewChoice,
    actions: SheetActions,
) {
    val colors = SkwirlTheme.colors
    val shape = RoundedCornerShape(topStart = DashboardDimens.SheetCorner, topEnd = DashboardDimens.SheetCorner)
    val edge = colors.sheetEdge
    val edgeWidth = SkwirlTheme.sizes.sheetEdge
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sheetMinHeight = minHeight
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = sheetMaxWidth(width))
                    .fillMaxWidth()
                    // Reaches the bottom of the viewport when the content is short.
                    .heightIn(min = minHeight)
                    .background(colors.sheet, shape)
                    .drawWithCache {
                        // The lit top edge follows the rounded corners (dark theme; transparent-free in light).
                        val stroke = edgeWidth.toPx()
                        val path = sheetEdgePath(size.width, DashboardDimens.SheetCorner.toPx(), stroke / 2)
                        onDrawBehind { drawPath(path, edge, style = Stroke(stroke)) }
                    }.padding(top = DashboardDimens.SheetTopPadding),
        ) {
            val motion = SkwirlTheme.motion
            AnimatedContent(
                targetState = state,
                contentKey = { sheetKey(it) },
                transitionSpec = {
                    (fadeIn(motion.standard()) togetherWith fadeOut(motion.fast()))
                        .using(if (motion.reduced) null else SizeTransform(clip = false))
                },
                label = "sheetContent",
            ) { target ->
                when (target) {
                    is WeatherUiState.Content -> {
                        SheetContent(target, width, entrance, hourlyView, actions.onAttributionError)
                    }

                    is WeatherUiState.Loading -> {
                        LoadingSkeleton(margin(width))
                    }

                    is WeatherUiState.Error -> {
                        DashboardError(target, actions.onRetry)
                    }

                    WeatherUiState.NoPlace -> {
                        WelcomeBlock(
                            onSearch = actions.searchOpener.open,
                            showMascot = hasSkwirlMascotRoom(sheetMinHeight),
                            searchFocus = rememberReturnFocus(actions.searchOpener),
                            location = actions.welcomeLocation,
                        )
                    }
                }
            }
            Spacer(Modifier.height(SkwirlTheme.spacing.space12))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
        }
    }
}

@Composable
private fun SheetContent(
    content: WeatherUiState.Content,
    width: WidthClass,
    entrance: DashboardEntrance,
    hourlyView: HourlyViewChoice,
    onAttributionError: () -> Unit,
) {
    val margin = margin(width)
    val daypartOf = rememberHourDaypart(content)
    Column(Modifier.fillMaxWidth()) {
        EntranceGroup(entrance, index = 1) {
            HourlySection(content.hourly, hourlyView.showList, hourlyView.onToggle, daypartOf, horizontalPadding = margin)
        }
        Spacer(Modifier.height(DashboardDimens.SectionGap))
        EntranceGroup(entrance, index = 2) {
            BoxWithConstraints(Modifier.padding(horizontal = margin)) {
                val twoColumns =
                    width == WidthClass.EXPANDED && maxWidth >= DashboardDimens.ExpandedColumnMin * 2 + DashboardDimens.ExpandedColumnGap
                val current = content.hero.conditions?.temperature
                if (twoColumns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(DashboardDimens.ExpandedColumnGap)) {
                        DailySection(content.daily, current, revealKey = content.place, modifier = Modifier.weight(1f))
                        DetailsSection(content.details, Modifier.weight(1f))
                    }
                } else {
                    Column {
                        DailySection(content.daily, current, revealKey = content.place)
                        Spacer(Modifier.height(DashboardDimens.SectionGap))
                        DetailsSection(content.details)
                    }
                }
            }
        }
        Spacer(Modifier.height(SkwirlTheme.spacing.space6))
        AttributionLink(
            attribution = content.attribution,
            onOpenError = onAttributionError,
            modifier = Modifier.padding(horizontal = margin - SkwirlTheme.spacing.space1),
        )
    }
}

/** What the sheet's states do: retry a failed load, and open search or use the location from the welcome block. */
@Immutable
private data class SheetActions(
    val onRetry: () -> Unit,
    val searchOpener: SearchOpener,
    val welcomeLocation: @Composable () -> Unit,
    val onAttributionError: () -> Unit,
)

internal fun placeOf(state: WeatherUiState) =
    when (state) {
        is WeatherUiState.Content -> state.place
        is WeatherUiState.Loading -> state.place
        is WeatherUiState.Error -> state.place
        WeatherUiState.NoPlace -> null
    }

/** Replays the sheet crossfade only when the phase or the place changes, not on every refresh. */
private fun sheetKey(state: WeatherUiState): Any =
    when (state) {
        is WeatherUiState.Content -> "content" to state.place
        is WeatherUiState.Loading -> "loading" to state.place
        is WeatherUiState.Error -> "error" to state.place
        WeatherUiState.NoPlace -> "empty"
    }

@Composable
internal fun margin(width: WidthClass): Dp = if (width == WidthClass.COMPACT) SkwirlTheme.spacing.space4 else SkwirlTheme.spacing.space6

@Composable
internal fun contentMaxWidth(width: WidthClass): Dp =
    when (width) {
        WidthClass.COMPACT -> Dp.Unspecified
        WidthClass.MEDIUM -> SkwirlTheme.sizes.contentMaxWidth
        WidthClass.EXPANDED -> DashboardDimens.ExpandedSheetMaxWidth
    }

@Composable
private fun sheetMaxWidth(width: WidthClass): Dp = contentMaxWidth(width)
