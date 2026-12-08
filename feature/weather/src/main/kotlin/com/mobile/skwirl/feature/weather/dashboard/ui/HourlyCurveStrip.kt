package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlColors
import com.mobile.skwirl.core.designsystem.theme.SkwirlSizes
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.HourUi
import kotlin.math.ceil

/** Bézier control points sit a third of a column from each hour, as for a cubic Hermite segment. */
private const val CONTROL_POINT_SPACING = 1f / 3f

/** The midnight rule sits on the boundary between two columns. */
private const val HALF_COLUMN = 0.5f

/**
 * The hourly curve strip (VISUAL_DIRECTION.md §6.1): 24 fixed columns in a non-lazy, horizontally scrolling [Row], so
 * one cached canvas behind the row draws the monotone temperature curve with its soft fill, the now marker, the
 * midnight rule and the precipitation bars. The canvas has no semantics; every column is one focusable node with the
 * full spoken text, and D-pad focus scrolls it into view with a focus ring.
 */
@Composable
internal fun HourlyCurveStrip(
    hours: List<HourUi>,
    daypartOf: (HourUi) -> Daypart,
    modifier: Modifier = Modifier,
    contentPadding: Dp = DashboardDimens.StripContentPadding,
) {
    val columnWidth = rememberHourColumnWidth(hours)
    val twoLineLabels = hours.any { it.startsTomorrow }
    val chart = remember(hours) { HourlyChartData.of(hours) }
    val bands = remember { ChartBands() }
    val colors = SkwirlTheme.colors
    val sizes = SkwirlTheme.sizes
    val entrance = rememberStripEntrance()
    Row(
        modifier =
            modifier
                .testTag(HOURLY_CHART_TAG)
                .horizontalScroll(rememberScrollState())
                .graphicsLayer { translationX = entrance.value * DashboardDimens.StripEntranceOffset.toPx() }
                .padding(PaddingValues(horizontal = contentPadding))
                .drawWithCache { drawChart(chart, bands, columnWidth.toPx(), colors, sizes) },
    ) {
        hours.forEachIndexed { index, hour ->
            HourColumn(
                hour = hour,
                width = columnWidth,
                twoLineLabels = twoLineLabels,
                daypart = daypartOf(hour),
                bands = bands.takeIf { index == 0 },
            )
        }
    }
}

/** Offsets of the curve and precipitation bands inside a column, written once at placement and read only in draw. */
private class ChartBands {
    val curveTop: MutableFloatState = mutableFloatStateOf(0f)
    val precipTop: MutableFloatState = mutableFloatStateOf(0f)
}

/** The strip arrives from 24 dp to the right and settles once (MOTION.md §4); not under reduced motion. */
@Composable
private fun rememberStripEntrance(): Animatable<Float, *> {
    val motion = SkwirlTheme.motion
    val offset = remember { Animatable(if (motion.reduced) 0f else 1f) }
    LaunchedEffect(Unit) { offset.animateTo(0f, motion.enter()) }
    return offset
}

/** Every column has the width of the widest label, at least 56 dp, so the scale grows with the font (§6.1). */
@Composable
private fun rememberHourColumnWidth(hours: List<HourUi>): Dp {
    val measurer = rememberTextMeasurer()
    val styles = SkwirlTheme.textStyles
    val density = LocalDensity.current
    val labels = hours.flatMap { hour -> hour.label().split('\n') }
    val values = hours.map { it.temperature.short() }
    val percents = hours.map { it.precipitationProbability.display() }
    return remember(labels, values, percents, density, styles) {
        fun widest(
            texts: List<String>,
            style: TextStyle,
        ) = texts.maxOfOrNull { measurer.measure(it, style, softWrap = false).size.width } ?: 0
        val widestPx =
            maxOf(
                widest(labels, styles.chartAxis.copy(fontWeight = FontWeight.SemiBold)),
                widest(values, styles.chartValue),
                widest(percents, styles.chartAxis),
            )
        val padding = DashboardDimens.HourColumnPadding * 2
        maxOf(DashboardDimens.HourColumnMin, with(density) { ceil(widestPx.toFloat()).toDp() } + padding)
    }
}

@Composable
private fun HourColumn(
    hour: HourUi,
    width: Dp,
    twoLineLabels: Boolean,
    daypart: Daypart,
    bands: ChartBands?,
) {
    val scheme = SkwirlTheme.colorScheme
    val styles = SkwirlTheme.textStyles
    val spoken = hour.spoken()
    val probability = hour.precipitationProbability
    Column(
        modifier =
            Modifier
                .width(width)
                .hourFocusRing(scheme.primary)
                .clearAndSetSemantics { contentDescription = spoken }
                .focusable(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            // With a two-line "Tomorrow / 00:00" label in the strip, one-line labels sit on the lower line, so the
            // times share a baseline and the icons below line up.
            text = hour.label().let { if (twoLineLabels && '\n' !in it) "\n$it" else it },
            style = styles.chartAxis,
            color = if (hour.isNow) scheme.primary else scheme.onSurfaceVariant,
            fontWeight = if (hour.isNow) FontWeight.SemiBold else null,
            textAlign = TextAlign.Center,
            minLines = if (twoLineLabels) 2 else 1,
            softWrap = false,
        )
        Spacer(Modifier.height(DashboardDimens.HourIconGap))
        WeatherIcon(
            type = hour.condition.iconType(),
            modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
            tint = scheme.onSurface,
            daypart = daypart,
        )
        Spacer(Modifier.height(DashboardDimens.HourIconGap))
        Text(text = hour.temperature.short(), style = styles.chartValue, color = scheme.onSurface, softWrap = false)
        Spacer(
            Modifier
                .height(DashboardDimens.CurveBand)
                .onPlaced { coordinates -> bands?.curveTop?.floatValue = coordinates.positionInParent().y },
        )
        Spacer(Modifier.height(DashboardDimens.PrecipGap))
        Spacer(
            Modifier
                .height(DashboardDimens.PrecipBand)
                .onPlaced { coordinates -> bands?.precipTop?.floatValue = coordinates.positionInParent().y },
        )
        Spacer(Modifier.height(DashboardDimens.PrecipLabelGap))
        Text(
            text = probability.display(),
            style = styles.chartAxis,
            color = if (probability == null || probability.value == 0) scheme.onSurfaceVariant else scheme.tertiary,
            softWrap = false,
        )
        Spacer(Modifier.height(SkwirlTheme.spacing.space2))
    }
}

/** A 3 dp `primary` ring with 12 dp corners around a focused hour column (§6.1); drawn only, never recomposes. */
@Composable
private fun Modifier.hourFocusRing(color: Color): Modifier {
    val width = SkwirlTheme.sizes.focusRingWidth
    var focused by remember { mutableStateOf(false) }
    return onFocusChanged { focused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (focused) {
                val stroke = width.toPx()
                drawRoundRect(
                    color = color,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(DashboardDimens.HourFocusRadius.toPx()),
                    style = Stroke(stroke),
                )
            }
        }
}

/** The numbers behind the drawing, computed once per hour list. */
private class HourlyChartData(
    val count: Int,
    val runs: List<CurveRun>,
    val precipitation: List<Int?>,
    val midnightIndex: Int,
    val nowKnown: Boolean,
) {
    companion object {
        fun of(hours: List<HourUi>): HourlyChartData {
            val celsius = hours.map { it.temperature?.celsius }
            val scale = curveScale(celsius)
            val fractions = celsius.map { value -> if (value == null || scale == null) null else scale.fraction(value) }
            return HourlyChartData(
                count = hours.size,
                runs = curveRuns(fractions),
                precipitation = hours.map { it.precipitationProbability?.value },
                midnightIndex = hours.indexOfFirst { it.startsTomorrow },
                nowKnown = hours.firstOrNull()?.let { it.isNow && it.temperature != null } == true,
            )
        }
    }
}

private fun CacheDrawScope.drawChart(
    chart: HourlyChartData,
    bands: ChartBands,
    columnWidth: Float,
    colors: SkwirlColors,
    sizes: SkwirlSizes,
): DrawResult {
    val sheet = colors.sheet
    val rtl = layoutDirection == LayoutDirection.Rtl
    val curveTop = bands.curveTop.floatValue
    val precipTop = bands.precipTop.floatValue
    val inset = DashboardDimens.CurveBandInset.toPx()
    val bandHeight = DashboardDimens.CurveBand.toPx()
    val curveBottom = curveTop + bandHeight
    val precipBand = DashboardDimens.PrecipBand.toPx()
    val precipBottom = precipTop + precipBand

    fun x(index: Float): Float {
        val ltr = index * columnWidth + columnWidth / 2
        return if (rtl) size.width - ltr else ltr
    }

    fun y(fraction: Float) = curveTop + inset + (1f - fraction) * (bandHeight - 2 * inset)

    val third = columnWidth * CONTROL_POINT_SPACING * (if (rtl) -1 else 1)
    val lines = chart.runs.map { run -> run.linePath(::x, ::y, third) }
    val fills =
        chart.runs
            .zip(lines)
            .filter { (run, _) -> run.values.size > 1 }
            .map { (run, line) -> run.fillPath(line, ::x, curveBottom) }
    val fillBrush =
        Brush.verticalGradient(
            0f to colors.chartTempLine.copy(alpha = CURVE_FILL_ALPHA),
            1f to colors.chartTempLine.copy(alpha = 0f),
            startY = curveTop,
            endY = curveBottom,
        )
    val stroke =
        Stroke(width = DashboardDimens.CurveStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val bars = precipitationBars(chart.precipitation, ::x, precipBottom, precipBand)
    val grid = DashboardDimens.GridLine.toPx()
    return onDrawBehind {
        fills.forEach { drawPath(it, fillBrush) }
        lines.forEach { drawPath(it, colors.chartTempLine, style = stroke) }
        chart.runs.filter { it.values.size == 1 }.forEach { run ->
            drawCircle(colors.chartTempLine, radius = stroke.width, center = Offset(x(run.firstIndex.toFloat()), y(run.values[0])))
        }
        if (chart.midnightIndex > 0) {
            val ruleX = x(chart.midnightIndex - HALF_COLUMN)
            drawLine(colors.chartGrid, Offset(ruleX, curveTop), Offset(ruleX, precipBottom), strokeWidth = grid)
        }
        drawLine(colors.chartGrid, Offset(0f, precipBottom), Offset(size.width, precipBottom), strokeWidth = grid)
        bars.forEach { drawPath(it, colors.chartPrecipBar) }
        val first = chart.runs.firstOrNull()
        if (chart.nowKnown && first != null && first.firstIndex == 0) {
            val center = Offset(x(0f), y(first.values[0]))
            // The same marker as on today's range bar.
            drawCircle(sheet, radius = sizes.rangeMarkerRing.toPx() / 2, center = center)
            drawCircle(colors.rangeMarkerCore, radius = sizes.rangeMarkerCore.toPx() / 2, center = center)
        }
    }
}

private fun CurveRun.linePath(
    x: (Float) -> Float,
    y: (Float) -> Float,
    third: Float,
): Path =
    Path().apply {
        moveTo(x(firstIndex.toFloat()), y(values[0]))
        segments.forEach { segment ->
            val x0 = x(segment.startIndex.toFloat())
            val x1 = x(segment.endIndex.toFloat())
            cubicTo(x0 + third, y(segment.control1), x1 - third, y(segment.control2), x1, y(segment.y1))
        }
    }

private fun CurveRun.fillPath(
    line: Path,
    x: (Float) -> Float,
    bottom: Float,
): Path =
    Path().apply {
        addPath(line)
        lineTo(x(lastIndex.toFloat()), bottom)
        lineTo(x(firstIndex.toFloat()), bottom)
        close()
    }

private fun CacheDrawScope.precipitationBars(
    probabilities: List<Int?>,
    x: (Float) -> Float,
    bottom: Float,
    band: Float,
): List<Path> {
    val width = DashboardDimens.PrecipBarWidth.toPx()
    val radius = CornerRadius(DashboardDimens.PrecipBarRadius.toPx())
    val minimum = DashboardDimens.PrecipBarMin.toPx()
    return probabilities.mapIndexedNotNull { index, probability ->
        val height = probability?.let { precipitationBarHeight(it, band, minimum) } ?: 0f
        if (height <= 0f) return@mapIndexedNotNull null
        val centre = x(index.toFloat())
        val corner = if (height < radius.y * 2) CornerRadius(height / 2) else radius
        Path().apply {
            addRoundRect(
                RoundRect(
                    left = centre - width / 2,
                    top = bottom - height,
                    right = centre + width / 2,
                    bottom = bottom,
                    topLeftCornerRadius = corner,
                    topRightCornerRadius = corner,
                    bottomRightCornerRadius = CornerRadius.Zero,
                    bottomLeftCornerRadius = CornerRadius.Zero,
                ),
            )
        }
    }
}
