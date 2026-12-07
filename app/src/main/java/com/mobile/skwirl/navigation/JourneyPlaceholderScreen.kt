package com.mobile.skwirl.navigation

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
import com.mobile.skwirl.R
import com.mobile.skwirl.core.designsystem.preview.PreviewSkwirl
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/** Stands in for Journey until P1; J-008 replaces it with `:feature:journey`. */
@Composable
fun JourneyPlaceholderScreen(modifier: Modifier = Modifier) {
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
                text = stringResource(R.string.journey_title),
                style = SkwirlTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.journey_coming_soon),
                style = SkwirlTheme.typography.bodyLarge,
            )
        }
    }
}

@PreviewSkwirl
@Composable
private fun JourneyPlaceholderScreenPreview() {
    SkwirlTheme {
        JourneyPlaceholderScreen()
    }
}
