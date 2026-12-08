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
)

/** No request is sent in `[from, until)`. A clock set back to before [from] ends the hold instead of extending it. */
internal data class RateLimitHold(
    val from: Instant,
    val until: Instant,
    val blocksExplicit: Boolean,
) {
    fun blocks(
        trigger: RefreshTrigger,
        now: Instant,
    ): Boolean = (trigger == RefreshTrigger.AUTOMATIC || blocksExplicit) && !now.isBefore(from) && now.isBefore(until)
}

/**
 * Keeps at most one refresh in flight per [PlaceKey], remembers its outcome and enforces the 429 hold (ADR-0011).
 *
 * Refreshes run in [scope], not in the caller: cancelling one waiter never cancels work that others await, and the
 * finished forecast is still cached. The work cannot leak because every request it makes has a call timeout and the
 * number of requests is bounded (ADR-0009).
 */
internal class RefreshCoordinator(
    private val scope: CoroutineScope,
    private val clock: Clock,
) {
    private val lock = Any()
    private val inFlight = mutableMapOf<PlaceKey, Deferred<RefreshResult>>()

    /** Only places that are refreshing or whose last refresh failed have an entry. */
    private val statuses = MutableStateFlow(emptyMap<PlaceKey, RefreshStatus>())

    fun status(key: PlaceKey): Flow<RefreshStatus> = statuses.map { it[key] ?: RefreshStatus() }.distinctUntilChanged()

    fun currentStatus(key: PlaceKey): RefreshStatus = statuses.value[key] ?: RefreshStatus()

    /**
     * Joins the running refresh for [key], or starts [work]. Inside a 429 hold nothing is started and the returned
     * value already holds `RateLimited` with the remaining wait. The status says "refreshing" before this returns.
     */
    fun refresh(
        key: PlaceKey,
        trigger: RefreshTrigger,
        work: suspend () -> RefreshResult,
    ): Deferred<RefreshResult> {
        val refresh =
            synchronized(lock) {
                inFlight[key] ?: held(key, trigger) ?: newRefresh(key, work)
            }
        // Started outside the lock: an immediate dispatcher would otherwise finish before the entry is registered.
        refresh.start()
        return refresh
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
        val refresh =
            scope.async(start = CoroutineStart.LAZY) {
                var error: WeatherError? = null
                try {
                    work().also { error = it.errorOrNull() }
                } finally {
                    settle(key, error)
                }
            }
        inFlight[key] = refresh
        statuses.value += key to RefreshStatus(isRefreshing = true)
        return refresh
    }

    private fun settle(
        key: PlaceKey,
        error: WeatherError?,
    ) {
        synchronized(lock) {
            inFlight.remove(key)
            if (error == null) {
                statuses.value -= key
            } else {
                statuses.value += key to RefreshStatus(lastError = error, hold = holdFor(error))
            }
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
