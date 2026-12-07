package com.mobile.skwirl

import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Smoke test for the JVM test stack: JUnit, kotlinx-coroutines-test virtual time and Turbine. */
@OptIn(ExperimentalCoroutinesApi::class)
class CoroutineTestInfrastructureTest {
    private val hourlyTicks =
        flow {
            repeat(TICKS) { tick ->
                delay(ONE_HOUR_MILLIS)
                emit(tick)
            }
        }

    @Test
    fun delaysRunOnVirtualTimeAndTurbineSeesEveryEmission() =
        runTest {
            hourlyTicks.test {
                repeat(TICKS) { tick ->
                    assertEquals(tick, awaitItem())
                    assertEquals((tick + 1) * ONE_HOUR_MILLIS, currentTime)
                }
                awaitComplete()
            }
        }

    private companion object {
        const val TICKS = 3
        const val ONE_HOUR_MILLIS = 3_600_000L
    }
}
