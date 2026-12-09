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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.mobile.skwirl.core.designsystem.component.MascotPose
import com.mobile.skwirl.core.designsystem.component.SectionHeader
import com.mobile.skwirl.core.designsystem.component.SkwirlMascot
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

/** Test tag of the status node. */
internal const val SEARCH_STATUS_TAG = "searchStatus"

/** Test tag of the idle offline notice line. */
internal const val SEARCH_OFFLINE_LINE_TAG = "searchOfflineLine"

internal fun LazyListScope.idleMessage(mascotProgress: (() -> Float)?) =
    item(key = "idle", contentType = "message") {
        SearchMessage(
            title = stringResource(R.string.search_idle_title),
            message = stringResource(R.string.search_idle_message),
            mascotProgress = mascotProgress,
        )
    }

/** A message in place of results: decorative illustration, title (a heading) and what to do. */
@Immutable
internal data class SearchMessageUi(
    val title: String,
    val body: String,
    @param:DrawableRes val icon: Int? = null,
)

/**
 * The status of a search (SCREENS.md §2 "count/status"): a one-line [line] ("Searching…", "3 results") or, when there is
 * nothing to list, a [message]. TalkBack speaks [spoken]. Only [settled] states are a polite live region, so each settled
 * result set (or failure) is announced once, and "Searching…" is never announced while typing.
 */
@Immutable
internal data class SearchStatus(
    val spoken: String,
    val settled: Boolean,
    val line: String? = null,
    val message: SearchMessageUi? = null,
)

@Composable
internal fun searchStatus(content: PlaceSearchContent): SearchStatus? =
    when (content) {
        PlaceSearchContent.Idle, is PlaceSearchContent.Recent -> {
            null
        }

        is PlaceSearchContent.Loading -> {
            // Says why the rows below are dimmed and cannot be chosen; read when visited, never announced while typing.
            val line =
                if (content.previousResults.isEmpty()) {
                    stringResource(R.string.search_searching)
                } else {
                    stringResource(R.string.search_updating, content.query)
                }
            SearchStatus(spoken = line, settled = false, line = line)
        }

        is PlaceSearchContent.Results -> {
            val count = content.items.size
            SearchStatus(
                spoken = pluralStringResource(R.plurals.search_result_count_spoken, count, count, content.query),
                settled = true,
                line = pluralStringResource(R.plurals.search_result_count, count, count),
            )
        }

        is PlaceSearchContent.Empty -> {
            SearchStatus(
                spoken = stringResource(R.string.search_empty_spoken, content.query),
                settled = true,
                message =
                    SearchMessageUi(
                        title = stringResource(R.string.search_empty_title, content.query),
                        body = stringResource(R.string.search_empty_message),
                    ),
            )
        }

        is PlaceSearchContent.Offline -> {
            SearchStatus(
                spoken = stringResource(R.string.search_offline_spoken),
                settled = true,
                message =
                    SearchMessageUi(
                        icon = SkwirlIcons.Offline,
                        title = stringResource(R.string.search_offline_title),
                        body = stringResource(R.string.search_offline_message),
                    ),
            )
        }

        is PlaceSearchContent.Error -> {
            errorStatus(content)
        }
    }

@Composable
private fun errorStatus(content: PlaceSearchContent.Error): SearchStatus =
    if (content.isRateLimited) {
        SearchStatus(
            spoken = stringResource(R.string.search_rate_limited_message),
            settled = true,
            message =
                SearchMessageUi(
                    icon = SkwirlIcons.Error,
                    title = stringResource(R.string.search_rate_limited_status),
                    body = stringResource(R.string.search_rate_limited_body),
                ),
        )
    } else {
        val cause = stringResource(content.error.searchMessageRes())
        SearchStatus(
            spoken = stringResource(R.string.search_error_spoken, cause),
            settled = true,
            message = SearchMessageUi(icon = SkwirlIcons.Error, title = stringResource(R.string.search_error_title), body = cause),
        )
    }

/**
 * The status as one node that keeps its identity across states (the same lazy item): its text changes and, once
 * settled, it is a polite live region, so TalkBack announces it once. As a message it is also a heading.
 */
@Composable
internal fun SearchStatusItem(
    status: SearchStatus,
    margin: Dp,
    modifier: Modifier = Modifier,
    mascotProgress: (() -> Float)? = null,
) {
    val message = status.message
    Box(
        modifier =
            modifier
                .testTag(SEARCH_STATUS_TAG)
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = status.spoken
                    if (status.settled) liveRegion = LiveRegionMode.Polite
                    if (message != null) heading()
                },
    ) {
        if (message != null) {
            SearchMessage(
                title = message.title,
                message = message.body,
                icon = message.icon,
                titleIsHeading = false,
                mascotProgress = mascotProgress,
                // No results: the cloudy pose, a little puzzled.
                mascotPose = MascotPose.CLOUDY,
            )
        } else {
            Text(
                text = status.line.orEmpty(),
                style = SkwirlTheme.typography.labelLarge,
                color = SkwirlTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = margin, vertical = SkwirlTheme.spacing.space2),
            )
        }
    }
}

@Composable
internal fun RetryButton(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryDescription = stringResource(R.string.search_retry_description)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Button(
            onClick = onRetry,
            modifier =
                Modifier
                    .skwirlFocusRing(SkwirlTheme.colorScheme.primary)
                    .buttonLabel(retryDescription, onRetry),
        ) {
            Text(stringResource(DesignR.string.ds_action_retry), style = SkwirlTheme.typography.labelLarge)
        }
    }
}

/**
 * Idle, no match, offline and failure (SCREENS.md §2): a decorative illustration, title and plain-words message.
 * The surrounding status node handles live announcements.
 */
@Composable
internal fun SearchMessage(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    titleIsHeading: Boolean = true,
    mascotProgress: (() -> Float)? = null,
    mascotPose: MascotPose = MascotPose.WELCOME,
) {
    val spacing = SkwirlTheme.spacing
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = spacing.space8, end = spacing.space8, top = spacing.space6, bottom = spacing.space4)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = SkwirlTheme.sizes.errorMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            StateIllustration(icon)
            Spacer(Modifier.height(spacing.space4))
        } else if (mascotProgress != null) {
            SkwirlMascot(
                pose = mascotPose,
                height = SkwirlTheme.sizes.mascotState,
                progress = mascotProgress,
                modifier = Modifier.padding(bottom = spacing.space3),
            )
        }
        Text(
            text = title,
            style = SkwirlTheme.typography.headlineSmall,
            color = SkwirlTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = if (titleIsHeading) Modifier.semantics { heading() } else Modifier,
        )
        Spacer(Modifier.height(spacing.space2))
        Text(
            text = message,
            style = SkwirlTheme.typography.bodyLarge,
            color = SkwirlTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Inline offline notice while no query is active; Saved and Recent below remain selectable. */
@Composable
internal fun SearchOfflineLine(
    margin: Dp,
    modifier: Modifier = Modifier,
) {
    val scheme = SkwirlTheme.colorScheme
    Row(
        modifier =
            modifier
                .testTag(SEARCH_OFFLINE_LINE_TAG)
                .padding(horizontal = margin, vertical = SkwirlTheme.spacing.space2)
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(SkwirlIcons.Offline),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(SkwirlTheme.sizes.iconInline),
        )
        Spacer(Modifier.width(SkwirlTheme.spacing.space2))
        Text(
            text = stringResource(R.string.search_offline_label),
            style = SkwirlTheme.typography.titleMedium,
            color = scheme.onSurface,
        )
        Spacer(Modifier.width(SkwirlTheme.spacing.space2))
        Text(
            text = stringResource(R.string.search_offline_message),
            style = SkwirlTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The cause of a failed search in words a person can act on. */
internal fun WeatherError.searchMessageRes(): Int =
    when (this) {
        is WeatherError.Network -> {
            when (kind) {
                NetworkFailureKind.TIMEOUT -> R.string.search_error_timeout
                NetworkFailureKind.OFFLINE, NetworkFailureKind.CONNECTION -> R.string.search_error_connection
            }
        }

        is WeatherError.Http -> {
            if (isServerError) R.string.search_error_server else R.string.search_error_generic
        }

        is WeatherError.RateLimited -> {
            R.string.search_rate_limited_message
        }

        is WeatherError.NotFound, is WeatherError.Parse, is WeatherError.Unknown -> {
            R.string.search_error_generic
        }
    }
