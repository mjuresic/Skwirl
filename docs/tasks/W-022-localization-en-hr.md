# W-022 — Localization: English + Croatian
P2 · ui/i18n   Depends on: W-020 (P0 gate)   ADRs: new ADR "localization"
SPEC: §2.4 ("English default; externalize strings and units for future localization, Croatian optional"), §2.5 TalkBack
(localized content descriptions), §5.2 (Croatian place names)

## Goal
Ship a complete Croatian (`hr`) translation alongside English, switchable by the system locale and the Android 13+
per-app language setting, without layout or data-formatting defects.

## Scope
In: `values-hr/strings.xml` for every module (incl. plurals: Croatian has one/few/other), per-app language via
`android:localeConfig` (`res/xml/locales_config.xml`) + `AppCompatDelegate`/`LocaleManager` (API 33+), locale-aware
date/time/number formatting audit (24 h vs 12 h follows locale and the system 24-hour setting, decimal comma, `°C`,
`km/h`), content descriptions and TalkBack phrases translated, pass `language = "hr"` to Open-Meteo geocoding when the app
locale is Croatian, pseudo-locale (`en-XA`, `ar-XB`) layout check for expansion and RTL robustness, screenshot tests for
`hr`, translation glossary (weather terms) reviewed by a native speaker (owner).
Out: other languages; translating provider data (WMO condition text is ours, place names come from the provider).

## Acceptance
- [ ] No hard-coded user-facing strings (Lint `HardcodedText`/`SetTextI18n` clean; custom check or review for Compose).
- [ ] All strings/plurals present in `hr`; missing-translation Lint check enabled as error.
- [ ] Dashboard, search, saved places and settings render without clipping in `hr` at 1.0× and 2.0× font.
- [ ] Per-app language switch works on API 33+ without restart glitches.

## Tests
Robolectric UI tests under `hr` qualifiers; plural selection tests (1, 2–4, 5+, 21, 22); formatting tests per locale.

## Validation
`./gradlew qualityCheck` + screenshot tests in `hr`; manual pass on the emulator in Croatian.

## Commit
`feat(i18n): add Croatian localization`
