package com.mobile.skwirl.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.R
import com.mobile.skwirl.core.designsystem.theme.HazardColors
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/** Forecast risk severity (TOKENS.md §2). [UNKNOWN] is its own level and is never shown as [LOW]. */
enum class HazardLevel(
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    LOW(R.string.ds_hazard_low, R.drawable.ds_ic_hazard_low),
    CAUTION(R.string.ds_hazard_caution, R.drawable.ds_ic_hazard_caution),
    HIGH(R.string.ds_hazard_high, R.drawable.ds_ic_hazard_high),
    UNKNOWN(R.string.ds_hazard_unknown, R.drawable.ds_ic_hazard_unknown),
}

@Composable
private fun HazardLevel.colors(): HazardColors =
    when (this) {
        HazardLevel.LOW -> SkwirlTheme.colors.hazardLow
        HazardLevel.CAUTION -> SkwirlTheme.colors.hazardCaution
        HazardLevel.HIGH -> SkwirlTheme.colors.hazardHigh
        HazardLevel.UNKNOWN -> SkwirlTheme.colors.hazardUnknown
    }

/**
 * Severity as icon shape, word and colour, so it never depends on colour. Spoken as "Forecast risk: Caution"; inside a
 * parent that merges its descendants, that phrase joins the parent's node. Lists and alerts must add a reason as text.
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
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        color = colors.container,
        contentColor = colors.onContainer,
        shape = SkwirlTheme.shapes.small,
        border = BorderStroke(1.dp, colors.accent),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SkwirlTheme.spacing.space2, vertical = SkwirlTheme.spacing.space1),
            horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(level.iconRes),
                contentDescription = null,
                modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
                tint = colors.accent,
            )
            Column {
                Text(text = word, style = SkwirlTheme.typography.labelLarge)
                if (showDataMissing) {
                    Text(text = stringResource(R.string.ds_hazard_data_missing), style = SkwirlTheme.typography.labelMedium)
                }
            }
        }
    }
}
