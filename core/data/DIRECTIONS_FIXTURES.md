# Directions fixtures

The three routes in `src/main/assets/journey` are hand-authored synthetic examples using public locations around Krk, Zagreb, Split, and Rijeka. Their polylines, distances, and durations are illustrative. They contain no Mapbox responses, traffic observations, or private GPS traces. Each preset matches its exact ordered endpoints. The provider returns `DEMO_FIXTURE` on success and `RoutingUnavailable` for other pairs.

The fixtures in `src/test/resources/journey` are also synthetic. They use the Directions v5 response structure for a two-leg Krk → Karlovac → Zagreb request, with a snapped origin and a second version that omits the first leg's annotations.

The workspace review on 2026-12-09 checked the driving profile, waypoint limit, full GeoJSON overview, annotation units, and response codes. The client requests standard driving directions. It has no persistent response cache. When Journey starts displaying Mapbox results, the UI needs to display provider attribution and the terms require disclosure of the driving directions policy. [Directions API](https://docs.mapbox.com/api/navigation/directions/) · [Attribution](https://docs.mapbox.com/help/dive-deeper/attribution/) · [Terms of Service](https://www.mapbox.com/legal/tos)
