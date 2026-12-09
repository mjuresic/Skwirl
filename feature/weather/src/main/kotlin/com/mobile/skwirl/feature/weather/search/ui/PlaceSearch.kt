package com.mobile.skwirl.feature.weather.search.ui

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.component.AtmosphereBackground
import com.mobile.skwirl.core.designsystem.component.hasSkwirlMascotRoom
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.ui.DashboardDimens
import com.mobile.skwirl.feature.weather.dashboard.ui.WidthClass
import com.mobile.skwirl.feature.weather.dashboard.ui.currentWindowWidthClass
import com.mobile.skwirl.feature.weather.dashboard.ui.margin
import com.mobile.skwirl.feature.weather.dashboard.ui.sheetEdgePath
import com.mobile.skwirl.feature.weather.location.CurrentLocationControls
import com.mobile.skwirl.feature.weather.search.PlaceSearchContent
import com.mobile.skwirl.feature.weather.search.PlaceSearchUiState

/** Test tags of the search screen. */
internal const val SEARCH_FIELD_TAG = "searchField"
internal const val SEARCH_PROGRESS_TAG = "searchProgress"

/** What the search screen can ask for. Everything else (typing, clearing) acts on the field state directly. */
@Immutable
internal data class PlaceSearchActions(
    val onBack: () -> Unit,
    val onSelect: (Place) -> Unit,
    val onRetry: () -> Unit,
    val onClearRecents: () -> Unit,
)

/**
 * City search (SCREENS.md §2): a quiet `unknown` atmosphere with Back and the search field, and the content sheet rising
 * over it with the status line and the results, recent searches or a message. Stateless apart from focus and scroll;
 * [PlaceSearchScreen] connects it to the view model.
 *
 * The field is focused on open. IME Search only hides the keyboard and moves focus down to the first result: nothing is
 * ever chosen automatically. Keyboard: Down from the field enters the results, Enter selects, Escape clears the field
 * and, when it is empty, goes back.
 *
 * @param query the field's text, owned by the caller so that every keystroke stays synchronous.
 * @param focusField focuses the field when the screen first appears (off for captures and some tests).
 * @param location "Use my location" above Saved and Recent; `null` leaves it out.
 * @param inPane inside the expanded list pane (VISUAL_DIRECTION.md §4.3): on the pane's plain `surfaceContainerLow`
 *   ground with `onSurface` ink and compact margins, without the atmosphere or the content sheet.
 */
@Composable
internal fun PlaceSearch(
    state: PlaceSearchUiState,
    query: TextFieldState,
    actions: PlaceSearchActions,
    modifier: Modifier = Modifier,
    transition: SearchTransition? = null,
    width: WidthClass = currentWindowWidthClass(),
    focusField: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    inPane: Boolean = false,
    location: CurrentLocationControls? = null,
) {
    val fieldFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val clear: () -> Unit = {
        query.clearText()
        // "Clear search" keeps focus in the field (SCREENS.md §2), also when the button itself had it.
        fieldFocus.requestFocus()
    }
    if (focusField) {
        LaunchedEffect(fieldFocus) { fieldFocus.requestFocus() }
    }
    // Whether the view model has seen the field's text yet; derived, so it recomposes only when that flips.
    val stateQuery by rememberUpdatedState(state.query)
    val fieldCurrent = remember(query) { derivedStateOf { query.text.contentEquals(stateQuery) } }
    val isFieldCurrent = remember(fieldCurrent) { { fieldCurrent.value } }
    SearchGround(
        inPane = inPane,
        modifier =
            modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (event.key != Key.Escape) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) {
                        if (query.text.isNotEmpty()) clear() else actions.onBack()
                    }
                    true
                },
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            SearchHeader(onBack = actions.onBack, width = width, inPane = inPane) { fieldModifier ->
                SearchField(
                    query = query,
                    focusRequester = fieldFocus,
                    onClear = clear,
                    onImeSearch = {
                        keyboard?.hide()
                        focusManager.moveFocus(FocusDirection.Down)
                    },
                    transition = transition,
                    modifier = fieldModifier,
                )
            }
            SearchProgressLine(visible = state.content is PlaceSearchContent.Loading)
            Spacer(Modifier.height(SkwirlTheme.spacing.space2))
            SearchSheet(transition = transition, width = width, plain = inPane, modifier = Modifier.weight(1f)) { height ->
                SearchBody(
                    state = state,
                    actions = actions,
                    margin = margin(width),
                    listState = listState,
                    showMascot = hasSkwirlMascotRoom(height),
                    isFieldCurrent = isFieldCurrent,
                    location = location,
                )
            }
        }
    }
}

/** The atmosphere behind full-screen search; the pane's own plain ground (drawn by the pane) inside the list pane. */
@Composable
private fun SearchGround(
    inPane: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        if (!inPane) AtmosphereBackground(atmosphere = Atmosphere.UNKNOWN, daypart = Daypart.DAY, modifier = Modifier.matchParentSize()) {}
        content()
    }
}

/** Back and the search field, on the atmosphere (`heroOn` ink) under the status bar, or `onSurface` in the pane. */
@Composable
private fun SearchHeader(
    onBack: () -> Unit,
    width: WidthClass,
    inPane: Boolean,
    field: @Composable (Modifier) -> Unit,
) {
    val ink = if (inPane) SkwirlTheme.colorScheme.onSurface else SkwirlTheme.colors.heroOn
    val ring = if (inPane) SkwirlTheme.colorScheme.primary else SkwirlTheme.colors.heroAccent
    Row(
        modifier =
            Modifier
                // In the list pane the pane already consumed its insets; the screen's far-edge cutout is not ours.
                .then(
                    if (inPane) {
                        Modifier
                    } else {
                        Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        )
                    },
                ).widthIn(max = searchMaxWidth(width))
                .fillMaxWidth()
                // The Back button's own 48 dp target already insets its glyph, so the row starts a little earlier.
                .padding(start = margin(width) - SkwirlTheme.spacing.space2, end = margin(width))
                .heightIn(min = DashboardDimens.TopBar),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            colors = IconButtonDefaults.iconButtonColors(contentColor = ink),
            modifier = Modifier.skwirlFocusRing(ring),
        ) {
            Icon(painter = painterResource(R.drawable.weather_ic_back), contentDescription = stringResource(R.string.search_back))
        }
        Spacer(Modifier.width(SkwirlTheme.spacing.space1))
        field(Modifier.weight(1f))
    }
}

/**
 * The field: a solid `sheet` pill with a 1 dp `outline` edge that becomes a 2 dp `primary` ring while focused, a
 * decorative search glyph, the hint "Search for a place" (spoken as the field's hint) and "Clear search" while there is
 * text. Unicode and Croatian names are typed as they are; the view model normalises them.
 */
@Composable
private fun SearchField(
    query: TextFieldState,
    focusRequester: FocusRequester,
    onClear: () -> Unit,
    onImeSearch: () -> Unit,
    transition: SearchTransition?,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.search_field_label)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    // Derived, so the decoration recomposes only when the field turns empty or non-empty, not on every keystroke.
    val empty by remember(query) { derivedStateOf { query.text.isEmpty() } }
    val sharedBar = rememberSearchBarShared(transition)
    val focusManager = LocalFocusManager.current
    val scheme = SkwirlTheme.colorScheme
    BasicTextField(
        state = query,
        modifier =
            modifier
                .searchBarSharedBounds(sharedBar, CircleShape)
                .testTag(SEARCH_FIELD_TAG)
                .focusRequester(focusRequester)
                .semantics { hintText = label }
                .onPreviewKeyEvent { event ->
                    // A single-line field would swallow Down; it leads into the results instead (SCREENS.md §2).
                    val down = event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown
                    down && focusManager.moveFocus(FocusDirection.Down)
                },
        inputTransformation = InputTransformation.maxLengthTrim(MAX_QUERY_LENGTH),
        textStyle = SkwirlTheme.typography.bodyLarge.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Search,
            ),
        onKeyboardAction = { onImeSearch() },
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interactions,
        decorator = { innerTextField ->
            SearchFieldDecoration(empty = empty, focused = focused, label = label, onClear = onClear, innerTextField = innerTextField)
        },
    )
}

/** The pill around the editable text: glyph, hint or text, and "Clear search" while there is text. */
@Composable
private fun SearchFieldDecoration(
    empty: Boolean,
    focused: Boolean,
    label: String,
    onClear: () -> Unit,
    innerTextField: @Composable () -> Unit,
) {
    val scheme = SkwirlTheme.colorScheme
    val shape = CircleShape
    val edge = if (focused) SearchDimens.FieldFocusedEdge else SkwirlTheme.sizes.sheetEdge
    val edgeColor = if (focused) scheme.primary else scheme.outline
    Row(
        modifier =
            Modifier
                .heightIn(min = SearchDimens.FieldHeight)
                .background(SkwirlTheme.colors.sheet, shape)
                .border(edge, edgeColor, shape)
                .padding(start = SkwirlTheme.spacing.space4, end = SkwirlTheme.spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.weather_ic_search),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
        )
        Spacer(Modifier.width(SkwirlTheme.spacing.space3))
        Box(Modifier.weight(1f).padding(vertical = SkwirlTheme.spacing.space3)) {
            if (empty) {
                // Spoken through the field's hint instead, so it is not read twice.
                Text(
                    text = label,
                    style = SkwirlTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            innerTextField()
        }
        if (empty) {
            Spacer(Modifier.width(SkwirlTheme.spacing.space3))
        } else {
            IconButton(onClick = onClear, modifier = Modifier.skwirlFocusRing(scheme.primary)) {
                Icon(
                    painter = painterResource(R.drawable.weather_ic_clear),
                    contentDescription = stringResource(R.string.search_clear),
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The 2 dp indeterminate line under the header while a search runs, as on the dashboard. Its height is always reserved,
 * so nothing jumps, and it is decorative: the status line says "Searching…".
 */
@Composable
private fun SearchProgressLine(visible: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(DashboardDimens.RefreshLine)
            .clearAndSetSemantics {},
    ) {
        if (visible) {
            LinearProgressIndicator(
                modifier = Modifier.testTag(SEARCH_PROGRESS_TAG).fillMaxWidth().height(DashboardDimens.RefreshLine),
                color = SkwirlTheme.colors.heroAccent,
                trackColor = Color.Transparent,
            )
        }
    }
}

/**
 * The content sheet (VISUAL_DIRECTION.md §3.3): `sheet` with 28 dp top corners and, in the dark theme, the lit top edge.
 * It rises 32 dp and fades in with the screen (`motionEnter`), and sinks back on the way out; still under reduced motion.
 * [plain] (the list pane) draws no sheet: the results sit on the pane's ground like the saved rows.
 */
@Composable
private fun SearchSheet(
    transition: SearchTransition?,
    width: WidthClass,
    plain: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (Dp) -> Unit,
) {
    val colors = SkwirlTheme.colors
    val shape = RoundedCornerShape(topStart = DashboardDimens.SheetCorner, topEnd = DashboardDimens.SheetCorner)
    val edge = colors.sheetEdge
    val edgeWidth = SkwirlTheme.sizes.sheetEdge
    val entrance = sheetEntrance(transition)
    val rise = SearchDimens.SheetRise
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val height = maxHeight
        Box(
            modifier =
                if (plain) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = searchMaxWidth(width))
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .graphicsLayer {
                            val progress = entrance?.value ?: 1f
                            alpha = progress
                            translationY = (1f - progress) * rise.toPx()
                        }.background(colors.sheet, shape)
                        .drawWithCache {
                            val stroke = edgeWidth.toPx()
                            val path = sheetEdgePath(size.width, DashboardDimens.SheetCorner.toPx(), stroke / 2)
                            onDrawBehind { drawPath(path, edge, style = Stroke(stroke)) }
                        }.clip(shape)
                },
        ) { content(height) }
    }
}

/** The sheet's rise with the host's transition, 0 → 1; read in the draw layer only. `null` when it does not move. */
@Composable
private fun sheetEntrance(transition: SearchTransition?): State<Float>? {
    val motion = SkwirlTheme.motion
    if (transition == null || motion.reduced) return null
    return transition.animatedVisibilityScope.transition.animateFloat(
        transitionSpec = { if (targetState == EnterExitState.Visible) motion.enter() else motion.exit() },
        label = "searchSheet",
    ) { if (it == EnterExitState.Visible) 1f else 0f }
}

/** Full width on compact windows; a centred column of at most 640 dp on wider ones (SCREENS.md §1.2 single column). */
@Composable
private fun searchMaxWidth(width: WidthClass): Dp = if (width == WidthClass.COMPACT) Dp.Unspecified else SkwirlTheme.sizes.contentMaxWidth

/** Longer input is cut off, so a pasted paragraph cannot flood the request or the layout. */
internal const val MAX_QUERY_LENGTH = 100
