package com.mobile.skwirl.diagnostics

import com.mobile.skwirl.core.domain.privacy.TelemetryConsent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TelemetryStartupModuleTest {
    @Test
    fun startUpAppliesTheStoredChoiceWithoutBlockingTheCaller() =
        runTest {
            var applied = 0
            val consent =
                object : TelemetryConsent {
                    override val isAvailable = true
                    override val enabled: Flow<Boolean> = flowOf(false)

                    override suspend fun setEnabled(enabled: Boolean) = error("Start-up never changes the choice")

                    override suspend fun applyStored() {
                        applied++
                    }
                }

            TelemetryStartupModule.provideTelemetryStartupTask(consent, this).run()

            assertEquals("Not run on the caller's stack", 0, applied)
            runCurrent()
            assertEquals(1, applied)
        }
}
