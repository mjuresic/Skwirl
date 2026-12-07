package com.mobile.skwirl.startup

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

/** Work run once, on the main thread, from `SkwirlApplication.onCreate`. Contribute one with `@IntoSet`. */
fun interface StartupTask {
    fun run()
}

/** Declares the set so that a build with no contributions, such as release, still has a binding. */
@Module
@InstallIn(SingletonComponent::class)
interface StartupModule {
    @Multibinds
    fun startupTasks(): Set<StartupTask>
}
