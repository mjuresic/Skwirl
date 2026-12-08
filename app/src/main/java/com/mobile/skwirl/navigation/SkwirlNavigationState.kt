package com.mobile.skwirl.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator

private val StartDestination = TopLevelDestination.WEATHER

/**
 * One back stack per top-level destination, so switching destinations keeps each one's screens, scroll, inputs and
 * ViewModels. The start destination (Weather) always lies underneath the others: back from Journey returns to Weather,
 * back from Weather's root is left to the system and leaves the app (docs/design/SCREENS.md §0).
 *
 * Create it with [rememberSkwirlNavigationState], which saves it across rotation and process death.
 */
@Stable
class SkwirlNavigationState internal constructor(
    private val selection: MutableState<TopLevelDestination>,
    internal val backStacks: Map<TopLevelDestination, NavBackStack<NavKey>>,
) {
    /** A restored selection that this build no longer offers falls back to the start destination. */
    val selected: TopLevelDestination
        get() = selection.value.takeIf { it in backStacks } ?: StartDestination

    /** Switches destination; selecting the current one again returns to its first screen. */
    fun select(destination: TopLevelDestination) {
        if (destination == selected) {
            val stack = backStacks.getValue(destination)
            while (stack.size > 1) stack.removeAt(stack.lastIndex)
        } else {
            selection.value = destination
        }
    }

    /** Opens a screen on top of the current destination; one already on top is not opened twice (a double tap). */
    fun navigate(key: NavKey) {
        val stack = backStacks.getValue(selected)
        if (stack.lastOrNull() != key) stack.add(key)
    }

    /**
     * Closes [key] if it is the screen on top of the current destination, and does nothing otherwise, so a screen that
     * closes itself twice (a second tap during its exit) never takes another screen with it.
     */
    fun close(key: NavKey) {
        val stack = backStacks.getValue(selected)
        if (stack.size > 1 && stack.last() == key) stack.removeAt(stack.lastIndex)
    }

    fun back() {
        val stack = backStacks.getValue(selected)
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        } else {
            selection.value = StartDestination
        }
    }
}

@Composable
fun rememberSkwirlNavigationState(destinations: List<TopLevelDestination>): SkwirlNavigationState {
    require(StartDestination in destinations) { "$StartDestination must be enabled" }
    val selection = rememberSaveable { mutableStateOf(StartDestination) }
    val backStacks =
        destinations.associateWith { destination ->
            // Keyed by name: the saved-state key must be the same in the next process.
            key(destination.name) { rememberNavBackStack(destination.rootKey) }
        }
    return remember(selection, backStacks) { SkwirlNavigationState(selection, backStacks) }
}

/** The entries to display: the start destination's stack, then the selected one's. */
@Composable
internal fun SkwirlNavigationState.rememberVisibleEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
    // Every stack is decorated, shown or not, so a hidden destination keeps its saved state and ViewModels.
    val entries =
        backStacks.mapValues { (destination, backStack) ->
            key(destination.name) {
                rememberDecoratedNavEntries(
                    backStack = backStack,
                    entryDecorators =
                        listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                    entryProvider = entryProvider,
                )
            }
        }
    val start = entries.getValue(StartDestination)
    return if (selected == StartDestination) start else start + entries.getValue(selected)
}
