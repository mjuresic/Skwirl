package com.mobile.skwirl.feature.weather.places

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.icon.WeatherIcon
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.benchmarkSelectorTag
import com.mobile.skwirl.feature.weather.dashboard.AgeUi
import com.mobile.skwirl.feature.weather.dashboard.AgeUnit
import com.mobile.skwirl.feature.weather.dashboard.ui.display
import com.mobile.skwirl.feature.weather.dashboard.ui.iconType
import com.mobile.skwirl.feature.weather.dashboard.ui.labelRes
import com.mobile.skwirl.feature.weather.dashboard.ui.short
import com.mobile.skwirl.feature.weather.dashboard.ui.spoken
import com.mobile.skwirl.feature.weather.dashboard.ui.spokenNumber

/** Test tag prefix of a saved row's selectable node; the row key follows. */
internal const val SAVED_ROW_TAG = "savedRow:"

/** One action of a row, shown in its menu and offered to TalkBack as a custom action. */
@Immutable
internal data class RowAction(
    val label: String,
    val invoke: () -> Unit,
)

/**
 * A saved place as a plain row (SCREENS.md §3): the selected mark, name (`titleMedium`), "region · country", and one line
 * "local time · condition · H/L", the current temperature as a Fraunces numeral at the end, then "Options for {name}".
 * A stale forecast adds "Retrieved {age}" with a clock; nothing cached reads "No forecast saved". The selected row sits
 * on `secondaryContainer` (VISUAL_DIRECTION.md §4.3) with a check, so selection never relies on colour.
 *
 * TalkBack reads the row as one node with the SCREENS §3 sentence, its selected state, and the same Move up / Move
 * down / Remove as custom actions; the options button is the next node.
 */
@Composable
internal fun SavedPlaceRow(
    row: SavedPlaceRowUi,
    actions: List<RowAction>,
    onSelect: () -> Unit,
    margin: Dp,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = SkwirlTheme.colorScheme
    val spacing = SkwirlTheme.spacing
    val shape = SkwirlTheme.shapes.large
    val inset = spacing.space2
    val ink = if (row.isSelected) scheme.onSecondaryContainer else scheme.onSurface
    val inkVariant = if (row.isSelected) scheme.onSecondaryContainer else scheme.onSurfaceVariant
    val spoken = spokenRow(row)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = margin - inset)
                .clip(shape)
                .background(if (row.isSelected) scheme.secondaryContainer else Color.Transparent),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .benchmarkSelectorTag("benchmarkSavedPlace:${row.name}", fallbackTag = SAVED_ROW_TAG + row.key)
                    .focusRequester(focus)
                    .skwirlFocusRing(scheme.primary)
                    .clip(shape)
                    .clickable(role = Role.Button, onClick = onSelect)
                    .rowSemantics(spoken, row.isSelected, actions)
                    .heightIn(min = SkwirlTheme.sizes.rowMinHeight)
                    .padding(start = inset, top = spacing.space3, bottom = spacing.space3),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.padding(top = spacing.space1).size(SkwirlTheme.sizes.iconInline)) {
                if (row.isSelected) {
                    Icon(painterResource(R.drawable.weather_ic_check), contentDescription = null, tint = ink)
                }
            }
            Spacer(Modifier.width(spacing.space3))
            // At largeFont the temperature joins the text column, so the lines keep the full width (TOKENS.md §9).
            val stacked = isLargeFont()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PlacesDimens.LineGap)) {
                Text(row.name, style = SkwirlTheme.typography.titleMedium, color = ink)
                if (stacked) row.forecast?.let { CurrentTemperature(it, ink, inkVariant) }
                row.subtitle?.let { Text(it, style = SkwirlTheme.typography.bodyMedium, color = inkVariant) }
                ForecastLines(row.forecast, row.forecastUnreadable, ink, inkVariant)
            }
            if (!stacked) {
                row.forecast?.let { forecast ->
                    Spacer(Modifier.width(spacing.space2))
                    CurrentTemperature(forecast, ink, inkVariant)
                }
            }
        }
        RowMenu(row.name, actions, ink)
    }
}

/** After `clickable`: one node read once (not label + every visible line), its selected state and its actions. */
private fun Modifier.rowSemantics(
    spoken: String,
    isSelected: Boolean,
    actions: List<RowAction>,
): Modifier =
    clearAndSetSemantics {
        contentDescription = spoken
        role = Role.Button
        selected = isSelected
        customActions =
            actions.map { action ->
                CustomAccessibilityAction(action.label) {
                    action.invoke()
                    true
                }
            }
    }

/** The condition glyph and the current temperature as a Fraunces numeral, "◐ 18°". */
@Composable
private fun CurrentTemperature(
    forecast: SavedForecastUi,
    ink: Color,
    inkVariant: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        WeatherIcon(
            type = forecast.condition.iconType(),
            daypart = forecast.daypart,
            tint = inkVariant,
            modifier = Modifier.size(SkwirlTheme.sizes.iconControl),
        )
        Spacer(Modifier.width(SkwirlTheme.spacing.space1))
        Text(forecast.temperature.short(), style = SkwirlTheme.typography.headlineMedium, color = ink)
    }
}

@Composable
private fun ForecastLines(
    forecast: SavedForecastUi?,
    unreadable: Boolean,
    ink: Color,
    inkVariant: Color,
) {
    val body = SkwirlTheme.typography.bodyMedium
    if (forecast == null) {
        Text(stringResource(if (unreadable) R.string.places_unreadable else R.string.places_uncached), style = body, color = inkVariant)
        return
    }
    val separator = stringResource(R.string.places_line_separator)
    val line =
        listOf(
            forecast.localTime,
            stringResource(forecast.condition.labelRes()),
            stringResource(R.string.places_high_low, forecast.high.short(), forecast.low.short()),
        ).joinToString(separator)
    Column(verticalArrangement = Arrangement.spacedBy(PlacesDimens.LineGap)) {
        Text(line, style = body, color = ink)
        if (forecast.isStale) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(SkwirlIcons.Clock),
                    contentDescription = null,
                    tint = inkVariant,
                    modifier = Modifier.size(PlacesDimens.StaleIcon),
                )
                Spacer(Modifier.width(SkwirlTheme.spacing.space1))
                Text(stringResource(R.string.places_retrieved, forecast.age.display()), style = body, color = inkVariant)
            }
        }
    }
}

/** "Options for Zagreb": a 48 dp button with the row's actions in a menu. */
@Composable
private fun RowMenu(
    name: String,
    actions: List<RowAction>,
    ink: Color,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.padding(top = SkwirlTheme.spacing.space1)) {
        IconButton(
            onClick = { open = true },
            colors = IconButtonDefaults.iconButtonColors(contentColor = ink),
            modifier = Modifier.skwirlFocusRing(SkwirlTheme.colorScheme.primary),
        ) {
            Icon(painterResource(R.drawable.weather_ic_more), contentDescription = stringResource(R.string.places_options, name))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label, style = SkwirlTheme.typography.bodyLarge) },
                    onClick = {
                        open = false
                        action.invoke()
                    },
                )
            }
        }
    }
}

/**
 * "Zagreb, City of Zagreb, Croatia. Local time 14:20. Forecast: rain, 9 degrees Celsius, high 11, low 6. Retrieved 3
 * hours ago." The retrieval age is spoken when the row shows it (stale); "No forecast saved." when nothing is cached.
 */
@Composable
internal fun spokenRow(row: SavedPlaceRowUi): String {
    val name =
        when {
            row.region != null && row.country != null -> {
                stringResource(R.string.search_result_spoken_name_region_country, row.name, row.region, row.country)
            }

            row.region != null || row.country != null -> {
                stringResource(R.string.search_result_spoken_name_part, row.name, row.region ?: row.country.orEmpty())
            }

            else -> {
                row.name
            }
        }
    val forecast =
        row.forecast ?: return stringResource(
            R.string.places_spoken_row,
            name,
            stringResource(if (row.forecastUnreadable) R.string.places_spoken_unreadable else R.string.places_spoken_uncached),
        )
    val parts =
        buildList {
            add(stringResource(R.string.places_spoken_local_time, forecast.localTime))
            add(
                stringResource(
                    R.string.places_spoken_forecast,
                    stringResource(forecast.condition.labelRes()),
                    forecast.temperature.spoken(),
                    forecast.high.spokenNumber(),
                    forecast.low.spokenNumber(),
                ),
            )
            if (forecast.isStale) add(stringResource(R.string.places_spoken_retrieved, forecast.age.spoken()))
        }
    return stringResource(R.string.places_spoken_row, name, parts.joinToString(" "))
}

/** "just now", "5 minutes ago", "3 hours ago", "2 days ago": the visible age in words. */
@Composable
internal fun AgeUi.spoken(): String =
    when (unit) {
        AgeUnit.JUST_NOW -> stringResource(R.string.places_age_spoken_just_now)
        AgeUnit.MINUTES -> pluralStringResource(R.plurals.places_age_spoken_minutes, amount, amount)
        AgeUnit.HOURS -> pluralStringResource(R.plurals.places_age_spoken_hours, amount, amount)
        AgeUnit.DAYS -> pluralStringResource(R.plurals.places_age_spoken_days, amount, amount)
    }
