package com.mobile.skwirl.core.domain.weather

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.time.currentHourBucket
import com.mobile.skwirl.core.domain.time.currentLocalDate
import com.mobile.skwirl.core.domain.time.toLocalDateIn
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Provider attribution metadata for a [Forecast].
 */
data class WeatherSource(
    val id: String,
    val displayName: String,
    val attributionUrl: String,
) {
    init {
        require(id.isNotBlank()) { "WeatherSource id must not be blank" }
        require(displayName.isNotBlank()) { "WeatherSource displayName must not be blank" }
        require(attributionUrl.isNotBlank()) { "WeatherSource attributionUrl must not be blank" }
    }

    companion object {
        val OpenMeteo =
            WeatherSource(
                id = "open-meteo",
                displayName = "Open-Meteo",
                attributionUrl = "https://open-meteo.com/",
            )
    }
}

/**
 * Model-forecast snapshot for the current period. All measurements are nullable; missing values are `null`, never `0`.
 */
data class CurrentConditions(
    val validAt: Instant,
    val temperature: Celsius?,
    val apparentTemperature: Celsius?,
    val relativeHumidity: Percent?,
    val precipitation: Millimetres?,
    val condition: WeatherCondition?,
    val windSpeed: KmPerHour?,
    val windGusts: KmPerHour?,
    val visibility: Metres? = null,
)

/**
 * Single hourly forecast entry anchored to a UTC [Instant]. All measurements are nullable; missing values are `null`.
 */
data class HourlyForecast(
    val time: Instant,
    val temperature: Celsius?,
    val precipitationProbability: Percent?,
    val precipitation: Millimetres?,
    val rain: Millimetres?,
    val snowfall: Centimetres?,
    val visibility: Metres?,
    val windSpeed: KmPerHour?,
    val windGusts: KmPerHour?,
    val condition: WeatherCondition?,
    val apparentTemperature: Celsius? = null,
    val relativeHumidity: Percent? = null,
)

/**
 * Daily summary keyed by the location-local calendar [date] (ADR-0008). [sunrise] and [sunset] are UTC [Instant]s.
 */
data class DailyForecast(
    val date: LocalDate,
    val temperatureMax: Celsius?,
    val temperatureMin: Celsius?,
    val precipitationProbabilityMax: Percent?,
    val condition: WeatherCondition?,
    val sunrise: Instant?,
    val sunset: Instant?,
)

/**
 * Inclusive UTC instant bounds covered by a forecast's hourly series.
 */
data class ForecastCoverage(
    val start: Instant,
    val endInclusive: Instant,
) {
    init {
        require(!endInclusive.isBefore(start)) {
            "ForecastCoverage endInclusive ($endInclusive) must not be before start ($start)"
        }
    }

    fun contains(instant: Instant): Boolean = !instant.isBefore(start) && !instant.isAfter(endInclusive)
}

/**
 * Immutable weather forecast for a [place] with explicit UTC retrieval/expiry instants and time-zone-aware helpers.
 *
 * Invariants:
 * - [hourly] is strictly ascending by UTC [HourlyForecast.time].
 * - [daily] is strictly ascending by location-local [DailyForecast.date].
 * - [currentExpiresAt] and [forecastExpiresAt] are not before [retrievedAt].
 */
data class Forecast(
    val place: Place,
    val source: WeatherSource,
    val current: CurrentConditions?,
    val hourly: List<HourlyForecast>,
    val daily: List<DailyForecast>,
    val retrievedAt: Instant,
    val currentExpiresAt: Instant,
    val forecastExpiresAt: Instant,
) {
    init {
        require(hourly.zipWithNext().all { (previous, next) -> previous.time.isBefore(next.time) }) {
            "Hourly forecast timestamps must be strictly ascending"
        }
        require(daily.zipWithNext().all { (previous, next) -> previous.date.isBefore(next.date) }) {
            "Daily forecast dates must be strictly ascending"
        }
        require(!currentExpiresAt.isBefore(retrievedAt)) {
            "currentExpiresAt ($currentExpiresAt) must not be before retrievedAt ($retrievedAt)"
        }
        require(!forecastExpiresAt.isBefore(retrievedAt)) {
            "forecastExpiresAt ($forecastExpiresAt) must not be before retrievedAt ($retrievedAt)"
        }
    }

    /**
     * First and last UTC instant covered by [hourly], or `null` when [hourly] is empty.
     */
    val coverage: ForecastCoverage?
        get() =
            if (hourly.isEmpty()) {
                null
            } else {
                ForecastCoverage(start = hourly.first().time, endInclusive = hourly.last().time)
            }

    /**
     * Returns hourly entries inside the half-open window `[currentHourBucket, currentHourBucket + hours)` computed in
     * [Place.timeZone] from [clock]. Never pads missing hours or pulls entries past the window end.
     */
    fun next24Hours(
        clock: Clock,
        hours: Int = DEFAULT_HOURLY_WINDOW_HOURS,
    ): List<HourlyForecast> {
        require(hours > 0) { "hours must be positive, was $hours" }
        val start = clock.currentHourBucket(place.timeZone)
        val endExclusive = start.plus(hours.toLong(), ChronoUnit.HOURS)
        return hourly.filter { entry -> !entry.time.isBefore(start) && entry.time.isBefore(endExclusive) }
    }

    /**
     * Returns the hourly entry matching the current local hour bucket in [Place.timeZone], or `null` if unavailable.
     */
    fun currentHourForecast(clock: Clock): HourlyForecast? {
        val bucketStart = clock.currentHourBucket(place.timeZone)
        return hourly.firstOrNull { it.time == bucketStart }
    }

    /**
     * Groups [hourly] entries by location-local calendar [LocalDate] in [Place.timeZone], preserving chronological
     * order. Handles DST transitions naturally (23h spring-forward, 25h fall-back).
     */
    fun hourlyByLocalDate(): Map<LocalDate, List<HourlyForecast>> = hourly.groupBy { it.time.toLocalDateIn(place.timeZone) }

    /**
     * Returns all [hourly] entries falling on the given location-local [date] in [Place.timeZone].
     */
    fun hourlyForLocalDate(date: LocalDate): List<HourlyForecast> = hourly.filter { it.time.toLocalDateIn(place.timeZone) == date }

    /**
     * Maps [daily] entries by their location-local [LocalDate], preserving chronological order.
     */
    fun dailyByLocalDate(): Map<LocalDate, DailyForecast> = daily.associateBy { it.date }

    /**
     * Returns up to [maxDays] daily entries starting from today in [Place.timeZone], dropping past local dates.
     */
    fun upcomingDaily(
        clock: Clock,
        maxDays: Int = DEFAULT_DAILY_WINDOW_DAYS,
    ): List<DailyForecast> {
        require(maxDays > 0) { "maxDays must be positive, was $maxDays" }
        val today = clock.currentLocalDate(place.timeZone)
        return daily.filter { !it.date.isBefore(today) }.take(maxDays)
    }

    /**
     * Evaluates freshness at [clock]. Uses stored expiry instants by default, or recalculates from [retrievedAt] when
     * an explicit [policy] override is supplied. Validity is half-open `[retrievedAt, expiresAt)`.
     */
    fun evaluateFreshness(
        clock: Clock,
        policy: FreshnessPolicy? = null,
    ): ForecastFreshness {
        val now = clock.instant()
        val effectiveCurrentExpiry = policy?.currentExpiresAt(retrievedAt) ?: currentExpiresAt
        val effectiveForecastExpiry = policy?.forecastExpiresAt(retrievedAt) ?: forecastExpiresAt
        val rawAge = Duration.between(retrievedAt, now)
        val clampedAge = if (rawAge.isNegative) Duration.ZERO else rawAge
        val bucketStart = clock.currentHourBucket(place.timeZone)
        val currentCoverage = coverage

        return ForecastFreshness(
            evaluatedAt = now,
            age = clampedAge,
            isCurrentStale = current != null && !now.isBefore(effectiveCurrentExpiry),
            isForecastStale = !now.isBefore(effectiveForecastExpiry),
            isBeyondCoverage = currentCoverage == null || !currentCoverage.contains(bucketStart),
        )
    }

    companion object {
        const val DEFAULT_HOURLY_WINDOW_HOURS: Int = 24
        const val DEFAULT_DAILY_WINDOW_DAYS: Int = 7

        /**
         * Convenience factory that derives [currentExpiresAt] and [forecastExpiresAt] from [retrievedAt] and [policy].
         */
        fun create(
            place: Place,
            source: WeatherSource,
            retrievedAt: Instant,
            current: CurrentConditions? = null,
            hourly: List<HourlyForecast> = emptyList(),
            daily: List<DailyForecast> = emptyList(),
            policy: FreshnessPolicy = FreshnessPolicy.Default,
        ): Forecast =
            Forecast(
                place = place,
                source = source,
                current = current,
                hourly = hourly,
                daily = daily,
                retrievedAt = retrievedAt,
                currentExpiresAt = policy.currentExpiresAt(retrievedAt),
                forecastExpiresAt = policy.forecastExpiresAt(retrievedAt),
            )
    }
}
