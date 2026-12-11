package com.mobile.skwirl.feature.journey.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.core.domain.place.Place
import com.mobile.skwirl.feature.journey.R
import com.mobile.skwirl.feature.journey.searchMessageRes

internal data class PickerActions(
    val query: (String) -> Unit = {},
    val submit: () -> Unit = {},
    val select: (Place) -> Unit = {},
    val dismiss: () -> Unit = {},
)

@Composable
internal fun JourneyPlacePicker(
    state: JourneySearchState,
    fieldLabel: String,
    actions: PickerActions,
) {
    val spacing = SkwirlTheme.spacing
    Dialog(onDismissRequest = actions.dismiss) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = SkwirlTheme.shapes.large) {
            Column(
                modifier = Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(spacing.space4),
                verticalArrangement = Arrangement.spacedBy(spacing.space3),
            ) {
                Text(
                    text = stringResource(R.string.journey_search_title, fieldLabel),
                    modifier = Modifier.semantics { heading() },
                    style = SkwirlTheme.typography.titleLarge,
                )
                PickerQuery(state, actions)
                PickerResults(state.status, actions)
                TextButton(onClick = actions.dismiss, modifier = Modifier.journeyButton()) {
                    Text(stringResource(R.string.journey_cancel))
                }
            }
        }
    }
}

@Composable
private fun PickerQuery(
    state: JourneySearchState,
    actions: PickerActions,
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(state.slot) { requester.requestFocus() }
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = actions.query,
            modifier = Modifier.fillMaxWidth().focusRequester(requester),
            label = { Text(stringResource(R.string.journey_search_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { actions.submit() }),
        )
        if (state.query.isNotEmpty()) {
            TextButton(onClick = {
                actions.query("")
                requester.requestFocus()
            }, modifier = Modifier.journeyButton()) {
                Text(stringResource(R.string.journey_clear_search))
            }
        }
    }
}

@Composable
private fun PickerResults(
    status: SearchStatus,
    actions: PickerActions,
) {
    val statusText =
        when (status) {
            SearchStatus.Idle -> {
                stringResource(R.string.journey_search_hint)
            }

            SearchStatus.Loading -> {
                stringResource(R.string.journey_search_loading)
            }

            is SearchStatus.Failed -> {
                stringResource(status.error.searchMessageRes())
            }

            is SearchStatus.Matches -> {
                if (status.places.isEmpty()) {
                    stringResource(R.string.journey_search_empty)
                } else {
                    stringResource(R.string.journey_search_choose)
                }
            }
        }
    Column(verticalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space2)) {
        Text(
            text = statusText,
            modifier =
                Modifier.semantics {
                    if (status is SearchStatus.Failed ||
                        status is SearchStatus.Matches
                    ) {
                        liveRegion = LiveRegionMode.Polite
                    }
                },
            style = SkwirlTheme.typography.bodyMedium,
        )
        when (status) {
            SearchStatus.Idle, SearchStatus.Loading -> {
                Unit
            }

            is SearchStatus.Failed -> {
                TextButton(onClick = actions.submit, modifier = Modifier.journeyButton()) {
                    Text(stringResource(R.string.journey_retry_search))
                }
            }

            is SearchStatus.Matches -> {
                PickerPlaceMatches(status.places, actions.select)
            }
        }
        Text(stringResource(R.string.journey_search_source), style = SkwirlTheme.typography.bodySmall)
    }
}

@Composable
private fun PickerPlaceMatches(
    results: List<Place>,
    onSelect: (Place) -> Unit,
) {
    val places = results.distinct()
    val labels = places.map { placeLabel(it) }
    val alternatives = alternativeIndices(places, labels)
    places.forEachIndexed { index, place ->
        val label = labels[index]
        val matching = alternatives.getValue(label)
        val display =
            if (matching.size > 1) {
                stringResource(R.string.journey_place_alternative, label, matching.indexOf(index) + 1)
            } else {
                label
            }
        OutlinedButton(
            shape = JourneyButtonShape,
            onClick = { onSelect(place) },
            modifier = Modifier.fillMaxWidth().journeyButton(),
        ) {
            Text(display)
        }
    }
}

@Composable
internal fun placeLabel(place: Place): String {
    val details = listOfNotNull(place.region, place.country).filter { it.isNotBlank() && it != place.name }.distinct()
    return if (details.isEmpty()) place.name else stringResource(R.string.journey_place_details, place.name, details.joinToString())
}

private fun alternativeIndices(
    places: List<Place>,
    labels: List<String>,
): Map<String, List<Int>> =
    places.indices
        .sortedWith(
            compareBy(
                { places[it].coordinates.latitude },
                { places[it].coordinates.longitude },
                { places[it].timeZone.id },
            ),
        ).groupBy(labels::get)
