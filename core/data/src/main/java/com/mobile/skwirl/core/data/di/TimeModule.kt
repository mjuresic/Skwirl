package com.mobile.skwirl.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/**
 * The application [Clock]. It is UTC on purpose: it answers "what instant is it", and anything shown to the user is
 * projected through the place's own time zone, never the clock's or the device's.
 */
@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    @Provides
    fun provideClock(): Clock = Clock.systemUTC()
}
