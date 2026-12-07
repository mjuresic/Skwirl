package com.mobile.skwirl.feature.weather

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.preview.PreviewSkwirl
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/**
 * Entry point of the Weather destination. A placeholder until W-009, which renders the dashboard here.
 *
 * Screens draw edge to edge and apply the window insets themselves; the app shell has already consumed those covered
 * by its navigation bar or rail.
 */
@Composable
fun WeatherHomeScreen(modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .wrapContentWidth()
                    .widthIn(max = SkwirlTheme.sizes.contentMaxWidth)
                    .fillMaxWidth()
                    .padding(SkwirlTheme.spacing.space4),
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        ) {
            Text(
                text = stringResource(R.string.weather_home_title),
                style = SkwirlTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.weather_home_placeholder),
                style = SkwirlTheme.typography.bodyLarge,
            )
        }
    }
}

@PreviewSkwirl
@Composable
private fun WeatherHomeScreenPreview() {
    SkwirlTheme {
        WeatherHomeScreen()
    }
}
