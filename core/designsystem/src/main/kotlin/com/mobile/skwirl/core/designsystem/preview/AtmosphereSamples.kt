// Atmosphere sample compositions shared by the @Preview functions and the JVM capture test (PreviewCaptureTest), so what is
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

/** A representative condition per atmosphere, for samples only. */
internal fun Atmosphere.sampleCondition(daypart: Daypart): Pair<WeatherIconType, String> =
    when (this) {
        Atmosphere.CLEAR -> WeatherIconType.CLEAR to if (daypart == Daypart.NIGHT) "Clear" else "Sunny"
        Atmosphere.PARTLY_CLOUDY -> WeatherIconType.PARTLY_CLOUDY to "Partly cloudy"
        Atmosphere.CLOUDY -> WeatherIconType.CLOUDY to "Overcast"
        Atmosphere.FOG -> WeatherIconType.FOG to "Fog"
        Atmosphere.RAIN -> WeatherIconType.RAIN to "Moderate rain"
        Atmosphere.SNOW -> WeatherIconType.SNOW to "Light snow"
        Atmosphere.THUNDERSTORM -> WeatherIconType.THUNDERSTORM to "Thunderstorm"
        Atmosphere.UNKNOWN -> WeatherIconType.UNKNOWN to "Condition not available"
    }

/** Hero readings that agree with each other and with the sky (temperature, feels-like, high, low, forecast hour). */
internal data class SampleReading(
    val temperature: String,
    val feelsLike: String,
    val high: String,
    val low: String,
    val forecastHour: String,
    val localTime: String,
    val retrieved: String,
) {
    val cold: Boolean get() = temperature.startsWith("−")
}

private val WarmDay = SampleReading("18", "16", "21", "12", "14:00", "14:20", "14:10")
private val SnowDay = SampleReading("−1", "−4", "1", "−3", "14:00", "14:20", "14:10")
private val ColdNight = SampleReading("−3", "−6", "2", "−5", "22:00", "22:40", "22:30")
private val MildWetNight = SampleReading("9", "7", "13", "8", "22:00", "22:40", "22:30")

/** Rain and storms stay above freezing (freezing rain is its own condition); snow and clear nights are cold. */
internal fun Atmosphere.sampleReading(daypart: Daypart): SampleReading =
    when {
        daypart == Daypart.NIGHT && (this == Atmosphere.RAIN || this == Atmosphere.THUNDERSTORM) -> MildWetNight
        daypart == Daypart.NIGHT -> ColdNight
        this == Atmosphere.SNOW -> SnowDay
        else -> WarmDay
    }

/**
 * A hero on the atmosphere, as VISUAL_DIRECTION.md §4.1 lays it out: start-aligned, Fraunces numeral with an acorn
 * degree glyph, 64 dp condition icon at the end (moved above the condition at large font). Only `hero*` colours.
 */
@Composable
internal fun AtmosphereHeroSample(
    atmosphere: Atmosphere,
    daypart: Daypart,
    modifier: Modifier = Modifier,
    bottomSpace: Dp = 32.dp,
) {
    val colors = SkwirlTheme.colors
    val (icon, condition) = atmosphere.sampleCondition(daypart)
    val reading = atmosphere.sampleReading(daypart)
    val largeFont = isLargeFont()
    val time = "${reading.localTime} · Mon 7 Dec"
    AtmosphereBackground(atmosphere = atmosphere, daypart = daypart, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = bottomSpace)) {
            Text(text = "Split", style = SkwirlTheme.typography.headlineSmall, color = colors.heroOn)
            Spacer(Modifier.height(16.dp))
            Text(text = time, style = SkwirlTheme.typography.bodyMedium, color = colors.heroOnVariant)
            Spacer(Modifier.height(4.dp))
            val numeral =
                buildAnnotatedString {
                    append(reading.temperature)
                    withStyle(SpanStyle(color = colors.heroAccent)) { append("°") }
                }
            val heroStyle = SkwirlTheme.textStyles.heroNumeral
            if (largeFont) {
                WeatherIcon(type = icon, daypart = daypart, tint = colors.heroOn, modifier = Modifier.size(64.dp))
                Text(
                    text = numeral,
                    style = heroStyle,
                    color = colors.heroOn,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 44.sp, maxFontSize = heroStyle.fontSize),
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = numeral, style = heroStyle, color = colors.heroOn, modifier = Modifier.weight(1f))
                    WeatherIcon(type = icon, daypart = daypart, tint = colors.heroOn, modifier = Modifier.size(64.dp))
                }
            }
            Text(text = condition, style = SkwirlTheme.textStyles.heroCondition, color = colors.heroOn)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Feels like ${reading.feelsLike}°C · H ${reading.high}° · L ${reading.low}°",
                style = SkwirlTheme.typography.bodyLarge,
                color = colors.heroOn,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Forecast for ${reading.forecastHour} · Retrieved ${reading.retrieved} · Open-Meteo",
                style = SkwirlTheme.typography.bodySmall,
                color = colors.heroOnVariant,
            )
        }
    }
}

/** The hero with the content sheet rising 48 dp into the atmosphere, holding real components (VISUAL_DIRECTION.md §4.1). */
@Composable
internal fun AtmosphereInContextSample(
    atmosphere: Atmosphere,
    daypart: Daypart,
    modifier: Modifier = Modifier,
) {
    val colors = SkwirlTheme.colors
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(modifier = modifier.background(SkwirlTheme.colorScheme.background)) {
        AtmosphereHeroSample(atmosphere, daypart, bottomSpace = 32.dp + 48.dp)
        CompositionLocalProvider(LocalContentColor provides SkwirlTheme.colorScheme.onSurface) {
            Column(
                modifier =
                    Modifier
                        .offset(y = (-48).dp)
                        .fillMaxWidth()
                        // Dark theme: a 1 dp lit top edge (sheetEdge); in light theme it equals the sheet.
                        .background(colors.sheetEdge, sheetShape)
                        .padding(top = SkwirlTheme.sizes.sheetEdge)
                        .background(colors.sheet, sheetShape)
                        .padding(horizontal = 16.dp, vertical = 24.dp),
            ) {
                SectionHeader(title = "7 days")
                Spacer(Modifier.height(8.dp))
                DayRangeRowsSample(cold = atmosphere.sampleReading(daypart).cold)
                Spacer(Modifier.height(32.dp))
                SectionHeader(title = "Details")
                Spacer(Modifier.height(12.dp))
                StatTileGridSample()
            }
        }
    }
}
