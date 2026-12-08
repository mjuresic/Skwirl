package com.mobile.skwirl.core.data.diagnostics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DiagnosticsTest {
    @Test
    fun noOpDiagnosticsIsUnconfiguredAndRunsTraceBlock() {
        assertFalse(NoOpDiagnostics.isConfigured)
        NoOpDiagnostics.setCollectionEnabled(true)
        NoOpDiagnostics.setCollectionEnabled(false)
        NoOpDiagnostics.recordNonFatal(IllegalStateException("unexpected"), mapOf("source" to "cache"))

        val value =
            NoOpDiagnostics.trace("weather_dashboard_load", mapOf("cache_hit" to "true")) { trace ->
                trace.putAttribute("outcome", "success")
                42
            }

        assertEquals(42, value)
    }

    @Test
    fun traceStartsAppliesAttributesAndStopsOnSuccess() {
        val fake = RecordingDiagnostics()

        val result =
            fake.trace("city_search_response", mapOf("source" to "network")) { trace ->
                trace.putAttribute("outcome", "success")
                "ok"
            }

        assertEquals("ok", result)
        val recorded = fake.traces.single()
        assertEquals("city_search_response", recorded.name)
        assertEquals(mapOf("source" to "network", "outcome" to "success"), recorded.attributes)
        assertTrue(recorded.stopped)
    }

    @Test
    fun traceStopsAndRethrowsException() {
        val fake = RecordingDiagnostics()

        try {
            fake.trace("route_plan_load") { trace ->
                trace.putAttribute("outcome", "error")
                throw IllegalArgumentException("boom")
            }
            fail("Expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            assertEquals("boom", expected.message)
        }

        val recorded = fake.traces.single()
        assertEquals("route_plan_load", recorded.name)
        assertEquals(mapOf("outcome" to "error"), recorded.attributes)
        assertTrue(recorded.stopped)
    }

    @Test
    fun traceStopsAndNeverSwallowsCancellation() =
        runTest {
            val fake = RecordingDiagnostics()

            try {
                fake.trace("weather_dashboard_load") { trace ->
                    trace.putAttribute("outcome", "cancelled")
                    throw CancellationException("job cancelled")
                }
                fail("Expected CancellationException")
            } catch (expected: CancellationException) {
                assertEquals("job cancelled", expected.message)
            }

            val recorded = fake.traces.single()
            assertEquals(mapOf("outcome" to "cancelled"), recorded.attributes)
            assertTrue(recorded.stopped)
        }
}

private class RecordingDiagnostics : Diagnostics {
    override val isConfigured: Boolean = false
    val traces = mutableListOf<RecordingTrace>()

    override fun recordNonFatal(
        throwable: Throwable,
        attributes: Map<String, String>,
    ) = Unit

    override fun startTrace(name: String): DiagnosticsTrace = RecordingTrace(name).also(traces::add)

    override fun setCollectionEnabled(enabled: Boolean) = Unit
}

private class RecordingTrace(
    val name: String,
) : DiagnosticsTrace {
    val attributes = linkedMapOf<String, String>()
    var stopped: Boolean = false
        private set

    override fun putAttribute(
        key: String,
        value: String,
    ) {
        attributes[key] = value
    }

    override fun stop() {
        stopped = true
    }
}
