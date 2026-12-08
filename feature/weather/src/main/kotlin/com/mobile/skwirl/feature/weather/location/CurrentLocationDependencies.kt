package com.mobile.skwirl.feature.weather.location

import android.content.Context
import com.mobile.skwirl.feature.weather.R
import com.mobile.skwirl.feature.weather.dashboard.LocaleProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle

/** The device's current time zone, read each time. */
fun interface DeviceZoneProvider {
    fun zone(): ZoneId
}

/** The name of a device position no town name was found for, e.g. "Current location (8 Dec, 14:20)". */
fun interface UnnamedLocationLabel {
    fun label(fixedAt: ZonedDateTime): String
}

@Module
@InstallIn(ViewModelComponent::class)
internal object CurrentLocationModule {
    @Provides
    fun provideDeviceZoneProvider(): DeviceZoneProvider = DeviceZoneProvider { ZoneId.systemDefault() }

    @Provides
    fun provideUnnamedLocationLabel(
        @ApplicationContext context: Context,
        locales: LocaleProvider,
    ): UnnamedLocationLabel =
        UnnamedLocationLabel { fixedAt ->
            val locale = locales.locale()
            val decimals = DecimalStyle.of(locale)
            val date = DateTimeFormatter.ofPattern("d MMM", locale).withDecimalStyle(decimals).format(fixedAt)
            val time =
                DateTimeFormatter
                    .ofLocalizedTime(FormatStyle.SHORT)
                    .withLocale(locale)
                    .withDecimalStyle(decimals)
                    .format(fixedAt)
            context.getString(R.string.location_unnamed, date, time)
        }
}
