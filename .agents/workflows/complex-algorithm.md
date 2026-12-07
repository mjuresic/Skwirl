# Workflow — Complex algorithm development

**Roles:** Lead → Algorithms Engineer (high tier) → Independent Reviewer (other provider, high tier) → Lead.

1. **Spec first (algorithms engineer, may be read-only first pass):** invariants + case table + ADR delta (e.g. RiskProfile
   thresholds) committed as the first commit on the branch. Lead/architect approves the table before implementation when the
   task changes rules (risk thresholds, ranking).
2. **Implement:** pure Kotlin, TDD against the table, deterministic fixtures, Kover report.
3. **Independent correctness review:** reviewer re-derives ≥3 expected values from SPEC, checks boundaries, DST/midnight,
   degenerate inputs, UNKNOWN handling; may add failing test proposals as findings (not commits).
4. **Optional second opinion** for J-003, J-011, J-013, G-001: a second read-only reviewer from the third provider if quota allows.
5. **Integrate** as standard workflow; record coverage of critical branches in PROGRESS.

**Done when:** every invariant tested; reviewer `independent_checks` present and matching; no flaky timing assertions.
