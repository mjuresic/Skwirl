package com.mobile.skwirl

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented smoke test: the launcher activity starts on a device and reaches RESUMED. */
@RunWith(AndroidJUnit4::class)
class MainActivityLaunchTest {
    @Test
    fun launcherActivityReachesResumed() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }
}
