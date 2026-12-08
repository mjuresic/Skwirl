package com.mobile.skwirl.feature.weather.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.skwirl.core.domain.location.LocationProvider
import com.mobile.skwirl.core.domain.location.LocationResult
import com.mobile.skwirl.core.domain.location.ReverseGeocoder
import com.mobile.skwirl.core.domain.location.TimeZoneLookup
import com.mobile.skwirl.core.domain.location.fallbackTimeZone
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What "Use my location" is doing (SCREENS.md §2). Every state leaves search usable. */
enum class CurrentLocationState {
    IDLE,

    /** Why location is wanted, shown before asking again. */
    RATIONALE,
    LOCATING,

    /** Not allowed this time; the system can still ask. */
    DENIED,

    /** Not allowed, and only the app settings can change that. */
    PERMANENTLY_DENIED,

    /** Location is off for the whole device. */
    DISABLED,
    TIMED_OUT,
    UNAVAILABLE,
}

/**
 * State holder of "Use my location". The screen owns the permission dialog and tells this class what the system says;
 * the dialog is only ever shown in answer to a tap ([start] or [acceptRationale] returning true), never from a state,
 * so a denial cannot loop.
 *
 * A fix becomes the selected place through [PlaceLibrary.chooseCurrentLocation], which drops it when the user chose
 * another place meanwhile. Nothing about the position is logged.
 */
@HiltViewModel
class CurrentLocationViewModel
    @Inject
    constructor(
        private val provider: LocationProvider,
        private val geocoder: ReverseGeocoder,
        private val timeZones: TimeZoneLookup,
        private val library: PlaceLibrary,
        private val deviceZone: DeviceZoneProvider,
        private val unnamedLabel: UnnamedLocationLabel,
    ) : ViewModel() {
        private val current = MutableStateFlow(CurrentLocationState.IDLE)
        val state: StateFlow<CurrentLocationState> = current.asStateFlow()

        private val chosenPlaces = Channel<Place>(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        /** The place just selected from the device's position, for a screen that closes on a choice. */
        val chosen: Flow<Place> = chosenPlaces.receiveAsFlow()

        private var job: Job? = null

        /** The library's selection mark when the user asked, kept across the permission dialog. */
        private var askedAt: Long? = null

        /**
         * The user asked for their location.
         *
         * @param granted approximate or precise location is already allowed.
         * @param showRationale the system says the reason should be explained first.
         * @return true when the screen should now show the system permission dialog.
         */
        fun start(
            granted: Boolean,
            showRationale: Boolean,
        ): Boolean {
            if (current.value == CurrentLocationState.LOCATING) return false
            askedAt = library.selectionMark()
            when {
                granted -> locate()
                showRationale -> current.value = CurrentLocationState.RATIONALE
                else -> current.value = CurrentLocationState.IDLE
            }
            return !granted && !showRationale
        }

        /** "Continue" on the rationale. @return true when the screen should now show the permission dialog. */
        fun acceptRationale(): Boolean {
            if (current.value != CurrentLocationState.RATIONALE) return false
            current.value = CurrentLocationState.IDLE
            return true
        }

        /** The answer of the permission dialog. */
        fun onPermissionResult(
            granted: Boolean,
            showRationale: Boolean,
        ) {
            when {
                granted -> locate()
                showRationale -> current.value = CurrentLocationState.DENIED
                else -> current.value = CurrentLocationState.PERMANENTLY_DENIED
            }
        }

        /**
         * Back on screen: drops a message the user has meanwhile fixed in the system settings. Never asks again. The
         * system is only queried for a message that a setting could have fixed.
         */
        fun onResume(
            granted: () -> Boolean,
            locationEnabled: () -> Boolean,
        ) {
            val fixed =
                when (current.value) {
                    CurrentLocationState.DENIED, CurrentLocationState.PERMANENTLY_DENIED -> granted()
                    CurrentLocationState.DISABLED -> locationEnabled()
                    else -> false
                }
            if (fixed) current.value = CurrentLocationState.IDLE
        }

        /** The user moved on (Cancel, typing, picking a place, leaving): stop waiting and clear any message. */
        fun cancel() {
            job?.cancel()
            job = null
            askedAt = null
            // A success nobody has seen yet must not close the next search opened with this state holder.
            chosenPlaces.tryReceive()
            current.value = CurrentLocationState.IDLE
        }

        private fun locate() {
            // Taken now only if the process was recreated while the permission dialog was open.
            val mark = askedAt ?: library.selectionMark()
            job?.cancel()
            current.value = CurrentLocationState.LOCATING
            job =
                viewModelScope.launch {
                    current.value =
                        when (val result = provider.currentLocation()) {
                            is LocationResult.Located -> {
                                select(result, mark)
                            }

                            LocationResult.PermissionDenied -> {
                                CurrentLocationState.DENIED
                            }

                            LocationResult.PermanentlyDenied -> {
                                CurrentLocationState.PERMANENTLY_DENIED
                            }

                            LocationResult.Disabled -> {
                                CurrentLocationState.DISABLED
                            }

                            LocationResult.Timeout -> {
                                CurrentLocationState.TIMED_OUT
                            }

                            LocationResult.Unavailable -> {
                                CurrentLocationState.UNAVAILABLE
                            }
                        }
                }
        }

        /** @return what to show afterwards. */
        private suspend fun select(
            fix: LocationResult.Located,
            mark: Long,
        ): CurrentLocationState {
            // Asked together: neither waits for the other.
            val (name, exactZone) =
                coroutineScope {
                    val name = async { geocoder.nameAt(fix.coordinates) }
                    val zone = async { timeZones.zoneAt(fix.coordinates) }
                    name.await() to zone.await()
                }
            // Without a zone that can be trusted the hours and days would be wrong, so nothing is shown.
            val zone =
                exactZone
                    ?: fallbackTimeZone(deviceZone.zone(), name?.countryZones.orEmpty(), fix.fixedAt)
                    ?: return CurrentLocationState.UNAVAILABLE
            val place =
                Place(
                    // Without a town name the label carries the time of the fix: this place is saved and restored, and
                    // must not read as "where you are" later.
                    name = name?.name ?: unnamedLabel.label(fix.fixedAt.atZone(zone)),
                    timeZone = zone,
                    coordinates = fix.coordinates,
                    region = name?.region,
                    country = name?.country,
                )
            try {
                if (library.chooseCurrentLocation(place, mark)) chosenPlaces.trySend(place)
            } catch (_: PlaceWriteFailure) {
                // The library reports the failed write; the previous selection stays.
            }
            return CurrentLocationState.IDLE
        }
    }
