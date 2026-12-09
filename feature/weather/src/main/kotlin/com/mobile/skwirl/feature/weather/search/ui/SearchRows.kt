package com.mobile.skwirl.feature.weather.search.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.component.skwirlFocusRing
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.buttonLabel
import com.mobile.skwirl.feature.weather.dashboard.ui.StateIllustration
import com.mobile.skwirl.feature.weather.search.PlaceSearchContent
import com.mobile.skwirl.feature.weather.search.PlaceSearchItemUi
import com.mobile.skwirl.feature.weather.search.PlaceSearchUiState
import com.mobile.skwirl.core.designsystem.R as DesignR

/**
 * One place: name (`titleMedium`), then "region · country" (`bodyMedium`), both wrapping, never truncated. One button
 * node for TalkBack, "Krk, Primorje-Gorski Kotar, Croatia". [alpha] is read in the draw layer only.
 */
@Composable
internal fun PlaceRow(
    item: PlaceSearchItemUi,
    @DrawableRes icon: Int,
    enabled: Boolean,
    onSelect: (Place) -> Unit,
    margin: Dp,
    modifier: Modifier = Modifier,
    alpha: () -> Float = { 1f },
) {
    val spoken = spokenPlace(item)
    val shape = SkwirlTheme.shapes.large
    val inset = SkwirlTheme.spacing.space2
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = margin - inset)
                .graphicsLayer { this.alpha = alpha() }
                .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                .clip(shape)
                .clickable(enabled = enabled, role = Role.Button) { onSelect(item.place) }
                // Clear the child Texts so TalkBack reads the spoken label once, not label + visible text.
                .clearAndSetSemantics { contentDescription = spoken }
                .heightIn(min = SkwirlTheme.sizes.rowMinHeight)
                .padding(horizontal = inset, vertical = SkwirlTheme.spacing.space3),
        // Top, so the glyph stays with the name when the region wraps at large font sizes.
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(SearchDimens.RowIconCircle).background(SkwirlTheme.colors.tile, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = SkwirlTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
            )
        }
        Spacer(Modifier.width(SkwirlTheme.spacing.space4))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SearchDimens.RowLineGap)) {
            Text(text = item.name, style = SkwirlTheme.typography.titleMedium, color = SkwirlTheme.colorScheme.onSurface)
            item.disambiguationLabel?.let { label ->
                Text(text = label, style = SkwirlTheme.typography.bodyMedium, color = SkwirlTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** "Name, region, country" with whatever parts exist, as one spoken label. */
@Composable
internal fun spokenPlace(item: PlaceSearchItemUi): String {
    val region = item.region
    val country = item.country
    return when {
        region != null && country != null -> {
            stringResource(R.string.search_result_spoken_name_region_country, item.name, region, country)
        }

        region != null || country != null -> {
            stringResource(R.string.search_result_spoken_name_part, item.name, region ?: country.orEmpty())
        }

        else -> {
            item.name
        }
    }
}

/** "Recent" heading with the "Clear" action, which asks first. */
@Composable
internal fun RecentHeader(
    margin: Dp,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.search_recent_clear_description)
    SectionHeader(
        title = stringResource(R.string.search_recent),
        modifier = modifier.padding(start = margin, end = margin - SkwirlTheme.spacing.space3, top = SkwirlTheme.spacing.space2),
        action = {
            TextButton(
                onClick = onClear,
                modifier = Modifier.skwirlFocusRing(SkwirlTheme.colorScheme.primary).buttonLabel(description, onClear),
            ) {
                Text(stringResource(R.string.search_recent_clear), style = SkwirlTheme.typography.labelLarge)
            }
        },
    )
}

/** "Saved", in the same section style as "Recent". */
@Composable
internal fun SavedHeader(
    margin: Dp,
    modifier: Modifier = Modifier,
) {
    SectionHeader(
        title = stringResource(R.string.search_saved),
        modifier = modifier.padding(start = margin, end = margin, top = SkwirlTheme.spacing.space2),
    )
}

@Composable
internal fun ClearRecentsDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_recent_clear_title)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.search_recent_clear_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.search_recent_clear_cancel)) } },
    )
}
