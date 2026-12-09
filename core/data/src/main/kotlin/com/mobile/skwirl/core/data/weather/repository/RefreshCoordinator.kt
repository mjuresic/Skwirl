package com.mobile.skwirl.core.data.weather.repository

import com.mobile.skwirl.core.data.cache.PlaceKey
import com.mobile.skwirl.core.domain.result.DomainResult
import com.mobile.skwirl.core.domain.weather.Forecast
import com.mobile.skwirl.core.domain.weather.WeatherError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.Instant

private typealias RefreshResult = DomainResult<Forecast, WeatherError>

/** Who asked for a refresh; only an explicit request may override a cooldown the provider did not ask for. */
internal enum class RefreshTrigger {
    AUTOMATIC,
    EXPLICIT,
}

/** What observers need to know about the refreshes of one place. */
internal data class RefreshStatus(
    val isRefreshing: Boolean = false,
    val lastError: WeatherError? = null,
    val hold: RateLimitHold? = null,
    /** Numbers the finished refresh and never repeats, so an observer that missed "refreshing" still sees a change. */
    val completion: Long = 0,
)

/** A requested refresh and the place's status at the moment of that decision, before any work could finish. */
internal class PendingRefresh(
    val result: Deferred<RefreshResult>,
    val status: RefreshStatus,
)

/** No request is sent in `[from, until)`. A clock set back to before [from] ends the hold instead of extending it. */
internal data class RateLimitHold(
    val from: Instant,
    val until: Instant,
    val blocksExplicit: Boolean,
) {
    fun isActive(now: Instant): Boolean = !now.isBefore(from) && now.isBefore(until)

    fun blocks(
        trigger: RefreshTrigger,
        now: Instant,
    ): Boolean = (trigger == RefreshTrigger.AUTOMATIC || blocksExplicit) && isActive(now)
}

/**
 * Keeps at most one refresh in flight per [PlaceKey], remembers its outcome and enforces the 429 hold (ADR-0011).
 *
 * Refreshes run in [scope], not in the caller: cancelling one waiter never cancels work that others await, and the
 * finished forecast is still cached (unless the user cleared the cache meanwhile). The work cannot leak because every
 * request it makes has a call timeout and the number of requests is bounded (ADR-0009).
 */
internal class RefreshCoordinator(
    private val scope: CoroutineScope,
    private val clock: Clock,
) {
    private val lock = Any()
    private val inFlight = mutableMapOf<PlaceKey, Deferred<RefreshResult>>()

    // Retain completion ordering while a detached refresh can still settle, even if its status was pruned.
    private class PendingWork {
        var count = 0
        var latestCompletedGeneration = -1L
    }

    private val pendingWork = mutableMapOf<PlaceKey, PendingWork>()
    private val observers = mutableMapOf<PlaceKey, Int>()
    private var completions = 0L
    private var forgotten = 0L

    /**
     * Entries exist for places that are refreshing, observed or inside a 429 hold. Others are dropped, so the map does
     * not grow with every place ever visited.
     */
    private val statuses = MutableStateFlow(emptyMap<PlaceKey, RefreshStatus>())

    fun status(key: PlaceKey): Flow<RefreshStatus> = statuses.map { it[key] ?: RefreshStatus() }.distinctUntilChanged()

    fun currentStatus(key: PlaceKey): RefreshStatus = statuses.value[key] ?: RefreshStatus()

    /** Keeps the failure of [key] available for as long as [block], an observation of that place, runs. */
    suspend fun observing(
        key: PlaceKey,
        block: suspend () -> Unit,
    ) {
        synchronized(lock) { observers[key] = (observers[key] ?: 0) + 1 }
        try {
            block()
        } finally {
            synchronized(lock) {
                val remaining = observers.getValue(key) - 1
                if (remaining == 0) observers.remove(key) else observers[key] = remaining
                dropUnusedStatuses()
            }
        }
    }

    /**
     * Joins the running refresh for [key], or starts [work]. Inside a 429 hold nothing is started and the returned
     * result already holds `RateLimited` with the remaining wait.
     */
    fun refresh(
        key: PlaceKey,
        trigger: RefreshTrigger,
        work: suspend () -> RefreshResult,
    ): PendingRefresh {
        val pending =
            synchronized(lock) {
                val result = inFlight[key] ?: held(key, trigger) ?: newRefresh(key, work)
                PendingRefresh(result, currentStatus(key))
            }
        // Started outside the lock: an immediate dispatcher would otherwise finish before the entry is registered.
        pending.result.start()
        return pending
    }

    /**
     * The stored forecasts were removed: running refreshes are no longer joined and past outcomes are dropped. A 429
     * hold stays, with the failure that explains it.
     */
    fun forget() {
        synchronized(lock) {
            forgotten++
            inFlight.clear()
            val now = clock.instant()
            statuses.value = statuses.value.filterValues { it.hold?.isActive(now) == true }
        }
    }

    private fun held(
        key: PlaceKey,
        trigger: RefreshTrigger,
    ): Deferred<RefreshResult>? {
        val now = clock.instant()
        val hold = statuses.value[key]?.hold?.takeIf { it.blocks(trigger, now) } ?: return null
        val error = WeatherError.RateLimited(Duration.between(now, hold.until), HELD_DETAIL)
        return CompletableDeferred(DomainResult.Failure(error))
    }

    private fun newRefresh(
        key: PlaceKey,
        work: suspend () -> RefreshResult,
    ): Deferred<RefreshResult> {
        val startedAfter = forgotten
        val pending = pendingWork.getOrPut(key) { PendingWork() }
        pending.count++
        val refresh =
            scope.async(start = CoroutineStart.LAZY) {
                var error: WeatherError? = null
                try {
                    work().also { error = it.errorOrNull() }
                } finally {
                    settle(key, pending, startedAfter, error)
                }
            }
        inFlight[key] = refresh
        statuses.value += key to RefreshStatus(isRefreshing = true)
        refresh.invokeOnCompletion {
            synchronized(lock) {
                pending.count--
                if (pending.count == 0) pendingWork.remove(key)
            }
        }
        return refresh
    }

    private fun settle(
        key: PlaceKey,
        pending: PendingWork,
        startedAfter: Long,
        error: WeatherError?,
    ) {
        synchronized(lock) {
            val hold = error?.let(::holdFor)
            if (startedAfter == forgotten) {
                inFlight.remove(key)
                pending.latestCompletedGeneration = startedAfter
                completions++
                val retainedHold = hold ?: currentStatus(key).hold?.takeIf { it.isActive(clock.instant()) }
                statuses.value += key to RefreshStatus(lastError = error, hold = retainedHold, completion = completions)
            } else if (hold != null) {
                val status = currentStatus(key)
                val displayError = if (pending.latestCompletedGeneration > startedAfter) status.lastError else error
                statuses.value += key to status.copy(lastError = displayError, hold = hold)
            }
            dropUnusedStatuses()
        }
    }

    private fun dropUnusedStatuses() {
        val now = clock.instant()
        statuses.value =
            statuses.value.filter { (key, status) ->
                status.isRefreshing || key in observers || status.hold?.isActive(now) == true
            }
    }

    private fun holdFor(error: WeatherError): RateLimitHold? {
        if (error !is WeatherError.RateLimited) return null
        val now = clock.instant()
        val retryAfter = error.retryAfter
        // The cap also keeps an absurd header value from overflowing Instant arithmetic.
        val wait = if (retryAfter == null) COOLDOWN_WITHOUT_RETRY_AFTER else minOf(retryAfter, MAX_HOLD)
        return RateLimitHold(from = now, until = now.plus(wait), blocksExplicit = retryAfter != null)
    }

    private companion object {
        const val HELD_DETAIL = "Waiting before the next request"
        val COOLDOWN_WITHOUT_RETRY_AFTER: Duration = Duration.ofMinutes(1)
        val MAX_HOLD: Duration = Duration.ofDays(1)
    }
}
