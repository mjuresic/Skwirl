// Sample compositions shared by the @Preview functions and the JVM capture test (PreviewCaptureTest), so what is
// reviewed as PNG is exactly what the IDE previews show. Sample values and layout literals are invented demo data, not
// tokens (narrow scope, ADR-0005).
@file:Suppress("MagicNumber")

package com.mobile.skwirl.core.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobile.skwirl.core.designsystem.component.AtmosphereBackground
import com.mobile.skwirl.core.designsystem.component.BannerTone
import com.mobile.skwirl.core.designsystem.component.ErrorRetry
import com.mobile.skwirl.core.designsystem.component.HazardBadge
import com.mobile.skwirl.core.designsystem.component.HazardLevel
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.component.SkwirlAction
import com.mobile.skwirl.core.designsystem.component.StaleBanner
import com.mobile.skwirl.core.designsystem.component.StatTile
import com.mobile.skwirl.core.designsystem.component.StatusBanner
import com.mobile.skwirl.core.designsystem.component.TemperatureRangeBar
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.icon.WeatherIconType
import com.mobile.skwirl.core.designsystem.theme.Atmosphere
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.core.designsystem.theme.tabularFigures

@Composable
internal fun SectionHeaderSample() {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        SectionHeader(title = "Next 24 hours") {
            TextButton(onClick = {}) { Text("View as list", style = SkwirlTheme.typography.labelLarge) }
        }
        SectionHeader(title = "7 days")
    }
}

@Composable
internal fun StatTileGridSample() {
    val tiles: List<@Composable (Modifier) -> Unit> =
        listOf(
            { StatTile(label = "Humidity", value = "62", unit = "%", iconRes = SkwirlIcons.Droplet, modifier = it) },
            { StatTile(label = "Wind", value = "14", unit = "km/h", supportingText = "Gusts 31 km/h", modifier = it) },
            { StatTile(label = "Visibility", value = "10", unit = "km", supportingText = "At 14:00", modifier = it) },
            { StatTile(label = "UV index", value = null, modifier = it) },
        )
    if (isLargeFont()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { tiles.forEach { it(Modifier.fillMaxWidth()) } }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.chunked(2).forEach { pair ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

@Composable
internal fun HazardBadgeSample() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HazardLevel.entries.forEach { HazardBadge(level = it) }
        HazardBadge(level = HazardLevel.CAUTION, dataMissing = true)
    }
}

@Composable
internal fun StatusBannerSample() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {})
        StaleBanner(ageText = "2 h ago", timeText = "12:10", onRefresh = {}, refreshing = true)
        StatusBanner(
            title = "Couldn't refresh",
            detail = "Showing forecast from 12:10.",
            iconRes = SkwirlIcons.Error,
            action = SkwirlAction(label = "Retry", onClick = {}),
            tone = BannerTone.FAILURE,
        )
    }
}

@Composable
internal fun ErrorRetrySample() {
    ErrorRetry(
        title = "Couldn't load the forecast",
        message = "The weather service did not answer. Try again in a moment.",
        onRetry = {},
        secondaryAction = SkwirlAction(label = "Choose another place", onClick = {}),
    )
}

/** Range bars as the 7-day rows use them: tabular low and high around a shared-scale bar, today with its marker. */
@Composable
internal fun DayRangeRowsSample() {
    data class Day(
        val name: String,
        val low: Float?,
        val high: Float?,
        val current: Float? = null,
    )
    val days =
        listOf(
            Day("Today", 12f, 21f, current = 18f),
            Day("Tue", 11f, 17f),
            Day("Wed", 8f, 13f),
            Day("Thu", 15f, 15f),
            Day("Fri", null, null),
        )
    val tnum = SkwirlTheme.typography.bodyLarge.tabularFigures()
    Column {
        days.forEachIndexed { index, day ->
            if (index > 0) Spacer(Modifier.fillMaxWidth().height(1.dp).background(SkwirlTheme.colors.chartGrid))
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = day.name,
                    style = if (index == 0) SkwirlTheme.typography.titleMedium else SkwirlTheme.typography.bodyLarge,
                    modifier = Modifier.widthIn(min = 64.dp),
                )
                Text(
                    text = day.low?.let { "${it.toInt()}°" } ?: "—",
                    style = tnum,
                    color = SkwirlTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 36.dp),
                )
                Spacer(Modifier.width(12.dp))
                TemperatureRangeBar(
                    low = day.low,
                    high = day.high,
                    scaleMin = 8f,
                    scaleMax = 24f,
                    current = day.current,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = day.high?.let { "${it.toInt()}°" } ?: "—",
                    style = tnum.copy(fontWeight = SkwirlTheme.typography.titleMedium.fontWeight),
                    modifier = Modifier.widthIn(min = 36.dp),
                )
            }
        }
    }
}

@Composable
internal fun WeatherIconSample() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val night = listOf(WeatherIconType.CLEAR, WeatherIconType.PARTLY_CLOUDY).map { it to Daypart.NIGHT }
        val entries = WeatherIconType.entries.map { it to Daypart.DAY } + night
        entries.forEach { (type, daypart) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
                WeatherIcon(type = type, daypart = daypart, modifier = Modifier.size(32.dp))
                Text(
                    text = type.name.lowercase().replace('_', ' ') + if (daypart == Daypart.NIGHT) " (night)" else "",
                    style = SkwirlTheme.typography.labelMedium,
                    color = SkwirlTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Type roles, each set in its own face, for the type specimen preview. */
@Composable
internal fun TypeSpecimenSample() {
    val type = SkwirlTheme.typography
    val roles = SkwirlTheme.textStyles
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("18°", style = roles.heroNumeral)
        Text("Tile value 14 km/h", style = type.headlineMedium)
        Text("Split · Zagreb · Čakovec", style = type.headlineSmall)
        Text("Next 24 hours", style = type.titleLarge)
        Text("Partly cloudy", style = roles.heroCondition)
        Text("Banner title · Out of date", style = type.titleMedium)
        Text("Feels like 16°C · H 21° · L 12° · đ š ž č ć", style = type.bodyLarge)
        Text("Highest chance of precipitation: 60% at 17:00.", style = type.bodyMedium)
        Text("Forecast for 14:00 · Retrieved 12:10 · Open-Meteo ↗", style = type.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("18° 11° 7°", style = roles.chartValue)
            Text("Now 15:00 10% 60%", style = roles.chartAxis)
        }
        Text("Retry · Humidity", style = type.labelLarge)
        Text("Tile label · Wind", style = type.labelMedium)
    }
}
