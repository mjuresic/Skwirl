package com.mobile.skwirl

import android.app.Application
import com.mobile.skwirl.startup.StartupTask
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/** Hilt composition root. */
@HiltAndroidApp
class SkwirlApplication : Application() {
    @Inject
    lateinit var startupTasks: Set<@JvmSuppressWildcards StartupTask>

    override fun onCreate() {
        super.onCreate()
        startupTasks.forEach(StartupTask::run)
    }
}
