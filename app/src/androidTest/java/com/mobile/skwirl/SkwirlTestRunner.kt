package com.mobile.skwirl

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import com.mobile.skwirl.splash.LaunchIntroSwitch
import dagger.hilt.android.testing.HiltTestApplication

/**
 * Replaces `SkwirlApplication` with [HiltTestApplication] so tests can build and override the Hilt graph, and turns
 * the launch intro off so it never covers the screen under test.
 */
class SkwirlTestRunner : AndroidJUnitRunner() {
    override fun onCreate(arguments: Bundle?) {
        LaunchIntroSwitch.enabled = false
        super.onCreate(arguments)
    }

    override fun newApplication(
        cl: ClassLoader?,
        className: String?,
        context: Context?,
    ): Application = super.newApplication(cl, HiltTestApplication::class.java.name, context)
}
