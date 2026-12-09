package com.mobile.skwirl.core.domain.hazard

import com.mobile.skwirl.core.domain.weather.Celsius
import com.mobile.skwirl.core.domain.weather.Centimetres
import com.mobile.skwirl.core.domain.weather.HourlyForecast
import com.mobile.skwirl.core.domain.weather.KmPerHour
import com.mobile.skwirl.core.domain.weather.Metres
import com.mobile.skwirl.core.domain.weather.Millimetres
import com.mobile.skwirl.core.domain.weather.WeatherCondition
import com.mobile.skwirl.core.domain.weather.WeatherSource
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class HazardEvaluatorTest {
    private val hour =
        HourlyForecast(
            time = Instant.EPOCH,
            windGusts = KmPerHour(0.0),
            visibility = Metres(2000.0),
            temperature = Celsius(10.0),
            precipitation = Millimetres(0.0),
            rain = Millimetres(0.0),
            snowfall = Centimetres(0.0),
            condition = WeatherCondition.Known.CLEAR_SKY,
            windSpeed = null,
            precipitationProbability = null,
        )

    private fun evaluate(sample: HourlyForecast) = HazardEvaluator().evaluate(sample, WeatherSource.OpenMeteo)

    @Test
    fun metricThresholdsBelowAtAndAbove() {
        val low = Severity.LOW
        val caution = Severity.CAUTION
        val high = Severity.HIGH

        fun boundary(
            value: Double,
            below: Severity,
            at: Severity,
            above: Severity,
            sample: (Double) -> HourlyForecast,
        ) {
            listOf(Math.nextDown(value) to below, value to at, Math.nextUp(value) to above).forEach { (input, expected) ->
                assertEquals("input=$input", expected, evaluate(sample(input)).severity)
            }
        }

        boundary(50.0, low, caution, caution) { hour.copy(windGusts = KmPerHour(it)) }
        boundary(75.0, caution, caution, high) { hour.copy(windGusts = KmPerHour(it)) }
        boundary(300.0, high, caution, caution) { hour.copy(visibility = Metres(it)) }
        boundary(1000.0, caution, caution, low) { hour.copy(visibility = Metres(it)) }
        boundary(2.0, caution, caution, low) { hour.copy(temperature = Celsius(it)) }
        boundary(1.0, high, high, caution) { hour.copy(temperature = Celsius(it), precipitation = Millimetres(0.1)) }
        boundary(2.5, low, caution, caution) { hour.copy(rain = Millimetres(it)) }
        boundary(7.5, caution, high, high) { hour.copy(rain = Millimetres(it)) }
        boundary(1.0, low, caution, caution) { hour.copy(snowfall = Centimetres(it)) }
        boundary(2.0, caution, high, high) { hour.copy(snowfall = Centimetres(it)) }
    }

    @Test
    fun oneHourDepthsUseMillimetresForRainAndCentimetresForSnow() {
        // Equal physical depths (2 mm = 0.2 cm) both fall below their family's caution rate.
        val light = hour.copy(rain = Millimetres(2.0), snowfall = Centimetres(0.2))
        assertEquals(Severity.LOW, evaluate(light).severity)
        // 20 mm of snow in the hour is 2 cm/h. The rain amount still falls below 2.5 mm/h.
        val heavySnow = light.copy(snowfall = Centimetres(2.0))
        assertEquals(listOf(HazardReason(HazardKind.SNOWFALL, Severity.HIGH)), evaluate(heavySnow).reasons)
    }

    @Test
    fun wmoIntensityAndFreezingEvidence() {
        for ((codes, expected) in listOf(listOf(63, 81, 73) to Severity.CAUTION, listOf(65, 67, 82, 75, 86) to Severity.HIGH)) {
            for (code in codes) assertEquals(expected, evaluate(hour.copy(condition = WeatherCondition.fromWmoCode(code))).severity)
        }
        val cold = hour.copy(temperature = Celsius(1.0))
        assertEquals(Severity.CAUTION, evaluate(cold).severity)
        for (code in listOf(56, 57, 66, 67, 61, 71, 96)) {
            val result = evaluate(cold.copy(condition = WeatherCondition.fromWmoCode(code)))
            assertEquals(HazardReason(HazardKind.POTENTIAL_FREEZING, Severity.HIGH), result.reasons.first())
        }
        for (wet in listOf(cold.copy(rain = Millimetres(Double.MIN_VALUE)), cold.copy(snowfall = Centimetres(Double.MIN_VALUE)))) {
            assertEquals(Severity.HIGH, evaluate(wet).severity)
        }
        assertEquals(Severity.LOW, evaluate(hour.copy(condition = WeatherCondition.fromWmoCode(97))).severity)
    }

    @Test
    fun incompleteInputsRetainExactMissingFieldsAndKnownHazards() {
        val omissions =
            mapOf<HazardField, (HourlyForecast) -> HourlyForecast>(
                HazardField.GUST to { it.copy(windGusts = null) },
                HazardField.VISIBILITY to { it.copy(visibility = null) },
                HazardField.TEMPERATURE to { it.copy(temperature = null) },
                HazardField.PRECIPITATION to { it.copy(precipitation = null) },
                HazardField.RAIN to { it.copy(rain = null) },
                HazardField.SNOWFALL to { it.copy(snowfall = null) },
                HazardField.CONDITION to { it.copy(condition = null) },
            )
        for (mask in 1 until (1 shl omissions.size)) {
            val missing = omissions.keys.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
            val partial = missing.fold(hour) { sample, field -> omissions.getValue(field)(sample) }
            val result = evaluate(partial)
            assertEquals(missing.toSet(), result.missingFields)
            assertEquals(true, result.hasMissingData)
            assertEquals(Severity.UNKNOWN, result.severity)
        }
        for ((gust, expected) in listOf(50.0 to Severity.CAUTION, 80.0 to Severity.HIGH)) {
            val result = evaluate(hour.copy(condition = WeatherCondition.Unknown(101), rain = null, windGusts = KmPerHour(gust)))
            assertEquals(expected, result.severity)
            assertEquals(setOf(HazardField.CONDITION, HazardField.RAIN), result.missingFields)
        }
    }

    @Test
    fun multipleSignalsKeepFamilyOrderAndStrongerIntensity() {
        val sample =
            hour.copy(
                windGusts = KmPerHour(50.0),
                visibility = Metres(299.0),
                temperature = Celsius(1.0),
                rain = Millimetres(8.0),
                snowfall = Centimetres(1.0),
                condition = WeatherCondition.Known.MODERATE_RAIN,
            )
        val result = evaluate(sample)
        assertEquals(Severity.HIGH, result.severity)
        assertEquals(
            listOf(
                HazardReason(HazardKind.WIND_GUST, Severity.CAUTION),
                HazardReason(HazardKind.LOW_VISIBILITY, Severity.HIGH),
                HazardReason(HazardKind.POTENTIAL_FREEZING, Severity.HIGH),
                HazardReason(HazardKind.RAIN, Severity.HIGH),
                HazardReason(HazardKind.SNOWFALL, Severity.CAUTION),
            ),
            result.reasons,
        )
        assertEquals(result, evaluate(sample))
        assertEquals(false, result.hasMissingData)
        assertEquals(WeatherSource.OpenMeteo, result.source)
        assertEquals(sample.time, result.hour)
        assertEquals(RiskProfile.V1, result.profile)
    }
}
