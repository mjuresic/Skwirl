package com.mobile.skwirl.feature.weather.location

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = margin - inset)
                    .focusRequester(press.focus)
                    .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                    .clip(SkwirlTheme.shapes.large)
                    .testTag(LOCATION_ENTRY_TAG)
                    .clickable(enabled = controls.state != CurrentLocationState.LOCATING, role = Role.Button, onClick = press.onClick)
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
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(
            onClick = press.onClick,
            enabled = controls.state != CurrentLocationState.LOCATING,
            modifier =
                Modifier
                    .focusRequester(press.focus)
                    .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                    .testTag(LOCATION_ENTRY_TAG),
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
    val onClick: () -> Unit,
)

/**
 * A tap puts the keyboard away and leaves focus on the entry, so that after the permission dialog the keyboard does not
 * come back over the message and keyboard users are where they were.
 */
@Composable
private fun rememberUseLocation(controls: CurrentLocationControls): UseLocationPress {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return UseLocationPress(focus) {
        keyboard?.hide()
        focusManager.clearFocus()
        focus.requestFocus()
        controls.onUse()
    }
}

private class LocationAction(
    val label: Int,
    val description: Int,
    val onClick: () -> Unit,
)

private class LocationMessage(
    val text: Int,
    val actions: List<LocationAction> = emptyList(),
)

private fun message(controls: CurrentLocationControls): LocationMessage? {
    val retry = LocationAction(DesignR.string.ds_action_retry, R.string.location_retry_description, controls.onUse)
    return when (controls.state) {
        CurrentLocationState.IDLE -> {
            null
        }

        CurrentLocationState.RATIONALE -> {
            LocationMessage(
                R.string.location_rationale,
                listOf(
                    LocationAction(R.string.location_continue, R.string.location_continue_description, controls.onContinue),
                    LocationAction(R.string.location_not_now, R.string.location_not_now, controls.onCancel),
                ),
            )
        }

        CurrentLocationState.LOCATING -> {
            LocationMessage(
                R.string.location_finding,
                listOf(LocationAction(R.string.location_cancel, R.string.location_cancel_description, controls.onCancel)),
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
                        R.string.location_open_settings_description,
                        controls.onOpenAppSettings,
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
                        R.string.location_open_location_settings_description,
                        controls.onOpenLocationSettings,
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
            val description = stringResource(action.description)
            TextButton(
                onClick = action.onClick,
                modifier =
                    Modifier
                        .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                        .semantics { contentDescription = description },
            ) {
                Text(stringResource(action.label), style = SkwirlTheme.typography.labelLarge)
            }
        }
    }
}
