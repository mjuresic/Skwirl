package com.mobile.skwirl.diagnostics

import android.os.StrictMode
import com.mobile.skwirl.startup.StartupTask
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/**
 * Debug source set only, so release builds contain no StrictMode setup. Violations are logged under the `StrictMode`
 * tag rather than crashing, because platform and library code can trigger them too.
 */
@Module
@InstallIn(SingletonComponent::class)
object StrictModeModule {
    @Provides
    @IntoSet
    fun provideStrictModeStartupTask(): StartupTask =
        StartupTask {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy
                    .Builder()
                    .detectAll()
                    .penaltyLog()
                    .build(),
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy
                    .Builder()
                    .detectAll()
                    .penaltyLog()
                    .build(),
            )
        }
}
