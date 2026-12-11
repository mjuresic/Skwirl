package com.mobile.skwirl.feature.weather.search

import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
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
    fun provideRecentSearches(library: PlaceLibrary): RecentSearches =
        object : RecentSearches {
            override val problem = library.problem

            override fun dismissProblem() = library.dismissProblem()

            override val savedPlaces = library.saved
            override val selectedPlace = library.selected
            override val recentPlaces = library.recent

            override suspend fun record(place: Place) = library.choose(place)

            override suspend fun clear() = library.clearRecent()
        }
}
