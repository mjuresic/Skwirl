package com.mobile.skwirl.feature.weather.location

import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import com.mobile.skwirl.core.domain.location.LocatedName
import com.mobile.skwirl.core.domain.location.LocationProvider
import com.mobile.skwirl.core.domain.location.LocationResult
import com.mobile.skwirl.core.domain.location.ReverseGeocoder
import com.mobile.skwirl.core.domain.location.TimeZoneLookup
import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.core.domain.place.PlaceLibrary
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem
import com.mobile.skwirl.core.domain.place.PlaceWriteFailure
import com.mobile.skwirl.core.domain.place.libraryKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The public centre of Zagreb, coarsened as a provider returns it. Never anyone's real position. */
internal val FixedAt: Instant = Instant.parse("2026-12-08T13:20:00Z")
internal val Fix = LocationResult.Located(Coordinates.of(45.81, 15.98), FixedAt)
internal val ZagrebName = LocatedName("Zagreb", "City of Zagreb", "Croatia", listOf(ZoneId.of("Europe/Zagreb")))

/** Answers when the test says so ([answer]), so that "still locating" can be held as long as needed. */
internal class FakeLocationProvider : LocationProvider {
    var calls = 0
        private set
    var cancellations = 0
        private set
    private var pending = CompletableDeferred<LocationResult>()

    /** Answers every request at once when set. */
    var immediate: LocationResult? = null

    override suspend fun currentLocation(): LocationResult {
        calls++
        immediate?.let { return it }
        pending = CompletableDeferred()
        return try {
            pending.await()
        } catch (cancelled: CancellationException) {
            cancellations++
            throw cancelled
        }
    }

    fun answer(result: LocationResult) {
        pending.complete(result)
    }
}

internal class FakeReverseGeocoder(
    var name: LocatedName? = ZagrebName,
) : ReverseGeocoder {
    val asked = mutableListOf<Coordinates>()

    override suspend fun nameAt(coordinates: Coordinates): LocatedName? {
        asked += coordinates
        return name
    }
}

/** The exact zone of the position; `null` is the offline case. */
internal class FakeTimeZoneLookup(
    var zone: ZoneId? = ZoneId.of("Europe/Zagreb"),
) : TimeZoneLookup {
    val asked = mutableListOf<Coordinates>()

    override suspend fun zoneAt(coordinates: Coordinates): ZoneId? {
        asked += coordinates
        return zone
    }
}

/** The [PlaceLibrary] contract in memory, selection mark included. */
internal class FakePlaceLibrary(
    initial: Place? = null,
) : PlaceLibrary {
    override val problem = MutableStateFlow<PlaceLibraryProblem?>(null)
    override val selected = MutableStateFlow(initial)
    override val saved = MutableStateFlow<List<Place>>(emptyList())
    override val recent = MutableStateFlow<List<Place>>(emptyList())
    var failWrites = false
    private var mark = 0L

    override fun dismissProblem() {
        problem.value = null
    }

    override suspend fun choose(place: Place) {
        mark++
        write()
        selected.value = place
        recent.value = listOf(place) + recent.value.filterNot { it.libraryKey() == place.libraryKey() }
    }

    override fun selectionMark(): Long = mark

    override suspend fun chooseCurrentLocation(
        place: Place,
        mark: Long,
    ): Boolean {
        write()
        if (mark != this.mark) return false
        this.mark++
        selected.value = place
        return true
    }

    private fun write() {
        if (!failWrites) return
        problem.value = PlaceLibraryProblem.WRITE
        throw PlaceWriteFailure()
    }

    override suspend fun clearRecent() {
        recent.value = emptyList()
    }

    override suspend fun setSaved(
        place: Place,
        saved: Boolean,
    ) = Unit

    override suspend fun move(
        place: Place,
        up: Boolean,
    ) = Unit

    override suspend fun restore(
        place: Place,
        index: Int,
    ) = Unit
}

internal class LocationHarness(
    val library: FakePlaceLibrary = FakePlaceLibrary(),
    val provider: FakeLocationProvider = FakeLocationProvider(),
    val geocoder: FakeReverseGeocoder = FakeReverseGeocoder(),
    var deviceZone: ZoneId = ZoneId.of("Europe/Zagreb"),
    val timeZones: FakeTimeZoneLookup = FakeTimeZoneLookup(),
) {
    fun viewModel() =
        CurrentLocationViewModel(
            provider = provider,
            geocoder = geocoder,
            timeZones = timeZones,
            library = library,
            deviceZone = { deviceZone },
            unnamedLabel = { "Current location (${DateTimeFormatter.ofPattern("HH:mm").format(it)})" },
        )
}

/** Stands in for the system permission dialog: counts requests and answers when told to. */
internal class FakePermissionDialog : ActivityResultRegistryOwner {
    var requests = 0
        private set
    var requested: List<String> = emptyList()
        private set
    private var code = 0

    override val activityResultRegistry: ActivityResultRegistry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                requests++
                code = requestCode
                requested = (input as Array<*>).map { it as String }
            }
        }

    /** The contract's parsed answer: permission to granted. */
    fun answer(grants: Map<String, Boolean>) {
        activityResultRegistry.dispatchResult(code, grants)
    }
}
