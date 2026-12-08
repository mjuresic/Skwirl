// Previews for every design system component (Skwirl multi-preview annotations are allow-listed in detekt.yml).
// Each one renders a shared sample from PreviewSamples.kt, which PreviewCaptureTest also captures to PNG.
package com.mobile.skwirl.core.designsystem.preview

import androidx.compose.runtime.Composable

@PreviewSkwirl
@Composable
private fun SectionHeaderPreview() {
    SkwirlPreviewSurface { SectionHeaderSample() }
}

@PreviewSkwirl
@Composable
private fun StatTilePreview() {
    SkwirlPreviewSurface { StatTileGridSample() }
}

@PreviewSkwirl
@Composable
private fun HazardBadgePreview() {
    SkwirlPreviewSurface { HazardBadgeSample() }
}

@PreviewSkwirl
@Composable
private fun StatusBannerPreview() {
    SkwirlPreviewSurface { StatusBannerSample() }
}

@PreviewSkwirl
@Composable
private fun ErrorRetryPreview() {
    SkwirlPreviewSurface { ErrorRetrySample() }
}

@PreviewSkwirl
@Composable
private fun TemperatureRangeBarPreview() {
    SkwirlPreviewSurface { DayRangeRowsSample() }
}

@PreviewSkwirlThemes
@PreviewSkwirlLargeFont
@Composable
private fun WeatherIconPreview() {
    SkwirlPreviewSurface { WeatherIconSample() }
}

@PreviewSkwirlThemes
@PreviewSkwirlLargeFont
@Composable
private fun TypeSpecimenPreview() {
    SkwirlPreviewSurface { TypeSpecimenSample() }
}
