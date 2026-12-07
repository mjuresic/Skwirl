# X-003 — Opt-in TTS summaries and voice query (optional P2)
P2 · M5 · experiment
SPEC: §8.2 para 1, §7 para 4 (TTS), §2.5 "Trip Guard"   Depends on: G-007   ADRs: —

## Goal
Deterministic weather/trip summaries spoken on opt-in; optional speech-recognizer query with keyboard fallback.

## Scope
In: TTS with audio focus, opt-in setting, summary builder reuse; speech recognizer availability check + consent + note on remote processing.
Out: AI parsing.

## Acceptance
- [ ] Off by default; no intrusive narration; works with TalkBack running.

## Tests
Unit tests for summary text; manual check recorded.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(platform): add opt-in spoken summaries`
