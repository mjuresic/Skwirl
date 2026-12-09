# ADR-0012 — RiskProfile v1 for hourly forecast hazards

Status: Proposed

## Context

Journey planning and replay need reproducible, explainable checkpoint ratings. These are illustrative product thresholds, without scientific validation or a vehicle-specific operating envelope. A change to a threshold, required input or code interpretation requires a new profile version and ADR.

## Decision

Evaluate one selected hourly bucket using the domain's metric units. Rain and snowfall are accumulated depths over one hour. Dividing by that one hour gives mean rates in mm/h and cm/h respectively. Total precipitation supplies evidence of wet conditions and includes forms other than rain. Never convert snow depth to a liquid equivalent or infer a rate from precipitation probability.

| Forecast evidence | CAUTION | HIGH |
| --- | --- | --- |
| Wind gust, km/h | 50 through 75 inclusive | >75 |
| Visibility, m | 300 through 1000 inclusive | <300 |
| Air temperature, °C | ≤2 | ≤1 with precipitation evidence |
| Rain, mm/h | ≥2.5 and <7.5 | ≥7.5 |
| Snowfall, cm/h | ≥1 and <2 | ≥2 |

Any positive total precipitation, rain or snowfall depth is precipitation evidence. A known WMO precipitation kind (drizzle, freezing drizzle, rain, freezing rain, snow or hail) is also evidence, including freezing codes 56, 57, 66 and 67. The temperature limit applies to all of them. Independently, moderate rain/snow codes (63, 81, 73) imply CAUTION and heavy rain/snow codes (65, 67, 82, 75, 86) imply HIGH for the corresponding family. Other codes supply no intensity override. Use the weather domain mapping. When code and quantity disagree, keep the stronger result for each family.

Required inputs are gust, visibility, air temperature, total precipitation, rain, snowfall and recognised WMO condition. Return every missing field, including an unrecognised code as missing condition. Preserve the source and hour. Keep one reason per triggered family, in table order, with its own severity. The highest triggered severity wins even with missing fields. With no triggered rules return UNKNOWN for incomplete data and LOW for complete data. Retrieval age and expiry can be evaluated separately by the caller.

## Acceptance examples

| Input (remaining fields complete and benign) | Expected | Reason |
| --- | --- | --- |
| Gust 75 km/h, visibility 299 m | HIGH | Gust CAUTION and visibility HIGH |
| 1 °C, freezing drizzle code, zero amounts | HIGH | Potential freezing conditions |
| 1 °C, clear code, zero amounts | CAUTION | Low air temperature |
| Gust missing, rain 7.5 mm in one hour | HIGH, partial | Heavy forecast rain |
| Gust missing, no triggered rules | UNKNOWN | Incomplete coverage |

Use wording such as “No elevated forecast hazards detected”, “Forecast gusts” and “Potential freezing conditions”. Describe predicted weather and coverage. Avoid claims of safe or optimal travel, confirmed ice or road surface temperature.

## Notes from review (2026-12-09)

- Rain cutoffs 2.5 / 7.5 mm/h approximate the common light/moderate/heavy rain-rate categories (e.g. the AMS Glossary's
  2.5 and 7.6 mm/h boundaries), rounded for a readable rule. Snowfall cutoffs 1 / 2 cm/h are a project choice for driving
  relevance, not taken from a standard; revisit with real-route feedback.
- v1 deliberately gates freezing-precipitation codes (56, 57, 66, 67) on air temperature ≤ 1 °C. With a missing temperature
  such a code yields UNKNOWN/CAUTION rather than HIGH; a later profile version may escalate these codes unconditionally.
- Status stays **Proposed** until the owner accepts it (ADR acceptance needs owner approval).
