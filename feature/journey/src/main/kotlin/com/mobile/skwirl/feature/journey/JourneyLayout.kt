package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.component.HazardIcon
import com.mobile.skwirl.core.designsystem.component.HazardLevel
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.journey.checkpoints.level
import com.mobile.skwirl.feature.journey.planner.journeyButton

internal val JourneySheetMaxWidth = 720.dp
internal val JourneyCardShape = RoundedCornerShape(24.dp)
private const val EXPANDED_DEGREES = 180f

/** Every sheet item shares one readable column, centred on wide windows. */
@Composable
internal fun Modifier.journeySheetItem(): Modifier =
    widthIn(max = JourneySheetMaxWidth)
        .fillMaxWidth()
        .padding(horizontal = SkwirlTheme.spacing.space4)

/** A borderless tile card on the sheet, like the Weather detail tiles. */
@Composable
internal fun JourneyCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier = modifier.fillMaxWidth(), shape = JourneyCardShape, color = SkwirlTheme.colors.tile) {
        Column(
            modifier = Modifier.padding(SkwirlTheme.spacing.space4),
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
            content = content,
        )
    }
}

/** A "More / Fewer" toggle; the label itself says which way it goes, so no extra state is announced. */
@Composable
internal fun JourneyExpander(
    expanded: Boolean,
    toggle: () -> Unit,
    collapsedLabel: String,
    expandedLabel: String,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = toggle, modifier = modifier.journeyButton()) {
        Text(if (expanded) expandedLabel else collapsedLabel)
        Icon(
            painter = painterResource(R.drawable.journey_ic_expand),
            contentDescription = null,
            modifier = Modifier.padding(start = SkwirlTheme.spacing.space1).size(18.dp).rotate(if (expanded) EXPANDED_DEGREES else 0f),
        )
    }
}

/** A hazard reason: the level's sign (V-014) and one line of text. */
@Composable
internal fun JourneyHazardLine(
    level: HazardLevel,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HazardIcon(level)
        Text(text, style = SkwirlTheme.typography.bodyMedium)
    }
}

/** A small icon and one line of text: notes, reasons and times instead of label-value prose. */
@Composable
internal fun JourneyIconLine(
    iconRes: Int,
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = SkwirlTheme.colorScheme.onSurfaceVariant,
    color: Color = Color.Unspecified,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(SkwirlTheme.sizes.iconInline), tint = tint)
        Text(text, style = SkwirlTheme.typography.bodyMedium, color = color)
    }
}
