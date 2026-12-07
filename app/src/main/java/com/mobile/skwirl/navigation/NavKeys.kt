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
