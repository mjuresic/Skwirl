package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.core.designsystem.theme.tabularFigures
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.HourUi
import com.mobile.skwirl.feature.weather.dashboard.HourlyUi
import com.mobile.skwirl.feature.weather.dashboard.PrecipitationSummaryUi

// Traversal indices inside the hourly section; the heading keeps the default 0.
internal const val SUMMARY_ORDER = 1f
internal const val TOGGLE_ORDER = 2f
internal const val HOURS_ORDER = 3f
private const val HOURS_END_ORDER = 4f

/** Test tags of the two hourly views. */
internal const val HOURLY_CHART_TAG = "hourlyChart"
internal const val HOURLY_LIST_TAG = "hourlyList"

/**
 * "Next 24 hours" (SCREENS.md §1.3): heading with the "View as list" / "View as chart" toggle, the precipitation summary,
 * then the curve strip or the list. Both views give one TalkBack node per hour with the same text, so the curve is never
 * the only way to read a value.
 *
 * @param horizontalPadding the sheet's side padding; the strip scrolls edge to edge and pads its own content.
 */
@Composable
internal fun HourlySection(
    hourly: HourlyUi,
    showList: Boolean,
    onToggleView: () -> Unit,
    daypartOf: (HourUi) -> Daypart,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = SkwirlTheme.spacing.space4,
) {
    val motion = SkwirlTheme.motion
    // TalkBack and keyboard order: heading, summary, toggle, then the hours (SCREENS.md §1.5 item 5), although the
    // toggle sits beside the heading.
    Column(modifier = modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
        HourlyHeader(hourly, showList, onToggleView, Modifier.padding(horizontal = horizontalPadding))
        if (hourly.hours.isEmpty()) {
            Spacer(Modifier.height(SkwirlTheme.spacing.space2))
            val expiredMessage =
                hourly.forecastEndsAt?.let { stringResource(R.string.weather_hourly_expired_ended, it.display()) }
                    ?: stringResource(R.string.weather_hourly_empty)
            Text(
                text = expiredMessage,
                style = SkwirlTheme.typography.bodyMedium,
                color = SkwirlTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .padding(horizontal = horizontalPadding)
                        .semantics { traversalIndex = HOURS_END_ORDER },
            )
        } else {
            Spacer(Modifier.height(SkwirlTheme.spacing.space4))
            AnimatedContent(
                targetState = showList,
                modifier =
                    Modifier.semantics {
                        isTraversalGroup = true
                        traversalIndex = HOURS_ORDER
                    },
                transitionSpec = {
                    (fadeIn(motion.standard()) togetherWith fadeOut(motion.standard()))
                        .using(if (motion.reduced) null else SizeTransform(clip = false))
                },
                label = "hourlyView",
            ) { list ->
                if (list) {
                    HourlyList(hourly.hours, daypartOf, Modifier.padding(horizontal = horizontalPadding))
                } else {
                    HourlyCurveStrip(hourly.hours, daypartOf, contentPadding = horizontalPadding)
                }
            }
            hourly.forecastEndsAt?.let { end ->
                Text(
                    text = stringResource(R.string.weather_forecast_ends, end.display()),
                    style = SkwirlTheme.typography.bodyMedium,
                    color = SkwirlTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .padding(horizontal = horizontalPadding, vertical = SkwirlTheme.spacing.space2)
                            .semantics { traversalIndex = HOURS_END_ORDER },
                )
            }
        }
    }
}

/** Heading with the view toggle, then the precipitation summary. */
@Composable
private fun HourlyHeader(
    hourly: HourlyUi,
    showList: Boolean,
    onToggleView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(
            title = stringResource(R.string.weather_hourly_title),
            action =
                if (hourly.hours.isNotEmpty()) {
                    {
                        TextButton(
                            onClick = onToggleView,
                            modifier =
                                Modifier
                                    .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                                    .semantics { traversalIndex = TOGGLE_ORDER },
                        ) {
                            Text(
                                text = stringResource(if (showList) R.string.weather_view_as_chart else R.string.weather_view_as_list),
                                style = SkwirlTheme.typography.labelLarge,
                            )
                        }
                    }
                } else {
                    null
                },
        )
        hourly.precipitationSummary?.let { summary ->
            Text(
                text = summary.text(),
                style = SkwirlTheme.typography.bodyMedium,
                color = SkwirlTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { traversalIndex = SUMMARY_ORDER },
            )
        }
    }
}

@Composable
private fun PrecipitationSummaryUi.text(): String =
    when (this) {
        PrecipitationSummaryUi.NoneExpected -> {
            stringResource(R.string.weather_hourly_none)
        }

        is PrecipitationSummaryUi.Peak -> {
            val res = if (hour.isTomorrow) R.string.weather_hourly_peak_tomorrow else R.string.weather_hourly_peak
            stringResource(res, probability.text, hour.time)
        }
    }

/** The list alternative: one row per hour, wrapping at large font instead of scrolling sideways. */
@Composable
private fun HourlyList(
    hours: List<HourUi>,
    daypartOf: (HourUi) -> Daypart,
    modifier: Modifier = Modifier,
) {
    val twoLine = isLargeFont()
    Column(modifier = modifier.testTag(HOURLY_LIST_TAG)) {
        hours.forEachIndexed { index, hour ->
            if (index > 0) Spacer(Modifier.fillMaxWidth().height(DashboardDimens.GridLine).background(SkwirlTheme.colors.chartGrid))
            val spoken = hour.spoken()
            val rowModifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = SkwirlTheme.sizes.rowMinHeight)
                    .clearAndSetSemantics { contentDescription = spoken }
            if (twoLine) {
                // Large font: time, temperature and chance on the first line, the condition with its icon below, so
                // words wrap whole instead of breaking in a narrow middle column.
                Column(
                    modifier = rowModifier.padding(vertical = SkwirlTheme.spacing.space3),
                    verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space1),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
                    ) {
                        HourTime(hour, Modifier.weight(1f))
                        HourTemperature(hour)
                        // A shared minimum keeps the temperatures in one column when a percentage is shorter.
                        PrecipitationValue(hour, Modifier.widthIn(min = DashboardDimens.DayPrecip * 2))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
                    ) {
                        HourIcon(hour, daypartOf(hour))
                        HourCondition(hour, Modifier.weight(1f))
                    }
                }
            } else {
                Row(
                    modifier = rowModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
                ) {
                    HourTime(hour, Modifier.widthIn(min = DashboardDimens.DayLabelMin))
                    HourIcon(hour, daypartOf(hour))
                    HourCondition(hour, Modifier.weight(1f))
                    HourTemperature(hour)
                    PrecipitationValue(hour, Modifier.widthIn(min = DashboardDimens.DayPrecip))
                }
            }
        }
    }
}

@Composable
private fun HourTime(
    hour: HourUi,
    modifier: Modifier = Modifier,
) {
    val scheme = SkwirlTheme.colorScheme
    Text(
        text = hour.label().replace('\n', ' '),
        style = SkwirlTheme.typography.bodyLarge.tabularFigures(),
        color = if (hour.isNow) scheme.primary else scheme.onSurface,
        fontWeight = if (hour.isNow) FontWeight.SemiBold else null,
        modifier = modifier,
    )
}

@Composable
private fun HourIcon(
    hour: HourUi,
    daypart: Daypart,
) {
    WeatherIcon(
        type = hour.condition.iconType(),
        modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
        tint = SkwirlTheme.colorScheme.onSurface,
        daypart = daypart,
    )
}

@Composable
private fun HourCondition(
    hour: HourUi,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(hour.condition.labelRes()),
        style = SkwirlTheme.typography.bodyMedium,
        color = SkwirlTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun HourTemperature(hour: HourUi) {
    Text(
        text = hour.temperature.short(),
        style = SkwirlTheme.typography.bodyLarge.tabularFigures(),
        fontWeight = FontWeight.SemiBold,
        color = SkwirlTheme.colorScheme.onSurface,
        softWrap = false,
    )
}

@Composable
private fun PrecipitationValue(
    hour: HourUi,
    modifier: Modifier = Modifier,
) {
    val probability = hour.precipitationProbability
    val color =
        if (probability == null ||
            probability.value == 0
        ) {
            SkwirlTheme.colorScheme.onSurfaceVariant
        } else {
            SkwirlTheme.colorScheme.tertiary
        }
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
