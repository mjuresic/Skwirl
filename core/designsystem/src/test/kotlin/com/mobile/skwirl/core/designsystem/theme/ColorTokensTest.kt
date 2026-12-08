package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The Kotlin colours must equal the contrast-checked tables in docs/design/TOKENS.md, token for token. */
class ColorTokensTest {
    private val tokensDoc = File("../../docs/design/TOKENS.md").readText()

    private val documented: Map<String, Pair<String, String>> =
        Regex("""^\| `(\w+)` \| `(#[0-9A-F]{6})` \| `(#[0-9A-F]{6})` \|$""", RegexOption.MULTILINE)
            .findAll(tokensDoc)
            .associate { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) }

    // "Visual direction tokens": | `heroOn` | `#14181F` | `#F6F3EE` | note |
    private val visualDirection: Map<String, Pair<String, String>> =
        Regex("""^\| `(\w+)` \| `(#[0-9A-F]{6})` \| `(#[0-9A-F]{6})` \| [^|]+ \|$""", RegexOption.MULTILINE)
            .findAll(tokensDoc)
            .associate { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) }

    // "Atmosphere gradient stops": | clear | day | top | `#A6CFF4` | `#1C4A79` |
    private val atmosphereStops: Map<String, Pair<String, String>> =
        Regex("""^\| (\w+) \| (day|night) \| (top|mid|glow) \| `(#[0-9A-F]{6})` \| `(#[0-9A-F]{6})` \|$""", RegexOption.MULTILINE)
            .findAll(tokensDoc)
            .associate { "${it.groupValues[1]} ${it.groupValues[2]} ${it.groupValues[3]}" to (it.groupValues[4] to it.groupValues[5]) }

    @Test
    fun lightColorsMatchTheDesignTokens() {
        assertEquals(documented.mapValues { it.value.first }, tokens(LightColorScheme, LightSkwirlColors))
    }

    @Test
    fun darkColorsMatchTheDesignTokens() {
        assertEquals(documented.mapValues { it.value.second }, tokens(DarkColorScheme, DarkSkwirlColors))
    }

    @Test
    fun visualDirectionColorsMatchTheDesignTokens() {
        assertEquals(9, visualDirection.size)
        assertEquals(visualDirection.mapValues { it.value.first }, visualDirectionTokens(LightSkwirlColors))
        assertEquals(visualDirection.mapValues { it.value.second }, visualDirectionTokens(DarkSkwirlColors))
    }

    @Test
    fun atmosphereStopsMatchTheDesignTokens() {
        // 16 atmospheres × top/mid, plus 3 glows.
        assertEquals(35, atmosphereStops.size)
        assertEquals(atmosphereStops.mapValues { it.value.first }, atmosphereTokens(LightSkwirlColors.atmospheres))
        assertEquals(atmosphereStops.mapValues { it.value.second }, atmosphereTokens(DarkSkwirlColors.atmospheres))
    }

    @Test
    fun everyAtmosphereFadesIntoTheBackground() {
        Atmosphere.entries.forEach { atmosphere ->
            Daypart.entries.forEach { daypart ->
                assertEquals(LightColorScheme.background, LightSkwirlColors.atmospheres[atmosphere, daypart].bottom)
                assertEquals(DarkColorScheme.background, DarkSkwirlColors.atmospheres[atmosphere, daypart].bottom)
            }
        }
    }

    private fun visualDirectionTokens(colors: SkwirlColors): Map<String, String> =
        with(colors) {
            mapOf(
                "heroOn" to heroOn,
                "heroOnVariant" to heroOnVariant,
                "heroAccent" to heroAccent,
                "sheet" to sheet,
                "tile" to tile,
                "sheetEdge" to sheetEdge,
                "chartTempLine" to chartTempLine,
                "chartPrecipBar" to chartPrecipBar,
                "chartGrid" to chartGrid,
            )
        }.mapValues { it.value.hex() }

    private fun atmosphereTokens(palette: AtmospherePalette): Map<String, String> =
        Atmosphere.entries
            .flatMap { atmosphere ->
                Daypart.entries.flatMap { daypart ->
                    val colors = palette[atmosphere, daypart]
                    val key = "${atmosphere.docName()} ${daypart.name.lowercase()}"
                    listOfNotNull(
                        "$key top" to colors.top,
                        "$key mid" to colors.mid,
                        colors.glow?.let { "$key glow" to it },
                    )
                }
            }.associate { (key, color) -> key to color.hex() }

    // PARTLY_CLOUDY -> partlyCloudy, as TOKENS.md names the conditions.
    private fun Atmosphere.docName() =
        name
            .lowercase()
            .split('_')
            .mapIndexed { i, part -> if (i == 0) part else part.replaceFirstChar(Char::uppercase) }
            .joinToString("")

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
