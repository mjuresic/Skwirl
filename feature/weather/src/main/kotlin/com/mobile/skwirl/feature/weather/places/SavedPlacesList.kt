package com.mobile.skwirl.feature.weather.places

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.component.ErrorRetry
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlMotion
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.ui.DashboardDimens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Test tags. */
internal const val PLACES_SEARCH_TAG = "placesSearch"
internal const val PLACES_ANNOUNCEMENT_TAG = "placesAnnouncement"

/**
 * What the saved places list does. [close] is `null` where the list cannot be closed (the expanded list pane). [move]
 * returns once the move is stored: true when it was, false when it failed.
 */
@Stable
internal class SavedPlacesActions(
    val select: (SavedPlaceRowUi) -> Unit,
    val search: () -> Unit,
    val move: suspend (SavedPlaceRowUi, Boolean) -> Boolean,
    val remove: (SavedPlaceRowUi) -> Unit,
    val retry: () -> Unit,
    val close: (() -> Unit)?,
)

/**
 * Saved places (SCREENS.md §3), shared by the compact sheet and the expanded list pane: heading (+ ✕), a search entry
 * styled as the search field, the "Offline" line, then the state — skeleton rows, rows, empty, or read error.
 *
 * TalkBack order: heading → close → search → rows. Once a move is stored, focus stays on the moved row and "Moved {name}
 * up" is announced (nothing when it failed); after a remove, focus goes to the next row (or the search entry when none is
 * left). Focus moves only once the row menu has closed and the window has focus again. Rows fade and slide to their new
 * place with the motion tokens; nothing moves when motion is reduced.
 */
@Composable
internal fun SavedPlacesList(
    state: SavedPlacesUi,
    offline: Boolean,
    title: String,
    actions: SavedPlacesActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(),
) {
    val margin = SkwirlTheme.spacing.space4
    val follow = remember { FocusFollow() }
    val scope = rememberCoroutineScope()
    val window = LocalWindowInfo.current
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(follow.pending) { if (follow.takeWhenFocused(SEARCH_FOCUS_KEY, window)) searchFocus.requestFocus() }
    LazyColumn(modifier = modifier, state = listState, contentPadding = contentPadding) {
        item(key = "header", contentType = "header") {
            PlacesHeader(title, actions.close, margin)
            follow.announcement?.let { Announcement(it.spokenText()) }
        }
        item(key = "search", contentType = "search") {
            SearchEntry(actions.search, margin, Modifier.focusRequester(searchFocus))
        }
        if (offline) {
            item(key = "offline", contentType = "offline") {
                OfflineLine(margin, Modifier.rowMotion(this, SkwirlTheme.motion))
            }
        }
        when (state) {
            SavedPlacesUi.Loading -> {
                item(key = "loading", contentType = "loading") { LoadingRows(margin) }
            }

            SavedPlacesUi.ReadError -> {
                item(key = "error", contentType = "error") {
                    ErrorRetry(
                        title = stringResource(R.string.places_read_error),
                        message = stringResource(R.string.places_read_error_message),
                        onRetry = actions.retry,
                        retryDescription = stringResource(R.string.places_read_error_retry),
                    )
                }
            }

            is SavedPlacesUi.Content -> {
                if (state.rows.isEmpty()) {
                    item(key = "empty", contentType = "empty") { EmptyPlaces(actions.search, margin) }
                }
                items(state.rows, key = { it.key }, contentType = { "row" }) { row ->
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(follow.pending) { if (follow.takeWhenFocused(row.key, window)) focus.requestFocus() }
                    SavedPlaceRow(
                        row = row,
                        actions = rowActions(row, state.rows, actions, follow, scope),
                        onSelect = { actions.select(row) },
                        margin = margin,
                        focus = focus,
                        modifier = Modifier.rowMotion(this, SkwirlTheme.motion),
                    )
                }
            }
        }
        item(key = "end", contentType = "end") { Spacer(Modifier.height(SkwirlTheme.spacing.space6)) }
    }
}

/** Where keyboard focus goes after a move or remove, and the last announcement. */
@Stable
private class FocusFollow {
    var pending by mutableStateOf<String?>(null)
    var announcement by mutableStateOf<Announced?>(null)

    /** True once for [key] when focus should go there. */
    fun take(key: String): Boolean = (pending == key).also { if (it) pending = null }

    /**
     * Like [take], but first waits until [window] has focus: while the row menu (a popup window) is still open or
     * closing, a focus request would be lost.
     */
    suspend fun takeWhenFocused(
        key: String,
        window: WindowInfo,
    ): Boolean {
        if (pending != key) return false
        snapshotFlow { window.isWindowFocused }.first { it }
        return take(key)
    }

    fun moved(
        key: String,
        text: String,
    ) {
        pending = key
        announcement = Announced.next(announcement, text)
    }
}

/** Move up / Move down (omitted at the ends) and Remove, for the menu and TalkBack's custom actions. */
@Composable
private fun rowActions(
    row: SavedPlaceRowUi,
    rows: List<SavedPlaceRowUi>,
    actions: SavedPlacesActions,
    follow: FocusFollow,
    scope: CoroutineScope,
): List<RowAction> {
    val up = stringResource(R.string.places_up)
    val down = stringResource(R.string.places_down)
    val remove = stringResource(R.string.places_remove)
    val movedUp = stringResource(R.string.places_moved_up, row.name)
    val movedDown = stringResource(R.string.places_moved_down, row.name)
    return remember(row, rows, actions, follow, scope, up, down, remove, movedUp, movedDown) {
        // Announced and followed only once the move is stored, so a failed write never says "Moved".
        fun move(
            toUp: Boolean,
            said: String,
        ) = scope.launch { if (actions.move(row, toUp)) follow.moved(row.key, said) }
        buildList {
            if (row.canMoveUp) add(RowAction(up) { move(toUp = true, said = movedUp) })
            if (row.canMoveDown) add(RowAction(down) { move(toUp = false, said = movedDown) })
            add(
                RowAction(remove) {
                    val index = rows.indexOf(row)
                    val next = rows.getOrNull(index + 1) ?: rows.getOrNull(index - 1)
                    follow.pending = next?.key ?: SEARCH_FOCUS_KEY
                    actions.remove(row)
                },
            )
        }
    }
}

private const val SEARCH_FOCUS_KEY = "\u0000search"

/**
 * Rows fade in and out and slide to their new place with the motion tokens (`motionStandard`, `motionFast` out); under
 * reduced motion nothing animates, as in search (SearchBody).
 */
private fun Modifier.rowMotion(
    scope: LazyItemScope,
    motion: SkwirlMotion,
): Modifier =
    with(scope) {
        if (motion.reduced) {
            this@rowMotion.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
        } else {
            this@rowMotion.animateItem(fadeInSpec = motion.standard(), placementSpec = motion.standard(), fadeOutSpec = motion.fast())
        }
    }

/**
 * The last announcement and how many were made. A live region speaks only when its text changes, so the same
 * "Moved Zagreb up" twice in a row alternates a zero-width space to be spoken again.
 */
private data class Announced(
    val text: String,
    val count: Int,
) {
    fun spokenText(): String = if (count % 2 == 1) text else text + ZERO_WIDTH_SPACE

    companion object {
        fun next(
            previous: Announced?,
            text: String,
        ) = Announced(text, (previous?.count ?: 0) + 1)
    }
}

private const val ZERO_WIDTH_SPACE = "\u200B"

@Composable
private fun PlacesHeader(
    title: String,
    close: (() -> Unit)?,
    margin: Dp,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = SkwirlTheme.sizes.minTouchTarget)
                .padding(start = margin, end = margin - SkwirlTheme.spacing.space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = SkwirlTheme.typography.titleLarge,
            color = SkwirlTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (close != null) {
            IconButton(onClick = close, modifier = Modifier.skwirlFocusRing(SkwirlTheme.colorScheme.primary)) {
                Icon(
                    painter = painterResource(R.drawable.weather_ic_clear),
                    contentDescription = stringResource(R.string.places_close),
                    tint = SkwirlTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Polite, once per change: "Moved Zagreb up". Drawn nowhere. */
@Composable
private fun Announcement(text: String) {
    Box(
        Modifier
            .testTag(PLACES_ANNOUNCEMENT_TAG)
            .size(DashboardDimens.StatusNode)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = text
            },
    )
}

/** Looks like the search field it opens (W-011): a 56 dp pill with the glyph and the hint; one button node. */
@Composable
private fun SearchEntry(
    onSearch: () -> Unit,
    margin: Dp,
    modifier: Modifier = Modifier,
) {
    val scheme = SkwirlTheme.colorScheme
    val label = stringResource(R.string.places_search)
    Row(
        modifier =
            modifier
                .testTag(PLACES_SEARCH_TAG)
                .padding(start = margin, end = margin, top = SkwirlTheme.spacing.space2, bottom = SkwirlTheme.spacing.space3)
                .fillMaxWidth()
                .skwirlFocusRing(scheme.primary)
                .clip(CircleShape)
                .background(SkwirlTheme.colors.sheet, CircleShape)
                .border(SkwirlTheme.sizes.sheetEdge, scheme.outline, CircleShape)
                .clickable(role = Role.Button, onClick = onSearch)
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = label
                }.heightIn(min = PlacesDimens.SearchEntryHeight)
                .padding(horizontal = SkwirlTheme.spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.weather_ic_search),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
        )
        Spacer(Modifier.width(SkwirlTheme.spacing.space3))
        Text(
            label,
            style = SkwirlTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = SkwirlTheme.spacing.space3),
        )
    }
}

@Composable
private fun OfflineLine(
    margin: Dp,
    modifier: Modifier = Modifier,
) {
    val scheme = SkwirlTheme.colorScheme
    Row(
        modifier =
            modifier
                .padding(horizontal = margin, vertical = SkwirlTheme.spacing.space2)
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(SkwirlIcons.Offline),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
        )
        Spacer(Modifier.width(SkwirlTheme.spacing.space2))
        Text(
            stringResource(R.string.places_offline),
            style = SkwirlTheme.typography.titleMedium,
            color = scheme.onSurface,
        )
        Spacer(Modifier.width(SkwirlTheme.spacing.space2))
        Text(
            stringResource(R.string.places_offline_detail),
            style = SkwirlTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Static skeletons (no shimmer): a local read is normally momentary. One node says "Loading saved places". */
@Composable
private fun LoadingRows(margin: Dp) {
    val label = stringResource(R.string.places_loading)
    val block = SkwirlTheme.colorScheme.surfaceContainerHigh
    val shape = SkwirlTheme.shapes.small
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = margin)
            .clearAndSetSemantics { contentDescription = label },
    ) {
        repeat(SKELETON_ROWS) {
            Column(
                Modifier.heightIn(min = SkwirlTheme.sizes.rowMinHeight).padding(vertical = SkwirlTheme.spacing.space3),
                verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
            ) {
                Box(Modifier.size(PlacesDimens.SkeletonTitleWidth, PlacesDimens.SkeletonTitle).background(block, shape))
                Box(Modifier.size(PlacesDimens.SkeletonLineWidth, PlacesDimens.SkeletonLine).background(block, shape))
            }
        }
    }
}

private const val SKELETON_ROWS = 3

/** "No saved places" + why + [Search for a place]; the wording never points at a screen position (SCREENS.md §3). */
@Composable
private fun EmptyPlaces(
    onSearch: () -> Unit,
    margin: Dp,
) {
    val scheme = SkwirlTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = margin, vertical = SkwirlTheme.spacing.space6),
        verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
    ) {
        Text(
            stringResource(R.string.places_empty_title),
            style = SkwirlTheme.typography.titleMedium,
            color = scheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.places_empty), style = SkwirlTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(SkwirlTheme.spacing.space2))
        OutlinedButton(onClick = onSearch, modifier = Modifier.skwirlFocusRing(scheme.primary)) {
            Text(stringResource(R.string.places_search), style = SkwirlTheme.typography.labelLarge)
        }
    }
}
