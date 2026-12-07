package com.mobile.skwirl.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.tabularFigures

/** "62%" and "18°C" attach to the number; other units follow a space, where the line may wrap. */
internal fun formatStatValue(
    value: String,
    unit: String?,
): String =
    when {
        unit.isNullOrEmpty() -> value
        unit.startsWith("%") || unit.startsWith("°") -> value + unit
        else -> "$value $unit"
    }

/**
 * One metric (label, value, unit) read by accessibility services as a single stop.
 *
 * @param value null when the metric is absent; the tile then says "Not available" and omits the unit.
 * @param contentDescription spoken form with units in words, e.g. "Wind 14 kilometres per hour, gusts 31". When null
 *   the visible texts are read.
 */
@Composable
fun StatTile(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    unit: String? = null,
    supportingText: String? = null,
    contentDescription: String? = null,
) {
    val spoken = contentDescription
    Surface(
        modifier =
            modifier.semantics(mergeDescendants = true) {
                if (spoken != null) this.contentDescription = spoken
            },
        color = SkwirlTheme.colorScheme.surfaceContainerLow,
        shape = SkwirlTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(SkwirlTheme.spacing.space3),
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space1),
        ) {
            Text(
                text = label,
                style = SkwirlTheme.typography.labelMedium,
                color = SkwirlTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value?.let { formatStatValue(it, unit) } ?: stringResource(R.string.ds_value_not_available),
                style = SkwirlTheme.typography.titleMedium.tabularFigures(),
                color = SkwirlTheme.colorScheme.onSurface,
            )
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    style = SkwirlTheme.typography.bodyMedium.tabularFigures(),
                    color = SkwirlTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
