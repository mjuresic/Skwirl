# V-003 — Mascot chatter easter egg
P1 · M1 · weather/delight   Depends on: V-001   ADRs: —

## Goal
Owner request (2026-12-10): tapping the dashboard mascot changes its text. After three taps it does something funny
for a while, animated if possible.

## Scope
In:
- The hero mascot becomes a button ("Skwirl the squirrel", click label "chat").
- Taps 1 and 2 each get a reply and a squash. Tap 3 starts a short act: five lines, 1.8 s each, with one hop and spin.
  Then the weather remark returns.
- A single reply gives way after 6 s.
- Taps during the act are ignored. State survives rotation and resets for a new place.
- EN and HR strings.
- The remark is a polite live region while the mascot chats.

Out: sounds, haptics, looping motion, any change to weather data or the remark logic.

## Acceptance
- [x] Sequence, timing, ignored taps and reset (`MascotChatterTest`, `WeatherDashboardUiTest`).
- [x] Labelled button role, and replies announced politely; the live region is dropped when the weather remark
      returns.
- [x] Under reduced motion the lines still change, without the squash or spin.
- [x] Every line has an EN and an HR string.

## Validation
`./gradlew qualityCheck assembleDebug`; emulator walkthrough of five taps on the Split dashboard.

## Commits
`feat(weather): mascot chatter easter egg`. See PROGRESS.
