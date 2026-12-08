package com.mobile.skwirl.feature.weather.dashboard

import com.mobile.skwirl.core.domain.place.PlaceLibrary
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import java.util.Locale

/** The dashboard's own bindings. `WeatherRepository` and `Clock` come from the data layer through `:app`'s graph. */
@Module
@InstallIn(ViewModelComponent::class)
internal object DashboardModule {
    @Provides
    @PresentationDispatcher
    fun providePresentationDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    fun provideLocaleProvider(): LocaleProvider = LocaleProvider { Locale.getDefault(Locale.Category.FORMAT) }

    @Provides
    fun provideDefaultPlaceProvider(library: PlaceLibrary): DefaultPlaceProvider =
        object : DefaultPlaceProvider {
            override val selections = library.selected

            override suspend fun defaultPlace() = selections.first()
        }
}
