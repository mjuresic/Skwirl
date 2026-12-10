# V-001 — Official mascot and visual delivery
P0 · M1 · design/motion   Depends on: D-005, W-021, W-024, W-022   ADRs: —

## Goal
Replace the provisional D-005 mark with the owner-supplied, owner-approved Skwirl mascot everywhere. Make the weather
dashboard feel alive with a weather-aware mascot and short, native, accessible sky motion.

## Scope
In: nine poses derived reproducibly from the unchanged source sheets (`docs/design/mascot/`); launcher icon (adaptive,
themed) and native splash (no delay); deterministic pose selection from current conditions with an EN/HR remark;
mascot on welcome, search idle and no-results; transient weather scenes (sun, stars, clouds, rain, storm, snow, wind)
drawn with Compose Canvas, under 5 s, skipped under reduced motion, stopped off screen; goldens and tests.
Out: Journey, routing, Trip Guard, Lottie, new dependencies, looping motion.

## Acceptance
- [x] Source sheets unchanged (SHA-256 in `docs/design/mascot/README.md`); assets rebuilt by script.
- [x] Splash has no keep-on-screen condition or delay (`SplashScreenTest`).
- [x] Pose selection deterministic and total (`MascotPoseSelectorTest`); every pose has an EN and HR line.
- [x] Scenes: draw phase only, no per-frame allocation or recomposition, reduced motion → nothing drawn, no replay on
      recreation (`WeatherSceneTest`, `WeatherSceneSelectorTest`).
- [x] Artwork decorative; remark read by TalkBack (`WeatherDashboardUiTest`); mascot hidden for large text.
- [x] Goldens re-recorded (dashboard, welcome, search, HR, font200) and new `weather-scenes-{light,dark}`.

## Validation
`./gradlew qualityCheck assembleDebug`; emulator screenshots (light, dark, HR, largest font).

## Commits
`feat(branding): …`, `feat(weather): …` (×2), `fix(weather): …` — see PROGRESS.
