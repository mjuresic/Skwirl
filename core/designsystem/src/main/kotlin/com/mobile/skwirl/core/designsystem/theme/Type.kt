// Type roles from docs/design/TOKENS.md §5: axis values, sizes and tracking are the definition, not magic numbers
// (narrow scope, ADR-0005).
@file:Suppress("MagicNumber")

package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mobile.skwirl.core.designsystem.R

/*
 * Bundled OFL-1.1 fonts (core/designsystem/fonts/README.md): subset variable Fraunces (wght 300–600, opsz 20–144,
 * SOFT 50–100, WONK pinned 0) and Inter (wght 400–600, opsz pinned 14). Resource variable fonts take variation settings
 * from API 26 (minSdk 33). Every Fraunces role sets all of its axes, so no role depends on the font's default instance;
 * a role that shares a weight with another but differs in opsz/SOFT needs its own family, because a FontFamily matches
 * fonts by weight and style only.
 */

private fun fraunces(
    weight: Int,
    opticalSize: Float,
    soft: Float,
): FontFamily =
    FontFamily(
        Font(
            resId = R.font.skwirl_fraunces,
            weight = FontWeight(weight),
            variationSettings =
                FontVariation.Settings(
                    FontVariation.weight(weight),
                    FontVariation.Setting("opsz", opticalSize),
                    FontVariation.Setting("SOFT", soft),
                ),
        ),
    )

private fun interFont(weight: FontWeight) =
    Font(
        resId = R.font.skwirl_inter,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
    )

/** Inter 400/500/600 (TOKENS.md §5). Text, labels and every data column. */
internal val InterFamily: FontFamily =
    FontFamily(interFont(FontWeight.Normal), interFont(FontWeight.Medium), interFont(FontWeight.SemiBold))

private val FrauncesHero = fraunces(weight = 300, opticalSize = 144f, soft = 100f)
private val FrauncesValue = fraunces(weight = 400, opticalSize = 72f, soft = 50f)
private val FrauncesHeadline = fraunces(weight = 600, opticalSize = 24f, soft = 50f)
private val FrauncesTitle = fraunces(weight = 600, opticalSize = 20f, soft = 50f)

// Line heights below the font size (hero 112/104) must not add or cut space unevenly above the first line.
private val TightLines = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None)

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: TextUnit,
    line: TextUnit,
    tracking: TextUnit = 0.em,
    features: String? = null,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size,
    lineHeight = line,
    letterSpacing = tracking,
    fontFeatureSettings = features,
    lineHeightStyle = TightLines,
)

private fun inter(
    weight: FontWeight,
    size: TextUnit,
    line: TextUnit,
    tracking: TextUnit = 0.em,
) = style(InterFamily, weight, size, line, tracking)

private const val TABULAR = "tnum"

/**
 * TOKENS.md §5 Skwirl roles that have no Material 3 slot. Read through `SkwirlTheme.textStyles`.
 *
 * @property heroNumeral hero temperature on compact windows (= `typography.displayLarge`), 112/104 sp.
 * @property heroNumeralLarge the same on medium and expanded windows, 136/124 sp.
 * @property heroCondition hero condition text, Inter 500 20/26 sp.
 * @property chartValue temperature labels on the hourly curve, Inter 600 15/20 sp, tabular figures.
 * @property chartAxis hour labels and precipitation % on the chart, Inter 500 12/16 sp, tabular figures.
 */
@Immutable
data class SkwirlTextStyles(
    val heroNumeral: TextStyle,
    val heroNumeralLarge: TextStyle,
    val heroCondition: TextStyle,
    val chartValue: TextStyle,
    val chartAxis: TextStyle,
)

private val HeroTracking = (-0.03).em

internal val DefaultSkwirlTextStyles =
    SkwirlTextStyles(
        heroNumeral = style(FrauncesHero, FontWeight.Light, 112.sp, 104.sp, HeroTracking),
        heroNumeralLarge = style(FrauncesHero, FontWeight.Light, 136.sp, 124.sp, HeroTracking),
        heroCondition = inter(FontWeight.Medium, 20.sp, 26.sp),
        chartValue = style(InterFamily, FontWeight.SemiBold, 15.sp, 20.sp, features = TABULAR),
        chartAxis = style(InterFamily, FontWeight.Medium, 12.sp, 16.sp, features = TABULAR),
    )

/**
 * TOKENS.md §5: Fraunces for numerals and headings, Inter for everything else. Unlisted Material roles default to
 * Inter 400 and are unused. Sizes are in `sp` and `fontScale` is never clamped.
 */
internal val SkwirlTypography: Typography =
    Typography().run {
        val unused = inter(FontWeight.Normal, 14.sp, 20.sp)
        copy(
            displayLarge = DefaultSkwirlTextStyles.heroNumeral,
            displayMedium = unused.copy(fontSize = 45.sp, lineHeight = 52.sp),
            displaySmall = unused.copy(fontSize = 36.sp, lineHeight = 44.sp),
            headlineLarge = unused.copy(fontSize = 32.sp, lineHeight = 40.sp),
            headlineMedium = style(FrauncesValue, FontWeight.Normal, 28.sp, 34.sp),
            headlineSmall = style(FrauncesHeadline, FontWeight.SemiBold, 24.sp, 30.sp),
            titleLarge = style(FrauncesTitle, FontWeight.SemiBold, 20.sp, 26.sp),
            titleMedium = inter(FontWeight.SemiBold, 16.sp, 24.sp),
            titleSmall = unused,
            bodyLarge = inter(FontWeight.Normal, 16.sp, 24.sp),
            bodyMedium = inter(FontWeight.Normal, 14.sp, 20.sp),
            bodySmall = inter(FontWeight.Normal, 12.sp, 16.sp),
            labelLarge = inter(FontWeight.SemiBold, 14.sp, 20.sp),
            labelMedium = inter(FontWeight.Medium, 12.sp, 16.sp, tracking = 0.02.em),
            labelSmall = unused.copy(fontSize = 11.sp, lineHeight = 16.sp),
        )
    }

/** Tabular figures for numbers that line up in columns (TOKENS.md §5). Use with an Inter role; Fraunces has no `tnum`. */
fun TextStyle.tabularFigures(): TextStyle = copy(fontFeatureSettings = TABULAR)
