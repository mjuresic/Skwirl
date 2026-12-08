package com.mobile.skwirl.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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

// The unit is quieter than the Fraunces value so the number dominates (Inter 500, 15 sp).
private val UnitFontSize = 15.sp

/**
 * The value with its unit as a smaller, quieter span: "14" in the tile's numeral face, " km/h" in Inter. The plain text
 * is the same as [formatStatValue], so it reads and wraps the same.
 */
internal fun statValueText(
    value: String,
    unit: String?,
    unitStyle: SpanStyle,
): AnnotatedString {
    val text = formatStatValue(value, unit)
    return buildAnnotatedString {
        append(text)
        if (text.length > value.length) addStyle(unitStyle, value.length, text.length)
    }
}

/**
 * One metric (icon, label, value, unit) read by accessibility services as a single stop (VISUAL_DIRECTION.md §5): a
 * `tile` fill with 20 dp corners, a small label over a large Fraunces value, no border or shadow. At least 112 dp high, so
 * tiles in a row line up; give each tile the row's full height (`Modifier.fillMaxHeight()` in an intrinsic-height row) to
 * keep them equal when one has supporting text.
 *
 * @param value null when the metric is absent; the tile then says "Not available" and omits the unit.
 * @param iconRes optional 20 dp glyph before the label; decorative.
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
    @DrawableRes iconRes: Int? = null,
) {
    val spoken = contentDescription
    val scheme = SkwirlTheme.colorScheme
    val typography = SkwirlTheme.typography
    val spacing = SkwirlTheme.spacing
    Surface(
        modifier =
            modifier.semantics(mergeDescendants = true) {
                if (spoken != null) this.contentDescription = spoken
            },
        color = SkwirlTheme.colors.tile,
        contentColor = scheme.onSurface,
        shape = SkwirlTheme.shapes.largeIncreased,
    ) {
        Column(
            modifier =
                Modifier
                    .heightIn(min = SkwirlTheme.sizes.tileMinHeight)
                    .padding(spacing.space4),
        ) {
            // At least icon height, so labels line up across tiles with and without an icon.
            Row(
                modifier = Modifier.heightIn(min = SkwirlTheme.sizes.iconInline),
                horizontalArrangement = Arrangement.spacedBy(spacing.space2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
                        tint = scheme.onSurfaceVariant,
                    )
                }
                Text(text = label, style = typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(spacing.space2))
            if (value != null) {
                val unitStyle =
                    typography.titleMedium
                        .toSpanStyle()
                        .copy(fontSize = UnitFontSize, fontWeight = FontWeight.Medium, color = scheme.onSurfaceVariant)
                Text(text = statValueText(value, unit, unitStyle), style = typography.headlineMedium)
            } else {
                Text(
                    text = stringResource(R.string.ds_value_not_available),
                    style = typography.titleMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (supportingText != null) {
                Spacer(Modifier.height(spacing.space1))
                Text(text = supportingText, style = typography.bodyMedium.tabularFigures(), color = scheme.onSurfaceVariant)
            }
        }
    }
}
