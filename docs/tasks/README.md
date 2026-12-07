# Tasks

One file per task: `<ID>-<slug>.md`. Status lives **only** in `docs/PROGRESS.md`. Task files are specs; edit them
only to fix errors or split a task (new IDs, never reuse). Each file has:

```
# <ID> — <title>
Tier · Milestone · Type
SPEC: sections to read (awk by heading)       Depends on: task IDs       ADRs: links
## Goal            one or two sentences
## Scope           In / Out
## Acceptance      checklist; accessibility + tests are part of done
## Tests           what to add
## Validation      exact commands; record real output in PROGRESS
## Commit          expected commit(s), conventional format
```

Prefixes: T foundation · D design · W weather (P0) · J journey · G trip guard (P1) · X optional (P2/P3) · Q release · S squad tooling.

Rules: keep a task ≤ ~1 day of focused work and ≤ ~2 commits; if it grows, split it. If a validation command does not
exist yet (e.g. `qualityCheck` before T-006), use the fallback listed. "Not run: <reason>" is a valid recorded result;
"passed" without running is not.

Reading a SPEC section: `awk '/^### 5.2/,/^### 5.3/' SPEC.md` (sub-section) or `awk '/^## 7\./,/^## 8\./' SPEC.md`.
