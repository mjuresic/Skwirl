package com.mobile.skwirl.core.data.diagnostics

/**
 * Hands fatal crashes to [delegate] (the crash reporter's handler) only after [DiagnosticsSanitizer.sanitizeThrowable]
 * has dropped every message (V-015). Non-fatals are already sanitized in [SanitizingDiagnostics]. Without this handler,
 * an uncaught exception whose message holds a place name, query or coordinates would reach the crash reporter unchanged.
 *
 * Install it after the reporter has installed its own handler, so that this handler runs first.
 */
class SanitizingCrashHandler(
    private val delegate: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(
        thread: Thread,
        throwable: Throwable,
    ) {
        delegate?.uncaughtException(thread, DiagnosticsSanitizer.sanitizeThrowable(throwable))
    }

    companion object {
        /** Wraps the current default handler. Call it once, after the crash reporter has started. */
        fun install() {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current !is SanitizingCrashHandler) Thread.setDefaultUncaughtExceptionHandler(SanitizingCrashHandler(current))
        }
    }
}
