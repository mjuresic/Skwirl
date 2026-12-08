package com.mobile.skwirl.core.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowConnectivityManager
import org.robolectric.shadows.ShadowNetworkCapabilities

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ConnectivityNetworkMonitorTest {
    private lateinit var connectivityManager: ConnectivityManager
    private lateinit var shadowConnectivity: ShadowConnectivityManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        connectivityManager = context.getSystemService(ConnectivityManager::class.java)
        shadowConnectivity = shadowOf(connectivityManager)
    }

    private fun validatedCapabilities(): NetworkCapabilities =
        ShadowNetworkCapabilities.newInstance().also { capabilities ->
            shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }

    private fun unvalidatedInternetCapabilities(): NetworkCapabilities =
        ShadowNetworkCapabilities.newInstance().also { capabilities ->
            shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

    private fun setActiveCapabilities(capabilities: NetworkCapabilities?): Network {
        val network = checkNotNull(connectivityManager.activeNetwork)
        shadowConnectivity.setNetworkCapabilities(network, capabilities)
        return network
    }

    @Test
    fun `emits true initially when default network has internet and validated capabilities`() =
        runTest {
            setActiveCapabilities(validatedCapabilities())
            val monitor = ConnectivityNetworkMonitor(connectivityManager, backgroundScope, stopTimeoutMillis = 0L)

            monitor.isOnline.test {
                assertTrue(awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `emits false initially when internet capability is not validated`() =
        runTest {
            setActiveCapabilities(unvalidatedInternetCapabilities())
            val monitor = ConnectivityNetworkMonitor(connectivityManager, backgroundScope, stopTimeoutMillis = 0L)

            monitor.isOnline.test {
                assertFalse(awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `emits false initially when there is no active network`() =
        runTest {
            shadowConnectivity.setDefaultNetworkActive(false)
            shadowConnectivity.clearAllNetworks()
            val monitor = ConnectivityNetworkMonitor(connectivityManager, backgroundScope, stopTimeoutMillis = 0L)

            monitor.isOnline.test {
                assertFalse(awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `emits distinct transitions across capabilities changed, lost, available and unavailable callbacks`() =
        runTest {
            val network = setActiveCapabilities(validatedCapabilities())
            val monitor = ConnectivityNetworkMonitor(connectivityManager, backgroundScope, stopTimeoutMillis = 0L)

            monitor.isOnline.test {
                assertTrue(awaitItem())
                val callback = shadowConnectivity.networkCallbacks.single()

                // Duplicate validated capabilities update does not re-emit.
                callback.onCapabilitiesChanged(network, validatedCapabilities())
                expectNoEvents()

                // Losing VALIDATED switches to offline.
                callback.onCapabilitiesChanged(network, unvalidatedInternetCapabilities())
                assertFalse(awaitItem())

                // Regaining VALIDATED switches back to online.
                callback.onCapabilitiesChanged(network, validatedCapabilities())
                assertTrue(awaitItem())

                // Losing default network with no replacement switches to offline.
                shadowConnectivity.clearAllNetworks()
                callback.onLost(network)
                assertFalse(awaitItem())

                // Duplicate unavailable stays deduplicated.
                callback.onUnavailable()
                expectNoEvents()

                // Becoming available with validated capabilities switches back to online.
                shadowConnectivity.setNetworkCapabilities(network, validatedCapabilities())
                callback.onAvailable(network)
                assertTrue(awaitItem())

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `shares one platform callback across multiple collectors and unregisters after stop timeout`() =
        runTest {
            setActiveCapabilities(validatedCapabilities())
            val monitor = ConnectivityNetworkMonitor(connectivityManager, backgroundScope, stopTimeoutMillis = 5_000L)

            val first = backgroundScope.launch { monitor.isOnline.collect {} }
            val second = backgroundScope.launch { monitor.isOnline.collect {} }
            runCurrent()
            assertEquals(1, shadowConnectivity.networkCallbacks.size)

            first.cancel()
            runCurrent()
            assertEquals(1, shadowConnectivity.networkCallbacks.size)

            second.cancel()
            advanceTimeBy(4_999L)
            runCurrent()
            assertEquals(1, shadowConnectivity.networkCallbacks.size)

            advanceTimeBy(1L)
            runCurrent()
            assertTrue(shadowConnectivity.networkCallbacks.isEmpty())
        }

    @Test
    fun `fails open when ConnectivityManager is absent`() =
        runTest {
            val monitor = ConnectivityNetworkMonitor(connectivityManager = null, applicationScope = backgroundScope, stopTimeoutMillis = 0L)

            monitor.isOnline.test {
                assertTrue(awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `disconnect occurring just before callback registration reports offline instead of stale online`() =
        runTest {
            setActiveCapabilities(validatedCapabilities())
            val monitor =
                ConnectivityNetworkMonitor(
                    connectivityManager = connectivityManager,
                    applicationScope = backgroundScope,
                    stopTimeoutMillis = 0L,
                    registerDefaultNetwork = { manager, callback ->
                        // Network drops right before default callback registration completes (so no onLost fires).
                        shadowConnectivity.clearAllNetworks()
                        manager.registerDefaultNetworkCallback(callback)
                    },
                )

            monitor.isOnline.test {
                assertFalse(awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `callback delivered synchronously during registration is not overwritten by post-register sample`() =
        runTest {
            val network = setActiveCapabilities(validatedCapabilities())
            val monitor =
                ConnectivityNetworkMonitor(
                    connectivityManager = connectivityManager,
                    applicationScope = backgroundScope,
                    stopTimeoutMillis = 0L,
                    registerDefaultNetwork = { manager, callback ->
                        manager.registerDefaultNetworkCallback(callback)
                        // Callback reports loss of VALIDATED synchronously during registration while activeNetwork still looks online.
                        callback.onCapabilitiesChanged(network, unvalidatedInternetCapabilities())
                    },
                )

            monitor.isOnline.test {
                assertFalse(awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }
}
