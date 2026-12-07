# W-003 — Open-Meteo geocoding client
P0 · M1 · data
SPEC: §5.1 para 1, §5.2 (Unicode, Croatian names, disambiguation)   Depends on: W-002   ADRs: —

## Goal
City search API adapter returning disambiguable `Place` results.

## Scope
In: geocoding endpoint client (name, count, language), mapping region/admin1/country/timezone, Unicode/diacritics (e.g.
"Čakovec", "Šibenik", "Kraljevica"), empty results, errors; query not logged.
Out: debounce/cancellation UI logic (W-010).

## Acceptance
- [ ] Results carry enough fields to disambiguate same-name cities (e.g. multiple "Split"/"Springfield").
- [ ] Empty `results` field → empty list, not error.

## Tests
MockWebServer: multi-result, no results, Unicode query encoding, HTTP errors, malformed payload.

## Validation
```bash
./gradlew :core:data:testDebugUnitTest qualityCheck
```

## Commit
`feat(search): add Open-Meteo geocoding client`
