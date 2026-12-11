package com.mobile.skwirl.feature.weather.location

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.mobile.skwirl.core.domain.place.Place

// A weather place needs a town, not a street: approximate location only.
private val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)

/** The state of "Use my location" and what its controls do. */
@Immutable
internal data class CurrentLocationControls(
    val state: CurrentLocationState,
    /** "Use my location" and Retry. */
    val onUse: () -> Unit,
    val onContinue: () -> Unit,
    /** Cancel while locating, and "Not now" on the rationale. */
    val onCancel: () -> Unit,
    val onOpenAppSettings: () -> Unit,
    val onOpenLocationSettings: () -> Unit,
    /** Grows each time the system permission dialog closes, so that focus can be put back. */
    val permissionAnswers: Int = 0,
)

/**
 * Connects [viewModel] to the system: the permission dialog (approximate location only), the
 * settings screens, and the screen's lifetime. Leaving the screen stops a running request; a configuration change does
 * not.
 *
 * @param onChoose the device's position was selected; a search screen closes itself here.
 */
@Composable
internal fun rememberCurrentLocation(
    viewModel: CurrentLocationViewModel,
    onChoose: (Place) -> Unit = {},
): CurrentLocationControls {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var permissionAnswers by remember { mutableIntStateOf(0) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
            permissionAnswers++
            // An interrupted dialog answers nothing: not a denial.
            if (answers.isEmpty()) {
                viewModel.cancel()
            } else {
                viewModel.onPermissionResult(context.mayLocate(), activity.shouldExplainLocation())
            }
        }
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume(granted = { context.mayLocate() }, locationEnabled = { context.isLocationOn() })
        onPauseOrDispose {}
    }
    DisposableEffect(viewModel) {
        onDispose { if (activity?.isChangingConfigurations != true) viewModel.cancel() }
    }
    val currentOnChosen by rememberUpdatedState(onChoose)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.chosen.collect { currentOnChosen(it) }
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, context, activity, launcher) {
            CurrentLocationControls(
                state = CurrentLocationState.IDLE,
                onUse = {
                    if (viewModel.start(context.mayLocate(), activity.shouldExplainLocation())) {
                        launcher.launch(LOCATION_PERMISSIONS)
                    }
                },
                onContinue = { if (viewModel.acceptRationale()) launcher.launch(LOCATION_PERMISSIONS) },
                onCancel = viewModel::cancel,
                onOpenAppSettings = {
                    context.open(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                },
                onOpenLocationSettings = { context.open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
            )
        }
    return actions.copy(state = state, permissionAnswers = permissionAnswers)
}

private fun Context.mayLocate(): Boolean = LOCATION_PERMISSIONS.any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

private fun Activity?.shouldExplainLocation(): Boolean =
    this != null && LOCATION_PERMISSIONS.any { shouldShowRequestPermissionRationale(it) }

private fun Context.isLocationOn(): Boolean = getSystemService(LocationManager::class.java)?.isLocationEnabled == true

private fun Context.open(settings: Intent) {
    try {
        startActivity(settings)
    } catch (_: ActivityNotFoundException) {
        // A device without that settings screen: the message already says what to change, and search still works.
    }
}
