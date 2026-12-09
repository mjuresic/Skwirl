package com.mobile.skwirl.core.data.diagnostics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class DiagnosticsTest {
    @Test
    fun noOpDiagnosticsIsUnconfiguredAndRunsTraceBlock() {
        assertFalse(NoOpDiagnostics.isConfigured)
        NoOpDiagnostics.setCollectionEnabled(true)
        NoOpDiagnostics.setCollectionEnabled(false)
        NoOpDiagnostics.recordNonFatal(
            IllegalStateException("unexpected"),
            DiagnosticsErrorCategory.DATABASE,
            setOf(DiagnosticsAttribute.Source(DiagnosticsSource.CACHE)),
        )

        val value =
            NoOpDiagnostics.trace(
                DiagnosticsTraceName.WEATHER_DASHBOARD_LOAD,
                setOf(DiagnosticsAttribute.CacheHit(true)),
            ) { trace ->
                trace.putAttribute(DiagnosticsAttribute.Outcome(DiagnosticsOutcome.SUCCESS))
                42
            }

        assertEquals(42, value)
    }

    @Test
    fun traceStartsAppliesApprovedAttributesAndStopsOnSuccess() {
        val reporter = RecordingReporter()
        val diagnostics = SanitizingDiagnostics(reporter).apply { setCollectionEnabled(true) }

        val result =
            diagnostics.trace(
                DiagnosticsTraceName.CITY_SEARCH_RESPONSE,
                setOf(DiagnosticsAttribute.Source(DiagnosticsSource.NETWORK)),
            ) { trace ->
                trace.putAttribute(DiagnosticsAttribute.Outcome(DiagnosticsOutcome.SUCCESS))
                "ok"
            }

        assertEquals("ok", result)
        val recorded = reporter.traces.single()
        assertEquals("city_search_response", recorded.name)
        assertEquals(mapOf("source" to "network", "outcome" to "success"), recorded.attributes)
        assertEquals(1, recorded.stopCount)
    }

    @Test
    fun traceStopsAndRethrowsException() {
        val reporter = RecordingReporter()
        val diagnostics = SanitizingDiagnostics(reporter).apply { setCollectionEnabled(true) }

        try {
            diagnostics.trace(DiagnosticsTraceName.ROUTE_PLAN_LOAD) { trace ->
                trace.putAttribute(DiagnosticsAttribute.Outcome(DiagnosticsOutcome.ERROR))
                throw IllegalArgumentException("boom")
            }
            fail("Expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            assertEquals("boom", expected.message)
        }

        val recorded = reporter.traces.single()
        assertEquals("route_plan_load", recorded.name)
        assertEquals(mapOf("outcome" to "error"), recorded.attributes)
        assertEquals(1, recorded.stopCount)
    }

    @Test
    fun traceStopsAndNeverSwallowsCancellation() =
        runTest {
            val reporter = RecordingReporter()
            val diagnostics = SanitizingDiagnostics(reporter).apply { setCollectionEnabled(true) }

            try {
                diagnostics.trace(DiagnosticsTraceName.WEATHER_DASHBOARD_LOAD) { trace ->
                    trace.putAttribute(DiagnosticsAttribute.Outcome(DiagnosticsOutcome.CANCELLED))
                    throw CancellationException("job cancelled")
                }
                fail("Expected CancellationException")
            } catch (expected: CancellationException) {
                assertEquals("job cancelled", expected.message)
            }

            val recorded = reporter.traces.single()
            assertEquals(mapOf("outcome" to "cancelled"), recorded.attributes)
            assertEquals(1, recorded.stopCount)
        }

    @Test
    fun explicitCategoryWinsOverConflictingCategoryAttribute() {
        val reporter = RecordingReporter()
        SanitizingDiagnostics(reporter).apply { setCollectionEnabled(true) }.recordNonFatal(
            throwable = IllegalStateException("x"),
            category = DiagnosticsErrorCategory.NETWORK,
            attributes = setOf(DiagnosticsAttribute.Category(DiagnosticsErrorCategory.DATABASE)),
        )

        assertEquals("network", reporter.exceptions.single().attributes["category"])
    }

    @Test
    fun recordNonFatalStripsNestedExceptionMessagesUrlsAndCoordinates() {
        val reporter = RecordingReporter()
        val diagnostics = SanitizingDiagnostics(reporter).apply { setCollectionEnabled(true) }

        val rootCause =
            RuntimeException(
                "GET https://api.mapbox.com/directions/v5/mapbox/driving/15.9819,45.8150;16.4402,43.5081 failed",
            )
        val middleCause =
            IOException(
                "Forecast request https://api.open-meteo.com/v1/forecast?latitude=45.8150&longitude=15.9819 failed",
                rootCause,
            )
        val topException = IllegalStateException("Search query Zagreb failed at 45.8150,15.9819", middleCause)
        topException.addSuppressed(IllegalArgumentException("suppressed-secret https://example.invalid/45.8150"))

        diagnostics.recordNonFatal(
            throwable = topException,
            category = DiagnosticsErrorCategory.NETWORK,
            attributes = setOf(DiagnosticsAttribute.Source(DiagnosticsSource.NETWORK)),
        )

        val recorded = reporter.exceptions.single()
        val sanitized = recorded.throwable
        assertEquals("network:java.lang.IllegalStateException", sanitized.message)
        assertArrayEquals(topException.stackTrace, sanitized.stackTrace)
        assertTrue(sanitized.suppressedExceptions.isEmpty())

        val sanitizedCause = sanitized.cause
        assertNotNull(sanitizedCause)
        assertEquals("java.io.IOException", sanitizedCause!!.message)
        assertArrayEquals(middleCause.stackTrace, sanitizedCause.stackTrace)

        val sanitizedRootCause = sanitizedCause.cause
        assertNotNull(sanitizedRootCause)
        assertEquals("java.lang.RuntimeException", sanitizedRootCause!!.message)
        assertArrayEquals(rootCause.stackTrace, sanitizedRootCause.stackTrace)
        assertNull(sanitizedRootCause.cause)

        val rendered = sanitized.stackTraceToString()
        listOf(
            "https://",
            "open-meteo",
            "mapbox",
            "45.8150",
            "15.9819",
            "16.4402",
            "43.5081",
            "Zagreb",
            "suppressed-secret",
        ).forEach { forbidden ->
            assertFalse("Expected sanitized payload to omit '$forbidden'", rendered.contains(forbidden))
        }

        assertEquals(mapOf("category" to "network", "source" to "network"), recorded.attributes)
    }

    @Test
    fun recordNonFatalHandlesCauseCyclesAndIgnoresCancellation() {
        val reporter = RecordingReporter()
        val diagnostics = SanitizingDiagnostics(reporter).apply { setCollectionEnabled(true) }

        diagnostics.recordNonFatal(CancellationException("cancelled"))
        assertTrue(reporter.exceptions.isEmpty())

        val first = IllegalStateException("secret 45.8150")
        val second = IOException("secret 15.9819", first)
        first.initCause(second)

        diagnostics.recordNonFatal(first, DiagnosticsErrorCategory.UNKNOWN)

        val sanitized = reporter.exceptions.single().throwable
        assertEquals("unknown:java.lang.IllegalStateException", sanitized.message)
        assertEquals("java.io.IOException", sanitized.cause?.message)
        assertNull(sanitized.cause?.cause)
        assertFalse(sanitized.stackTraceToString().contains("secret"))
    }

    @Test
    fun unapprovedAttributesAreDroppedAtSanitizerAndAdapterSeams() {
        val filtered =
            DiagnosticsSanitizer.sanitizeAttributes(
                mapOf(
                    "outcome" to "success",
                    "url" to "https://api.open-meteo.com/v1/forecast?latitude=45.8150",
                    "query" to "Zagreb",
                    "source" to "https://api.mapbox.com/directions/v5/15.9819,45.8150",
                    "cache_hit" to "true",
                    "user_id" to "abc-123",
                ),
            )
        assertEquals(mapOf("outcome" to "success", "cache_hit" to "true"), filtered)

        val reporter = RecordingReporter()
        val diagnostics = SanitizingDiagnostics(reporter).apply { setCollectionEnabled(true) }

        diagnostics.recordNonFatalInternal(
            throwable = IOException("https://api.open-meteo.com/v1/forecast?latitude=45.8150"),
            category = DiagnosticsErrorCategory.NETWORK,
            rawAttributes =
                mapOf(
                    "category" to "network",
                    "query" to "Zagreb",
                    "outcome" to "unapproved_free_form_value",
                    "stage" to "fetch",
                ),
        )
        assertEquals(
            mapOf("category" to "network", "stage" to "fetch"),
            reporter.exceptions.single().attributes,
        )

        val trace = diagnostics.startTrace(DiagnosticsTraceName.WEATHER_DASHBOARD_LOAD) as SanitizingDiagnostics.SanitizingTrace
        trace.putRawAttributeInternal("query", "Zagreb")
        trace.putRawAttributeInternal("source", "45.8150,15.9819")
        trace.putAttribute(DiagnosticsAttribute.Source(DiagnosticsSource.CACHE))
        trace.stop()
        trace.putAttribute(DiagnosticsAttribute.Outcome(DiagnosticsOutcome.SUCCESS))
        trace.stop()

        val recordedTrace = reporter.traces.single()
        assertEquals(mapOf("source" to "cache"), recordedTrace.attributes)
        assertEquals(1, recordedTrace.stopCount)
    }

    @Test
    fun setCollectionEnabledForwardsToReporter() {
        val reporter = RecordingReporter()
        val diagnostics = SanitizingDiagnostics(reporter)

        diagnostics.setCollectionEnabled(true)
        diagnostics.setCollectionEnabled(false)

        assertEquals(listOf(true, false), reporter.collectionStates)
    }

    @Test
    fun tracesAndNonFatalsRespectConsentAndDoNotCollectWhenDisabled() {
        val reporter = RecordingReporter()
        val diagnostics = SanitizingDiagnostics(reporter)

        // Default is disabled until user opt-in (TelemetryConsent / W-018).
        val unconsented = diagnostics.startWeatherDashboardTrace()
        unconsented.recordSuccess(fromCache = true)
        unconsented.stop()
        diagnostics.recordNonFatal(IllegalStateException("before consent"), DiagnosticsErrorCategory.NETWORK)
        assertTrue(reporter.traces.isEmpty())
        assertTrue(reporter.exceptions.isEmpty())

        // Opting in enables collection.
        diagnostics.setCollectionEnabled(true)
        val consented = diagnostics.startCitySearchTrace()

        // Opting out while a trace is in flight drops subsequent attributes and prevents future traces.
        diagnostics.setCollectionEnabled(false)
        consented.recordCancelled()
        consented.stop()

        assertEquals(1, reporter.traces.size)
        assertTrue(
            reporter.traces
                .single()
                .attributes
                .isEmpty(),
        )
        assertEquals(0, reporter.traces.single().stopCount)

        val afterOptOut = diagnostics.startCitySearchTrace()
        afterOptOut.recordCancelled()
        afterOptOut.stop()
        diagnostics.recordNonFatal(IllegalStateException("after opt-out"), DiagnosticsErrorCategory.NETWORK)
        assertEquals(1, reporter.traces.size)
        assertTrue(reporter.exceptions.isEmpty())
    }

    @Test
    fun revokedTraceStaysDiscardedAfterOptingBackIn() {
        val reporter = RecordingReporter()
        val diagnostics = SanitizingDiagnostics(reporter).apply { setCollectionEnabled(true) }
        val revoked = diagnostics.startTrace(DiagnosticsTraceName.WEATHER_DASHBOARD_LOAD)
        revoked.putAttribute(DiagnosticsAttribute.Source(DiagnosticsSource.CACHE))
        val revokedWithoutWrites = diagnostics.startTrace(DiagnosticsTraceName.CITY_SEARCH_RESPONSE)

        diagnostics.setCollectionEnabled(false)
        diagnostics.setCollectionEnabled(true)
        revoked.putAttribute(DiagnosticsAttribute.Outcome(DiagnosticsOutcome.SUCCESS))
        revoked.stop()
        revokedWithoutWrites.stop()

        val (discardedWithWrites, discardedWithoutWrites) = reporter.traces
        assertEquals(mapOf("source" to "cache"), discardedWithWrites.attributes)
        assertEquals(listOf(0, 0), listOf(discardedWithWrites.stopCount, discardedWithoutWrites.stopCount))

        val current = diagnostics.startTrace(DiagnosticsTraceName.WEATHER_DASHBOARD_LOAD)
        diagnostics.setCollectionEnabled(true)
        current.putAttribute(DiagnosticsAttribute.Outcome(DiagnosticsOutcome.SUCCESS))
        current.stop()

        val reported = reporter.traces.last()
        assertEquals(mapOf("outcome" to "success"), reported.attributes)
        assertEquals(1, reported.stopCount)
    }
}

private data class RecordedException(
    val throwable: SanitizedNonFatalException,
    val attributes: Map<String, String>,
)

private class RecordingReporter : DiagnosticsReporter {
    val exceptions = mutableListOf<RecordedException>()
    val traces = mutableListOf<RecordingTraceReporter>()
    val collectionStates = mutableListOf<Boolean>()

    override fun recordException(
        throwable: SanitizedNonFatalException,
        attributes: Map<String, String>,
    ) {
        exceptions.add(RecordedException(throwable, attributes))
    }

    override fun startTrace(name: String): DiagnosticsTraceReporter = RecordingTraceReporter(name).also(traces::add)

    override fun setCollectionEnabled(enabled: Boolean) {
        collectionStates.add(enabled)
    }
}

private class RecordingTraceReporter(
    val name: String,
) : DiagnosticsTraceReporter {
    val attributes = linkedMapOf<String, String>()
    var stopCount: Int = 0
        private set

    override fun putAttribute(
        key: String,
        value: String,
    ) {
        attributes[key] = value
    }

    override fun stop() {
        stopCount += 1
    }
}
