package com.mobile.skwirl.core.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.mobile.skwirl.core.data.di.ApplicationScope
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import javax.inject.Inject
import javax.inject.Singleton

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * Event-driven [NetworkMonitor] backed by [ConnectivityManager.registerDefaultNetworkCallback] (no polling).
 *
 * Considers the device online only when the default network declares both [NetworkCapabilities.NET_CAPABILITY_INTERNET]
 * and [NetworkCapabilities.NET_CAPABILITY_VALIDATED]. The callback is registered before sampling [ConnectivityManager.activeNetwork]
 * so a disconnect right before registration can never leave the monitor stuck reporting online. A single callback is
 * shared across collectors while active and unregistered after [stopTimeoutMillis] with no collectors.
 */
@Singleton
internal class ConnectivityNetworkMonitor internal constructor(
    private val connectivityManager: ConnectivityManager?,
    applicationScope: CoroutineScope,
    stopTimeoutMillis: Long = STOP_TIMEOUT_MILLIS,
    private val registerDefaultNetwork: (ConnectivityManager, ConnectivityManager.NetworkCallback) -> Unit =
        ConnectivityManager::registerDefaultNetworkCallback,
) : NetworkMonitor {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        @ApplicationScope applicationScope: CoroutineScope,
    ) : this(
        connectivityManager = context.getSystemService(ConnectivityManager::class.java),
        applicationScope = applicationScope,
    )

    override val isOnline: Flow<Boolean> =
        observeConnectivity()
            .distinctUntilChanged()
            .shareIn(
                scope = applicationScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = stopTimeoutMillis, replayExpirationMillis = 0L),
                replay = 1,
            )

    private fun observeConnectivity(): Flow<Boolean> =
        callbackFlow {
            val manager = connectivityManager
            if (manager == null) {
                trySend(true)
                awaitClose {}
                return@callbackFlow
            }

            val stateLock = Any()
            var trackedNetwork: Network? = null
            var callbackDelivered = false

            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        synchronized(stateLock) {
                            callbackDelivered = true
                            trackedNetwork = network
                            trySend(manager.isValidatedInternet(network))
                        }
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        synchronized(stateLock) {
                            callbackDelivered = true
                            trackedNetwork = network
                            trySend(networkCapabilities.hasValidatedInternet())
                        }
                    }

                    override fun onLost(network: Network) {
                        synchronized(stateLock) {
                            callbackDelivered = true
                            val replacement = manager.activeNetwork?.takeIf { it != network }
                            if (replacement != null) {
                                trackedNetwork = replacement
                                trySend(manager.isValidatedInternet(replacement))
                            } else if (trackedNetwork == null || trackedNetwork == network) {
                                trackedNetwork = null
                                trySend(false)
                            }
                        }
                    }

                    override fun onUnavailable() {
                        synchronized(stateLock) {
                            callbackDelivered = true
                            trackedNetwork = null
                            trySend(false)
                        }
                    }
                }

            val registered =
                registerDefaultCallback(manager, callback, registerDefaultNetwork) { fallbackOnline ->
                    trySend(fallbackOnline)
                }

            // Sample after registration so a disconnect before registerDefaultNetworkCallback is never missed, and
            // skip if a callback already delivered fresher state during registration.
            if (registered) {
                synchronized(stateLock) {
                    if (!callbackDelivered) {
                        val active = manager.activeNetwork
                        trackedNetwork = active
                        trySend(manager.isValidatedInternet(active))
                    }
                }
            }

            awaitClose {
                if (registered) {
                    unregisterSafely(manager, callback)
                }
            }
        }
}

@Suppress("TooGenericExceptionCaught")
private fun registerDefaultCallback(
    manager: ConnectivityManager,
    callback: ConnectivityManager.NetworkCallback,
    registerDefaultNetwork: (ConnectivityManager, ConnectivityManager.NetworkCallback) -> Unit,
    onFallback: (Boolean) -> Unit,
): Boolean =
    try {
        registerDefaultNetwork(manager, callback)
        true
    } catch (_: SecurityException) {
        onFallback(true)
        false
    } catch (_: RuntimeException) {
        onFallback(manager.isValidatedInternet(manager.activeNetwork))
        false
    }

@Suppress("TooGenericExceptionCaught")
private fun unregisterSafely(
    manager: ConnectivityManager,
    callback: ConnectivityManager.NetworkCallback,
) {
    try {
        manager.unregisterNetworkCallback(callback)
    } catch (_: RuntimeException) {
        // Already unregistered or platform rejected duplicate unregister.
    }
}

private fun ConnectivityManager.isValidatedInternet(network: Network?): Boolean =
    network?.let { getNetworkCapabilities(it)?.hasValidatedInternet() } == true

private fun NetworkCapabilities.hasValidatedInternet(): Boolean =
    hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
