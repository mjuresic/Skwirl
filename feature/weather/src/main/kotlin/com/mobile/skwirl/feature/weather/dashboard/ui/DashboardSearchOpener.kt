package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester

/**
 * Opens search and remembers that it did, across leaving composition (search replaces this screen) and process death,
 * so that on the way back keyboard focus returns to an opener: the place selector, or the welcome block's button.
 * Each opener asks for the focus itself once it is attached ([rememberReturnFocus]), so the request never targets a
 * control that is not on screen, e.g. while a restored dashboard is still looking up its place. In touch mode nothing
 * takes focus and the request does nothing.
 *
 * The app bar's "More options" uses its own instance the same way for Settings.
 */
@Stable
internal class SearchOpener(
    val open: () -> Unit,
    private val returning: MutableState<Boolean>,
) {
    /** True once after search closes; the opener that sees it takes the focus. */
    fun consumeReturn(): Boolean = returning.value.also { returning.value = false }
}

@Composable
internal fun rememberSearchOpener(onSearch: () -> Unit): SearchOpener {
    val returning = rememberSaveable { mutableStateOf(false) }
    val currentOnSearch by rememberUpdatedState(onSearch)
    return remember(returning) {
        SearchOpener(
            open = {
                returning.value = true
                currentOnSearch()
            },
            returning = returning,
        )
    }
}

/** The focus target of one opener: it takes keyboard focus back when it is the first opener shown after search. */
@Composable
internal fun rememberReturnFocus(opener: SearchOpener): FocusRequester {
    val focus = remember { FocusRequester() }
    // Launched after this composition is applied, so the opener's node is attached when focus is requested.
    LaunchedEffect(opener) {
        if (opener.consumeReturn()) focus.requestFocus()
    }
    return focus
}
