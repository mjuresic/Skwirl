package com.mobile.skwirl.feature.weather.dashboard

import android.content.Context
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first

/** The dashboard's own bindings. `WeatherRepository` and `Clock` come from the data layer through `:app`'s graph. */
@Module
@InstallIn(ViewModelComponent::class)
internal object DashboardModule {
    @Provides
    @PresentationDispatcher
    fun providePresentationDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    fun provideLocaleProvider(
        @ApplicationContext context: Context,
    ): LocaleProvider = ConfigurationLocaleProvider(context)

    @Provides
    fun provideDefaultPlaceProvider(library: PlaceLibrary): DefaultPlaceProvider =
        object : DefaultPlaceProvider {
            override val selections = library.selected

            override suspend fun defaultPlace() = selections.first()
        }
}
