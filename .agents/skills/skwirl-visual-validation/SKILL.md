---
name: skwirl-visual-validation
description: Use when a Skwirl UI change must be validated with real emulator screenshots, visual design review and accessibility inspection.
---
# Visual validation on an emulator

1. Start device: `android emulator start Pixel_7_Pro` (or `$ANDROID_HOME/emulator/emulator -avd Pixel_7_Pro`). Disable animations:
   `adb shell settings put global animator_duration_scale 0` (and window/transition scales) for deterministic captures; restore after.
2. Install/run: `android run` or `./gradlew :app:installDebug` + launch; load deterministic fixture/demo data, never real user location.
3. Capture each in-scope state: `android screen capture -o <run>/shots/<screen>-<state>-<theme>.png`
   (fallback `adb exec-out screencap -p > file.png`). Matrix: light/dark × font_scale 1.0/2.0 (`adb shell settings put system font_scale 2.0`)
   × compact (and expanded if task requires: resizable emulator or `adb shell wm size`). Restore settings afterwards.
4. Semantics: `android layout` (or `adb shell uiautomator dump`) → check labels, roles, headings, touch target bounds ≥48dp.
5. Visual evaluation: compare against `docs/design/SCREENS.md` + tokens; note clipping, contrast, hierarchy, spacing.
6. Record screenshot paths in result `screenshots`. Screenshots stay in the git-ignored run dir unless a doc intentionally commits one.
7. State clearly what was not checked (TalkBack audio, Switch Access) — those need a human.
