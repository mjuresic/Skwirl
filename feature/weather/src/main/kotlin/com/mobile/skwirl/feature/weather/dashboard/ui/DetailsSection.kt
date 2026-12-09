package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.component.StatTile
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.designsystem.theme.isLargeFont
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.AttributionUi
import com.mobile.skwirl.feature.weather.dashboard.DetailsUi
import com.mobile.skwirl.feature.weather.settings.openInBrowser

/** One detail tile's content; `value == null` renders "Not available". */
private data class Tile(
    val label: String,
    val value: String?,
    val unit: String?,
    val supporting: String?,
    val spoken: String,
    val icon: Int,
)

/**
 * "Details" (SCREENS.md §1.3): humidity, wind with gusts, visibility with the hour it is for, sunrise and sunset. Two
 * columns of equal-height tiles; one column at large font. No UV or pressure: they are not in the SPEC §5.3 data.
 */
@Composable
internal fun DetailsSection(
    details: DetailsUi,
    modifier: Modifier = Modifier,
) {
    val tiles = detailTiles(details)
    val columns = if (isLargeFont()) 1 else 2
    val gutter = SkwirlTheme.spacing.space3
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(title = stringResource(R.string.weather_details_title))
        Spacer(Modifier.height(DashboardDimens.HeaderGap))
        Column(verticalArrangement = Arrangement.spacedBy(gutter)) {
            tiles.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gutter)) {
                    row.forEach { tile ->
                        StatTile(
                            label = tile.label,
                            value = tile.value,
                            unit = tile.unit,
                            supportingText = tile.supporting,
                            contentDescription = tile.spoken,
                            iconRes = tile.icon,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun detailTiles(details: DetailsUi): List<Tile> {
    val humidity = details.humidity
    val wind = details.wind?.text?.valueAndUnit()
    val gusts = details.gusts?.text
    val visibility = details.visibility
    val visibilityAt = details.visibilityAt?.display()
    val sunrise = details.sunrise?.display()
    val sunset = details.sunset?.display()
    val notAvailable = stringResource(R.string.weather_not_available)
    return listOf(
        Tile(
            label = stringResource(R.string.weather_humidity),
            value = humidity?.text,
            unit = null,
            supporting = null,
            spoken = stringResource(R.string.weather_spoken_humidity, humidity.spokenPercent()),
            icon = SkwirlIcons.Droplet,
        ),
        Tile(
            label = stringResource(R.string.weather_wind),
            value = wind?.first,
            unit = wind?.second,
            supporting = if (wind == null && gusts == null) null else stringResource(R.string.weather_gusts, gusts ?: missing()),
            spoken =
                if (wind == null && gusts == null) {
                    stringResource(R.string.weather_spoken_wind_missing)
                } else {
                    stringResource(R.string.weather_spoken_wind, details.wind.spoken(), details.gusts.spoken())
                },
            icon = R.drawable.weather_ic_wind,
        ),
        Tile(
            label = stringResource(R.string.weather_visibility),
            value = visibility?.text?.valueAndUnit()?.first,
            unit = visibility?.text?.valueAndUnit()?.second,
            supporting = visibilityAt?.let { stringResource(R.string.weather_visibility_at, it) },
            spoken =
                if (visibility == null) {
                    stringResource(R.string.weather_spoken_visibility_missing)
                } else {
                    stringResource(R.string.weather_spoken_visibility, visibility.spoken(), visibilityAt ?: notAvailable)
                },
            icon = R.drawable.weather_ic_visibility,
        ),
        Tile(
            label = stringResource(R.string.weather_sunrise),
            value = sunrise,
            unit = null,
            supporting = stringResource(R.string.weather_sunset, sunset ?: missing()),
            spoken = stringResource(R.string.weather_spoken_sun, sunrise ?: notAvailable, sunset ?: notAvailable),
            icon = R.drawable.weather_ic_sunrise,
        ),
    )
}

/** "Weather data by Open-Meteo.com ↗": opens the provider site, the wording its terms ask for. 48 dp tall. */
@Composable
internal fun AttributionLink(
    attribution: AttributionUi,
    onOpenError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val host = attribution.displayHost()
    val label = stringResource(R.string.weather_attribution, host)
    val open: () -> Unit = { if (!context.openInBrowser(attribution.url)) onOpenError() }
    // Android exposes annotated semantics text as a link span. Keep the whole row as the touch and keyboard target.
    val link =
        buildAnnotatedString {
            withLink(LinkAnnotation.Url(attribution.url, linkInteractionListener = { open() })) { append(label) }
        }
    val action = stringResource(R.string.weather_attribution_action, host)
    val primary = SkwirlTheme.colorScheme.primary
    Row(
        modifier =
            modifier
                .heightIn(min = SkwirlTheme.sizes.minTouchTarget)
                .skwirlFocusRing(primary)
                .clickable(onClickLabel = action, onClick = open)
                .clearAndSetSemantics {
                    text = link
                    role = Role.Button
                    onClick(label = action) {
                        open()
                        true
                    }
                }.padding(horizontal = SkwirlTheme.spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.weather_external_link, label), style = SkwirlTheme.typography.bodySmall, color = primary)
    }
}

/** "Open-Meteo.com": the link's host, spelled like the source name where it starts with it. */
internal fun AttributionUi.displayHost(): String {
    val host = url.substringAfter("://").substringBefore('/').removePrefix("www.")
    return if (host.startsWith(sourceName, ignoreCase = true)) sourceName + host.substring(sourceName.length) else host
}
