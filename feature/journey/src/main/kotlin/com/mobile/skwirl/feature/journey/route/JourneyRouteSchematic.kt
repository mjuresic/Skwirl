package com.mobile.skwirl.feature.journey.route

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobile.skwirl.core.designsystem.component.HazardIcon
import com.mobile.skwirl.core.designsystem.component.colors
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.checkpoints.labelRes
import com.mobile.skwirl.feature.journey.checkpoints.level
import com.mobile.skwirl.feature.journey.planner.labelRes

internal const val JOURNEY_SCHEMATIC_TAG = "journey-route-schematic"

@Composable
internal fun JourneyRouteSchematic(
    schematic: RouteSchematic,
    selectedCheckpointId: Long?,
    modifier: Modifier = Modifier,
) {
    val colors = SkwirlTheme.colors
    val strokes =
        mapOf(
            Severity.LOW to SchematicStroke(colors.hazardLow.accent),
            Severity.CAUTION to SchematicStroke(colors.hazardCaution.accent, dash = 10.dp, gap = 3.dp),
            Severity.HIGH to SchematicStroke(colors.hazardHigh.accent, dash = 5.dp, gap = 3.dp),
            Severity.UNKNOWN to SchematicStroke(colors.hazardUnknown.accent, dash = 2.dp, gap = 3.dp),
        )
    val marker = SkwirlTheme.colorScheme.onSurface
    val markerFill = SkwirlTheme.colorScheme.surface
    val selectedCheckpoint = schematic.selectedCheckpoint(selectedCheckpointId)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        Text(stringResource(R.string.journey_route_schematic), style = SkwirlTheme.typography.titleMedium)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .testTag(JOURNEY_SCHEMATIC_TAG)
                .clearAndSetSemantics {},
        ) {
            val inset = 10.dp.toPx().coerceAtMost(center.x)
            val usableWidth = size.width - 2 * inset

            val hazardY = size.height * HAZARD_LANE_FRACTION
            val markerY = size.height * MARKER_LANE_FRACTION

            fun point(
                fraction: Float,
                y: Float,
            ) = Offset(inset + usableWidth * fraction, y)

            drawLine(marker.copy(alpha = 0.35f), point(0f, hazardY), point(1f, hazardY), strokeWidth = 2.dp.toPx())
            schematic.segments.forEach { segment ->
                drawSchematicStroke(strokes.getValue(segment.severity), point(segment.start, hazardY), point(segment.end, hazardY))
            }
            schematic.checkpoints.forEach { checkpoint ->
                val position = point(checkpoint.fraction, markerY)
                drawCircle(marker, radius = 2.dp.toPx(), center = position)
            }
            selectedCheckpoint?.let {
                val position = point(it.fraction, markerY)
                drawCircle(markerFill, radius = 7.dp.toPx(), center = position)
                drawCircle(marker, radius = 7.dp.toPx(), center = position, style = Stroke(width = 2.dp.toPx()))
                drawCircle(marker, radius = 3.dp.toPx(), center = position)
            }
        }
        SchematicLegend(strokes)
    }
}

/** Each level as a small tinted pill (V-014): its sign, its word and the line pattern it draws on the band. */
@Composable
private fun SchematicLegend(strokes: Map<Severity, SchematicStroke>) {
    val spacing = SkwirlTheme.spacing
    FlowRow(
        modifier = Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(spacing.space2),
        verticalArrangement = Arrangement.spacedBy(spacing.space2),
    ) {
        for ((severity, stroke) in strokes) {
            val level = severity.level()
            val colors = level.colors()
            Row(
                modifier =
                    Modifier
                        .background(colors.container, CircleShape)
                        .padding(start = spacing.space1, end = spacing.space3, top = spacing.space1, bottom = spacing.space1),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space2),
            ) {
                HazardIcon(level, size = LegendIcon)
                Text(stringResource(level.labelRes), style = SkwirlTheme.typography.labelMedium, color = colors.onContainer)
                Canvas(Modifier.width(LegendSwatch).height(LegendIcon)) {
                    drawSchematicStroke(stroke, Offset(0f, center.y), Offset(size.width, center.y), width = 3.dp)
                }
            }
        }
    }
}

private val LegendIcon = 16.dp
private val LegendSwatch = 18.dp

private data class SchematicStroke(
    val color: Color,
    val dash: Dp = 0.dp,
    val gap: Dp = 0.dp,
)

private fun DrawScope.drawSchematicStroke(
    stroke: SchematicStroke,
    start: Offset,
    end: Offset,
    width: Dp = 5.dp,
) {
    val effect = if (stroke.dash > 0.dp) PathEffect.dashPathEffect(floatArrayOf(stroke.dash.toPx(), stroke.gap.toPx())) else null
    drawLine(stroke.color, start, end, strokeWidth = width.toPx(), pathEffect = effect)
}

/** The hazard band and checkpoint markers use separate lanes so dense markers never cover a hazard segment. */
private const val HAZARD_LANE_FRACTION = 0.25f
private const val MARKER_LANE_FRACTION = 0.75f
