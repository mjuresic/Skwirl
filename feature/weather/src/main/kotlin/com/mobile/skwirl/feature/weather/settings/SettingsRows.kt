package com.mobile.skwirl.feature.weather.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.buttonLabel

/**
 * The frame of a tappable row: the page margin outside the focus ring, the same inset inside, at least 56 dp tall, with
 * the row's own [interaction] between them.
 */
@Composable
internal fun Modifier.rowFrame(interaction: Modifier.() -> Modifier): Modifier =
    fillMaxWidth()
        .padding(horizontal = SkwirlTheme.spacing.space2)
        .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
        .clip(SkwirlTheme.shapes.large)
        .interaction()
        .heightIn(min = SkwirlTheme.sizes.rowMinHeight)
        .padding(horizontal = SkwirlTheme.spacing.space2, vertical = SkwirlTheme.spacing.space2)

@Composable
private fun ColumnScope.Texts(
    title: String,
    detail: String?,
    enabled: Boolean = true,
) {
    Text(
        text = title,
        style = SkwirlTheme.typography.bodyLarge,
        // A disabled row keeps readable text; its state is spoken.
        color = if (enabled) SkwirlTheme.colorScheme.onSurface else SkwirlTheme.colorScheme.onSurfaceVariant,
    )
    if (detail != null) {
        Text(text = detail, style = SkwirlTheme.typography.bodyMedium, color = SkwirlTheme.colorScheme.onSurfaceVariant)
    }
}

/** One node with the switch role and its on/off state; the whole row toggles. */
@Composable
internal fun SwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier.rowFrame {
                toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) { Texts(title, detail, enabled) }
        Spacer(Modifier.width(SkwirlTheme.spacing.space3))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
internal fun ActionRow(
    title: String,
    detail: String,
    enabled: Boolean,
    focus: FocusRequester,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier.rowFrame {
                focusRequester(focus).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            },
        verticalArrangement = Arrangement.Center,
    ) { Texts(title, detail, enabled) }
}

/** A web address as text; spoken "Open-Meteo website, https://…, button, double tap to open in browser". */
@Composable
internal fun LinkRow(
    @StringRes label: Int,
    url: String,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(label)
    val spoken = stringResource(R.string.settings_link_description, name, url)
    val action = stringResource(R.string.settings_link_action)
    Column(
        modifier =
            modifier.rowFrame {
                clickable(role = Role.Button, onClickLabel = action) { onOpen(url) }
                    .clearAndSetSemantics { contentDescription = spoken }
            },
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = name, style = SkwirlTheme.typography.labelLarge, color = SkwirlTheme.colorScheme.primary)
        Text(
            text = stringResource(R.string.weather_external_link, url),
            style = SkwirlTheme.typography.bodySmall,
            color = SkwirlTheme.colorScheme.primary,
        )
    }
}

/** Text only, read as one item. */
@Composable
internal fun InfoRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    note: String? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = SkwirlTheme.spacing.space4, vertical = SkwirlTheme.spacing.space2),
    ) {
        Texts(title, detail)
        if (note != null) {
            Text(
                text = note,
                modifier = Modifier.padding(top = SkwirlTheme.spacing.space1),
                style = SkwirlTheme.typography.labelLarge,
                color = SkwirlTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun InfoRow(
    @StringRes title: Int,
    @StringRes detail: Int,
) = InfoRow(stringResource(title), detail = stringResource(detail))

/** A failed action under its row: announced politely, with Retry. Wraps at large font. */
@Composable
internal fun InlineFailure(
    @StringRes message: Int,
    @StringRes retryDescription: Int,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(retryDescription)
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = SkwirlTheme.spacing.space4),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(message),
            style = SkwirlTheme.typography.bodyMedium,
            color = SkwirlTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.skwirlFocusRing(SkwirlTheme.colorScheme.primary).buttonLabel(description, onRetry),
        ) {
            Text(stringResource(R.string.weather_action_retry))
        }
    }
}
