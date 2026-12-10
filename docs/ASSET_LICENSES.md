# Asset licences

Index of third-party and original visual assets. Details live next to each asset set.

| Asset set | Location | Licence | Shipped in app? | Details |
|---|---|---|---|---|
| Weather/hazard/status icons (original) | `core/designsystem/src/main/res/drawable/ds_ic_*` | Original (Skwirl) | yes | `docs/design/ICONS.md` |
| Fraunces font (subset variable, upright) | `core/designsystem/src/main/res/font/skwirl_fraunces.ttf` | SIL OFL 1.1, no Reserved Font Name | yes | `core/designsystem/fonts/README.md`, `OFL-Fraunces.txt` |
| Inter font (subset variable) | `core/designsystem/src/main/res/font/skwirl_inter.ttf` | SIL OFL 1.1, no Reserved Font Name | yes | `core/designsystem/fonts/README.md`, `OFL-Inter.txt` |
| Navigation icons (original, AI-assisted) | `app/src/main/res/drawable/ic_nav_*` | Original (Skwirl) | yes | `docs/design/ICONS.md` |
| Lottie candidates (6, design references) | `docs/design/lottie/` | Lottie Simple License | no (P0 uses native Compose) | `docs/design/lottie/LICENSES.md` |
| Official mascot: 9 poses, launcher layers and splash (V-001, replaces the provisional D-005 mark) | `core/designsystem/src/main/res/drawable-nodpi/skwirl_mascot_*`, `app/src/main/res/{mipmap-*,drawable-*}/` | Owner-supplied original artwork, owner-approved (2026-12-09); derived by `docs/design/mascot/build_mascot_assets.py` | yes | `docs/design/mascot/README.md` |
| Titan One font, glyph outlines of "SKWIRL" only (V-005 launch intro) | `app/src/main/java/com/mobile/skwirl/splash/WordmarkGlyphs.kt` (generated); source font and licence in `docs/design/wordmark/` | SIL OFL 1.1, Reserved Font Name "Titan One" (Rodrigo Fuenzalida); unmodified font, no font file in the app | yes (outlines as path data) | `docs/design/wordmark/build_wordmark.py`, `OFL-TitanOne.txt` |
| Journey expand chevron (V-006) | `feature/journey/src/main/res/drawable/journey_ic_expand.xml` | Original Skwirl vector | yes | — |
| Map tiles and route data (ADR-0014) | fetched at runtime from OpenFreeMap and the OSRM demo server | OpenStreetMap data (ODbL), OpenMapTiles schema; attribution required | no (runtime only, credited on screen) | `docs/adr/0014-keyless-routing-and-map.md` |
| Settings flags and device icon (W-022) | `feature/weather/src/main/res/drawable/weather_{flag_hr,flag_gb,ic_device}.xml` | Original Skwirl vectors, AI-assisted (Codex) | yes | `docs/design/ICONS.md` |
