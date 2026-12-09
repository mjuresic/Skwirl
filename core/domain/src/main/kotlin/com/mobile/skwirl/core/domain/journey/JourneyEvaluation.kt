package com.mobile.skwirl.core.domain.journey

import com.mobile.skwirl.core.domain.hazard.HazardAssessment
import com.mobile.skwirl.core.domain.hazard.HazardEvaluator
import com.mobile.skwirl.core.domain.hazard.HazardField
import com.mobile.skwirl.core.domain.hazard.HazardKind
import com.mobile.skwirl.core.domain.hazard.RiskProfile
import com.mobile.skwirl.core.domain.hazard.Severity
import com.mobile.skwirl.core.domain.weather.WeatherError
import java.time.Instant
import java.util.Collections

data class JourneyEvaluation(
    val departure: Instant,
    val evaluatedAt: Instant,
    val checkpoints: List<JourneyCheckpointEvaluation>,
    val zones: List<HazardZone>,
)

data class JourneyCheckpointEvaluation(
    val assessed: AssessedCheckpoint,
    val weather: RouteWeatherSample?,
    val retrievedAt: Instant?,
    val expiresAt: Instant?,
    val refreshError: WeatherError?,
) {
    fun isStaleAt(instant: Instant): Boolean = expiresAt?.let { instant >= it } ?: false
}

internal fun evaluateCheckpoint(
    checkpoint: TimedCheckpoint,
    forecast: CheckpointForecast,
    evaluator: HazardEvaluator,
): JourneyCheckpointEvaluation {
    val weather =
        forecast.sample(checkpoint.arrival)?.let {
            it.copy(hazardHours = Collections.unmodifiableList(it.hazardHours.toList()))
        }
    val raw = weather?.hazardHours.orEmpty().map { evaluator.evaluate(it, forecast.source) }
    val assessment =
        summarizeHours(raw) ?: HazardAssessment(
            RiskProfile.V1,
            forecast.source,
            checkpoint.arrival,
            Severity.UNKNOWN,
            emptyList(),
            Collections.unmodifiableSet(HazardField.entries.toSet()),
        )
    return JourneyCheckpointEvaluation(
        AssessedCheckpoint(checkpoint, assessment),
        weather,
        forecast.retrievedAt,
        forecast.expiresAt,
        forecast.refreshError,
    )
}

private fun summarizeHours(hours: List<HazardAssessment>): HazardAssessment? {
    // A missing hour outranks LOW. Triggered rules still win when another raw hour is partial.
    val strongest = hours.maxByOrNull { SEVERITY_ORDER.indexOf(it.severity) } ?: return null
    val reasons = hours.flatMap { it.reasons }.groupBy { it.kind }
    return strongest.copy(
        reasons =
            buildList {
                HazardKind.entries.forEach { kind ->
                    reasons[kind]?.maxByOrNull { it.severity }?.let(::add)
                }
            },
        missingFields = buildSet { hours.forEach { addAll(it.missingFields) } },
    )
}

private val SEVERITY_ORDER = listOf(Severity.LOW, Severity.UNKNOWN, Severity.CAUTION, Severity.HIGH)
