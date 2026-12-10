# Weather home motion (D-004, input for W-009)

Tokens: [TOKENS.md](TOKENS.md) §8 and `SkwirlTheme.motion`. Layout and states: [SCREENS.md](SCREENS.md) §1.
**Status:** proposal, 2026-12-08. Nothing here has been built, measured or seen on a device. Frame and size budgets are
targets.

## 0. Identity: "weather arrives, then holds still"

> **Lead decision 2026-12-08 (final, after design review):** the v2 hero **atmosphere** (VISUAL_DIRECTION §3.2) replaces the
> separate 112 dp sky window. In P0 the atmosphere is static except for (1) a `motionStandard` crossfade on place/condition
> change and (2) one **glow settle**: where a glow exists, the radial glow drifts from 0.92 w to its resting centre 0.85 w
> and fades from 0 to its token alpha over `motionSettle` (4000 ms, once per arrival, instant with reduced motion). The glow
> stays inside the verified colour set (contrast.py samples glow→stop segments), so hero text stays legible throughout. No
> clouds, particles, sun disc, hills or separate box in P0 — §1 below is **deferred to X-004 (P2)**. Where §2 or §4 conflict
> with VISUAL_DIRECTION §4.1/§6.1 (no skeleton on the atmosphere; hourly is a non-lazy `Row` in `horizontalScroll` so one
> `drawBehind` curve spans all columns), VISUAL_DIRECTION wins.

Motion plays once to show what changed, comes to rest and stops. The signature is a small **sky window** in the hero,
where the sun or moon climbs to its place and the weather settles over two hills. Everything else is short and
directional.

Rules for every item below:

- Values never count up, interpolate or pass through numbers the forecast does not contain.
- Nothing loops except functional progress indicators. Nothing flashes or blinks.
- Text stays on solid surfaces. Nothing animated sits behind text, except the brief V-001 weather scene (§11).
- Content, focus and TalkBack nodes are available from the first frame; motion never gates input.
- No motion carries information that is not also written.

### Needs a lead decision before W-009 uses it

| # | Change | Conflicts with | Why it is still acceptable |
|---|---|---|---|
| M-1 | Gradient sky window above the hero text, no text on it | TOKENS §1 (solid surfaces, no gradients behind data), §7 (only banner and tiles get containers), SPEC §2.4 | Behind no data; decorative; removable in one call site |
| M-2 | New token `motionSettle` = 4000 ms, linear, runs once | TOKENS §8 table | Finite, ends under 5 s (WCAG 2.2.2), so "no looping decorative motion" still holds |
| M-3 | The sky window is the "weather-mood background" of X-004 (P2) pulled into P0 | PLAN tiering | Native Canvas, no dependency |

If M-1 is rejected, drop §1; §2–§8 do not depend on it.

## 1. Sky window — deferred to X-004 (P2); superseded in P0 by the lead decision above

**Purpose:** identity and an at-a-glance mood. Condition, local time, sunrise and sunset remain text.

**Placement:** full content width × 112 dp, `large` shape (16 dp), between the banner slot and "Local time". Hidden at
`largeFont`, when the window is under 600 dp high, when condition is null or `UNKNOWN` (never imply clear), and when
beyond coverage.

**Layers, back to front:** vertical two-stop gradient → stars (night, clear/partly) → sun or moon → clouds →
particles → two hill silhouettes (the fixed Skwirl horizon, drawn from `primary` and `secondary`).

**Day or night:** `sunrise <= heroValidTime < sunset` from that day's `DailyForecast`. No domain change. If either is
null or `sunset <= sunrise`, use the day palette and draw no sun or moon.

**Sun/moon position (the distinct part):** x follows the fraction of daylight elapsed
(`(valid − sunrise) / (sunset − sunrise)`), y follows a shallow arc. At night the moon sits at a fixed point (no moon
phase data; draw a plain crescent).

| Scene | `WeatherCategory` | Content | Motion during settle |
|---|---|---|---|
| Clear | `CLEAR` | Sun or moon; 12 stars at night | Disc rises from the horizon along the arc |
| Partly cloudy | `PARTLY_CLOUDY` | Disc + 2 clouds | Disc rises; clouds drift in 24 dp |
| Cloudy | `OVERCAST` | 4 clouds, two depths, no disc | Parallax drift: far 8 dp, near 20 dp |
| Fog | `FOG` | 3 horizontal rounded bands over hills | Bands slide 16 dp in alternate directions |
| Rain | `DRIZZLE`, `FREEZING_DRIZZLE`, `RAIN`, `FREEZING_RAIN`, `RAIN_SHOWERS` | Clouds + streaks | Streaks fall, decelerate, hang |
| Snow | `SNOW`, `SNOW_SHOWERS` | Clouds + dots, 2–4 dp | Slow fall with 4 dp sine sway |
| Thunderstorm | `THUNDERSTORM` | Dark clouds, streaks, one bolt | Rain as above; bolt fades in **once** (`motionEnter`), no screen brightening |

Particle count by `PrecipitationIntensity`: light 24, moderate or unknown 40, heavy 60. Rain streaks lean
`min(windSpeed / 60 km/h, 1) × 20°` (0° when missing; direction is decorative because there is no wind direction data).
Freezing precipitation uses the rain scene: the text carries "freezing", the art does not.

**Decorative colours (new; no contrast target because no text or control sits on them)**

| Scene | Day top → bottom | Night top → bottom |
|---|---|---|
| Clear | `#BFDCF5` → `#FFE6CC` | `#0E1A33` → `#2A3550` |
| Partly cloudy | `#C4DBEF` → `#F6E6D6` | `#131E36` → `#303A52` |
| Cloudy | `#C9D1DE` → `#E6E9EF` | `#1C2433` → `#333B4B` |
| Fog | `#D8DBE2` → `#ECEEF3` | `#262C38` → `#424A59` |
| Rain | `#A9B9CE` → `#D6DDE8` | `#121A28` → `#2B3547` |
| Snow | `#C6D3E6` → `#F2F4F8` | `#1E2A42` → `#46536C` |
| Thunderstorm | `#8C93AB` → `#C3C5D4` | `#11121F` → `#2C2A40` |

Dark theme: `lerp` day colours 45% toward `surface`; night colours unchanged. Sun `#FFB779`, moon and stars `#E2E5EC`,
clouds white (day) or `#424A59` (night), streaks `tertiary`, snow white (with an `outlineVariant` edge on pale skies).

**Timing:** `motionSettle`, progress `p` 0→1 over 4000 ms. 0–600 ms entrance (the `motionEnter` curve applied to this segment),
600–3200 ms full speed, 3200–4000 ms decelerate to rest.

**Trigger:** first content for a new key `(place, scene, isDay)`, and a successful user-initiated refresh. Not on
scroll-back, rotation, process recreation or timer-driven updates (keep the played key in `rememberSaveable`).

**Compose:** one `Spacer` with `Modifier.drawWithCache { onDrawBehind { … } }`; one `Animatable(0f)` started from a
`LaunchedEffect(key)` with `tween(4000, easing = LinearEasing)`. Read `progress.value` **only inside the draw lambda**.
Make the frame a pure function `skyFrame(scene, p, seed)`: particle position =
`seedPosition − velocity × (travel(1) − travel(p))`, so `p = 1` is the seeded rest layout. That one frame is also the
reduced-motion image, the preview and the screenshot fixture.

**Budget (targets, not measured):** 0 recompositions per frame; no allocation in `onDrawBehind` (brush, paths and
particle arrays built in `drawWithCache` or `remember`); ≤ 60 particles, ≤ 10 paths; no blur, `RenderEffect`, offscreen
layer or AGSL; **no frames requested after `p = 1`**.

**Visibility:** if the window leaves the viewport or the lifecycle drops below `STARTED`, `snapTo(1f)` and do not
resume. The dashboard placeholder uses `verticalScroll`, which keeps offscreen content composed: use a `LazyColumn`
item or a visibility modifier (check the current API name before use).

**Reduced motion:** draw `p = 1` immediately. Do not start the coroutine.

**Semantics:** `clearAndSetSemantics {}`, not focusable, not clickable.

## 2. Loading skeleton → content (no skeleton block on the atmosphere — VISUAL_DIRECTION §4.1)

| | |
|---|---|
| Purpose | Replace placeholders without a jump |
| Trigger | First data for a place that had none. Cached data renders directly, with no skeleton |
| Spec | Skeleton out `motionFast`, content in `motionStandard` (fade). Then three groups (hero; hourly; days and details) rise 12 dp, `motionEnter`, 50 ms apart: 400 ms total |
| Compose | `AnimatedContent(state, contentKey = { phase to placeId })` so refreshes do not replay; rise via `Modifier.graphicsLayer { translationY = … }` from one `Animatable` |
| Budget | Layer-only movement; no layout animation. Skeleton blocks match final sizes, including the 112 dp sky window |
| Reduced | Instant swap. Skeleton is static in both modes (no shimmer) |

Changing place uses the same crossfade without the rise. Error and empty states fade in with `motionStandard`.

## 3. Hero temperature

| | |
|---|---|
| Purpose | Land the one dominant number; show that it changed |
| Entrance | Part of the hero group in §2 (12 dp rise + fade). **No count-up** |
| Change | New value after refresh: old leaves and new arrives vertically, 16 dp; warmer moves up, cooler moves down. `motionStandard`. Unchanged value: no motion |
| Compose | `AnimatedContent(targetState = roundedTemperature)`, `slideInVertically + fadeIn togetherWith slideOutVertically + fadeOut`, `SizeTransform(clip = false)` (reduced motion: `sizeTransform = null`); tabular figures keep width stable |
| Semantics | Put the hero's merged description on the parent (`clearAndSetSemantics`) built from the target state, so the outgoing text is never read |
| Reduced | Instant replacement |

Missing value ("—") appears without direction.

## 4. Hourly strip and list (layout per VISUAL_DIRECTION §6.1: non-lazy Row + horizontalScroll; timings below still apply)

| | |
|---|---|
| Purpose | Say "this scrolls sideways" without a hint bubble |
| Affordance | Static: the clipped next column (SCREENS) and a `surfaceContainerHigh` pill behind "Now" |
| Entrance | The strip arrives from 24 dp to the right and settles, once, `motionEnter`. No bounce, no repeat |
| Scroll | `LazyRow` with `rememberSnapFlingBehavior(state, SnapPosition.Start)` so the first column is whole. No edge fade (it would dim text) |
| Strip ↔ list | `AnimatedContent`, fade + `SizeTransform` (reduced motion: `sizeTransform = null`), `motionStandard`; toggle keeps focus; no scroll jump above the heading |
| Budget | Entrance via `graphicsLayer { translationX }`; stable item keys (hour instant) |
| Reduced | No entrance; instant swap. User-driven fling stays platform default; programmatic scroll uses `scrollToItem` |

## 5. Pull to refresh

| | |
|---|---|
| Purpose | A tactile, on-brand pull that hands over to the standard progress state |
| Pull | **Acorn indicator**: tilts from −25° to 0° and drops into place as `distanceFraction` goes 0→1. At 1 the cap seats 2 dp (`motionFast`) with one `HapticFeedbackType.GestureThresholdActivate` |
| Release | Acorn retracts (`motionExit`). Only the linear progress under the app bar + "Refreshing…" remains (SCREENS §1.4): never two indicators |
| Success | Provenance line crossfades (`motionStandard`), hero change per §3, sky settle replays, "Forecast updated" announced once |
| Failure | Error banner per §6. No shake |
| Compose | `PullToRefreshBox(isRefreshing, onRefresh, indicator = { AcornIndicator(state) })`; rotate and translate in `graphicsLayer` reading `state.distanceFraction` |
| Budget | One original vector (record in ICONS.md); no recomposition while dragging |
| Reduced | Acorn follows the finger without tilt or seat animation; haptic stays (system haptic settings apply) |

The Refresh button does the same thing without a gesture and has no extra animation beyond the M3 press state.

## 6. Stale, offline and failure banner

| | |
|---|---|
| Purpose | Make a status change noticeable without moving the reader |
| Enter / exit | `expandVertically + fadeIn` / `shrinkVertically + fadeOut`, `motionStandard` |
| Type change | Offline ↔ failed ↔ stale: `AnimatedContent` keyed on **banner type only**, fade `motionStandard`. Age ticks never animate |
| Compose | `AnimatedVisibility` holding the last non-null banner during exit; `StatusBanner` unchanged |
| Scroll | If the user is scrolled below the slot, keep the visible content anchored |
| Semantics | Title stays the only polite live region; keying by type avoids repeat announcements. If focus was in a leaving banner, move it to the hero |
| Reduced | Appears and disappears instantly |

## 7. Daily range-bar reveal

| | |
|---|---|
| Purpose | Let the eye compare the week: each range grows from its low towards its high |
| Trigger | First time the section is visible for a place; not on refresh or scroll-back |
| Spec | Fill grows over `motionEnter`, rows 40 ms apart (540 ms for 7). Today's marker scales in over the last `motionFast`. Track and numbers are static |
| Compose | One section `Animatable`; each row derives its progress and passes `revealProgress: () -> Float` to `TemperatureRangeBar`, read in its `Canvas` only |
| Budget | Draw phase only; no recomposition per frame |
| Reduced | Full bars immediately |

`TemperatureRangeBar` needs that parameter (default `{ 1f }`, so existing callers and tests are unchanged). It grows
from the leading edge in RTL.

## 8. Not animated

Detail tiles, section headings, attribution, weather icons, the navigation bar. Mascot: static vector in the empty state
until the owner supplies artwork (B-2); see §10.

## 9. Reduced motion, visibility and tests

- One switch: `SkwirlTheme.motion.reduced` (system animator scale 0, or the in-app setting once W-018 adds it). Compose
  scales `Animatable` for other system values by itself, but knows nothing about the in-app setting, so every custom
  animation checks `reduced`.
- Use `SkwirlTheme.motion.fast()/standard()/enter()/exit()`; add `settle()` beside them. Under `reduced`, also drop the
  offsets (translation 0), not only the duration.
- A system animator scale above 1 lengthens the settle beyond 5 s. That is the user's own setting; not special-cased.
- The refresh progress indicator may freeze at scale 0; "Refreshing…" carries the state.
- Background: Compose's window frame clock pauses when stopped; still verify no frames with the app backgrounded.

**Tests for W-009**

1. `skyFrame` unit tests: category → scene, day/night including null and inverted sun times, `p = 1` equals the rest layout.
2. UI test with `SkwirlTheme(reduceMotion = true)`: final content is present on the first frame; range bars full.
3. `mainClock.autoAdvance = false`: hero node has the new description during the temperature change.
4. Screenshot fixtures use `reduceMotion = true`.
5. On device (manual, not done): `adb shell dumpsys gfxinfo` or a trace shows no new frames 5 s after load; animator
   scale 0; 200% font; TalkBack order unchanged.

**Accessibility design check** (design review only; no semantics, TalkBack or device test was run)

| Concern | Guideline | Answer in this spec |
|---|---|---|
| Auto-playing motion | WCAG 2.2.2 | Ends at 4 s (§1) |
| Flashing | WCAG 2.3.1, TOKENS §8 | None; bolt fades once |
| Interaction-triggered motion | WCAG 2.3.3 (AAA, target only) | Removed under reduced motion |
| Information by art or motion only | SPEC §2.5 | Condition, times, temperatures and states stay text |
| Contrast over atmosphere | WCAG 1.4.3 | No text on the sky window |
| Large text | TOKENS §9 | Sky window hidden at `largeFont` |

## 10. Lottie

**Recommendation: P0 uses native Compose only; do not add `lottie-compose`.** The weather candidates are looping icons
that would duplicate and clash with the original static set, and the only good use is one mascot moment, which SPEC §2.3
says is not worth a dependency. Candidates, licences and rejections: [lottie/LICENSES.md](lottie/LICENSES.md).

If the lead later wants the mascot: `squirrel-monoline-20715.json` (3 KB, one layer, one stroke colour), played once on
the no-place welcome screen, tinted `primary`, `progress = 1f` under reduced motion, with a static vector fallback.
Dependency would be `com.airbnb.android:lottie-compose:6.7.1` (latest in Maven Central metadata on 2026-12-08;
Apache-2.0). Compatibility with the current Compose BOM and APK size impact are not tested.

**Rule (all `AnimatedContent`):** under reduced motion pass `sizeTransform = null` — zero-duration tokens alone do not stop
the default spring size animation.

## 11. Weather scene (V-001, built)

The owner brief for V-001 asked for weather animation on the dashboard, so the deferred sky motion of §1 and X-004 is
now built, in a different form. It is a full-bleed layer over the atmosphere and under the hero, not a sky window.

- **Code:** `WeatherSceneLayer`, `WeatherSceneFrame` and `WeatherSceneSpec` in `core/designsystem/.../component/WeatherScene.kt`.
  The painters are in `WeatherSceneSky.kt` (sun, stars, clouds, wind) and `WeatherSceneWet.kt` (rain, storm, snow).
  The feature-side choice is `weatherSceneFor` in `feature/weather/.../dashboard/WeatherSceneSelector.kt`.
- **Scenes:**
  - Thunderstorm → storm: full rain and two short, soft flickers. A flicker is white at ≤ 22 % alpha, so there is no
    flash hazard.
  - Drizzle, rain, showers and freezing precipitation → rain, with density from the WMO intensity.
  - Snow and snow showers → snow, with density from the WMO intensity.
  - Windy (the same thresholds as the mascot) → wind streaks and acorn-coloured leaves, faster with stronger gusts.
  - Clear or partly cloudy by day → turning sun rays around the atmosphere glow.
  - Clear at night → twinkling stars.
  - Partly cloudy at night, overcast and fog → drifting clouds.
  - Unknown or no data → nothing.
- **Timing:** one play of 4.8 s, so no pause control is needed under WCAG 2.2.2. The envelope fades in over 0.6 s and
  out over 1.4 s, and at the end nothing is drawn and no frames are requested.
- **What replays it:** a new place or a different scene. Refreshes, rotation and process recreation do not, because the
  played key is saved with `rememberSaveable`.
- **Interruptions:** in the background it pauses with the frame clock. If the layer leaves the screen, the scene ends and
  does not resume. Under reduced motion it is never drawn.
- **Cost:** particles are fixed `FloatArray`s seeded per scene, with at most 120 used. All drawing happens in one
  `drawWithCache`/`onDrawBehind`, and the time is read only there. There is no allocation per frame (a leaf and a
  unioned cloud `Path`, cached per size), no recomposition, and no blur, `RenderEffect`, offscreen layer or AGSL. The layer is clipped to its bounds.
- **Legibility:** streaks use `heroOnVariant`, snow and stars use white with a faint `heroOnVariant` rim, and leaves use
  `heroAccent`, all at reduced alpha.
  - Known limit: for those seconds a particle can pass behind hero text and lower its local contrast. This is accepted
    because the scene is short, decorative, absent under reduced motion, and no text sits on a particle for more than a
    few frames. Contrast was not measured during motion.
- **Fixtures:** `WeatherScreenshotTest.weatherScenes` freezes every scene at its midpoint over its atmosphere, in light
  and dark (`weather-scenes-{light,dark}.png`). Tests: `WeatherSceneTest` and `WeatherSceneSelectorTest`.

## 12. Splash exit, welcome meadow and mascot antics (V-002, V-003, built)

- **Splash exit (`app/.../SplashExit.kt`).** Starts when the first frame is ready, so it adds no wait. The platform
  icon hops 20 dp and grows to 1.08× over 220 ms (FastOutSlowIn). The splash view fades out over 260 ms, after a
  140 ms delay. With animator duration scale 0 it is skipped and the splash is removed at once.
- **Welcome meadow (`WelcomeMeadow.kt`).** Plays once per saved state, lasting 3.2 s (`WELCOME_MEADOW_MILLIS`, under
  5 s, so it needs no pause control under WCAG 2.2.2). The clouds drift in with an ease-out and no overshoot. The sun's
  glow swells once by day, and the stars twinkle once at night. An acorn drops from 0.7 s, lands at 1.35 s with one
  small bounce, and rests at 1.7 s. The mascot plays its own Welcome entrance. All of it runs in the draw phase. It
  ends at rest if the scene leaves the screen, is never played under reduced motion, and does not replay after
  rotation (a `rememberSaveable` "played" flag). Tests are in `WelcomeMeadowTest`.
- **Mascot antics (`MascotAntics.kt`, dashboard).** Taps 1 and 2 give a 280 ms squash, and tap 3 gives one 900 ms
  hop and spin. These are the only motions the user starts here; each plays once and never loops. Under reduced
  motion they are skipped and the text lines alone carry the joke. The act's lines change every 1.8 s over 9 s in
  total, then the mascot settles back. Tests are in `MascotChatterTest` and `WeatherDashboardUiTest`.

## 13. Launch intro (V-005, built)

The SKWIRL wordmark arrives in motion after the platform splash (`app/.../splash/LaunchIntro.kt`, choreography in
`IntroTimeline.kt`). It is drawn on one Canvas over the app, on the splash sky, so the hand-off has no seam.

| Time (ms) | Beat |
|---|---|
| 0 | The platform splash hands over (`installSplashExit(onHandOff)`) and fades out on top over 260 ms. |
| 200 | The squirrel bounds in from off screen left (300 ms). |
| 500 + 160·i | It lands under letter i: a 70 ms squash, a pair of paw prints stamped over 90 ms, and a dust puff. 50 ms later the letter springs up out of the tracks (420 ms, overshoot easing to about 1.15). |
| 1300 | After the L it leaps up and off to the right (340 ms). |
| 1360 | The persimmon tail swoosh sweeps under the word (380 ms) and wipes the paw prints left to right; a sparkle twinkles at its tip (300 ms). |
| 1980 | Exit: the scene fades (320 ms) as the letters grow 1.08×. |
| 2300 | Gone. |

- **Feel.** Each letter rests at its own small tilt (−5° to +5°) and baseline offset, and wobbles ±16° as it lands,
  like stickers. The squirrel squashes on contact, stretches in the air and leans 12° into each hop.
- **Clock.** Frame-stepped: each frame moves the timeline by at most 100 ms. A start-up hitch (the app composing
  underneath) pauses the intro for a moment instead of skipping half of it.
- **Skip.** A tap anywhere jumps to 1980 ms (every letter is up) and plays the normal exit.
- **When it plays.** Once, after the splash hands over. Not after recreation (no splash), not under reduced motion,
  not with touch exploration (TalkBack) on, not in benchmark builds, not in instrumented tests. It is decorative
  (`clearAndSetSemantics`), and it is under 5 s, so it needs no pause control under WCAG 2.2.2. The app is composed
  underneath from the first frame. The welcome meadow's 3.2 s entrance plays partly under the intro, which is
  accepted.
- Tests are in `IntroTimelineTest` and `LaunchIntroTest`.
