package com.mobile.skwirl.core.data.di

import javax.inject.Qualifier

/** [kotlinx.coroutines.Dispatchers.IO]: blocking network, disk and database calls. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** [kotlinx.coroutines.Dispatchers.Default]: CPU-bound work such as mapping large payloads. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

/** A process-lifetime [kotlinx.coroutines.CoroutineScope] for work that must outlive the screen that started it. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/**
 * The shared [okhttp3.OkHttpClient] for Open-Meteo hosts only: its debug log includes the URL path, which other
 * providers may fill with user data.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class OpenMeteoHttp

/** Optional `Boolean`: an app binds `true` in debug builds to log method, path, status and duration. Default `false`. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class HttpDebugLogging
