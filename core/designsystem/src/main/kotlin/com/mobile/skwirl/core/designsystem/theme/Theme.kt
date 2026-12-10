// The compose-rules ktlint check reports from the file node, so only a file-level suppression reaches it. The one
// CompositionLocal it covers is justified at its declaration.
@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

@Immutable
private data class SkwirlTokens(
    val colors: SkwirlColors,
    val motion: SkwirlMotion,
    val spacing: SkwirlSpacing = SkwirlSpacing(),
    val sizes: SkwirlSizes = SkwirlSizes(),
    val elevation: SkwirlElevation = SkwirlElevation(),
    val textStyles: SkwirlTextStyles = DefaultSkwirlTextStyles,
)

// One local for all non-Material tokens: they are theme-wide and have no sensible per-call parameter.
@Suppress("CompositionLocalAllowlist")
private val LocalSkwirlTokens = staticCompositionLocalOf<SkwirlTokens> { error("No SkwirlTheme in this composition") }

/**
 * The Skwirl theme (D-003 + visual direction v2, docs/design/TOKENS.md): vivid persimmon accent on ink and clear blues (V-004), light and
 * dark, bundled Fraunces + Inter type, and the condition × day/night atmosphere palette in `SkwirlTheme.colors.atmospheres`.
 *
 * Dynamic colour is deliberately **off** (owner decision): wallpaper colours would void the measured contrast pairs and
 * blur hazard meaning, so there is no parameter to turn it on.
 *
 * @param reduceMotion zeroes the motion tokens; defaults to the system setting, see [rememberSystemReducedMotion].
 */
@Composable
fun SkwirlTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = rememberSystemReducedMotion(),
    content: @Composable () -> Unit,
) {
    val tokens =
        SkwirlTokens(
            colors = if (darkTheme) DarkSkwirlColors else LightSkwirlColors,
            motion = SkwirlMotion(reduced = reduceMotion),
        )
    CompositionLocalProvider(LocalSkwirlTokens provides tokens) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = SkwirlTypography,
            shapes = SkwirlShapes,
            content = content,
        )
    }
}

/** Token access inside [SkwirlTheme], e.g. `SkwirlTheme.spacing.space4`. */
object SkwirlTheme {
    val colorScheme: ColorScheme
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.colorScheme

    val typography: Typography
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography

    val shapes: Shapes
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.shapes

    val colors: SkwirlColors
        @Composable @ReadOnlyComposable
        get() = LocalSkwirlTokens.current.colors

    val spacing: SkwirlSpacing
        @Composable @ReadOnlyComposable
        get() = LocalSkwirlTokens.current.spacing

    val sizes: SkwirlSizes
        @Composable @ReadOnlyComposable
        get() = LocalSkwirlTokens.current.sizes

    val elevation: SkwirlElevation
        @Composable @ReadOnlyComposable
        get() = LocalSkwirlTokens.current.elevation

    val motion: SkwirlMotion
        @Composable @ReadOnlyComposable
        get() = LocalSkwirlTokens.current.motion

    /** Skwirl type roles without a Material slot: hero numeral, hero condition and chart labels (TOKENS.md §5). */
    val textStyles: SkwirlTextStyles
        @Composable @ReadOnlyComposable
        get() = LocalSkwirlTokens.current.textStyles
}
