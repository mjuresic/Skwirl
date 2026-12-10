// Colour tokens from docs/design/TOKENS.md §3: ARGB hex literals are the definition, not magic numbers
// (narrow scope, ADR-0005). docs/design/contrast.py owns the values; ColorTokensTest keeps this file in step.
@file:Suppress("MagicNumber")

package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Accent (icon, label, border), fill and text colours of one hazard severity. */
@Immutable
data class HazardColors(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
)

/**
 * Skwirl colours that have no Material 3 role. Read through `SkwirlTheme.colors`.
 *
 * Visual direction v2 (TOKENS.md §3 "Visual direction tokens"): only [heroOn], [heroOnVariant] and [heroAccent] may be
 * drawn on the atmosphere; [sheet] holds everything below the hero, [tile] the detail tiles, and [sheetEdge] is the 1 dp lit
 * top edge of the sheet (visible in dark theme). [chartTempLine] is acorn (temperature) and [chartPrecipBar] blue
 * (precipitation); never swap them or use them for hazards.
 */
@Immutable
data class SkwirlColors(
    val hazardLow: HazardColors,
    val hazardCaution: HazardColors,
    val hazardHigh: HazardColors,
    val hazardUnknown: HazardColors,
    val rangeTrack: Color,
    val rangeFill: Color,
    val rangeMarkerCore: Color,
    val rangeMarkerRing: Color,
    val heroOn: Color,
    val heroOnVariant: Color,
    val heroAccent: Color,
    val sheet: Color,
    val tile: Color,
    val sheetEdge: Color,
    val chartTempLine: Color,
    val chartPrecipBar: Color,
    val chartGrid: Color,
    val atmospheres: AtmospherePalette,
    val illustration: IllustrationColors,
)

// The M3 "fixed" roles are not listed in TOKENS.md and are unused. They are the same in both themes by definition and
// are filled from the matching tokens (light container, dark accent, light on-container, dark container), so that no
// Material baseline purple can leak through a component that reads them.
private val PrimaryFixed = Color(0xFFFFDCC8)
private val PrimaryFixedDim = Color(0xFFFFAA73)
private val OnPrimaryFixed = Color(0xFF3A0F00)
private val OnPrimaryFixedVariant = Color(0xFF842D00)
private val SecondaryFixed = Color(0xFFDAE4FF)
private val SecondaryFixedDim = Color(0xFFB3C6FF)
private val OnSecondaryFixed = Color(0xFF0B1A40)
private val OnSecondaryFixedVariant = Color(0xFF2E4482)
private val TertiaryFixed = Color(0xFFD4E3FF)
private val TertiaryFixedDim = Color(0xFFA2C9FF)
private val OnTertiaryFixed = Color(0xFF001B3E)
private val OnTertiaryFixedVariant = Color(0xFF00468C)

internal val LightColorScheme =
    lightColorScheme(
        primary = Color(0xFFA83B00),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDCC8),
        onPrimaryContainer = Color(0xFF3A0F00),
        secondary = Color(0xFF3557A0),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDAE4FF),
        onSecondaryContainer = Color(0xFF0B1A40),
        tertiary = Color(0xFF005FB8),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFD4E3FF),
        onTertiaryContainer = Color(0xFF001B3E),
        error = Color(0xFFA8101F),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        background = Color(0xFFF8F9FC),
        onBackground = Color(0xFF171C26),
        surface = Color(0xFFF8F9FC),
        onSurface = Color(0xFF171C26),
        surfaceVariant = Color(0xFFE0E4EC),
        onSurfaceVariant = Color(0xFF424A59),
        surfaceDim = Color(0xFFD8DBE2),
        surfaceBright = Color(0xFFF8F9FC),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF2F4F8),
        surfaceContainer = Color(0xFFECEEF3),
        surfaceContainerHigh = Color(0xFFE6E9EF),
        surfaceContainerHighest = Color(0xFFE0E4EC),
        outline = Color(0xFF656D7C),
        outlineVariant = Color(0xFFC2C8D3),
        inverseSurface = Color(0xFF2C313B),
        inverseOnSurface = Color(0xFFEFF1F6),
        inversePrimary = Color(0xFFFFAA73),
        surfaceTint = Color(0xFFA83B00),
        scrim = Color(0xFF000000),
        primaryFixed = PrimaryFixed,
        primaryFixedDim = PrimaryFixedDim,
        onPrimaryFixed = OnPrimaryFixed,
        onPrimaryFixedVariant = OnPrimaryFixedVariant,
        secondaryFixed = SecondaryFixed,
        secondaryFixedDim = SecondaryFixedDim,
        onSecondaryFixed = OnSecondaryFixed,
        onSecondaryFixedVariant = OnSecondaryFixedVariant,
        tertiaryFixed = TertiaryFixed,
        tertiaryFixedDim = TertiaryFixedDim,
        onTertiaryFixed = OnTertiaryFixed,
        onTertiaryFixedVariant = OnTertiaryFixedVariant,
    )

internal val DarkColorScheme =
    darkColorScheme(
        primary = Color(0xFFFFAA73),
        onPrimary = Color(0xFF561D00),
        primaryContainer = Color(0xFF842D00),
        onPrimaryContainer = Color(0xFFFFDCC8),
        secondary = Color(0xFFB3C6FF),
        onSecondary = Color(0xFF162C66),
        secondaryContainer = Color(0xFF2E4482),
        onSecondaryContainer = Color(0xFFDAE4FF),
        tertiary = Color(0xFFA2C9FF),
        onTertiary = Color(0xFF002F64),
        tertiaryContainer = Color(0xFF00468C),
        onTertiaryContainer = Color(0xFFD4E3FF),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF0F131A),
        onBackground = Color(0xFFE2E5EC),
        surface = Color(0xFF0F131A),
        onSurface = Color(0xFFE2E5EC),
        surfaceVariant = Color(0xFF3A4150),
        onSurfaceVariant = Color(0xFFC2C8D3),
        surfaceDim = Color(0xFF0F131A),
        surfaceBright = Color(0xFF353A45),
        surfaceContainerLowest = Color(0xFF0A0D13),
        surfaceContainerLow = Color(0xFF171B23),
        surfaceContainer = Color(0xFF1B2029),
        surfaceContainerHigh = Color(0xFF262A34),
        surfaceContainerHighest = Color(0xFF30353F),
        outline = Color(0xFF9199A8),
        outlineVariant = Color(0xFF424A59),
        inverseSurface = Color(0xFFE2E5EC),
        inverseOnSurface = Color(0xFF2C313B),
        inversePrimary = Color(0xFFA83B00),
        surfaceTint = Color(0xFFFFAA73),
        scrim = Color(0xFF000000),
        primaryFixed = PrimaryFixed,
        primaryFixedDim = PrimaryFixedDim,
        onPrimaryFixed = OnPrimaryFixed,
        onPrimaryFixedVariant = OnPrimaryFixedVariant,
        secondaryFixed = SecondaryFixed,
        secondaryFixedDim = SecondaryFixedDim,
        onSecondaryFixed = OnSecondaryFixed,
        onSecondaryFixedVariant = OnSecondaryFixedVariant,
        tertiaryFixed = TertiaryFixed,
        tertiaryFixedDim = TertiaryFixedDim,
        onTertiaryFixed = OnTertiaryFixed,
        onTertiaryFixedVariant = OnTertiaryFixedVariant,
    )

internal val LightSkwirlColors =
    SkwirlColors(
        hazardLow = HazardColors(Color(0xFF00605A), Color(0xFFC4ECE6), Color(0xFF00201E)),
        hazardCaution = HazardColors(Color(0xFF665200), Color(0xFFFFE580), Color(0xFF201A00)),
        hazardHigh = HazardColors(Color(0xFFA8101F), Color(0xFFFFDAD7), Color(0xFF410006)),
        hazardUnknown = HazardColors(Color(0xFF565265), Color(0xFFE5E0F2), Color(0xFF1C192B)),
        rangeTrack = Color(0xFFD3D8E1),
        rangeFill = Color(0xFFA83B00),
        rangeMarkerCore = Color(0xFF171C26),
        rangeMarkerRing = Color(0xFFF8F9FC),
        heroOn = Color(0xFF14181F),
        heroOnVariant = Color(0xFF363E4C),
        heroAccent = Color(0xFFA83B00),
        sheet = Color(0xFFFFFFFF),
        tile = Color(0xFFF2F4F8),
        sheetEdge = Color(0xFFFFFFFF),
        chartTempLine = Color(0xFFA83B00),
        chartPrecipBar = Color(0xFF1F6FD6),
        chartGrid = Color(0xFFE3E6EC),
        atmospheres = LightAtmospheres,
        illustration = LightIllustration,
    )

internal val DarkSkwirlColors =
    SkwirlColors(
        hazardLow = HazardColors(Color(0xFF6FD8CE), Color(0xFF00504A), Color(0xFFC4ECE6)),
        hazardCaution = HazardColors(Color(0xFFEBCB45), Color(0xFF524300), Color(0xFFFFE89A)),
        hazardHigh = HazardColors(Color(0xFFFFA9A3), Color(0xFF8C0F1B), Color(0xFFFFDAD7)),
        hazardUnknown = HazardColors(Color(0xFFC8C2DB), Color(0xFF454154), Color(0xFFE5E0F2)),
        rangeTrack = Color(0xFF69717F),
        rangeFill = Color(0xFFFFCBA8),
        rangeMarkerCore = Color(0xFFFFFFFF),
        rangeMarkerRing = Color(0xFF0F131A),
        heroOn = Color(0xFFF6F3EE),
        heroOnVariant = Color(0xFFC9CFD9),
        heroAccent = Color(0xFFFFAA73),
        sheet = Color(0xFF171B23),
        tile = Color(0xFF262A34),
        sheetEdge = Color(0xFF2A303B),
        chartTempLine = Color(0xFFFFAA73),
        chartPrecipBar = Color(0xFF7EB8FF),
        chartGrid = Color(0xFF2C323D),
        atmospheres = DarkAtmospheres,
        illustration = DarkIllustration,
    )
