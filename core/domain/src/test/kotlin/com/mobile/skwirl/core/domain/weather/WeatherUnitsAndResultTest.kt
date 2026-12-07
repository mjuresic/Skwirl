package com.mobile.skwirl.core.domain.weather

import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.result.fold
import com.mobile.skwirl.core.domain.result.map
import com.mobile.skwirl.core.domain.result.mapError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class WeatherUnitsAndResultTest {
    @Test
    fun celsiusAcceptsNegativeZeroAndPositiveFiniteValuesAndRejectsNonFinite() {
        assertTrue(Celsius(-15.5) < Celsius(0.0))
        assertTrue(Celsius(0.0) < Celsius(24.2))
        assertEquals(Celsius(12.5), Celsius.orNull(12.5))
        assertNull(Celsius.orNull(null))
        assertNull(Celsius.orNull(Double.NaN))
        assertNull(Celsius.orNull(Double.POSITIVE_INFINITY))

        assertThrows(IllegalArgumentException::class.java) { Celsius(Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { Celsius(Double.NEGATIVE_INFINITY) }
    }

    @Test
    fun nonNegativePhysicalUnitsAcceptZeroAndRejectNegativesAndNonFinite() {
        assertEquals(0.0, KmPerHour(0.0).value, 0.0)
        assertTrue(KmPerHour(10.0) < KmPerHour(30.0))
        assertNull(KmPerHour.orNull(-0.1))
        assertNull(KmPerHour.orNull(Double.NaN))
        assertThrows(IllegalArgumentException::class.java) { KmPerHour(-1.0) }

        assertEquals(0.0, Millimetres(0.0).value, 0.0)
        assertTrue(Millimetres(0.5) < Millimetres(2.0))
        assertNull(Millimetres.orNull(-0.01))
        assertThrows(IllegalArgumentException::class.java) { Millimetres(-0.5) }

        assertEquals(0.0, Centimetres(0.0).value, 0.0)
        assertTrue(Centimetres(1.0) < Centimetres(5.0))
        assertNull(Centimetres.orNull(-1.0))
        assertThrows(IllegalArgumentException::class.java) { Centimetres(-1.0) }

        assertEquals(0.0, Metres(0.0).value, 0.0)
        assertTrue(Metres(500.0) < Metres(10_000.0))
        assertNull(Metres.orNull(-1.0))
        assertThrows(IllegalArgumentException::class.java) { Metres(-1.0) }
    }

    @Test
    fun percentValidatesInclusiveZeroToHundredBounds() {
        assertEquals(0, Percent(0).value)
        assertEquals(100, Percent(100).value)
        assertTrue(Percent(10) < Percent(60))
        assertEquals(Percent(42), Percent.orNull(42))
        assertNull(Percent.orNull(null))
        assertNull(Percent.orNull(-1))
        assertNull(Percent.orNull(101))

        assertThrows(IllegalArgumentException::class.java) { Percent(-1) }
        assertThrows(IllegalArgumentException::class.java) { Percent(101) }
    }

    @Test
    fun domainResultTransformationsPreserveSuccessAndFailure() {
        val success: DomainResult<Int, WeatherError> = DomainResult.Success(21)
        val failure: DomainResult<Int, WeatherError> =
            DomainResult.Failure(WeatherError.RateLimited(retryAfter = Duration.ofSeconds(30)))

        assertTrue(success.isSuccess)
        assertFalse(success.isFailure)
        assertEquals(21, success.getOrNull())
        assertNull(success.errorOrNull())
        assertEquals(DomainResult.Success(42), success.map { it * 2 })
        assertEquals("ok:21", success.fold(onSuccess = { "ok:$it" }, onFailure = { "err" }))

        assertFalse(failure.isSuccess)
        assertTrue(failure.isFailure)
        assertNull(failure.getOrNull())
        assertEquals(WeatherError.RateLimited(retryAfter = Duration.ofSeconds(30)), failure.errorOrNull())
        assertEquals(failure, failure.map { it * 2 })
        assertEquals(
            DomainResult.Failure("rate-limited"),
            failure.mapError { "rate-limited" },
        )
        assertEquals("err", failure.fold(onSuccess = { "ok" }, onFailure = { "err" }))
    }

    @Test
    fun weatherErrorHttpDistinguishesServerErrors() {
        assertFalse(WeatherError.Http(400).isServerError)
        assertFalse(WeatherError.Http(404).isServerError)
        assertTrue(WeatherError.Http(500).isServerError)
        assertTrue(WeatherError.Http(503).isServerError)
        assertFalse(WeatherError.Http(600).isServerError)
    }
}
