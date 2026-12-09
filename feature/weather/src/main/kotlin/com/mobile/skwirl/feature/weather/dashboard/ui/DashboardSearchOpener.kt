package com.mobile.skwirl.feature.weather.dashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.flow.first

/**
 * Opens search and remembers that it did, across leaving composition (search replaces this screen) and process death,
 * so that on the way back keyboard focus returns to an opener: the place selector, or the welcome block's button.
 * Each opener asks for the focus itself once it is attached ([rememberReturnFocus]), so the request never targets a
 * control that is not on screen, e.g. while a restored dashboard is still looking up its place. In touch mode nothing
 * takes focus and the request does nothing.
 *
 * The place selector and the app bar's "More options" also use this for Saved places, which overlays the dashboard.
 */
@Stable
internal class SearchOpener(
    private val action: () -> Unit,
    private val returning: MutableState<Boolean>,
    private val sheetReturning: MutableState<Boolean>,
    private val returnBlocked: State<Boolean>,
) {
    val canReturn: Boolean get() = !returnBlocked.value
    val isReturning: Boolean get() = returning.value || sheetReturning.value
    val open: () -> Unit = {
        returning.value = true
        action()
    }

    fun openSheet(action: () -> Unit) {
        sheetReturning.value = true
        action()
    }

    /** True once after the destination closes; the opener that sees it takes the focus. */
    fun consumeReturn(): Boolean =
        isReturning.also {
            returning.value = false
            sheetReturning.value = false
        }
}

@Composable
internal fun rememberSearchOpener(
    onSearch: () -> Unit,
    returnBlocked: Boolean = false,
): SearchOpener {
    val returning = rememberSaveable { mutableStateOf(false) }
    // A sheet opened from overflow only returns focus on this dashboard visit. Search launched from the sheet
    // can remove the dashboard from composition, so the sheet's pending focus must not be restored on navigation back.
    val sheetReturning = remember { mutableStateOf(false) }
    val currentOnSearch by rememberUpdatedState(onSearch)
    val blocked = rememberUpdatedState(returnBlocked)
    return remember(returning) {
        SearchOpener(
            action = { currentOnSearch() },
            returning = returning,
            sheetReturning = sheetReturning,
            returnBlocked = blocked,
        )
    }
}

/** The visible opener takes keyboard focus back once the destination has closed. */
@Composable
internal fun rememberReturnFocus(opener: SearchOpener): FocusRequester {
    val focus = remember { FocusRequester() }
    val window = LocalWindowInfo.current
    // The modal has its own window. Wait for the dashboard's window before trying to take keyboard focus.
    LaunchedEffect(opener, opener.canReturn) {
        if (opener.canReturn && opener.isReturning) {
            snapshotFlow { window.isWindowFocused }.first { it }
            if (opener.canReturn && opener.consumeReturn()) focus.requestFocus()
        }
    }
    return focus
}
