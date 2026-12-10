package com.mobile.skwirl.core.data.diagnostics

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SanitizingCrashHandlerTest {
    private val original = Thread.getDefaultUncaughtExceptionHandler()

    @After
    fun restore() = Thread.setDefaultUncaughtExceptionHandler(original)

    @Test
    fun fatalCrashReachesTheReporterWithoutAnyMessage() {
        var received: Throwable? = null
        val handler = SanitizingCrashHandler { _, throwable -> received = throwable }
        val crash = IllegalStateException("Krk 45.0269,14.5762", IllegalArgumentException("query=Rijeka"))

        handler.uncaughtException(Thread.currentThread(), crash)

        val sent = requireNotNull(received)
        val texts = generateSequence(sent) { it.cause }.map { it.message.orEmpty() }.toList()
        assertEquals(listOf("unknown:java.lang.IllegalStateException", "java.lang.IllegalArgumentException"), texts)
        assertFalse(texts.any { "Krk" in it || "Rijeka" in it || "45.0" in it })
        assertArrayEquals(crash.stackTrace, sent.stackTrace)
    }

    @Test
    fun installWrapsTheCurrentHandlerOnce() {
        var received: Throwable? = null
        val reporter = Thread.UncaughtExceptionHandler { _, throwable -> received = throwable }
        Thread.setDefaultUncaughtExceptionHandler(reporter)

        SanitizingCrashHandler.install()
        val installed = Thread.getDefaultUncaughtExceptionHandler()
        SanitizingCrashHandler.install()

        assertTrue(installed is SanitizingCrashHandler)
        assertSame(installed, Thread.getDefaultUncaughtExceptionHandler())
        installed.uncaughtException(Thread.currentThread(), IllegalStateException("Zagreb"))
        assertTrue(received is SanitizedNonFatalException)
    }
}
