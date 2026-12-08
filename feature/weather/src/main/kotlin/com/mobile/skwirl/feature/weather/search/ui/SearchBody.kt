package com.mobile.skwirl.feature.weather.search.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlMotion
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.ui.StateIllustration
import com.mobile.skwirl.feature.weather.search.PlaceSearchContent
import com.mobile.skwirl.feature.weather.search.PlaceSearchItemUi
import com.mobile.skwirl.feature.weather.search.PlaceSearchUiState
import com.mobile.skwirl.core.designsystem.R as DesignR

/** Test tags of the search body. */
internal const val SEARCH_LIST_TAG = "searchList"

private const val STATUS_KEY = "status"
private const val MESSAGE_TYPE = "message"
private const val PLACE_TYPE = "place"
private const val RECENT_HEADER_KEY = "recentHeader"

/** Result keys and recent keys never meet in one list, but are prefixed so that they cannot collide if they do. */
private const val RESULT_KEY_PREFIX = "result:"
private const val RECENT_KEY_PREFIX = "recent:"

/**
 * Opacity of the previous results while a new search runs, together with "Updating results for …" and the progress line
 * (and the rows are not selectable). A mild dim only: the rows are still read, so their text keeps ≥ 4.5:1 and their
 * glyphs ≥ 3:1 on `sheet` in both themes. At 0.8 the weakest pair is light `onSurfaceVariant` at 5.1:1 (0.75 would be
 * 4.5:1, too close); `SearchContrastTest` checks it against the theme tokens.
 */
internal const val STALE_RESULTS_ALPHA = 0.8f

/**
 * One lazy list for every state, so the status line keeps its node (and its live region) across states, rows keep their
 * identity by [PlaceSearchItemUi.id] when results are replaced, and long content stays scrollable at 200 % font.
 */
@Composable
internal fun SearchBody(
    state: PlaceSearchUiState,
    actions: PlaceSearchActions,
    margin: Dp,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    isFieldCurrent: () -> Boolean = { true },
) {
    val content = state.content
    // Results belong to the text the view model has seen. Until it sees the latest edit (the next frame at most), the
    // rows on screen answer an older query: they are not selectable, and a tap in that frame is ignored as well.
    val resultsSelectable = isFieldCurrent()
    val onSelectResult: (Place) -> Unit =
        remember(actions, isFieldCurrent) { { place -> if (isFieldCurrent()) actions.onSelect(place) } }
    val motion = SkwirlTheme.motion
    val stale = content is PlaceSearchContent.Loading
    val rowAlpha by animateFloatAsState(if (stale) STALE_RESULTS_ALPHA else 1f, motion.standard(), label = "staleResults")
    val status = searchStatus(content)
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    ScrollToTopOnNewResults(content, listState)
    val bottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().testTag(SEARCH_LIST_TAG),
        contentPadding =
            PaddingValues(
                top = SkwirlTheme.spacing.space4,
                bottom = SkwirlTheme.spacing.space6 + bottom.calculateBottomPadding(),
            ),
    ) {
        if (status != null) {
            item(
                key = STATUS_KEY,
                contentType = STATUS_KEY,
            ) { SearchStatusItem(status, margin, Modifier.itemMotion(this, SkwirlTheme.motion)) }
        }
        stateItems(
            state = state,
            margin = margin,
            actions = actions,
            results = ResultRows(selectable = resultsSelectable, onSelect = onSelectResult, alpha = { rowAlpha }),
            onClearRecents = { confirmClear = true },
        )
    }
    if (confirmClear) {
        ClearRecentsDialog(
            onConfirm = {
                confirmClear = false
                actions.onClearRecents()
            },
            onDismiss = { confirmClear = false },
        )
    }
}

/** Everything below the status item, for the current state. */
private fun LazyListScope.stateItems(
    state: PlaceSearchUiState,
    margin: Dp,
    actions: PlaceSearchActions,
    results: ResultRows,
    onClearRecents: () -> Unit,
) {
    val content = state.content
    when (content) {
        PlaceSearchContent.Idle -> {
            message(MESSAGE_IDLE) {
                SearchMessage(
                    icon = R.drawable.weather_ic_acorn,
                    title = stringResource(R.string.search_idle_title),
                    message = stringResource(R.string.search_idle_message),
                    modifier = Modifier.itemMotion(this, SkwirlTheme.motion),
                )
            }
        }

        is PlaceSearchContent.Recent -> {
            recentPlaces(content.items, margin, actions.onSelect, onClearRecents)
        }

        is PlaceSearchContent.Loading -> {
            places(content.previousResults, margin, enabled = false, alpha = results.alpha, onSelect = results.onSelect)
        }

        is PlaceSearchContent.Results -> {
            places(content.items, margin, enabled = results.selectable, alpha = results.alpha, onSelect = results.onSelect)
        }

        is PlaceSearchContent.Empty -> {
            // The status item is the whole message; there is nothing to list.
        }

        is PlaceSearchContent.Offline -> {
            retry(actions.onRetry)
            // Recent places stay selectable without a connection (SCREENS.md §2).
            recentPlaces(state.recentSearches, margin, actions.onSelect, onClearRecents)
        }

        is PlaceSearchContent.Error -> {
            retry(actions.onRetry)
        }
    }
}

/**
 * Whether settled result rows can be chosen now, what choosing one does, and their opacity (read in the draw layer).
 * Recent places are always selectable.
 */
private class ResultRows(
    val selectable: Boolean,
    val onSelect: (Place) -> Unit,
    val alpha: () -> Float,
)

private const val MESSAGE_IDLE = "idle"
private const val RETRY_KEY = "retry"

private fun LazyListScope.retry(onRetry: () -> Unit) =
    item(key = RETRY_KEY, contentType = RETRY_KEY) {
        RetryButton(onRetry, Modifier.itemMotion(this, SkwirlTheme.motion))
    }

private fun LazyListScope.message(
    key: String,
    content: @Composable LazyItemScope.() -> Unit,
) = item(key = key, contentType = MESSAGE_TYPE, content = content)

private fun LazyListScope.places(
    items: List<PlaceSearchItemUi>,
    margin: Dp,
    enabled: Boolean,
    alpha: () -> Float,
    onSelect: (Place) -> Unit,
) {
    items(items = items, key = { RESULT_KEY_PREFIX + it.id }, contentType = { PLACE_TYPE }) { item ->
        PlaceRow(
            item = item,
            icon = R.drawable.weather_ic_place,
            enabled = enabled,
            onSelect = onSelect,
            margin = margin,
            alpha = alpha,
            modifier = Modifier.itemMotion(this, SkwirlTheme.motion),
        )
    }
}

private fun LazyListScope.recentPlaces(
    items: List<PlaceSearchItemUi>,
    margin: Dp,
    onSelect: (Place) -> Unit,
    onClear: () -> Unit,
) {
    if (items.isEmpty()) return
    item(key = RECENT_HEADER_KEY, contentType = RECENT_HEADER_KEY) {
        RecentHeader(margin, onClear, Modifier.itemMotion(this, SkwirlTheme.motion))
    }
    items(items = items, key = { RECENT_KEY_PREFIX + it.id }, contentType = { PLACE_TYPE }) { item ->
        PlaceRow(
            item = item,
            icon = SkwirlIcons.Clock,
            enabled = true,
            onSelect = onSelect,
            margin = margin,
            modifier = Modifier.itemMotion(this, SkwirlTheme.motion),
        )
    }
}

/**
 * Items fade in and out and slide to their new place (`motionStandard`) when results are replaced; nothing moves under
 * reduced motion.
 */
private fun Modifier.itemMotion(
    scope: LazyItemScope,
    motion: SkwirlMotion,
): Modifier =
    with(scope) {
        if (motion.reduced) {
            this@itemMotion.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
        } else {
            this@itemMotion.animateItem(fadeInSpec = motion.standard(), placementSpec = motion.standard(), fadeOutSpec = motion.fast())
        }
    }

/** A new settled result set for another query starts at the top; restored scroll and the same query are kept. */
@Composable
private fun ScrollToTopOnNewResults(
    content: PlaceSearchContent,
    listState: LazyListState,
) {
    val settledQuery = (content as? PlaceSearchContent.Results)?.query
    var shownQuery by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(settledQuery) {
        if (settledQuery == null) return@LaunchedEffect
        if (shownQuery != null && shownQuery != settledQuery) listState.requestScrollToItem(0)
        shownQuery = settledQuery
    }
}
