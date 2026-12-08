package com.mobile.skwirl.core.data.di

import android.content.Context
import com.mobile.skwirl.core.data.network.ConnectivityNetworkMonitor
import com.mobile.skwirl.core.domain.network.NetworkMonitor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import javax.inject.Singleton

/** Event-driven connectivity monitor; separate module so instrumented tests can replace it cleanly. */
@Module
@InstallIn(SingletonComponent::class)
object ConnectivityModule {
    @Provides
    @Singleton
    fun provideNetworkMonitor(
        @ApplicationContext context: Context,
        @ApplicationScope applicationScope: CoroutineScope,
    ): NetworkMonitor = ConnectivityNetworkMonitor(context, applicationScope)
}
