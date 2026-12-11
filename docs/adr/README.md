# Architecture Decision Records

Format: `NNNN-kebab-title.md` with Status (Proposed / Accepted / Superseded by NNNN), Context, Decision,
Alternatives rejected, Consequences/cost. "Proposed" ADRs are finalised by the task named in them.

| ADR | Title | Status |
|---|---|---|
| 0001 | Toolchain, SDK levels and dependency policy | Accepted (Kotlin version finalised by T-002) |
| 0002 | Initial module structure and layering | Accepted (T-007) |
| 0003 | Multi-agent workflow and progress tracking | Accepted; amended by 0007 |
| 0004 | Screenshot testing with Roborazzi | Accepted (W-016) |
| 0005 | Static analysis and formatting stack | Accepted (T-003, T-005) |
| 0006 | Firebase build isolation and consent | Accepted (T-009) |
| 0007 | Multi-provider agent orchestration approach | Accepted 2026-12-07; addendum 2: T3 Code preferred orchestrator |
| 0008 | Time handling, time zones, DST and staleness | Accepted (W-001) |
| 0009 | Weather provider: Open-Meteo and response handling | Accepted (W-002) |
| 0010 | Navigation: Navigation 3 shell and adaptive navigation | Accepted (W-007) |
| 0011 | Data caching: Room forecast cache, schema, freshness and retention | Accepted (W-004) |
| 0012 | RiskProfile v1 for hourly forecast hazards | Accepted (J-003) |
| 0013 | Journey routing provider and demo fallback | Accepted for Mapbox when a token is set; default routing superseded by 0014 |
| 0014 | Keyless routing (OSRM) and keyless map (MapLibre + OpenFreeMap) | Accepted (J-015, V-007) |
| 0015 | Road and nearest town per checkpoint | Accepted (V-011) |
| 0016 | Road status: Mapbox incidents, OSM bridges and tunnels via Valhalla, weather exposure | Accepted (V-012) |
