package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.place.Place

internal fun Place.toUi(): PlaceUi = PlaceUi(name = name, region = region, country = country)

internal fun ForecastMoment.hero(formatter: WeatherFormatter): HeroUi {
    val daily = forecast.dailyByLocalDate()[today]
    return HeroUi(
        localTime = formatter.timestamp(now),
        localDate = today,
        localDateText = formatter.dayDate(today),
        conditions =
            reading?.let {
                HeroConditionsUi(
                    validAt = formatter.timestamp(it.validAt),
                    temperature = formatter.temperature(it.temperature),
                    condition = it.condition,
                    feelsLike = formatter.temperature(it.feelsLike),
                )
            },
        high = formatter.temperature(daily?.temperatureMax),
        low = formatter.temperature(daily?.temperatureMin),
        retrievedAt = formatter.timestamp(forecast.retrievedAt),
    )
}

internal fun ForecastMoment.details(formatter: WeatherFormatter): DetailsUi {
    val daily = forecast.dailyByLocalDate()[today]
    val visibility = formatter.visibility(currentHour?.visibility)
    return DetailsUi(
        humidity = formatter.percent(reading?.humidity),
        wind = formatter.speed(reading?.wind),
        gusts = formatter.speed(reading?.gusts),
        visibility = visibility,
        visibilityAt = currentHour?.takeIf { visibility != null }?.let { formatter.timestamp(it.time) },
        sunrise = daily?.sunrise?.let(formatter::timestamp),
        sunset = daily?.sunset?.let(formatter::timestamp),
    )
}

internal fun ForecastMoment.attribution(): AttributionUi =
    AttributionUi(sourceName = forecast.source.displayName, url = forecast.source.attributionUrl)
