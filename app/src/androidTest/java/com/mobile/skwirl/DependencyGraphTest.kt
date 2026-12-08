package com.mobile.skwirl

import android.os.StrictMode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mobile.skwirl.core.data.di.ApplicationScope
import com.mobile.skwirl.core.data.di.DefaultDispatcher
import com.mobile.skwirl.core.data.di.IoDispatcher
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import com.mobile.skwirl.startup.StartupTask
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.ZoneOffset
import javax.inject.Inject

/** The debug app's Hilt graph provides what the data layer and `SkwirlApplication` will ask for. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DependencyGraphTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var clock: Clock

    @Inject
    @IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    @Inject
    @DefaultDispatcher
    lateinit var defaultDispatcher: CoroutineDispatcher

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    @Inject
    lateinit var startupTasks: Set<@JvmSuppressWildcards StartupTask>

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    @Before
    fun inject() {
        hiltRule.inject()
    }

    @Test
    fun clockIsUtc() {
        assertEquals(ZoneOffset.UTC, clock.zone)
    }

    @Test
    fun qualifiersSelectTheirDispatchers() {
        assertSame(Dispatchers.IO, ioDispatcher)
        assertSame(Dispatchers.Default, defaultDispatcher)
        assertTrue(applicationScope.isActive)
        org.junit.Assert.assertNotNull(networkMonitor)
    }

    @Test
    fun debugStartupTasksInstallStrictModePolicies() {
        val previousThread = StrictMode.getThreadPolicy()
        val previousVm = StrictMode.getVmPolicy()
        try {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.LAX)
            StrictMode.setVmPolicy(StrictMode.VmPolicy.LAX)

            startupTasks.forEach { it.run() }

            assertNotEquals(StrictMode.ThreadPolicy.LAX.toString(), StrictMode.getThreadPolicy().toString())
            assertNotEquals(StrictMode.VmPolicy.LAX.toString(), StrictMode.getVmPolicy().toString())
        } finally {
            StrictMode.setThreadPolicy(previousThread)
            StrictMode.setVmPolicy(previousVm)
        }
    }
}
