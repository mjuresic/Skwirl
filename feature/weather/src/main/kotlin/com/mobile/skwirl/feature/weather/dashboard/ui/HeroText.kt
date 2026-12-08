package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.AttributionUi
import com.mobile.skwirl.feature.weather.dashboard.HeroUi
import com.mobile.skwirl.feature.weather.dashboard.PlaceUi

@Composable
internal fun Provenance(
    place: PlaceUi,
    hero: HeroUi,
    attribution: AttributionUi,
) {
    val retrieved = hero.retrievedAt.display()
    val validAt = hero.conditions?.validAt?.display()
    val visible =
        if (validAt != null) {
            stringResource(R.string.weather_provenance, validAt, retrieved, attribution.sourceName)
        } else {
            stringResource(R.string.weather_provenance_no_current, retrieved, attribution.sourceName)
        }
    val spoken =
        if (validAt != null) {
            stringResource(R.string.weather_spoken_provenance, validAt, retrieved, attribution.sourceName, place.name)
        } else {
            stringResource(R.string.weather_spoken_provenance_no_current, retrieved, attribution.sourceName, place.name)
        }
    Text(
        text = visible,
        style = SkwirlTheme.typography.bodySmall,
        color = SkwirlTheme.colors.heroOnVariant,
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
    )
}

/** SCREENS.md §1.5 item 3. */
@Composable
internal fun heroSummary(hero: HeroUi): String {
    val conditions = hero.conditions
    val localTime = hero.localTime.time
    val date = hero.localDateText
    return if (conditions == null) {
        stringResource(R.string.weather_spoken_hero_no_current, hero.high.spokenNumber(), hero.low.spokenNumber(), localTime, date)
    } else {
        stringResource(
            R.string.weather_spoken_hero,
            conditions.temperature.spoken(),
            stringResource(conditions.condition.labelRes()).lowercase(),
            conditions.feelsLike.spokenNumber(),
            hero.high.spokenNumber(),
            hero.low.spokenNumber(),
            localTime,
            date,
        )
    }
}
