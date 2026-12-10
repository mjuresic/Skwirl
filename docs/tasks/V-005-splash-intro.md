# V-005 — Launch intro: the squirrel's tracks spell SKWIRL
P0 · M1 · branding/motion   Depends on: V-002   ADRs: —

## Goal
Owner feedback (2026-12-10): the V-002 Fraunces "Skwirl" wordmark under the splash looks plain. Make a better SKWIRL
title, look at how other apps do it, and give the launch more love, for example the squirrel falling or running past
and leaving SKWIRL tracks. Mobbin references: Yazio (bold rounded wordmark on a brand field), Keeta and Wolt (a
playful logo in motion before the app).

## Scope
In:
- **Wordmark.** "SKWIRL" in Titan One (SIL OFL 1.1), capitals with 0.05 em tracking. Only the glyph outlines ship,
  generated into `splash/WordmarkGlyphs.kt` by `docs/design/wordmark/build_wordmark.py`, so no font file is bundled.
  Sticker style: cream fill, ink outline and a drop shadow. Each letter has its own small tilt and baseline offset.
- **Intro (`splash/LaunchIntro.kt`, `IntroTimeline.kt`).** A Compose Canvas over the app on the splash sky:
  1. The squirrel bounds in from the left and lands under each letter in turn.
  2. Each landing stamps a pair of paw prints and a dust puff, and the letter springs up out of the tracks.
  3. After the last letter the squirrel leaps off. Its persimmon tail swoosh sweeps under the word and wipes the
     tracks, and a sparkle twinkles at the tip.
  4. The scene fades into the app.
  About 2.3 s in total.
- **Hand-off.** The intro starts when the platform splash's exit listener fires (`installSplashExit(onHandOff)`), so
  it never runs hidden under a slow splash. Recreation, which has no splash, has no intro. The platform branding
  image is removed; the platform splash keeps the V-002 scene icon and exit hop.
- **Clock.** Frame-stepped, with each frame moving the choreography by at most 100 ms. A start-up hitch pauses the
  intro instead of skipping it.

Out: Lottie, AGSL, new dependencies, sound, looping, keep-on-screen conditions.

## Acceptance
- [x] Starts only after the platform splash hands over. It plays once and is under 5 s (WCAG 2.2.2), and a tap
      anywhere skips to the exit (`LaunchIntroTest`, `IntroTimelineTest`).
- [x] Not shown under reduced motion, with TalkBack or other touch exploration on, in benchmark builds, or in
      instrumented tests (`LaunchIntroSwitch`). It is decorative (`clearAndSetSemantics`), and the app composes and
      is reachable underneath from the first frame.
- [x] Contrast: letter on outline 15.8:1 by day and 17.4:1 at night; the outline on the day sky is 6.6:1.
- [x] The splash has no branding image (`SplashScreenTest`); the icon and exit tests still pass.
- [x] Font provenance and licence are recorded (`docs/ASSET_LICENSES.md`, `docs/design/wordmark/`).

## Validation
`./gradlew qualityCheck assembleDebug`. Emulator API 37: cold-start video in light and dark, tap-to-skip, and
first-run to the welcome screen. The README GIF is refreshed.

## Commits
`feat(branding): launch intro with SKWIRL paw-print wordmark`. See PROGRESS.
