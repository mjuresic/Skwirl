package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mobile.skwirl.core.designsystem.preview.PreviewSkwirl
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState

// Previews of every Weather home state (W-009 scope): light, dark, 200 % font, compact and expanded via @PreviewSkwirl.
// Reduced motion, so each shows its resting frame.

@Composable
private fun DashboardPreview(state: WeatherUiState) {
    SkwirlTheme(reduceMotion = true) {
        WeatherDashboard(state = state, onRefresh = {}, onRetry = {}, onSearch = {})
    }
}

@PreviewSkwirl
@Composable
private fun ContentPreview() = DashboardPreview(DashboardSamples.content)

@PreviewSkwirl
@Composable
private fun StalePreview() = DashboardPreview(DashboardSamples.stale)

@PreviewSkwirl
@Composable
private fun LoadingPreview() = DashboardPreview(DashboardSamples.loading)

@PreviewSkwirl
@Composable
private fun ErrorPreview() = DashboardPreview(DashboardSamples.error)

@Preview(name = "Night", showBackground = true, widthDp = 393, heightDp = 1600)
@Composable
private fun NightPreview() = DashboardPreview(DashboardSamples.night)

@Preview(name = "Offline", showBackground = true, widthDp = 393, heightDp = 1600)
@Composable
private fun OfflinePreview() = DashboardPreview(DashboardSamples.offlineError)

@Preview(name = "Empty", showBackground = true, widthDp = 393, heightDp = 900)
@Composable
private fun EmptyPreview() = DashboardPreview(DashboardSamples.empty)
