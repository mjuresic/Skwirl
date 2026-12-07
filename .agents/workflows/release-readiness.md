# Workflow — Release readiness (gates W-020, G-007, Q-*)

**Roles:** Lead → Performance & Release Engineer (exclusive) → QA → Accessibility Specialist → Independent Reviewer → human.

1. **Freeze:** no parallel writers; main clean; list gate rows from PLAN.
2. **Deterministic checks on main:** `./gradlew qualityCheck assembleRelease assembleReview` (+ `verifyRoborazziDebug`,
   `connectedDebugAndroidTest` where devices exist). Record verbatim outcomes.
3. **Fresh clone build** in `$TMPDIR` without local secrets.
4. **Release smoke** on emulator/device: install review build, run CUJs manually/automated, screenshots.
5. **Audits:** manifest/exported components, permissions, secrets scan over history, licence inventory, telemetry privacy.
6. **Docs:** README, TESTING, ACCESSIBILITY, PERFORMANCE, IMPLEMENTATION_STATUS updated with real evidence only.
7. **Review:** independent reviewer checks evidence ↔ claims consistency (any unverifiable claim is a blocker).
8. **Human sign-off** for gate closure; tagging/pushing only with explicit approval.
