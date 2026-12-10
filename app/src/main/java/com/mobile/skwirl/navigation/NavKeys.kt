package com.mobile.skwirl.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// Typed navigation keys (ADR-0010). Back stacks are saved by serializing these, so every key must be @Serializable and
// carry only small identifiers, never loaded data. A key must not be pushed onto both destinations' stacks as an equal
// value: its saved state and ViewModels are identified by it.

/** Weather home, the start destination. */
@Serializable
data object WeatherKey : NavKey

/** Journey, a placeholder until P1. */
@Serializable
data object JourneyKey : NavKey

/**
 * City search, opened from Weather's place selector or welcome block; only the Weather stack holds it. Full screen on
 * every width until the expanded list pane exists (SCREENS.md §2; W-012 adds the list-detail scene).
 */
@Serializable
data object PlaceSearchKey : NavKey

/** Settings, about and data sources, opened from Weather's app bar; only the Weather stack holds it. */
@Serializable
data object SettingsKey : NavKey

/**
 * The same Settings, opened from Journey's header (V-013); only the Journey stack holds it. A key of its own, because
 * one key on both stacks would share its saved state and ViewModel.
 */
@Serializable
data object JourneySettingsKey : NavKey
