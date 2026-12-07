package com.mobile.skwirl.core.data.cache

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.time.hourBucketStart
import com.mobile.skwirl.core.domain.time.toLocalDateIn
import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Centimetres
import com.mobile.skwirl.core.domain.weather.CurrentConditions
import com.mobile.skwirl.core.domain.weather.DailyForecast
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.ForecastCoverage
import com.mobile.skwirl.core.domain.weather.FreshnessPolicy
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.Percent
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

internal fun toWriteBatch(
    place: Place,
    forecast: Forecast,
    placeKey: PlaceKey,
    accessedAt: Instant,
): ForecastWriteBatch {
    val key = placeKey.value
    val coverage = forecast.coverage
    val placeEntity =
        PlaceEntity(
            placeKey = key,
            name = place.name,
            region = place.region,
            country = place.country,
            timeZoneId = place.timeZone.id,
            latitude = place.coordinates.latitude,
            longitude = place.coordinates.longitude,
            lastAccessedAtEpochMs = accessedAt.toEpochMilli(),
        )
    val snapshotEntity =
        ForecastSnapshotEntity(
            placeKey = key,
            sourceId = forecast.source.id,
            sourceDisplayName = forecast.source.displayName,
            sourceAttributionUrl = forecast.source.attributionUrl,
            retrievedAtEpochMs = forecast.retrievedAt.toEpochMilli(),
            currentExpiresAtEpochMs = forecast.currentExpiresAt.toEpochMilli(),
            forecastExpiresAtEpochMs = forecast.forecastExpiresAt.toEpochMilli(),
            coverageStartEpochMs = coverage?.start?.toEpochMilli(),
            coverageEndEpochMs = coverage?.endInclusive?.toEpochMilli(),
            current = forecast.current?.toEmbedded(),
        )
    val hourlyEntities = forecast.hourly.map { it.toEntity(key) }
    val dailyEntities = forecast.daily.map { it.toEntity(key) }
    return ForecastWriteBatch(
        place = placeEntity,
        snapshot = snapshotEntity,
        hourly = hourlyEntities,
        daily = dailyEntities,
    )
}

internal fun CachedPlaceWithForecast.toCachedForecast(
    clock: Clock,
    freshnessPolicy: FreshnessPolicy?,
): CachedForecast? {
    val snapshotWithSeries = snapshot ?: return null
    val snapshotEntity = snapshotWithSeries.snapshot
    val domainPlace = place.toDomain()

    // Capture `now` once so coverage filtering and freshness evaluation share the exact same instant (ADR-0008).
    val now = clock.instant()
    val fixedClock = Clock.fixed(now, ZoneOffset.UTC)
    val nowBucket = now.hourBucketStart(domainPlace.timeZone)
    val today = now.toLocalDateIn(domainPlace.timeZone)

    val storedCoverage = snapshotEntity.toStoredCoverage()
    val isNowBucketInStoredSpan = storedCoverage == null || storedCoverage.contains(nowBucket)

    // Explicitly sort before domain construction: Room @Relation queries have no guaranteed SQL ORDER BY.
    val filteredHourly =
        snapshotWithSeries.hourly
            .sortedBy { it.timeEpochMs }
            .map { it.toDomain() }
            .filter { row ->
                !row.time.isBefore(nowBucket) &&
                    (storedCoverage == null || storedCoverage.contains(row.time))
            }

    val filteredDaily =
        snapshotWithSeries.daily
            .map { it.toDomain() }
            .sortedBy { it.date }
            .filter { row -> !row.date.isBefore(today) }

    // Never present current conditions from a snapshot whose coverage window no longer covers `nowBucket`.
    val filteredCurrent = if (isNowBucketInStoredSpan) snapshotEntity.current?.toDomain() else null

    val forecast =
        Forecast(
            place = domainPlace,
            source =
                WeatherSource(
                    id = snapshotEntity.sourceId,
                    displayName = snapshotEntity.sourceDisplayName,
                    attributionUrl = snapshotEntity.sourceAttributionUrl,
                ),
            retrievedAt = Instant.ofEpochMilli(snapshotEntity.retrievedAtEpochMs),
            currentExpiresAt = Instant.ofEpochMilli(snapshotEntity.currentExpiresAtEpochMs),
            forecastExpiresAt = Instant.ofEpochMilli(snapshotEntity.forecastExpiresAtEpochMs),
            current = filteredCurrent,
            hourly = filteredHourly,
            daily = filteredDaily,
        )

    val freshness = forecast.evaluateFreshness(fixedClock, freshnessPolicy)
    val status =
        when {
            freshness.isBeyondCoverage -> CacheStatus.EXPIRED_COVERAGE
            freshness.isStale -> CacheStatus.STALE
            else -> CacheStatus.FRESH
        }

    return CachedForecast(
        placeKey = PlaceKey(place.placeKey),
        forecast = forecast,
        freshness = freshness,
        status = status,
        storedCoverage = storedCoverage,
    )
}

private fun PlaceEntity.toDomain(): Place =
    Place(
        name = name,
        timeZone = ZoneId.of(timeZoneId),
        coordinates = Coordinates.of(latitude, longitude),
        region = region,
        country = country,
    )

private fun ForecastSnapshotEntity.toStoredCoverage(): ForecastCoverage? {
    val start = coverageStartEpochMs
    val end = coverageEndEpochMs
    return if (start != null && end != null) {
        ForecastCoverage(
            start = Instant.ofEpochMilli(start),
            endInclusive = Instant.ofEpochMilli(end),
        )
    } else {
        null
    }
}

private fun CurrentConditions.toEmbedded(): CurrentConditionsEmbedded =
    CurrentConditionsEmbedded(
        validAtEpochMs = validAt.toEpochMilli(),
        temperatureC = temperature?.value,
        apparentTemperatureC = apparentTemperature?.value,
        relativeHumidityPct = relativeHumidity?.value,
        precipitationMm = precipitation?.value,
        wmoCode = condition?.wmoCode,
        windSpeedKmh = windSpeed?.value,
        windGustsKmh = windGusts?.value,
        visibilityM = visibility?.value,
    )

private fun CurrentConditionsEmbedded.toDomain(): CurrentConditions =
    CurrentConditions(
        validAt = Instant.ofEpochMilli(validAtEpochMs),
        temperature = Celsius.orNull(temperatureC),
        apparentTemperature = Celsius.orNull(apparentTemperatureC),
        relativeHumidity = Percent.orNull(relativeHumidityPct),
        precipitation = Millimetres.orNull(precipitationMm),
        condition = WeatherCondition.fromWmoCodeOrNull(wmoCode),
        windSpeed = KmPerHour.orNull(windSpeedKmh),
        windGusts = KmPerHour.orNull(windGustsKmh),
        visibility = Metres.orNull(visibilityM),
    )

private fun HourlyForecast.toEntity(placeKey: String): HourlyForecastEntity =
    HourlyForecastEntity(
        placeKey = placeKey,
        timeEpochMs = time.toEpochMilli(),
        temperatureC = temperature?.value,
        apparentTemperatureC = apparentTemperature?.value,
        relativeHumidityPct = relativeHumidity?.value,
        precipitationProbabilityPct = precipitationProbability?.value,
        precipitationMm = precipitation?.value,
        rainMm = rain?.value,
        snowfallCm = snowfall?.value,
        visibilityM = visibility?.value,
        windSpeedKmh = windSpeed?.value,
        windGustsKmh = windGusts?.value,
        wmoCode = condition?.wmoCode,
    )

private fun HourlyForecastEntity.toDomain(): HourlyForecast =
    HourlyForecast(
        time = Instant.ofEpochMilli(timeEpochMs),
        temperature = Celsius.orNull(temperatureC),
        precipitationProbability = Percent.orNull(precipitationProbabilityPct),
        precipitation = Millimetres.orNull(precipitationMm),
        rain = Millimetres.orNull(rainMm),
        snowfall = Centimetres.orNull(snowfallCm),
        visibility = Metres.orNull(visibilityM),
        windSpeed = KmPerHour.orNull(windSpeedKmh),
        windGusts = KmPerHour.orNull(windGustsKmh),
        condition = WeatherCondition.fromWmoCodeOrNull(wmoCode),
        apparentTemperature = Celsius.orNull(apparentTemperatureC),
        relativeHumidity = Percent.orNull(relativeHumidityPct),
    )

private fun DailyForecast.toEntity(placeKey: String): DailyForecastEntity =
    DailyForecastEntity(
        placeKey = placeKey,
        dateIso = date.toString(),
        temperatureMaxC = temperatureMax?.value,
        temperatureMinC = temperatureMin?.value,
        precipitationProbabilityMaxPct = precipitationProbabilityMax?.value,
        wmoCode = condition?.wmoCode,
        sunriseEpochMs = sunrise?.toEpochMilli(),
        sunsetEpochMs = sunset?.toEpochMilli(),
    )

private fun DailyForecastEntity.toDomain(): DailyForecast =
    DailyForecast(
        date = LocalDate.parse(dateIso),
        temperatureMax = Celsius.orNull(temperatureMaxC),
        temperatureMin = Celsius.orNull(temperatureMinC),
        precipitationProbabilityMax = Percent.orNull(precipitationProbabilityMaxPct),
        condition = WeatherCondition.fromWmoCodeOrNull(wmoCode),
        sunrise = sunriseEpochMs?.let(Instant::ofEpochMilli),
        sunset = sunsetEpochMs?.let(Instant::ofEpochMilli),
    )
