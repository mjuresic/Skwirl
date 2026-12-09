package com.mobile.skwirl.benchmark

import androidx.activity.ComponentActivity

/** Compile-time counterpart for build types that exclude the benchmark implementation and assets. */
internal object BenchmarkHooks {
    @Suppress("FunctionOnlyReturningConstant", "UNUSED_PARAMETER")
    fun startFixtureSetup(activity: ComponentActivity): Boolean = false
}
