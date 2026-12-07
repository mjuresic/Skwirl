package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The Kotlin colours must equal the contrast-checked table in docs/design/TOKENS.md, token for token. */
class ColorTokensTest {
    private val documented: Map<String, Pair<String, String>> =
        Regex("""^\| `(\w+)` \| `(#[0-9A-F]{6})` \| `(#[0-9A-F]{6})` \|$""", RegexOption.MULTILINE)
            .findAll(File("../../docs/design/TOKENS.md").readText())
            .associate { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) }

    @Test
    fun lightColorsMatchTheDesignTokens() {
        assertEquals(documented.mapValues { it.value.first }, tokens(LightColorScheme, LightSkwirlColors))
    }

    @Test
    fun darkColorsMatchTheDesignTokens() {
        assertEquals(documented.mapValues { it.value.second }, tokens(DarkColorScheme, DarkSkwirlColors))
    }

    private fun tokens(
        scheme: ColorScheme,
        colors: SkwirlColors,
    ): Map<String, String> =
        with(scheme) {
            mapOf(
                "primary" to primary,
                "onPrimary" to onPrimary,
                "primaryContainer" to primaryContainer,
                "onPrimaryContainer" to onPrimaryContainer,
                "secondary" to secondary,
                "onSecondary" to onSecondary,
                "secondaryContainer" to secondaryContainer,
                "onSecondaryContainer" to onSecondaryContainer,
                "tertiary" to tertiary,
                "onTertiary" to onTertiary,
                "tertiaryContainer" to tertiaryContainer,
                "onTertiaryContainer" to onTertiaryContainer,
                "error" to error,
                "onError" to onError,
                "errorContainer" to errorContainer,
                "onErrorContainer" to onErrorContainer,
                "background" to background,
                "onBackground" to onBackground,
                "surface" to surface,
                "onSurface" to onSurface,
                "surfaceVariant" to surfaceVariant,
                "onSurfaceVariant" to onSurfaceVariant,
                "surfaceDim" to surfaceDim,
                "surfaceBright" to surfaceBright,
                "surfaceContainerLowest" to surfaceContainerLowest,
                "surfaceContainerLow" to surfaceContainerLow,
                "surfaceContainer" to surfaceContainer,
                "surfaceContainerHigh" to surfaceContainerHigh,
                "surfaceContainerHighest" to surfaceContainerHighest,
                "outline" to outline,
                "outlineVariant" to outlineVariant,
                "inverseSurface" to inverseSurface,
                "inverseOnSurface" to inverseOnSurface,
                "inversePrimary" to inversePrimary,
                "surfaceTint" to surfaceTint,
                "scrim" to scrim,
            ) + extended(colors)
        }.mapValues { it.value.hex() }

    private fun extended(colors: SkwirlColors): Map<String, Color> =
        hazard("Low", colors.hazardLow) +
            hazard("Caution", colors.hazardCaution) +
            hazard("High", colors.hazardHigh) +
            hazard("Unknown", colors.hazardUnknown) +
            mapOf(
                "rangeTrack" to colors.rangeTrack,
                "rangeFill" to colors.rangeFill,
                "rangeMarkerCore" to colors.rangeMarkerCore,
                "rangeMarkerRing" to colors.rangeMarkerRing,
            )

    private fun hazard(
        level: String,
        colors: HazardColors,
    ) = mapOf(
        "hazard$level" to colors.accent,
        "hazard${level}Container" to colors.container,
        "onHazard${level}Container" to colors.onContainer,
    )

    private fun Color.hex() = "#%02X%02X%02X".format((red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())
}
