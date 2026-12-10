package com.mobile.skwirl.feature.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme

@Composable
internal fun RouteStatus(
    planning: PlanningState,
    modifier: Modifier = Modifier,
    showIdle: Boolean = false,
) {
    val message =
        when (planning) {
            PlanningState.Idle -> if (showIdle) R.string.journey_preview_empty else return
            PlanningState.Loading -> R.string.journey_planning
            is PlanningState.Failed -> planning.error.messageRes()
            is PlanningState.Ready -> return
        }
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .padding(SkwirlTheme.spacing.space4)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2),
        ) {
            Text(
                text = stringResource(message),
                color = if (planning is PlanningState.Failed) SkwirlTheme.colorScheme.error else SkwirlTheme.colorScheme.onSurface,
            )
        }
    }
}
