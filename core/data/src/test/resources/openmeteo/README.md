# Open-Meteo test fixtures

## Recorded (real provider responses, unmodified)
Captured once on 2026-12-07 ~20:38 UTC with `curl` from `https://api.open-meteo.com/v1/forecast`, no API key.
Coordinates are public city-centre points, never a user location.

| File | Locations (`latitude` / `longitude`) |
|---|---|
| `forecast_zagreb.json` | Zagreb `45.815` / `15.982` (single object) |
| `forecast_zagreb_split.json` | Zagreb and Split `45.815,43.508` / `15.982,16.440` (array) |

Query: `timezone=Europe/Zagreb` (once per location), `current`, `hourly`, `daily` as in `OpenMeteoRequest` plus
`is_day` in `current` (since dropped from the request: no domain field), `temperature_unit=celsius`,
`wind_speed_unit=kmh`, `precipitation_unit=mm`, `timeformat=unixtime`, `forecast_days=8`.

Data: [Weather data by Open-Meteo.com](https://open-meteo.com/), CC BY 4.0.

## Synthetic (hand-built edge cases, not provider output)
`synthetic_*.json`.

## Recorded geocoding response (unmodified)
`geocoding_split.json`: captured once on 2026-12-08 00:11 UTC with `curl` from
`https://geocoding-api.open-meteo.com/v1/search?name=Split&count=10&language=en&format=json`, no API key.
Location data: [GeoNames](https://www.geonames.org/), CC BY 4.0, via [Open-Meteo.com](https://open-meteo.com/).

`geocoding_biograd.json`, `geocoding_vrh.json`, `geocoding_zagreb.json`: captured once on 2026-12-11 01:08 UTC with `curl`
from `https://geocoding-api.open-meteo.com/v1/search?name=<Biograd|Vrh|Zagreb>&count=100&language=en&format=json`, no
API key; they back the search ranking tests (R-002). Same attribution as above.
