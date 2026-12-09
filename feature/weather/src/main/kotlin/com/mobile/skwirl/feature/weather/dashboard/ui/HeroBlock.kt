package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.theme.Daypart
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.AttributionUi
import com.mobile.skwirl.feature.weather.dashboard.HeroUi
import com.mobile.skwirl.feature.weather.dashboard.PlaceUi

private const val NBSP = ' '
private const val DEGREE_SCALE = 0.62f
private const val DEGREE_RAISE = 0.14f

// Tracking on the figure before "°", so the glyph tucks into its shoulder; "4" and "7" have open shoulders.
private const val DEGREE_TUCK = -0.04f
private const val DEGREE_TUCK_OPEN = -0.10f
private const val OPEN_SHOULDERS = "47"

/** Test tag of the medium and expanded hero layout. */
internal const val HERO_WIDE_TAG = "heroWide"
internal const val HERO_COMPACT_TAG = "heroCompact"

/**
 * The hero on the atmosphere (VISUAL_DIRECTION.md §4): local time, the Fraunces numeral with an acorn degree glyph, the
 * condition, feels-like and today's high and low, then the provenance line. Only `hero*` colours are used here.
 *
 * TalkBack hears two nodes (SCREENS.md §1.5): one summary built from the target state, so an outgoing value during the
 * temperature change is never read, and the provenance.
 *
 * @param wide medium and expanded windows: a 136 sp numeral with the condition stack beside it.
 * @param remark the mascot's remark, between the summary and the provenance; read as its own node.
 * @param endInset room kept free at the end of the remark and provenance for the mascot standing beside them.
 */
@Composable
internal fun HeroBlock(
    place: PlaceUi,
    hero: HeroUi,
    attribution: AttributionUi,
    daypart: Daypart,
    wide: Boolean,
    modifier: Modifier = Modifier,
    heroFocus: FocusRequester = remember { FocusRequester() },
    remark: (@Composable () -> Unit)? = null,
    endInset: Dp = 0.dp,
) {
    val summary = heroSummary(hero)
    Column(modifier = modifier.fillMaxWidth().testTag(if (wide) HERO_WIDE_TAG else HERO_COMPACT_TAG)) {
        Column(
            Modifier
                .focusRequester(heroFocus)
                .skwirlFocusRing(SkwirlTheme.colors.heroAccent)
                .focusable()
                .clearAndSetSemantics { contentDescription = summary },
        ) {
            Text(
                text = stringResource(R.string.weather_local_time, hero.localTime.time, hero.localDateText),
                style = SkwirlTheme.typography.bodyMedium,
                color = SkwirlTheme.colors.heroOnVariant,
            )
            Spacer(Modifier.height(SkwirlTheme.spacing.space1))
            when {
                hero.conditions == null -> NoCurrentForecast(hero)
                isLargeFont() -> StackedHero(hero, daypart)
                wide -> WideHero(hero, daypart)
                else -> CompactHero(hero, daypart)
            }
        }
        if (remark != null) {
            Spacer(Modifier.height(SkwirlTheme.spacing.space4))
            Box(Modifier.padding(end = endInset)) { remark() }
        }
        Spacer(Modifier.height(SkwirlTheme.spacing.space4))
        Box(Modifier.padding(end = endInset)) { Provenance(place, hero, attribution) }
    }
}

@Composable
private fun CompactHero(
    hero: HeroUi,
    daypart: Daypart,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroNumeral(hero, SkwirlTheme.textStyles.heroNumeral, Modifier.weight(1f))
            HeroIcon(hero, daypart)
        }
        Spacer(Modifier.height(SkwirlTheme.spacing.space1))
        ConditionText(hero)
        Spacer(Modifier.height(SkwirlTheme.spacing.space1))
        FeelsLikeLine(hero)
    }
}

/** Medium and expanded (§4.2): the condition stack sits beside the numeral, bottom-aligned to its baseline. */
@Composable
private fun WideHero(
    hero: HeroUi,
    daypart: Daypart,
) {
    Row {
        HeroNumeral(hero, SkwirlTheme.textStyles.heroNumeralLarge, Modifier.alignBy(LastBaseline))
        Spacer(Modifier.width(DashboardDimens.MediumHeroGap))
        Column(Modifier.alignBy(LastBaseline)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
            ) {
                HeroIcon(hero, daypart)
                ConditionText(hero)
            }
            Spacer(Modifier.height(SkwirlTheme.spacing.space2))
            FeelsLikeLine(hero)
        }
    }
}

/** Large font (TOKENS.md §9): numeral, then the icon above the condition, then feels-like, high and low. */
@Composable
private fun StackedHero(
    hero: HeroUi,
    daypart: Daypart,
) {
    Column {
        HeroNumeral(hero, SkwirlTheme.textStyles.heroNumeral)
        Spacer(Modifier.height(SkwirlTheme.spacing.space2))
        HeroIcon(hero, daypart)
        Spacer(Modifier.height(SkwirlTheme.spacing.space2))
        ConditionText(hero)
        Spacer(Modifier.height(SkwirlTheme.spacing.space1))
        FeelsLikeLine(hero)
    }
}

@Composable
private fun NoCurrentForecast(hero: HeroUi) {
    Column {
        Spacer(Modifier.height(SkwirlTheme.spacing.space2))
        Text(
            text = stringResource(R.string.weather_no_current_forecast),
            style = SkwirlTheme.textStyles.heroCondition,
            color = SkwirlTheme.colors.heroOn,
        )
        Spacer(Modifier.height(SkwirlTheme.spacing.space1))
        FeelsLikeLine(hero)
    }
}

/**
 * "18°" in Fraunces with the degree glyph in acorn. One line at every font scale: it auto-sizes down to 44 sp
 * (TOKENS.md §9). A new value slides in from below when warmer and from above when cooler (MOTION.md §3).
 */
@Composable
private fun HeroNumeral(
    hero: HeroUi,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val temperature = hero.conditions?.temperature
    val motion = SkwirlTheme.motion
    val slide = with(LocalDensity.current) { DashboardDimens.TemperatureSlide.roundToPx() }
    AnimatedContent(
        targetState = temperature?.degrees,
        modifier = modifier,
        transitionSpec = {
            val warmer = (targetState ?: 0) > (initialState ?: 0)
            val direction = if (warmer) 1 else -1
            if (initialState == null || targetState == null || motion.reduced) {
                fadeIn(motion.standard()) togetherWith fadeOut(motion.standard())
            } else {
                (slideInVertically(motion.standard()) { direction * slide } + fadeIn(motion.standard())) togetherWith
                    (slideOutVertically(motion.standard()) { -direction * slide } + fadeOut(motion.standard()))
            }.using(if (motion.reduced) null else SizeTransform(clip = false))
        },
        label = "heroTemperature",
    ) { degrees ->
        val text = if (degrees == null || temperature == null) missing() else temperature.short()
        NumeralText(text, style)
    }
}

@Composable
private fun NumeralText(
    text: String,
    style: TextStyle,
) {
    val accent = SkwirlTheme.colors.heroAccent
    val annotated =
        buildAnnotatedString {
            val degree = text.indexOf('°')
            if (degree < 0) {
                append(text)
            } else {
                val figures = text.substring(0, degree)
                append(figures.dropLast(1))
                figures.lastOrNull()?.let { last ->
                    val tuck = if (last in OPEN_SHOULDERS) DEGREE_TUCK_OPEN else DEGREE_TUCK
                    withStyle(SpanStyle(letterSpacing = tuck.em)) { append(last) }
                }
                // Fraunces draws a full-size ring at display sizes; a smaller, raised glyph reads as a degree, not an "o".
                withStyle(SpanStyle(color = accent, fontSize = DEGREE_SCALE.em, baselineShift = BaselineShift(DEGREE_RAISE))) {
                    append('°')
                }
                append(text.substring(degree + 1))
            }
        }
    BasicText(
        text = annotated,
        style =
            style.copy(
                color = SkwirlTheme.colors.heroOn,
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            ),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = HERO_NUMERAL_MIN_SP.sp, maxFontSize = style.fontSize),
    )
}

@Composable
private fun HeroIcon(
    hero: HeroUi,
    daypart: Daypart,
) {
    WeatherIcon(
        type = hero.conditions?.condition.iconType(),
        modifier = Modifier.size(SkwirlTheme.sizes.iconHero),
        tint = SkwirlTheme.colors.heroOn,
        daypart = daypart,
    )
}

@Composable
private fun ConditionText(hero: HeroUi) {
    Text(
        text = stringResource(hero.conditions?.condition.labelRes()),
        style = SkwirlTheme.textStyles.heroCondition,
        color = SkwirlTheme.colors.heroOn,
    )
}

/** "Feels like 16°C · H 21° · L 12°", wrapping only at the separators. */
@Composable
private fun FeelsLikeLine(hero: HeroUi) {
    val parts =
        buildList {
            if (hero.conditions != null) add(stringResource(R.string.weather_feels_like, hero.conditions.feelsLike.full()))
            add(stringResource(R.string.weather_high, hero.high.short()).replace(' ', NBSP))
            add(stringResource(R.string.weather_low, hero.low.short()).replace(' ', NBSP))
        }
    // The separator stays on the line it ends; a line may break only after it.
    val separator = stringResource(R.string.weather_separator)
    val style = SkwirlTheme.typography.bodyLarge
    FlowRow {
        parts.forEachIndexed { index, part ->
            val text = if (index < parts.lastIndex) part + separator else part
            Text(text = text, style = style, color = SkwirlTheme.colors.heroOn)
        }
    }
}
