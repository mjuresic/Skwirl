package com.mobile.skwirl.core.domain.weather

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The stored forecasts could not be removed; nothing changed. */
class ForecastClearFailure : Exception()

/** The forecasts kept on the device, which the user can erase (SPEC §9). Implementations are main-safe. */
interface ForecastStorage {
    /** Whether any forecast is stored. */
    val hasForecasts: Flow<Boolean>

    /**
     * Counts the completed [clear] calls of this process. Whoever still holds a forecast read before a change of this
     * value must drop it: it must not be shown again.
     */
    val clears: StateFlow<Long>

    /**
     * Removes every stored forecast. Saved, recent and selected places stay. A refresh still running does not store
     * its answer. Not cancellable once started.
     *
     * @throws ForecastClearFailure when storage failed.
     */
    suspend fun clear()
}
