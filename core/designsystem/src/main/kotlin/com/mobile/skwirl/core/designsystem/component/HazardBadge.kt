package com.mobile.skwirl.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.theme.HazardColors
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/** Forecast risk severity (TOKENS.md §2). [UNKNOWN] is its own level and is never shown as [LOW]. */
enum class HazardLevel(
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
    @param:DrawableRes internal val signRes: Int,
    @param:DrawableRes internal val markRes: Int,
) {
    LOW(R.string.ds_hazard_low, R.drawable.ds_ic_hazard_low, R.drawable.ds_ic_hazard_low_sign, R.drawable.ds_ic_hazard_low_mark),
    CAUTION(
        R.string.ds_hazard_caution,
        R.drawable.ds_ic_hazard_caution,
        R.drawable.ds_ic_hazard_caution_sign,
        R.drawable.ds_ic_hazard_caution_mark,
    ),
    HIGH(R.string.ds_hazard_high, R.drawable.ds_ic_hazard_high, R.drawable.ds_ic_hazard_high_sign, R.drawable.ds_ic_hazard_high_mark),
    UNKNOWN(
        R.string.ds_hazard_unknown,
        R.drawable.ds_ic_hazard_unknown,
        R.drawable.ds_ic_hazard_unknown_sign,
        R.drawable.ds_ic_hazard_unknown_mark,
    ),
}

/** The level's colours: [HazardColors.accent] for the sign, [HazardColors.container] behind the word. */
@Composable
fun HazardLevel.colors(): HazardColors =
    when (this) {
        HazardLevel.LOW -> SkwirlTheme.colors.hazardLow
        HazardLevel.CAUTION -> SkwirlTheme.colors.hazardCaution
        HazardLevel.HIGH -> SkwirlTheme.colors.hazardHigh
        HazardLevel.UNKNOWN -> SkwirlTheme.colors.hazardUnknown
    }

// VISUAL_DIRECTION.md §5: icon–word gap and vertical padding sit between the 4 and 8 dp grid steps.
private val IconGap = 6.dp
private val BadgeVerticalPadding = 6.dp

/**
 * The level as a small filled sign (V-014): a disc, triangle, octagon or rounded square in the accent colour with a
 * light mark cut into it, like a road sign. Shapes differ so the level never depends on colour; LOW keeps a level bar,
 * never a check mark (TOKENS.md §2). Decorative: the level is always written next to it.
 */
@Composable
fun HazardIcon(
    level: HazardLevel,
    modifier: Modifier = Modifier,
    size: Dp = SkwirlTheme.sizes.iconInline,
) {
    val colors = level.colors()
    Box(modifier.size(size)) {
        Icon(painterResource(level.signRes), contentDescription = null, modifier = Modifier.matchParentSize(), tint = colors.accent)
        Icon(painterResource(level.markRes), contentDescription = null, modifier = Modifier.matchParentSize(), tint = colors.container)
    }
}

/**
 * Severity as a filled sign, word and colour on a soft tinted pill (V-014), so it never depends on colour. Spoken as "Forecast risk: Caution"; inside a
 * parent that merges its descendants, that phrase joins the parent's node. Lists and alerts must add a reason as text.
 *
 * A pill on one line; when it wraps ("Some data missing", or the word at large font sizes) it becomes a 16 dp rounded
 * rectangle so the text keeps its padding. Not interactive, so it needs no 48 dp target (32 dp visual minimum).
 *
 * @param dataMissing a known level computed with inputs missing; adds "Some data missing". Ignored for UNKNOWN.
 */
@Composable
fun HazardBadge(
    level: HazardLevel,
    modifier: Modifier = Modifier,
    dataMissing: Boolean = false,
) {
    val colors = level.colors()
    val word = stringResource(level.labelRes)
    val showDataMissing = dataMissing && level != HazardLevel.UNKNOWN
    val spoken =
        stringResource(
            if (showDataMissing) R.string.ds_hazard_spoken_data_missing else R.string.ds_hazard_spoken,
            word,
        )
    var wordWraps by remember { mutableStateOf(false) }
    val spacing = SkwirlTheme.spacing
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        color = colors.container,
        contentColor = colors.onContainer,
        shape = if (showDataMissing || wordWraps) SkwirlTheme.shapes.large else CircleShape,
    ) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = SkwirlTheme.sizes.badgeMinHeight)
                    .padding(start = BadgeVerticalPadding, end = spacing.space3, top = BadgeVerticalPadding, bottom = BadgeVerticalPadding),
            horizontalArrangement = Arrangement.spacedBy(IconGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HazardIcon(level)
            Column {
                Text(
                    text = word,
                    style = SkwirlTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    onTextLayout = { wordWraps = it.lineCount > 1 },
                )
                if (showDataMissing) {
                    Text(text = stringResource(R.string.ds_hazard_data_missing), style = SkwirlTheme.typography.labelMedium)
                }
            }
        }
    }
}
