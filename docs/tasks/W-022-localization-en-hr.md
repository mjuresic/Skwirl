# W-022 — Complete English and Croatian localization
**P0** (owner 2026-12-09; was P2) · M1 · i18n   Depends on: W-018 (Settings)   ADRs: —

## Goal
Two complete app languages — Hrvatski and English — through native string resources and the Android per-app language
mechanism (`LocaleManager`, `locales_config`, minSdk 33). Android's language configuration is the single source of truth: no
custom language persistence.

## Behaviour
- First launch follows the device language preferences; English is the fallback; no language prompt in onboarding.
- Explicit override persists across restarts/reboots (platform-managed); "System default" clears the override.
- Changes apply immediately (activity recreation by the platform), from Android system settings or Skwirl Settings.

## Language selector (Settings)
Three options: 🇭🇷 Hrvatski, 🇬🇧 English, System default (device icon). Original vector flag assets (Croatian tricolour with
chequy shield simplified for icon size; Union Flag), native language names, accessible labels, selected state not by
flag/colour alone (check mark + state description), light/dark, large font, adaptive; the selector itself is localized.

## Scope
All user-facing text: welcome, dashboard (current/hourly/daily), WMO conditions, search, saved places, recents, settings,
loading/empty/offline/stale, errors/retry, permission rationale, accessibility labels/announcements, Journey Planner /
Smart Departure and hazard texts (J-tasks use resources from their first commit). Place names are never translated.
Locale-aware dates, times, numbers, decimal separators, units, plurals (Croatian one/few/other); no concatenated sentences.
Croatian: natural, standard Croatian terminology, correct grammar and diacritics (č ć ž š đ), no Serbian terms or literal
calques.

## Acceptance
- [ ] No hard-coded user-facing strings (lint `HardcodedText`/`MissingTranslation`/`ExtraTranslation` clean, test that every
      default string has an `hr` translation).
- [ ] Tests: per-app locale switch via `AppCompatDelegate`-free platform API path (LocaleManager) wrapper; Croatian plural
      forms; locale formatting (decimal comma in hr).
- [ ] Screenshot goldens in EN and HR (compact/expanded, light/dark, 200 % font) incl. the language selector.
- [ ] Device validation recorded: first launch hr / en / unsupported (fallback en), switching, System default, persistence
      across restart, change via system settings, a11y labels in both languages.
- [ ] Independent native-quality review of Croatian copy.

## Validation
`./gradlew qualityCheck assembleDebug` + connected tests + device checks.

## Commit
`feat(i18n): add Croatian localization and language selector`
