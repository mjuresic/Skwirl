# X-006 — P3 stretch backlog (split into tasks only when P2 is done)
P3 · M5 · backlog
SPEC: §1.1 P3 row, §8.2 para 2 (ML Kit GenAI), §8.3 (radar, cameras, Glance, alternative routes)   Depends on: X-001, X-002   ADRs: optional AI

Not directly executable: this is a parking list. Promote a candidate to a full task file (Goal/Scope/Acceptance/Tests/
Validation/Commit) before starting it.

## Candidates (each becomes its own X-0NN task when started)
- On-device NL agent via ML Kit GenAI Prompt/Agent API (preview → isolated, confirm-before-action, deterministic fallback).
- RainViewer radar (only if terms allow; observed vs forecast labelling, bounded tile cache).
- Alternative routes comparison.
- Glance widget.
- Official camera links (links only; no scraping/inference).

## Rule
No P3 work may add dependencies or blockers to core modules. Remove cleanly if unfinished.
