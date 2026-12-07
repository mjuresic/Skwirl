package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private fun TextStyle.sized(
    size: TextUnit,
    line: TextUnit,
    weight: FontWeight = FontWeight.Normal,
) = copy(fontSize = size, lineHeight = line, fontWeight = weight)

/**
 * TOKENS.md §5: system font, the listed Material 3 roles pinned to their size/line height. Other roles keep Material
 * defaults and are unused. Sizes are in `sp` and `fontScale` is never clamped.
 */
internal val SkwirlTypography: Typography =
    Typography().run {
        copy(
            displayLarge = displayLarge.sized(57.sp, 64.sp),
            headlineMedium = headlineMedium.sized(28.sp, 36.sp),
            headlineSmall = headlineSmall.sized(24.sp, 32.sp),
            titleLarge = titleLarge.sized(22.sp, 28.sp),
            titleMedium = titleMedium.sized(16.sp, 24.sp, FontWeight.Medium),
            bodyLarge = bodyLarge.sized(16.sp, 24.sp),
            bodyMedium = bodyMedium.sized(14.sp, 20.sp),
            bodySmall = bodySmall.sized(12.sp, 16.sp),
            labelLarge = labelLarge.sized(14.sp, 20.sp, FontWeight.Medium),
            labelMedium = labelMedium.sized(12.sp, 16.sp, FontWeight.Medium),
        )
    }

/** Tabular figures for numbers that line up in columns (TOKENS.md §5). */
fun TextStyle.tabularFigures(): TextStyle = copy(fontFeatureSettings = "tnum")
