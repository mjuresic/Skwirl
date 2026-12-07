# Workflows

| Workflow | Use for | Task prefixes (typical) |
|---|---|---|
| `standard-feature.md` | data, repository, state holder, build tasks | T-, W-00x data, J-005..J-007, G-002..G-004 |
| `ui-feature.md` | anything with a visible screen/component | W-006..W-012, W-014, W-018, J-008..J-010, J-012, G-006 |
| `complex-algorithm.md` | pure domain algorithms | W-001, J-001..J-004, J-006 sampler, J-011, J-013, G-001 |
| `research-experiment.md` | spikes, provider terms, experimental APIs, design research | T-005, D-001..D-004, X-00x, S-009 |
| `release-readiness.md` | gates and release | W-020, G-007, Q-001..Q-006 |

Every workflow: lead owns dispatch, verification, integration and PROGRESS; human approves merge and push.
Review is mandatory for any change touching production code, build logic or tests; docs-only changes may use a light review.
