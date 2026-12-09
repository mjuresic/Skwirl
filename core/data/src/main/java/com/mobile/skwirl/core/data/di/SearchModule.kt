package com.mobile.skwirl.core.data.di

import com.mobile.skwirl.core.data.search.OpenMeteoPlaceSearchRepository
import com.mobile.skwirl.core.domain.place.PlaceSearchRepository
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.OkHttpClient
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SearchModule {
    @Provides
    @Singleton
    fun providePlaceSearchRepository(
        clock: Clock,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        @OpenMeteoHttp httpClient: Lazy<OkHttpClient>,
    ): PlaceSearchRepository = OpenMeteoPlaceSearchRepository.create(clock, ioDispatcher, httpClient::get)
}
