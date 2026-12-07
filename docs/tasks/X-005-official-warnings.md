# X-005 — Official warnings feasibility (MeteoAlarm/CAP, DHMZ) (optional P2)
P2 · M5 · spike
SPEC: §8.3 para 1   Depends on: G-007   ADRs: —

## Goal
Determine whether a documented, licensed endpoint permits integration; implement only if yes.

## Scope
In: research terms/endpoints, record findings; if permitted: route-segment + time-validity intersection, updates/cancellations,
attribution, clear "official warning" vs "Skwirl estimate" distinction.
Out: scraping; HAK integration.

## Acceptance
- [ ] Feasibility decision documented with sources and dates.

## Tests / Validation
If implemented: MockWebServer + geometry/time intersection tests; `./gradlew qualityCheck`.

## Commit
`docs: assess official weather warning sources` (+ `feat(journey): …` if implemented)
