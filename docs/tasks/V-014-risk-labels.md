# V-014 — Journey risk labels: icon + text
P1 · M1 · ui   Depends on: V-013   ADRs: none (decisions in PROGRESS "Decisions")

## Goal
Owner (2026-12-10): on Journey, the risk words ("Nizak" in green, "Oprez" in yellow, …) should look better: an icon
with the text, informed by how other apps show conditions.

Also from the owner: "Najgori sat" (worst hour) is unclear. Explain it and find a better wording.

## Scope
In:
- A filled, shape-coded hazard sign with a contrasting mark (`HazardIcon`): disc + bar, triangle + "!", octagon + "!",
  rounded square + "?". It keeps TOKENS §2 (no check mark, shield or "safe" for LOW).
- `HazardBadge`: soft tinted pill with no border, the filled sign and a SemiBold word.
- Journey: checkpoint chips, Smart Departure reasons and checkpoint reasons use the filled sign.
- The route legend becomes tinted pills, each with a sign, the word and the line pattern.
- "Worst hour · 15:00" becomes "Risk from the 15:00 forecast" / "Rizik prema prognozi za 15:00", shown only for Caution
  or High.

Out: new severity levels, rule changes, Weather screens.

References (Mobbin):
- (Not Boring) Weather: https://mobbin.com/screens/1a751cc6-fee9-489d-bc27-742f5c68385a
- Google weather alert tiles: https://mobbin.com/screens/875b0722-eaac-4467-b90f-536b3c6f08b2
- American Airlines "DELAYED" tag: https://mobbin.com/screens/2ffba5ef-9b21-48ad-9396-44dafb52ee34
- Apple Weather AQI: https://mobbin.com/screens/ed9441b9-6ced-47ec-a9f3-8c98862a6888
- Google Maps "● Good": https://mobbin.com/screens/02bceb33-8d4b-4323-aeee-6b6655b96446
- AllTrails trail conditions: https://mobbin.com/screens/2c760f30-efd0-4ba8-b0fd-7cb570024575

## Acceptance
- [x] Every risk level reads as a shape plus a word; colour is never the only signal. Icons are decorative because the
  word carries the meaning.
- [x] The legend explains colour, shape and line pattern together.
- [x] The forecast-hour line uses the new wording and appears only for Caution or High.
- [x] EN + HR strings; `qualityCheck` and androidTest compile pass; Journey goldens re-recorded.
