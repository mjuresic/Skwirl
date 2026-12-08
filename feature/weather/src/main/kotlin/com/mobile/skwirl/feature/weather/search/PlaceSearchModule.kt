package com.mobile.skwirl.feature.weather.search

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.Locale
import javax.inject.Singleton

/**
 * Search-specific bindings. `PlaceSearchRepository` comes from `:core:data` through `:app`'s graph, and
 * `@PresentationDispatcher` is shared from `dashboard`.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object PlaceSearchModule {
    @Provides
    fun provideSearchLanguageProvider(): SearchLanguageProvider =
        SearchLanguageProvider { Locale.getDefault(Locale.Category.DISPLAY).language.takeIf { it.isNotBlank() } }

    @Provides
    @Singleton
    fun provideRecentSearches(inMemory: InMemoryRecentSearches): RecentSearches = inMemory
}
