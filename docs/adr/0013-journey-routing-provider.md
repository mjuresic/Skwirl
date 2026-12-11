# ADR-0013 — Journey routing provider and demo fallback

- Status: Accepted for the Mapbox path when a token is set; the tokenless default (demo presets only) is superseded by [ADR-0014](0014-keyless-routing-and-map.md)
- Date: 2026-12-09
- Related: J-005, J-007, J-010

Journey uses the Mapbox Directions v5 driving profile when the build has a restricted public client token. The app reads `MAPBOX_PUBLIC_TOKEN` from untracked `local.properties`. Directions requests use full GeoJSON and leg distance/duration annotations. The app keeps route geometry in memory for planning and departure evaluation. Saved journeys may store inputs; persisting provider geometry requires a separate terms review.

Without a token, the bundled synthetic presets support deterministic demos. The provider explicitly identifies demo results and returns a typed routing-unavailable error for other requests. The Journey UI must identify demo routes, include provider attribution when displaying Mapbox results and expose an accessible timeline alongside any map.

The Directions transport sends no request logs and preserves the typed rate-limit response. The fallback keeps credential-free builds and tests runnable. Live Mapbox verification requires an owner-provided public token.

See [fixture and provider notes](../../core/data/DIRECTIONS_FIXTURES.md).
