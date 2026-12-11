# ADR-0010 — Navigation 3 shell and adaptive navigation

**Status:** Accepted (W-007). **Date:** 2026-12-07

## Context
SPEC §2.4 and §3 ask for two top-level destinations (Weather, Journey), typed keys, saved state, bottom navigation on
compact phones and a rail on larger widths, edge-to-edge and predictive back. Journey is P1.

## Decision
- **Navigation 3** (`navigation3-runtime`/`-ui` 1.2.2) with `lifecycle-viewmodel-navigation3`. Keys are `@Serializable`
  `NavKey`s in `:app`. Features expose screen composables and never depend on navigation.
- **One back stack per top-level destination** (`SkwirlNavigationState`). The Weather stack always lies under the
  selected one, so back from Journey's root returns to Weather and back from Weather's root is left to the system.
  Switching destinations keeps each stack's screens, saveable state and ViewModels (journey inputs must not be lost by
  looking at the weather). Selecting the current destination again returns to its root.
- **Saved state:** the stacks (`rememberNavBackStack`) and the selection survive rotation and process death. A restored
  selection that the build no longer offers falls back to Weather.
- **Navigation component** (`NavigationSuiteScaffold`), chosen from the window **width** only, as in
  [SCREENS.md §0](../design/SCREENS.md): short bar below 600 dp, collapsed rail from 600 dp, expanded rail from 600 dp at
  large font (`isLargeFont()`, 150%). The M3 default was not used because it shows a bar on short, wide windows
  (landscape phones) and in tabletop posture.
- **Journey is behind `BuildConfig.JOURNEY_ENABLED`**, on by default since 2026-12-10; `-Pskwirl.journey=false` builds
  the Weather-only app. With only one destination there is **no navigation component at all**: a one-item bar offers no choice and takes space.
- **Insets:** the activity is edge to edge. Each screen applies `safeDrawing` itself; the scaffold consumes what its bar
  or rail covers.
- **Predictive back:** `android:enableOnBackInvokedCallback="true"` (the default only from Android 16 for this target).
  `NavDisplay` crossfades with `SkwirlTheme.motion`; reduced motion also drops the predictive-back scale.
- **Window theme:** `Theme.DeviceDefault.DayNight` with the Skwirl `background` colour, so a dark start does not flash
  light. `WindowThemeTest` keeps the XML colours equal to the Compose theme.

## Adding a screen
1. Add a `@Serializable` key in `app/.../navigation/NavKeys.kt` with only identifiers as properties.
2. Add `entry<ThatKey> { FeatureScreen(...) }` to the entry provider in `SkwirlApp.kt`.
3. Open it with `SkwirlNavigationState.navigate(key)`, passed to the feature as a callback. `skwirlEntryProvider` takes no
   arguments today because nothing navigates yet; the first screen that does turns it into a function of the navigation
   state.

A ViewModel obtained inside an entry is scoped to that entry. A key's saved state and ViewModels are identified by its
value, so do not push equal keys onto both destinations' stacks (give shared screens such as search a distinguishing
property).

## Alternatives rejected
- **One shared back stack:** less code, but leaving Journey would pop it and discard its state.
- **Navigation Compose 2.x:** SPEC §3 names Navigation 3.
- **Hiding Journey by not writing it:** the second destination would then be untested when P1 starts.
- **`adaptive-navigation3` list-detail scenes:** no list-detail screen exists yet; add it with the screen that needs it.
- **Instrumented tests for the shell:** the behaviour tests run under Robolectric so that `qualityCheck` runs them. Only
  the Accessibility Test Framework checks need a device (`NavigationAccessibilityTest`).

## Consequences / cost
- A small amount of own navigation state to maintain instead of a single `rememberNavBackStack`.
- Navigation items are inset by 5 dp so the design system focus ring is not clipped. This makes the compact bar about
  10 dp taller than Material's 64 dp, while the scaffold still assumes 64 dp when it consumes the bottom inset; a screen
  using `imePadding` above the bar would get about 10 dp of extra space. A ring drawn inside the control's bounds in
  `:core:designsystem` would remove both.
