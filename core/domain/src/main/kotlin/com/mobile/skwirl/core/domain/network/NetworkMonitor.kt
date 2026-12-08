package com.mobile.skwirl.core.domain.network

import kotlinx.coroutines.flow.Flow

/**
 * Observes whether the device currently has a validated internet connection.
 *
 * Implementations must be event-driven (no polling) and emit distinct connectivity transitions only.
 */
interface NetworkMonitor {
    /** `true` when the device has a validated internet connection, `false` when offline. */
    val isOnline: Flow<Boolean>
}
