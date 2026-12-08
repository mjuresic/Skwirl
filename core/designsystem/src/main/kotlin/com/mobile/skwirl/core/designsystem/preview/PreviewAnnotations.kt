package com.mobile.skwirl.core.designsystem.preview

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.tooling.preview.Preview
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

/** Light and dark theme. */
@Preview(name = "Light", group = "theme", showBackground = true)
@Preview(name = "Dark", group = "theme", showBackground = true, uiMode = UI_MODE_NIGHT_YES)
annotation class PreviewSkwirlThemes

/** 200% font on a compact width. API 33 scales large text linearly and still needs its own device check (TOKENS.md §9). */
@Preview(name = "Font 200%", group = "font", showBackground = true, fontScale = 2f, widthDp = 360)
annotation class PreviewSkwirlLargeFont

/** Compact phone and expanded window widths. */
@Preview(name = "Compact 360dp", group = "width", showBackground = true, widthDp = 360)
@Preview(name = "Expanded 840dp", group = "width", showBackground = true, widthDp = 840)
annotation class PreviewSkwirlWidths

/** All of the above: the default set for a component or screen state. */
@PreviewSkwirlThemes
@PreviewSkwirlLargeFont
@PreviewSkwirlWidths
annotation class PreviewSkwirl

/**
 * Theme, surface and margin around previewed content; follows the preview's light or dark mode. Components are shown
 * on the v2 content `sheet` (where they live on the Weather home) unless [color] says otherwise. Previews never
 * animate (reduced motion), so they show the resting state.
 */
@Composable
fun SkwirlPreviewSurface(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    SkwirlTheme(reduceMotion = true) {
        Surface(
            modifier = modifier,
            color = color.takeOrElse { SkwirlTheme.colors.sheet },
            contentColor = SkwirlTheme.colorScheme.onSurface,
        ) {
            Box(modifier = Modifier.padding(SkwirlTheme.spacing.space4)) {
                content()
            }
        }
    }
}
