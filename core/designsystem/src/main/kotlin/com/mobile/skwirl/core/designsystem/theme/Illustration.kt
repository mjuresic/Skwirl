// Illustration paint (V-002): decorative fills for drawn scenes, matching the splash artwork in
// docs/design/mascot/build_mascot_assets.py. ARGB literals are the definition (ADR-0005 narrow scope). Nothing here
// carries text or meaning, so these are not contrast pairs; text never sits on them.
@file:Suppress("MagicNumber")

package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Paint for the welcome meadow: rolling hills, a little oak, acorns and the sun (day, light theme) or a moon and
 * stars (night, dark theme). The sky itself is the clear [Atmosphere] of the same [daypart].
 */
@Immutable
data class IllustrationColors(
    val daypart: Daypart,
    val hillFar: Color,
    val hillNear: Color,
    val hillShade: Color,
    val grass: Color,
    val oakLeaves: Color,
    val oakTrunk: Color,
    val acornNut: Color,
    val acornCap: Color,
    val sun: Color,
    val sunGlow: Color,
    val moon: Color,
    val star: Color,
    val cloud: Color,
)

internal val LightIllustration =
    IllustrationColors(
        daypart = Daypart.DAY,
        hillFar = Color(0xFF9ED67E),
        hillNear = Color(0xFF63B24C),
        hillShade = Color(0xFF4F9A40),
        grass = Color(0xFF3F8A36),
        oakLeaves = Color(0xFF4E9F45),
        oakTrunk = Color(0xFF8A5A33),
        acornNut = Color(0xFFD68C3E),
        acornCap = Color(0xFF784824),
        sun = Color(0xFFFFD666),
        sunGlow = Color(0x66FFECAA),
        moon = Color(0xFFFFF0C8),
        star = Color(0xFFFFF8E1),
        cloud = Color(0xF0FFFFFF),
    )

internal val DarkIllustration =
    IllustrationColors(
        daypart = Daypart.NIGHT,
        hillFar = Color(0xFF2B5A48),
        hillNear = Color(0xFF2C684E),
        hillShade = Color(0xFF22523F),
        grass = Color(0xFF1E4A38),
        oakLeaves = Color(0xFF25553F),
        oakTrunk = Color(0xFF4A3322),
        acornNut = Color(0xFFB8783A),
        acornCap = Color(0xFF5E3A1E),
        sun = Color(0xFFFFD666),
        sunGlow = Color(0x33FFF0C8),
        moon = Color(0xFFFFF0C8),
        star = Color(0xFFFFF8E1),
        cloud = Color(0x668A93B8),
    )
