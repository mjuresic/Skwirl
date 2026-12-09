package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.component.TemperatureRangeBar
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.tabularFigures
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.DailyUi
import com.mobile.skwirl.feature.weather.dashboard.DayUi
import com.mobile.skwirl.feature.weather.dashboard.TemperatureScaleUi
import com.mobile.skwirl.feature.weather.dashboard.TemperatureUi
import kotlin.math.abs

/**
 * Daily forecast: one row per local date with icon, precipitation, low, the range bar on the week's shared scale and high.
 * Each row is one TalkBack node with the values in words; the bar and icons are decorative. The bars grow from their
 * low end the first time the section is seen for a place (MOTION.md §7), drawn only, and are full under reduced motion.
 */
@Composable
internal fun DailySection(
    daily: DailyUi,
    current: TemperatureUi?,
    revealKey: Any,
    modifier: Modifier = Modifier,
) {
    val reveal = rememberRangeReveal(revealKey, daily.days.size)
    BoxWithConstraints(modifier = modifier.fillMaxWidth().onVisibilityChanged(minFractionVisible = 0f) { reveal.visible = it }) {
        val layout = dayRowLayout(maxWidth, LocalDensity.current.fontScale, SkwirlTheme.sizes.rangeMinWidth, SkwirlTheme.sizes.iconControl)
        Column {
            val days = daily.days.size
            val title =
                if (days == 0) {
                    stringResource(R.string.weather_daily_empty_title)
                } else {
                    pluralStringResource(R.plurals.weather_daily_title, days, days)
                }
            SectionHeader(title = title)
            Spacer(Modifier.height(DashboardDimens.HeaderGap - SkwirlTheme.spacing.space2))
            if (daily.days.isEmpty()) {
                Text(
                    text = stringResource(R.string.weather_daily_empty),
                    style = SkwirlTheme.typography.bodyMedium,
                    color = SkwirlTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                daily.days.forEachIndexed { index, day ->
                    if (index > 0) Spacer(Modifier.fillMaxWidth().height(DashboardDimens.GridLine).background(SkwirlTheme.colors.chartGrid))
                    DayRow(day, daily.scale, current, layout, revealProgress = { reveal.progress(index) })
                }
            }
        }
    }
}

private class RangeReveal(
    val elapsed: Animatable<Float, *>,
    val enterMillis: Int,
) {
    var visible by mutableStateOf(false)

    fun progress(index: Int): Float = rowRevealProgress(index, elapsed.value, enterMillis)
}

@Composable
private fun rememberRangeReveal(
    key: Any,
    rows: Int,
): RangeReveal {
    val motion = SkwirlTheme.motion
    val total = (motion.enterMillis + RANGE_ROW_STAGGER_MILLIS * (rows - 1).coerceAtLeast(0)).toFloat()
    val reveal = remember(key) { RangeReveal(Animatable(if (motion.reduced) total else 0f), motion.enterMillis) }
    LaunchedEffect(reveal, reveal.visible, motion.reduced) {
        if (motion.reduced) {
            reveal.elapsed.snapTo(total)
        } else if (reveal.visible && reveal.elapsed.value < total) {
            val remaining = (total - reveal.elapsed.value).toInt()
            reveal.elapsed.animateTo(total, tween(durationMillis = remaining, easing = LinearEasing))
        }
    }
    return reveal
}

@Composable
private fun DayRow(
    day: DayUi,
    scale: TemperatureScaleUi?,
    current: TemperatureUi?,
    layout: DayRowLayout,
    revealProgress: () -> Float,
) {
    val spoken = day.spoken(current?.takeIf { day.currentMarker != null })
    val tight = layout == DayRowLayout.TIGHT
    val gap = if (tight) DashboardDimens.DayGapTight else DashboardDimens.DayGap
    val rowModifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = SkwirlTheme.sizes.rowMinHeight)
            .clearAndSetSemantics { contentDescription = spoken }
    if (layout == DayRowLayout.TWO_LINE) {
        Column(
            rowModifier.padding(vertical = SkwirlTheme.spacing.space3),
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap)) {
                DayLabel(day, Modifier.weight(1f))
                DayIcon(day)
                DayPrecipitation(day)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                DayLow(day, Modifier.widthIn(min = DashboardDimens.DayTemperatureTwoLine))
                Spacer(Modifier.width(DashboardDimens.DayGap))
                DayBar(day, scale, revealProgress, Modifier.weight(1f))
                Spacer(Modifier.width(DashboardDimens.DayGap))
                DayHigh(day, Modifier.widthIn(min = DashboardDimens.DayTemperatureTwoLine))
            }
        }
    } else {
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
            DayLabel(day, Modifier.width(if (tight) DashboardDimens.DayLabelMinTight else DashboardDimens.DayLabelMin))
            Spacer(Modifier.width(gap))
            DayIcon(day)
            Spacer(Modifier.width(gap))
            DayPrecipitation(day, Modifier.width(DashboardDimens.DayPrecip))
            Spacer(Modifier.width(gap))
            DayLow(day, Modifier.width(DashboardDimens.DayTemperature))
            Spacer(Modifier.width(gap))
            DayBar(day, scale, revealProgress, Modifier.weight(1f))
            Spacer(Modifier.width(gap))
            DayHigh(day, Modifier.width(DashboardDimens.DayTemperature))
        }
    }
}

@Composable
private fun DayLabel(
    day: DayUi,
    modifier: Modifier = Modifier,
) {
    Text(
        text = if (day.isToday) stringResource(R.string.weather_today) else day.weekdayShort,
        style = SkwirlTheme.typography.bodyLarge,
        fontWeight = if (day.isToday) FontWeight.SemiBold else null,
        color = SkwirlTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

@Composable
private fun DayIcon(day: DayUi) {
    WeatherIcon(
        type = day.condition.iconType(),
        modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
        tint = SkwirlTheme.colorScheme.onSurface,
    )
}

@Composable
private fun DayPrecipitation(
    day: DayUi,
    modifier: Modifier = Modifier,
) {
    val probability = day.precipitationProbability
    val scheme = SkwirlTheme.colorScheme
    val color = if (probability == null || probability.value == 0) scheme.onSurfaceVariant else scheme.tertiary
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space1, Alignment.End),
    ) {
        Icon(
            painter = painterResource(SkwirlIcons.Droplet),
            contentDescription = null,
            modifier = Modifier.size(DashboardDimens.DropletInline),
            tint = color,
        )
        Text(text = probability.display(), style = SkwirlTheme.typography.bodyMedium.tabularFigures(), color = color, softWrap = false)
    }
}

@Composable
private fun DayLow(
    day: DayUi,
    modifier: Modifier = Modifier,
) {
    Text(
        text = day.low.short(),
        style = SkwirlTheme.typography.bodyLarge.tabularFigures(),
        color = SkwirlTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        softWrap = false,
        modifier = modifier,
    )
}

@Composable
private fun DayHigh(
    day: DayUi,
    modifier: Modifier = Modifier,
) {
    Text(
        text = day.high.short(),
        style = SkwirlTheme.typography.bodyLarge.tabularFigures(),
        fontWeight = FontWeight.SemiBold,
        color = SkwirlTheme.colorScheme.onSurface,
        textAlign = TextAlign.Start,
        softWrap = false,
        modifier = modifier,
    )
}

@Composable
private fun DayBar(
    day: DayUi,
    scale: TemperatureScaleUi?,
    revealProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val bar = day.rangeBar
    // The UI layer already placed the range on the shared 0..1 scale; the marker uses the same fractions.
    TemperatureRangeBar(
        low = bar?.start.takeIf { scale != null },
        high = bar?.end.takeIf { scale != null },
        scaleMin = 0f,
        scaleMax = 1f,
        current = day.currentMarker,
        contentDescription = null,
        revealProgress = revealProgress,
        modifier = modifier,
    )
}

/** SCREENS.md §1.5 item 6: "Tuesday, rain, low 11, high 17 degrees Celsius, 60 percent chance of precipitation." */
@Composable
private fun DayUi.spoken(current: TemperatureUi?): String {
    val name = if (isToday) stringResource(R.string.weather_today) else weekdayName
    val lowText =
        low?.let { pluralStringResource(R.plurals.weather_spoken_low, abs(it.degrees), it.degrees) }
            ?: stringResource(R.string.weather_spoken_low_missing)
    val highText =
        high?.let { pluralStringResource(R.plurals.weather_spoken_high, abs(it.degrees), it.degrees) }
            ?: stringResource(R.string.weather_spoken_high_missing)
    val text =
        stringResource(
            R.string.weather_spoken_day,
            name,
            stringResource(condition.labelRes()).lowercase(),
            lowText,
            highText,
            precipitationProbability.spokenPrecipitation(),
        )
    val currently = current?.let { pluralStringResource(R.plurals.weather_spoken_currently, abs(it.degrees), it.degrees) }
    return if (currently == null) text else "$text $currently"
}
