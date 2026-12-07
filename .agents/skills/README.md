# Skills

Skills follow the open Agent Skills layout (`<name>/SKILL.md` with `name` + `description` frontmatter) so Claude Code,
Codex and Antigravity can discover them and **load the body only when relevant**. Keep each body short.

## Skwirl process skills (this directory)
| Skill | Used by |
|---|---|
| `skwirl-coordinate` | Engineering Lead: dispatch, integrate, PROGRESS |
| `skwirl-task-execution` | all writer roles |
| `skwirl-handoff` | everyone: checkpoint/resume across providers, usage limits |
| `skwirl-review` | Independent Code Reviewer, Accessibility Specialist |
| `skwirl-visual-validation` | UI/UX, Motion, Feature Dev, QA, A11y: emulator screenshots |
| `skwirl-algorithm-verification` | Algorithms Engineer + reviewer |
| `skwirl-research` | Technical Researcher |

## Official Android skills (android/skills, Apache-2.0) — install selectively, project scope
Installed by S-002 with `android skills add <id> --project=. --agent=<claude|codex|gemini> --no-metrics` (verify flags),
only when the first task needing them starts. Re-running `add` overwrites — never edit installed copies; wrap them instead.

| Skill id | Tasks |
|---|---|
| `android-cli` | all device/emulator work |
| `agp-9-upgrade` | T-002 |
| `testing-setup` | T-006, W-015, W-016 |
| `navigation-3` | W-007, J-008 |
| `adaptive` | W-007, W-009, J-009 |
| `edge-to-edge` | W-007 |
| `jetpack-compose-performance` | W-009, J-012, Q-002 |
| `android-permissions-security` | W-013, G-004 |
| `r8-analyzer` | T-010, Q-004 |
| `android-profiler` | Q-002 |
| `appfunctions` | X-002 |
| `ml-kit-genai-prompt-api`, `mlkit-agent-api` | X-006 only |

Not installed: TV/Wear/XR/Cars/Play/Identity/Camera/Media/Glance (out of scope; Glance only if P3 widget is promoted).

## Third-party skills
Evaluate before installing: licence, maintainer, scripts it runs, network access, permissions requested. Record the review
in PROGRESS decisions. Already available in Claude Code (user scope, not vendored): superpowers (TDD, verification),
mobbin (`best-practices`, `search`). Rejected: wholesale persona packs (agency-agents) — token cost without engineering value.

## Provider adapters
- Antigravity: reads `.agents/skills/` natively (per docs).
- Codex: expected to read `.agents/skills/` (verify in S-002).
- Claude Code: reads `.claude/skills/`; S-002 creates per-skill symlinks `.claude/skills/<name> -> ../../.agents/skills/<name>`
  and verifies discovery. If symlinks are not followed, copy via a documented sync step instead.
