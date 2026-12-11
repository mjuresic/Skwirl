package com.mobile.skwirl.feature.journey.checkpoints

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.journey.CheckpointForecast
import com.mobile.skwirl.core.domain.journey.JourneyPlan
import com.mobile.skwirl.core.domain.journey.PlanningRouteRepository
import com.mobile.skwirl.core.domain.journey.RouteForecastRepository
import com.mobile.skwirl.core.domain.journey.RouteWeatherSample
import com.mobile.skwirl.core.domain.journey.TimedCheckpoint
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.route.ProvidedRoute
import com.mobile.skwirl.core.domain.route.Route
import com.mobile.skwirl.core.domain.route.RouteLeg
import com.mobile.skwirl.core.domain.route.RouteProvider
import com.mobile.skwirl.core.domain.route.RouteSource
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Centimetres
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import com.mobile.skwirl.feature.journey.JourneyActions
import com.mobile.skwirl.feature.journey.JourneyPlanner
import com.mobile.skwirl.feature.journey.JourneyUiState
import com.mobile.skwirl.feature.journey.PlanningState
import com.mobile.skwirl.feature.journey.planner.JourneyDraft
import com.mobile.skwirl.feature.journey.planner.StopDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val SampleZone = ZoneId.of("Europe/Zagreb")
internal val TimelineSampleDeparture: Instant = Instant.parse("2026-01-02T22:55:00Z")
internal val TimelineSampleDraft =
    JourneyDraft(
        origin = Place("Krk", SampleZone, Coordinates.of(0.0, 0.0)),
        destination = Place("Zagreb", SampleZone, Coordinates.of(0.0, 2.0)),
        departure = TimelineSampleDeparture,
        stops = listOf(StopDraft(0, Place("Rijeka", SampleZone, Coordinates.of(0.0, 1.0)), "15")),
    )

private const val SAMPLE_LEG_METERS = 10000.0
private const val SAMPLE_LEG_SECONDS = 600.0

/** Uses only in-memory synthetic data with deterministic forecast buckets and retrieval times. */
internal suspend fun timelineSamplePlan(
    legMeters: Double = SAMPLE_LEG_METERS,
    legSeconds: Double = SAMPLE_LEG_SECONDS,
): JourneyPlan {
    val clock = Clock.fixed(TimelineSampleDeparture, SampleZone)
    val planner =
        PlanningRouteRepository(
            RouteProvider { points ->
                val legs =
                    points.zipWithNext { from, to ->
                        RouteLeg(listOf(from, to), legMeters = legMeters, legSeconds = legSeconds)
                    }
                val route = (Route.create(legs) as DomainResult.Success).value
                DomainResult.Success(ProvidedRoute(route, points, RouteSource.DEMO_FIXTURE))
            },
            object : RouteForecastRepository {
                override suspend fun load(checkpoints: List<TimedCheckpoint>) =
                    DomainResult.Success(
                        checkpoints.mapIndexed { index, checkpoint ->
                            TimelineSampleForecast(
                                hasWeather = index < checkpoints.lastIndex,
                                hasHazards = index == 0,
                                firstHour = checkpoint.arrival.truncatedTo(ChronoUnit.HOURS),
                            )
                        },
                    )
            },
            clock,
            Dispatchers.Unconfined,
        )
    val inputs = (TimelineSampleDraft.toInputs(clock.instant()) as DomainResult.Success).value
    return (planner.plan(inputs) as DomainResult.Success).value
}

private const val SAMPLE_TEMPERATURE_C = 8.0
private const val CLEAR_VISIBILITY_METERS = 4_000.0
private const val CLEAR_GUST_KM_H = 20.0
private const val HIGH_GUST_KM_H = 85.0
private const val FOG_VISIBILITY_METERS = 500.0

private class TimelineSampleForecast(
    private val hasWeather: Boolean,
    private val hasHazards: Boolean,
    private val firstHour: Instant,
) : CheckpointForecast {
    override val source = WeatherSource.OpenMeteo
    override val retrievedAt: Instant? = Instant.parse("2026-01-02T20:00:00Z").takeIf { hasWeather }
    override val expiresAt: Instant? = Instant.parse("2026-01-02T21:00:00Z").takeIf { hasWeather }
    override val refreshError = null

    override fun sample(arrival: Instant): RouteWeatherSample? {
        if (!hasWeather) return null
        val first =
            HourlyForecast(
                time = firstHour,
                temperature = Celsius(SAMPLE_TEMPERATURE_C),
                precipitationProbability = null,
                precipitation = Millimetres(0.0),
                rain = Millimetres(0.0),
                snowfall = Centimetres(0.0),
                visibility = Metres(CLEAR_VISIBILITY_METERS),
                windSpeed = null,
                windGusts = KmPerHour(CLEAR_GUST_KM_H),
                condition = WeatherCondition.Known.CLEAR_SKY,
            )
        return if (hasHazards) hazardSample(first) else RouteWeatherSample(first, listOf(first))
    }

    private fun hazardSample(first: HourlyForecast): RouteWeatherSample {
        val gusts = first.copy(windGusts = KmPerHour(HIGH_GUST_KM_H))
        val fog =
            first.copy(
                time = firstHour.plus(1, ChronoUnit.HOURS),
                precipitation = null,
                visibility = Metres(FOG_VISIBILITY_METERS),
                condition = WeatherCondition.Known.FOG,
            )
        return RouteWeatherSample(fog, listOf(gusts, fog))
    }
}

private val PreviewPlan by lazy { runBlocking { timelineSamplePlan() } }

@Preview(widthDp = 390, heightDp = 1000)
@Composable
private fun StartedTimelinePreview() {
    SkwirlTheme(reduceMotion = true) {
        JourneyPlanner(
            state =
                JourneyUiState(
                    TimelineSampleDraft,
                    PlanningState.Ready(
                        PreviewPlan,
                        selectedCheckpointId =
                            PreviewPlan.initialEvaluation.checkpoints
                                .first()
                                .checkpointId,
                        started = true,
                    ),
                ),
            actions = JourneyActions(),
        )
    }
}

@Preview(widthDp = 850, heightDp = 1200, locale = "hr", fontScale = 2f)
@Composable
private fun ExpandedTimelinePreview() {
    SkwirlTheme(darkTheme = true, reduceMotion = true) {
        JourneyPlanner(JourneyUiState(TimelineSampleDraft, PlanningState.Ready(PreviewPlan, started = true)), JourneyActions())
    }
}
