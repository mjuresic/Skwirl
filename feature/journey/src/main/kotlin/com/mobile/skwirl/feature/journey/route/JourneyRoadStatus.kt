package com.mobile.skwirl.feature.journey.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.mobile.skwirl.core.designsystem.icon.SkwirlIcons
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.journey.JourneyEvaluation
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.RoadIncidentKind
import com.mobile.skwirl.core.domain.journey.RoadNotice
import com.mobile.skwirl.core.domain.journey.RoadStructure
import com.mobile.skwirl.core.domain.journey.RoadStructureKind
import com.mobile.skwirl.core.domain.journey.roadNotices
import com.mobile.skwirl.feature.journey.JourneyIconLine
import com.mobile.skwirl.feature.journey.R
import java.time.ZonedDateTime
import com.mobile.skwirl.core.designsystem.R as DesignR

private const val SUMMARY_NOTICES = 3
private const val FIX_THE_MAP_URL = "https://www.openstreetmap.org/fixthemap"

/** Where the bridge and tunnel lookup stands for the current plan (V-012). */
internal sealed interface StructureLookup {
    data object Pending : StructureLookup

    data object Unavailable : StructureLookup

    data class Found(
        val structures: List<RoadStructure>,
    ) : StructureLookup
}

/** The road next to the weather: live reports when a traffic source answered, and bridges exposed to the forecast. */
@Immutable
internal data class RoadStatus(
    val structures: StructureLookup,
    /** False when the route came without live traffic: closures are unknown, never "none". */
    val live: Boolean,
    val notices: List<RoadNotice>,
    /** When live traffic was read, in the trip's time zone: the route request of the plan on screen. */
    val checkedAt: ZonedDateTime? = null,
) {
    /** The most serious first (closures, then high-risk bridges), each group in route order. */
    val bySeriousness: List<RoadNotice> get() = notices.sortedBy { it.seriousness() }

    companion object {
        fun of(
            structures: StructureLookup,
            plan: JourneyPlan,
            evaluation: JourneyEvaluation,
        ): RoadStatus {
            val found = (structures as? StructureLookup.Found)?.structures.orEmpty()
            val incidents = plan.providedRoute.incidents
            return RoadStatus(
                structures = structures,
                live = incidents != null,
                notices = roadNotices(found, incidents, evaluation.checkpoints.map { it.assessed }),
                // The route and its traffic arrive together, just before the plan is first evaluated.
                checkedAt = incidents?.let { plan.initialEvaluation.evaluatedAt.atZone(plan.inputs.displayZone) },
            )
        }
    }
}

private fun RoadNotice.seriousness(): Int =
    when {
        this is RoadNotice.Live && incident.kind == RoadIncidentKind.CLOSED -> 0
        this is RoadNotice.Exposed && reason.severity == Severity.HIGH -> 1
        else -> 2
    }

/** The notices on the stretch a checkpoint stands for: halfway to its neighbours, as its hazard zone does. */
internal fun RoadStatus.near(
    evaluation: JourneyEvaluation,
    checkpointIndex: Int,
): List<RoadNotice> {
    val distances = evaluation.checkpoints.map { it.assessed.checkpoint.position.distanceMeters }
    val at = distances.getOrNull(checkpointIndex) ?: return emptyList()
    val from = distances.getOrNull(checkpointIndex - 1)?.let { (it + at) / 2 } ?: Double.NEGATIVE_INFINITY
    val to = distances.getOrNull(checkpointIndex + 1)?.let { (it + at) / 2 } ?: Double.POSITIVE_INFINITY
    return notices.filter { it.endMeters >= from && it.startMeters <= to }
}

/** Road status in the trip summary: up to three notices, then whether closures and bridges were checked at all. */
@Composable
internal fun RoadStatusSection(
    status: RoadStatus,
    roadside: RoadsideNames,
    modifier: Modifier = Modifier,
) {
    val format = rememberRouteFormat()
    val muted = SkwirlTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        Text(
            stringResource(R.string.journey_road_status),
            style = SkwirlTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        val shown = status.bySeriousness.take(SUMMARY_NOTICES)
        shown.forEach { RoadNoticeLine(it, roadside, format) }
        val more = status.notices.size - shown.size
        if (more > 0) {
            Text(pluralStringResource(R.plurals.journey_road_more, more, more), style = SkwirlTheme.typography.bodyMedium)
        }
        val checkedAt = status.checkedAt?.let(format::clock)
        when {
            !status.live -> {
                JourneyIconLine(SkwirlIcons.Offline, stringResource(R.string.journey_road_no_live), tint = muted)
            }

            checkedAt == null -> {
                Unit
            }

            status.notices.none { it is RoadNotice.Live } -> {
                JourneyIconLine(SkwirlIcons.Clock, stringResource(R.string.journey_road_live_clear, checkedAt), tint = muted)
            }

            else -> {
                JourneyIconLine(SkwirlIcons.Clock, stringResource(R.string.journey_road_live_checked, checkedAt), tint = muted)
            }
        }
        StructureLine(status.structures, muted)
    }
}

@Composable
private fun StructureLine(
    lookup: StructureLookup,
    muted: Color,
) {
    when (lookup) {
        StructureLookup.Pending -> {
            JourneyIconLine(SkwirlIcons.Clock, stringResource(R.string.journey_road_structures_pending), tint = muted)
        }

        StructureLookup.Unavailable -> {
            JourneyIconLine(SkwirlIcons.Offline, stringResource(R.string.journey_road_structures_unavailable), tint = muted)
        }

        is StructureLookup.Found -> {
            val bridges = lookup.structures.count { it.kind == RoadStructureKind.BRIDGE }
            val tunnels = lookup.structures.size - bridges
            Text(
                stringResource(
                    R.string.journey_road_structures_checked,
                    pluralStringResource(R.plurals.journey_road_bridges, bridges, bridges),
                    pluralStringResource(R.plurals.journey_road_tunnels, tunnels, tunnels),
                ),
                style = SkwirlTheme.typography.bodyMedium,
                color = muted,
            )
            StructureAttribution()
        }
    }
}

/** FOSSGIS asks apps using its Valhalla server to credit the data and link to "fix the map". */
@Composable
private fun StructureAttribution() {
    val linkStyle = TextLinkStyles(SpanStyle(color = SkwirlTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    val credit = stringResource(R.string.journey_road_attribution)
    val fix = stringResource(R.string.journey_road_fix_the_map)
    Text(
        buildAnnotatedString {
            append(credit)
            append(" · ")
            withLink(LinkAnnotation.Url(FIX_THE_MAP_URL, linkStyle)) { append(fix) }
        },
        style = SkwirlTheme.typography.labelSmall,
        color = SkwirlTheme.colorScheme.onSurfaceVariant,
    )
}

/** The notices on the selected checkpoint's stretch of road, in the checkpoint card. */
@Composable
internal fun CheckpointRoadNotices(
    notices: List<RoadNotice>,
    roadside: RoadsideNames,
    format: JourneyRouteFormat,
) {
    notices.forEach { RoadNoticeLine(it, roadside, format) }
}

@Composable
private fun RoadNoticeLine(
    notice: RoadNotice,
    roadside: RoadsideNames,
    format: JourneyRouteFormat,
) {
    val road = roadside.roadAt((notice.startMeters + notice.endMeters) / 2)
    val distance = format.distance(notice.startMeters)
    val where = if (road == null) distance else stringResource(R.string.journey_road_where, road, distance)
    when (notice) {
        is RoadNotice.Live -> {
            val kind = notice.incident.kind
            val label =
                stringResource(
                    when (kind) {
                        RoadIncidentKind.CLOSED -> R.string.journey_road_closed
                        RoadIncidentKind.RESTRICTED -> R.string.journey_road_restricted
                        RoadIncidentKind.WORKS -> R.string.journey_road_works
                        RoadIncidentKind.INCIDENT -> R.string.journey_road_incident
                    },
                )
            val text = listOfNotNull(label, where, notice.incident.description).joinToString(" · ")
            if (kind == RoadIncidentKind.CLOSED) {
                JourneyIconLine(SkwirlIcons.Error, text, tint = SkwirlTheme.colorScheme.error)
            } else {
                JourneyIconLine(DesignR.drawable.ds_ic_hazard_caution, text, tint = SkwirlTheme.colors.hazardCaution.accent)
            }
        }

        is RoadNotice.Exposed -> {
            val bridge = notice.structure.name ?: stringResource(R.string.journey_road_bridge_at, where)
            val reason =
                if (notice.reason.kind == HazardKind.WIND_GUST) R.string.journey_road_bridge_gusts else R.string.journey_road_bridge_icy
            val high = notice.reason.severity == Severity.HIGH
            JourneyIconLine(
                if (high) DesignR.drawable.ds_ic_hazard_high else DesignR.drawable.ds_ic_hazard_caution,
                stringResource(reason, bridge),
                tint = if (high) SkwirlTheme.colors.hazardHigh.accent else SkwirlTheme.colors.hazardCaution.accent,
            )
        }
    }
}
