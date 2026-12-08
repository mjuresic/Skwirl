package com.mobile.skwirl.feature.weather

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mobile.skwirl.core.domain.place.PlaceLibraryProblem

@Composable
internal fun LibraryProblemDialog(
    problem: PlaceLibraryProblem?,
    dismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (problem == null) return
    val read = problem == PlaceLibraryProblem.READ
    AlertDialog(
        modifier = modifier,
        onDismissRequest = dismiss,
        title = { Text(stringResource(if (read) R.string.places_read_failure else R.string.places_write_failure)) },
        confirmButton = {
            TextButton(onClick = dismiss) {
                Text(stringResource(if (read) R.string.weather_action_retry else android.R.string.ok))
            }
        },
    )
}
