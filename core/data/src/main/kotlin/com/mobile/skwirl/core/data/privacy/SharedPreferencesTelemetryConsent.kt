package com.mobile.skwirl.core.data.privacy

import android.annotation.SuppressLint
import android.content.SharedPreferences
import com.mobile.skwirl.core.data.diagnostics.Diagnostics
import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import com.mobile.skwirl.core.domain.privacy.TelemetryConsentWriteFailure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal const val TELEMETRY_ENABLED_KEY = "telemetry_enabled"

/**
 * [TelemetryConsent] as one boolean in a private preferences file, driving [Diagnostics.setCollectionEnabled].
 *
 * The file is excluded from backup and device transfer (`:app` backup rules): consent belongs to this installation.
 * [openPreferences] and every read, write and SDK call run on [ioDispatcher].
 */
internal class SharedPreferencesTelemetryConsent(
    openPreferences: () -> SharedPreferences,
    private val diagnostics: Diagnostics,
    private val ioDispatcher: CoroutineDispatcher,
) : TelemetryConsent {
    private val preferences by lazy(openPreferences)
    private val choice = MutableStateFlow<Boolean?>(null)

    /** One change at a time, so the stored value and the SDKs end on the same, latest choice. */
    private val lock = Mutex()

    override val isAvailable: Boolean
        get() = diagnostics.isConfigured

    override val enabled: Flow<Boolean> =
        flow {
            lock.withLock { read() }
            emitAll(choice.filterNotNull())
        }

    override suspend fun applyStored() =
        lock.withLock {
            val stored = read()
            withContext(ioDispatcher) { diagnostics.setCollectionEnabled(stored) }
        }

    override suspend fun setEnabled(enabled: Boolean) =
        lock.withLock {
            val previous = read()
            // Leaving the screen right after the tap must not lose the choice.
            withContext(NonCancellable + ioDispatcher) { store(enabled, previous) }
        }

    private fun store(
        enabled: Boolean,
        previous: Boolean,
    ) {
        // Off applies before anything can fail; on applies only once it is stored.
        if (!enabled) diagnostics.setCollectionEnabled(false)
        if (!write(enabled)) {
            // A failed commit still changes the in-memory value, so a rejected opt-in is taken back.
            if (enabled) write(previous)
            choice.value = enabled && previous
            throw TelemetryConsentWriteFailure()
        }
        if (enabled) diagnostics.setCollectionEnabled(true)
        choice.value = enabled
    }

    /**
     * `commit`, not `apply`: the user is told when the choice did not reach the disk. The KTX `edit { }` that lint
     * suggests drops that result.
     */
    @SuppressLint("UseKtx")
    private fun write(enabled: Boolean): Boolean = preferences.edit().putBoolean(TELEMETRY_ENABLED_KEY, enabled).commit()

    /** Call with [lock] held. */
    private suspend fun read(): Boolean =
        choice.value
            ?: withContext(ioDispatcher) { preferences.getBoolean(TELEMETRY_ENABLED_KEY, false) }.also { choice.value = it }
}
