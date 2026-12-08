package com.mobile.skwirl.feature.weather.location

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.search.ui.SearchDimens
import com.mobile.skwirl.core.designsystem.R as DesignR

/** Test tags of "Use my location". */
internal const val LOCATION_ENTRY_TAG = "useMyLocation"
internal const val LOCATION_STATUS_TAG = "locationStatus"

private val ProgressStroke = 2.dp

/** The smallest the announcement node gets: the same node, never zero sized, from one message to the next. */
private val AnnouncementNode = 1.dp

/** "Use my location" at the top of search, laid out like a place row, with what happens next under it. */
@Composable
internal fun SearchLocationEntry(
    controls: CurrentLocationControls,
    margin: Dp,
    modifier: Modifier = Modifier,
) {
    val inset = SkwirlTheme.spacing.space2
    val press = rememberUseLocation(controls)
    val locating = controls.state == CurrentLocationState.LOCATING
    Column(modifier.fillMaxWidth().then(press.block)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = margin - inset)
                    .focusRequester(press.focus)
                    .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                    .clip(SkwirlTheme.shapes.large)
                    .testTag(LOCATION_ENTRY_TAG)
                    // Never switched off, which would drop keyboard focus: while locating it says so and ignores presses.
                    .clickable(role = Role.Button, onClick = press.onClick)
                    .semantics { if (locating) disabled() }
                    .heightIn(min = SkwirlTheme.sizes.rowMinHeight)
                    .padding(horizontal = inset, vertical = SkwirlTheme.spacing.space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(SearchDimens.RowIconCircle).background(SkwirlTheme.colors.tile, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.weather_ic_my_location),
                    contentDescription = null,
                    tint = SkwirlTheme.colorScheme.primary,
                    modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
                )
            }
            Spacer(Modifier.width(SkwirlTheme.spacing.space4))
            Text(
                text = stringResource(R.string.location_use),
                style = SkwirlTheme.typography.titleMedium,
                color = SkwirlTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        LocationStatus(controls, centered = false, modifier = Modifier.padding(horizontal = margin))
    }
}

/** The welcome block's second action (SCREENS.md §1.4), under "Search for a place". */
@Composable
internal fun WelcomeLocationEntry(
    controls: CurrentLocationControls,
    modifier: Modifier = Modifier,
) {
    val press = rememberUseLocation(controls)
    val locating = controls.state == CurrentLocationState.LOCATING
    Column(modifier.fillMaxWidth().then(press.block), horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(
            onClick = press.onClick,
            // Looks and reads as unavailable while locating, but stays focusable (see the search row).
            colors =
                if (locating) {
                    ButtonDefaults.textButtonColors(contentColor = SkwirlTheme.colorScheme.onSurfaceVariant)
                } else {
                    ButtonDefaults.textButtonColors()
                },
            modifier =
                Modifier
                    .focusRequester(press.focus)
                    .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                    .testTag(LOCATION_ENTRY_TAG)
                    .semantics { if (locating) disabled() },
        ) {
            Icon(
                painter = painterResource(R.drawable.weather_ic_my_location),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.location_use), style = SkwirlTheme.typography.labelLarge)
        }
        LocationStatus(controls, centered = true)
    }
}

/** Its own state holder: search has another. */
private const val WELCOME_LOCATION_KEY = "weather.location.welcome"

/** [WelcomeLocationEntry] connected to its view model; the dashboard follows the selected place by itself. */
@Composable
internal fun WelcomeLocation(viewModel: CurrentLocationViewModel = hiltViewModel(key = WELCOME_LOCATION_KEY)) {
    WelcomeLocationEntry(rememberCurrentLocation(viewModel))
}

private class UseLocationPress(
    val focus: FocusRequester,
    /** For the container of the entry, its message and actions: notes whether focus is somewhere in it. */
    val block: Modifier,
    val onClick: () -> Unit,
)

/** Written by focus events and read while composing; not state, so moving focus recomposes nothing. */
private class FocusWithin {
    var value = false
}

/**
 * A press puts the keyboard away and leaves focus on the entry, so that after the permission dialog the keyboard does not
 * come back over the message and keyboard users are where they were.
 *
 * Continue, Not now, Cancel, Retry and "Open settings" all disappear with the state they act on. When that happens while
 * one of them (or the entry) has focus, focus goes to the entry; it is never pulled in from elsewhere, except when the
 * permission dialog closes, which only a press here opens.
 */
@Composable
private fun rememberUseLocation(controls: CurrentLocationControls): UseLocationPress {
    val focus = remember { FocusRequester() }
    val within = remember { FocusWithin() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    // Read while the new state is composed, before the controls it removes give up their focus.
    val hadFocus = remember(controls.state) { within.value }
    LaunchedEffect(controls.state) {
        if (hadFocus) focus.requestFocus()
    }
    val answersBefore = remember { controls.permissionAnswers }
    LaunchedEffect(controls.permissionAnswers) {
        if (controls.permissionAnswers != answersBefore) focus.requestFocus()
    }
    val block = remember(within) { Modifier.onFocusChanged { within.value = it.hasFocus }.focusGroup() }
    return UseLocationPress(focus, block) {
        if (controls.state != CurrentLocationState.LOCATING) {
            keyboard?.hide()
            focusManager.clearFocus()
            focus.requestFocus()
            controls.onUse()
        }
    }
}

/** @property description spoken instead of the label, when the label alone says too little. */
private class LocationAction(
    val label: Int,
    val onClick: () -> Unit,
    val description: Int? = null,
)

private class LocationMessage(
    val text: Int,
    val actions: List<LocationAction> = emptyList(),
)

private fun message(controls: CurrentLocationControls): LocationMessage? {
    val retry = LocationAction(DesignR.string.ds_action_retry, controls.onUse, R.string.location_retry_description)
    return when (controls.state) {
        CurrentLocationState.IDLE -> {
            null
        }

        CurrentLocationState.RATIONALE -> {
            LocationMessage(
                R.string.location_rationale,
                listOf(
                    LocationAction(R.string.location_continue, controls.onContinue, R.string.location_continue_description),
                    LocationAction(R.string.location_not_now, controls.onCancel),
                ),
            )
        }

        CurrentLocationState.LOCATING -> {
            LocationMessage(
                R.string.location_finding,
                listOf(LocationAction(R.string.location_cancel, controls.onCancel, R.string.location_cancel_description)),
            )
        }

        CurrentLocationState.DENIED -> {
            LocationMessage(R.string.location_denied)
        }

        CurrentLocationState.PERMANENTLY_DENIED -> {
            LocationMessage(
                R.string.location_blocked,
                listOf(
                    LocationAction(
                        R.string.location_open_settings,
                        controls.onOpenAppSettings,
                        R.string.location_open_settings_description,
                    ),
                ),
            )
        }

        CurrentLocationState.DISABLED -> {
            LocationMessage(
                R.string.location_disabled,
                listOf(
                    LocationAction(
                        R.string.location_open_settings,
                        controls.onOpenLocationSettings,
                        R.string.location_open_location_settings_description,
                    ),
                ),
            )
        }

        CurrentLocationState.TIMED_OUT -> {
            LocationMessage(R.string.location_timeout, listOf(retry))
        }

        CurrentLocationState.UNAVAILABLE -> {
            LocationMessage(R.string.location_unavailable, listOf(retry))
        }
    }
}

/**
 * Progress, the reason or the failure, in words, with what can be done about it. The message node is always there and is
 * a polite live region, so TalkBack announces each change of its description without moving focus; empty, it is hidden.
 * The height eases to the new size; nothing moves, and no spinner turns, under reduced motion.
 */
@Composable
private fun LocationStatus(
    controls: CurrentLocationControls,
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = SkwirlTheme.motion
    val message = message(controls)
    val spoken = message?.let { stringResource(it.text) }.orEmpty()
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (motion.reduced) Modifier else Modifier.animateContentSize(motion.standard())),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(
            Modifier
                .sizeIn(minWidth = AnnouncementNode, minHeight = AnnouncementNode)
                .testTag(LOCATION_STATUS_TAG)
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = spoken
                    // Empty, it is not an unlabelled element for screen readers and accessibility checks.
                    if (spoken.isEmpty()) hideFromAccessibility()
                },
        ) {
            if (message != null) {
                MessageLine(text = spoken, progress = controls.state == CurrentLocationState.LOCATING, centered = centered)
            }
        }
        if (message != null) LocationActions(message.actions, centered)
    }
}

/** The visible message. Spoken by the node around it, so it carries no semantics of its own. */
@Composable
private fun MessageLine(
    text: String,
    progress: Boolean,
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(vertical = SkwirlTheme.spacing.space1).clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
    ) {
        if (progress && !SkwirlTheme.motion.reduced) {
            CircularProgressIndicator(
                modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
                strokeWidth = ProgressStroke,
            )
        }
        Text(
            text = text,
            style = SkwirlTheme.typography.bodyMedium,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun LocationActions(
    actions: List<LocationAction>,
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    // Left aligned, the text buttons' own padding is taken back so their labels line up with the message.
    val inset = SkwirlTheme.spacing.space3
    FlowRow(
        modifier = if (centered) modifier else modifier.offset(x = -inset),
        horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
    ) {
        actions.forEach { action ->
            val description = action.description?.let { stringResource(it) }
            TextButton(
                onClick = action.onClick,
                modifier =
                    Modifier
                        .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                        .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
            ) {
                Text(
                    text = stringResource(action.label),
                    style = SkwirlTheme.typography.labelLarge,
                    // With its own description the button is read once: the label's text is left out.
                    modifier = if (description == null) Modifier else Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}
