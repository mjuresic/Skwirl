// Previews for every design system component. Detekt's UnusedPrivateMember only knows the plain @Preview annotation,
// not the @PreviewSkwirl multi-preview, so it is suppressed for this preview-only file.
@file:Suppress("UnusedPrivateMember")

package com.mobile.skwirl.core.designsystem.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

// Sample values are invented.

@PreviewSkwirl
@Composable
private fun SectionHeaderPreview() {
    SkwirlPreviewSurface {
        SectionHeader(title = "Next 24 hours") {
            TextButton(onClick = {}) { Text("View as list") }
        }
    }
}

@PreviewSkwirl
@Composable
private fun StatTilePreview() {
    SkwirlPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3)) {
            StatTile(label = "Wind", value = "14", unit = "km/h", supportingText = "Gusts 31 km/h", modifier = Modifier.fillMaxWidth())
            StatTile(label = "Humidity", value = null, unit = "%", modifier = Modifier.fillMaxWidth())
        }
    }
}

@PreviewSkwirl
@Composable
private fun HazardBadgePreview() {
    SkwirlPreviewSurface {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        ) {
            HazardLevel.entries.forEach { HazardBadge(level = it) }
            HazardBadge(level = HazardLevel.CAUTION, dataMissing = true)
        }
    }
}

@PreviewSkwirl
@Composable
private fun StatusBannerPreview() {
    SkwirlPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3)) {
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
}

@PreviewSkwirl
@Composable
private fun ErrorRetryPreview() {
    SkwirlPreviewSurface {
        ErrorRetry(
            title = "Couldn't load the forecast",
            message = "The weather service did not answer. Try again in a moment.",
            onRetry = {},
            secondaryAction = SkwirlAction(label = "Choose another place", onClick = {}),
        )
    }
}

@PreviewSkwirl
@Composable
private fun TemperatureRangeBarPreview() {
    SkwirlPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3)) {
            TemperatureRangeBar(low = 12f, high = 21f, scaleMin = 8f, scaleMax = 24f, current = 18f, modifier = Modifier.fillMaxWidth())
            TemperatureRangeBar(low = 8f, high = 13f, scaleMin = 8f, scaleMax = 24f, modifier = Modifier.fillMaxWidth())
            TemperatureRangeBar(low = 20f, high = 20f, scaleMin = 8f, scaleMax = 24f, modifier = Modifier.fillMaxWidth())
            TemperatureRangeBar(low = null, high = null, scaleMin = 8f, scaleMax = 24f, modifier = Modifier.fillMaxWidth())
        }
    }
}

@PreviewSkwirlThemes
@PreviewSkwirlLargeFont
@Composable
private fun WeatherIconPreview() {
    SkwirlPreviewSurface {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
        ) {
            WeatherIconType.entries.forEach { type ->
                Column {
                    WeatherIcon(type = type)
                    Text(text = type.name, style = SkwirlTheme.typography.labelMedium)
                }
            }
        }
    }
}
