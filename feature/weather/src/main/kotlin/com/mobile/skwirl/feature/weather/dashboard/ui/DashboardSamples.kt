// Fixed sample forecasts for @Preview functions and the JVM UI tests and captures. Temperatures, hours and percentages
// are sample data, not magic numbers (narrow scope, ADR-0005).
@file:Suppress("MagicNumber")

package com.mobile.skwirl.feature.weather.dashboard.ui

import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.DailyForecast
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastSnapshot
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.NetworkFailureKind
import com.mobile.skwirl.core.domain.weather.Percent
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherError
import com.mobile.skwirl.core.domain.weather.WeatherSource
import com.mobile.skwirl.feature.weather.dashboard.AgeUi
import com.mobile.skwirl.feature.weather.dashboard.AgeUnit
import com.mobile.skwirl.feature.weather.dashboard.AttributionUi
import com.mobile.skwirl.feature.weather.dashboard.BannerKind
import com.mobile.skwirl.feature.weather.dashboard.BannerUi
import com.mobile.skwirl.feature.weather.dashboard.DailyUi
import com.mobile.skwirl.feature.weather.dashboard.DashboardStateReducer
import com.mobile.skwirl.feature.weather.dashboard.DayUi
import com.mobile.skwirl.feature.weather.dashboard.DetailsUi
import com.mobile.skwirl.feature.weather.dashboard.DistanceUnit
import com.mobile.skwirl.feature.weather.dashboard.HeroConditionsUi
import com.mobile.skwirl.feature.weather.dashboard.HeroUi
import com.mobile.skwirl.feature.weather.dashboard.HourUi
import com.mobile.skwirl.feature.weather.dashboard.HourlyUi
import com.mobile.skwirl.feature.weather.dashboard.PercentUi
import com.mobile.skwirl.feature.weather.dashboard.PlaceUi
import com.mobile.skwirl.feature.weather.dashboard.PrecipitationSummaryUi
import com.mobile.skwirl.feature.weather.dashboard.RangeBarUi
import com.mobile.skwirl.feature.weather.dashboard.SpeedUi
import com.mobile.skwirl.feature.weather.dashboard.StalenessLevel
import com.mobile.skwirl.feature.weather.dashboard.StalenessUi
import com.mobile.skwirl.feature.weather.dashboard.TemperatureScaleUi
import com.mobile.skwirl.feature.weather.dashboard.TemperatureUi
import com.mobile.skwirl.feature.weather.dashboard.TimestampUi
import com.mobile.skwirl.feature.weather.dashboard.VisibilityUi
import com.mobile.skwirl.feature.weather.dashboard.WeatherUiState
import com.mobile.skwirl.feature.weather.search.ui.SearchSamples
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Sample states of the Weather home. Times are in Europe/Zagreb; nothing here is real forecast data. The values are
 * pre-formatted in one fixed style (24 h clock), whatever the host locale is.
 */
internal object DashboardSamples {
    private val zone = ZoneId.of("Europe/Zagreb")
    private val hourFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    /** 14:20 on Monday 7 December 2026 in Split. */
    private val now: Instant = Instant.parse("2026-12-07T13:20:00Z")
    private val today: LocalDate = LocalDate.of(2026, 12, 7)

    val place = PlaceUi(name = "Split", region = "Split-Dalmatia", country = "Croatia")
    private val attribution = AttributionUi(sourceName = "Open-Meteo", url = "https://open-meteo.com/")

    fun temperature(celsius: Double): TemperatureUi {
        val degrees = celsius.roundToInt()
        return TemperatureUi(celsius = celsius, degrees = degrees, text = "$degrees°C", shortText = "$degrees°")
    }

    private fun percent(value: Int) = PercentUi(value, "$value%")

    private fun timestamp(instant: Instant): TimestampUi {
        val local = instant.atZone(zone)
        val date =
            if (local.toLocalDate() ==
                today
            ) {
                null
            } else {
                "${local.dayOfMonth} ${local.month.getDisplayName(TextStyle.SHORT, Locale.UK)}"
            }
        return TimestampUi(instant = instant, time = hourFormat.format(local), date = date)
    }

    private data class HourSample(
        val celsius: Double?,
        val condition: WeatherCondition?,
        val precipitation: Int?,
    )

    private val partlyCloudy = WeatherCondition.Known.PARTLY_CLOUDY
    private val overcast = WeatherCondition.Known.OVERCAST
    private val lightRain = WeatherCondition.Known.SLIGHT_RAIN
    private val rain = WeatherCondition.Known.MODERATE_RAIN
    private val clear = WeatherCondition.Known.CLEAR_SKY
    private val mainlyClear = WeatherCondition.Known.MAINLY_CLEAR

    // From 14:00 today: a mild December afternoon, showers in the evening, clearing overnight.
    private val daySeries =
        listOf(
            HourSample(18.4, partlyCloudy, 10),
            HourSample(18.0, partlyCloudy, 20),
            HourSample(17.1, overcast, 40),
            HourSample(15.6, lightRain, 60),
            HourSample(14.4, rain, 50),
            HourSample(13.8, lightRain, 30),
            HourSample(13.2, overcast, 20),
            HourSample(12.9, overcast, 10),
            HourSample(12.5, partlyCloudy, 5),
            HourSample(12.2, partlyCloudy, 0),
            HourSample(12.0, mainlyClear, 0),
            HourSample(11.7, clear, 0),
            HourSample(11.4, clear, 0),
            HourSample(11.2, clear, 0),
            HourSample(11.0, clear, 0),
            HourSample(10.9, clear, 0),
            HourSample(10.8, mainlyClear, 0),
            HourSample(11.0, mainlyClear, 0),
            HourSample(11.9, partlyCloudy, 0),
            HourSample(13.4, partlyCloudy, 0),
            HourSample(15.0, partlyCloudy, 5),
            HourSample(16.3, partlyCloudy, 5),
            HourSample(17.2, partlyCloudy, 10),
            HourSample(17.6, overcast, 10),
        )

    private fun hours(
        series: List<HourSample>,
        first: Instant = Instant.parse("2026-12-07T13:00:00Z"),
    ): List<HourUi> {
        val firstTomorrow =
            series.indices.firstOrNull {
                first
                    .plusSeconds(it * 3600L)
                    .atZone(zone)
                    .toLocalDate()
                    .isAfter(today)
            }
        return series.mapIndexed { index, sample ->
            val instant = first.plusSeconds(index * 3600L)
            val isTomorrow = instant.atZone(zone).toLocalDate().isAfter(today)
            HourUi(
                instant = instant,
                time = hourFormat.format(instant.atZone(zone)),
                isNow = index == 0,
                startsTomorrow = index == firstTomorrow,
                isTomorrow = isTomorrow,
                temperature = sample.celsius?.let(::temperature),
                condition = sample.condition,
                precipitationProbability = sample.precipitation?.let(::percent),
            )
        }
    }

    private data class DaySample(
        val low: Double?,
        val high: Double?,
        val condition: WeatherCondition?,
        val precipitation: Int?,
    )

    private val week =
        listOf(
            DaySample(10.8, 18.6, partlyCloudy, 60),
            DaySample(9.6, 17.0, rain, 80),
            DaySample(null, null, null, null),
            DaySample(7.2, 13.4, overcast, 20),
            DaySample(5.1, 11.8, clear, 0),
            DaySample(6.0, 12.9, mainlyClear, 5),
            DaySample(8.4, 15.2, lightRain, 40),
        )

    private fun daily(
        days: List<DaySample>,
        current: Double?,
    ): DailyUi {
        val known = days.flatMap { listOf(it.low, it.high) }.filterNotNull() + listOfNotNull(current)
        val scale = TemperatureScaleUi(known.min(), known.max())

        fun position(value: Double) = ((value - scale.minCelsius) / (scale.maxCelsius - scale.minCelsius)).toFloat()
        return DailyUi(
            days =
                days.mapIndexed { index, day ->
                    val date = today.plusDays(index.toLong())
                    DayUi(
                        date = date,
                        isToday = index == 0,
                        weekdayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.UK),
                        weekdayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK),
                        condition = day.condition,
                        precipitationProbability = day.precipitation?.let(::percent),
                        low = day.low?.let(::temperature),
                        high = day.high?.let(::temperature),
                        rangeBar = if (day.low != null && day.high != null) RangeBarUi(position(day.low), position(day.high)) else null,
                        currentMarker = if (index == 0) current?.let(::position) else null,
                    )
                },
            scale = scale,
        )
    }

    private val retrieved: Instant = Instant.parse("2026-12-07T13:17:00Z")

    private fun hero(
        celsius: Double?,
        condition: WeatherCondition?,
        feelsLike: Double?,
        at: Instant = now,
        retrievedAt: Instant = retrieved,
    ) = HeroUi(
        localTime = timestamp(at),
        localDate = today,
        localDateText = "Mon 7 Dec",
        conditions =
            HeroConditionsUi(
                validAt = timestamp(Instant.parse("2026-12-07T13:00:00Z")),
                temperature = celsius?.let(::temperature),
                condition = condition,
                feelsLike = feelsLike?.let(::temperature),
            ),
        high = temperature(18.6),
        low = temperature(10.8),
        retrievedAt = timestamp(retrievedAt),
    )

    private val details =
        DetailsUi(
            humidity = percent(62),
            wind = SpeedUi(14.0, 14, "14 km/h"),
            gusts = SpeedUi(31.0, 31, "31 km/h"),
            visibility = VisibilityUi(10_000.0, 10.0, DistanceUnit.KILOMETRES, "10 km"),
            visibilityAt = timestamp(Instant.parse("2026-12-07T13:00:00Z")),
            sunrise = timestamp(Instant.parse("2026-12-07T06:02:00Z")),
            sunset = timestamp(Instant.parse("2026-12-07T15:16:00Z")),
        )

    /** Fresh content, no banner. */
    val content: WeatherUiState.Content =
        WeatherUiState.Content(
            place = place,
            hero = hero(18.4, partlyCloudy, 16.0),
            hourly =
                HourlyUi(
                    hours = hours(daySeries),
                    precipitationSummary = PrecipitationSummaryUi.Peak(percent(60), hours(daySeries)[3]),
                    forecastEndsAt = null,
                ),
            daily = daily(week, current = 18.4),
            details = details,
            attribution = attribution,
            isRefreshing = false,
            staleness = StalenessUi(StalenessLevel.NONE, AgeUi(AgeUnit.MINUTES, 3)),
            bannerMessage = null,
        )

    /** Retrieved two hours ago: the "Out of date" banner. */
    val stale: WeatherUiState.Content =
        content.copy(
            hero = hero(18.4, partlyCloudy, null, retrievedAt = Instant.parse("2026-12-07T11:10:00Z")),
            staleness = StalenessUi(StalenessLevel.CURRENT_STALE, AgeUi(AgeUnit.HOURS, 2)),
            bannerMessage = BannerUi(BannerKind.OUT_OF_DATE, timestamp(Instant.parse("2026-12-07T11:10:00Z")), AgeUi(AgeUnit.HOURS, 2)),
        )

    /** Offline with a cached forecast. */
    val offline: WeatherUiState.Content =
        stale.copy(bannerMessage = stale.bannerMessage?.copy(kind = BannerKind.OFFLINE))

    /**
     * Cached forecast whose hourly coverage has expired. The production [DashboardStateReducer] builds it, so it shows
     * what the app would: nothing as current (no hero conditions, temperature marker, humidity, wind or visibility),
     * while the daily rows and today's sunrise and sunset stay.
     */
    val expiredCoverage: WeatherUiState.Content = reduceExpired(expiredForecast())

    private fun reduceExpired(forecast: Forecast): WeatherUiState.Content {
        val freshness = forecast.evaluateFreshness(Clock.fixed(now, ZoneOffset.UTC))
        val snapshot = ForecastSnapshot(forecast.place, forecast, freshness)
        return DashboardStateReducer().reduce(snapshot, attempt = null, now = now, locale = Locale.UK) as WeatherUiState.Content
    }

    /** Retrieved two days ago: eight daily entries as the app requests, but an hourly series that ends on 6 December. */
    private fun expiredForecast(): Forecast {
        val retrievedAt = Instant.parse("2026-12-05T13:10:00Z")
        val pastDays = listOf(DaySample(11.2, 17.4, overcast, 30), DaySample(10.4, 16.8, lightRain, 50))
        return Forecast.create(
            place = SearchSamples.split,
            source = WeatherSource.OpenMeteo,
            retrievedAt = retrievedAt,
            hourly =
                daySeries.mapIndexed { index, sample ->
                    HourlyForecast(
                        time = Instant.parse("2026-12-05T13:00:00Z").plusSeconds(index * 3600L),
                        temperature = Celsius.orNull(sample.celsius),
                        precipitationProbability = Percent.orNull(sample.precipitation),
                        precipitation = null,
                        rain = null,
                        snowfall = null,
                        visibility = Metres.orNull(10_000.0),
                        windSpeed = KmPerHour.orNull(14.0),
                        windGusts = KmPerHour.orNull(31.0),
                        condition = sample.condition,
                    )
                },
            daily =
                (pastDays + week.take(6)).mapIndexed { index, day ->
                    val date = today.plusDays((index - pastDays.size).toLong())
                    DailyForecast(
                        date = date,
                        temperatureMax = Celsius.orNull(day.high),
                        temperatureMin = Celsius.orNull(day.low),
                        precipitationProbabilityMax = Percent.orNull(day.precipitation),
                        condition = day.condition,
                        sunrise = date.atTime(7, 2).atZone(zone).toInstant(),
                        sunset = date.atTime(16, 16).atZone(zone).toInstant(),
                    )
                },
        )
    }

    /** A refresh is running over stale content. */
    val refreshing: WeatherUiState.Content = stale.copy(isRefreshing = true)

    // A clear, frosty night: -3 °C at 22:00, crescent artwork and the night atmosphere.
    private val nightSeries =
        List(24) { index ->
            val celsius = -3.2 - 1.6 * kotlin.math.sin(index / 23.0 * Math.PI) + if (index > 14) (index - 14) * 0.9 else 0.0
            HourSample(celsius, if (index < 10) clear else mainlyClear, 0)
        }

    /** 22:00 on a clear night with frost: night atmosphere, negative values with U+2212. */
    val night: WeatherUiState.Content =
        content.copy(
            place = PlaceUi(name = "Zagreb", region = "City of Zagreb", country = "Croatia"),
            hero =
                hero(
                    -3.2,
                    clear,
                    -6.0,
                    at = Instant.parse("2026-12-07T21:10:00Z"),
                    retrievedAt = Instant.parse("2026-12-07T21:04:00Z"),
                ).copy(
                    conditions =
                        HeroConditionsUi(
                            validAt = timestamp(Instant.parse("2026-12-07T21:00:00Z")),
                            temperature = temperature(-3.2),
                            condition = clear,
                            feelsLike = temperature(-6.0),
                        ),
                    high = temperature(4.1),
                    low = temperature(-4.8),
                    localTime = timestamp(Instant.parse("2026-12-07T21:10:00Z")),
                ),
            hourly =
                HourlyUi(
                    hours = hours(nightSeries, first = Instant.parse("2026-12-07T21:00:00Z")),
                    precipitationSummary = PrecipitationSummaryUi.NoneExpected,
                    forecastEndsAt = null,
                ),
            daily =
                daily(
                    listOf(
                        DaySample(-4.8, 4.1, clear, 0),
                        DaySample(-5.2, 3.0, mainlyClear, 0),
                        DaySample(-2.0, 2.4, overcast, 30),
                        DaySample(-1.1, 1.8, WeatherCondition.Known.SLIGHT_SNOW_FALL, 70),
                        DaySample(-3.4, 0.6, WeatherCondition.Known.MODERATE_SNOW_FALL, 80),
                        DaySample(-6.0, -0.4, clear, 0),
                        DaySample(-4.2, 2.2, partlyCloudy, 10),
                    ),
                    current = -3.2,
                ),
            details =
                details.copy(
                    humidity = percent(81),
                    wind = SpeedUi(6.0, 6, "6 km/h"),
                    gusts = SpeedUi(13.0, 13, "13 km/h"),
                    visibility = VisibilityUi(800.0, 800.0, DistanceUnit.METRES, "800 m"),
                    visibilityAt = timestamp(Instant.parse("2026-12-07T21:00:00Z")),
                    sunrise = timestamp(Instant.parse("2026-12-07T06:25:00Z")),
                    sunset = timestamp(Instant.parse("2026-12-07T15:17:00Z")),
                ),
        )

    /** Partial data: a missing hour, no feels-like, no humidity, an unknown condition code. */
    val partial: WeatherUiState.Content =
        content.copy(
            hero = hero(18.4, WeatherCondition.Unknown(42), null),
            hourly =
                content.hourly.copy(
                    hours =
                        content.hourly.hours.mapIndexed { index, hour ->
                            if (index ==
                                2
                            ) {
                                hour.copy(temperature = null, condition = null, precipitationProbability = null)
                            } else {
                                hour
                            }
                        },
                    precipitationSummary = null,
                ),
            details = details.copy(humidity = null, visibility = null, visibilityAt = null),
        )

    val loading: WeatherUiState = WeatherUiState.Loading(place)
    val error: WeatherUiState = WeatherUiState.Error(place, WeatherError.Http(503))
    val offlineError: WeatherUiState = WeatherUiState.Error(place, WeatherError.Network(NetworkFailureKind.OFFLINE))
    val empty: WeatherUiState = WeatherUiState.NoPlace
}
