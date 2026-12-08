# Lottie candidates: provenance and licences (D-004)

**Candidates only. None is shipped, packaged or approved.** If one ships, copy its entry to `docs/ASSET_LICENSES.md`
(SPEC §2.3).

- Sourced 2026-12-08 through the LottieFiles MCP (claude.ai connector), read-only search. Nothing was saved to or
  created in any LottieFiles account.
- Files are byte-for-byte as downloaded from the `jsonUrl` returned by the API; only the file names are ours.
- Licence checked 2026-12-08 on **each animation's own page** ("Free to use under the Lottie Simple License") and on
  <https://lottiefiles.com/page/license>. Commercial use is allowed; attribution is not required but encouraged.
- Authorship is the uploader's own claim. We could not verify that any drawing is original.
- Judged from LottieFiles GIF previews and JSON structure. **Not rendered with `lottie-android`; frame cost not
  measured.**

## Files

| File | LottieFiles page (ID) | Author | Bytes (gzip) | Canvas · fps · length | Layers · costly features | Recolour |
|---|---|---|---|---|---|---|
| `squirrel-monoline-20715.json` | [squirrel-YjVysREu8k](https://lottiefiles.com/animations/squirrel-YjVysREu8k) (20715) | Tom Fabre (`/tomfabre`) | 3276 (1426) | 200² · 60 · 4.03 s | 1 · none | 1 stroke colour `#442C18` |
| `squirrel-lineart-61979.json` | [squirrel-Ao72ne5Brs](https://lottiefiles.com/animations/squirrel-Ao72ne5Brs) (61979) | Antoine CANDY (`/8ecice94ymo1ywpg`) | 35663 (4706) | 500² · 30.27 · 3.01 s | 7 · none | 1 colour `#000000` |
| `weather-clear-22249.json` | [weather-forecast-WHhlChqmqj](https://lottiefiles.com/animations/weather-forecast-WHhlChqmqj) (22249) | MarsG (`/MarsG`) | 9416 (1470) | 880² · 25 · 4.00 s | 2 · 1 merge path | white only |
| `weather-cloudy-22254.json` | [weather-forecast-KZkSDo6oWz](https://lottiefiles.com/animations/weather-forecast-KZkSDo6oWz) (22254) | MarsG | 10074 (1631) | 880² · 25 · 4.00 s | 3 · 1 matte, 3 merge paths | white only |
| `weather-rain-22253.json` | [weather-forecast-8DxweJ94pU](https://lottiefiles.com/animations/weather-forecast-8DxweJ94pU) (22253) | MarsG | 9120 (1903) | 880² · 25 · 4.00 s | 5 incl. precomps · none | white only |
| `weather-snow-22252.json` | [weather-forecast-SkO99FkUVs](https://lottiefiles.com/animations/weather-forecast-SkO99FkUVs) (22252) | MarsG | 15373 (3532) | 880² · 25 · 4.00 s | 3 incl. precomp · 1 merge path | white only |

No file has raster images, fonts, effects, gradients or expressions. Single colours can be replaced at run time with
Lottie dynamic properties (`rememberLottieDynamicProperties`, `COLOR` / `STROKE_COLOR`); untested. Files with merge
paths need merge paths enabled in `lottie-compose`.

## Assessment

- **20715, best mascot.** Restrained one-line drawing that draws itself on; fits a premium look. Thin stroke: check it
  at the intended size.
- **61979, mascot alternate.** Matches the stroked style of our icons. It is a conventional line-icon squirrel, so
  originality is the least certain.
- **MarsG set, coherent reference.** Clean monochrome outlines, readable when tinted. They are loops, duplicate our
  static icons and have no night variants, so they are kept as reference only.

## Rejected

| LottieFiles IDs | Reason |
|---|---|
| 22248 (MarsG thunderstorm) | Bolt opacity drops to 1% and back twice per loop: a blink (TOKENS §8, nothing flashes) |
| 51911, 35743, 51918 | Glossy gradient badges with sparkles or a snowman; up to 45 layers |
| 28136, 28138, 61302, 1502915, 1046760 | Generic flat art, off-palette, or white shapes invisible on light surfaces |
| 1032110, 103488, 20708, 53619 | Cartoon faces and characters; wrong tone (SPEC §2.4, not a children's app). 20708 also uses an expression |
| 1024682 | 12 s multi-condition reel with an expression; cannot be chosen per condition cleanly |
| 69213, 104670 | Looping running-squirrel loader; Skwirl skeletons are static. The two uploads have different authors and near-identical structure |
| 56306 | 583 KB (not downloaded) |
| 98226 | Search noise: a person at a desk, not an acorn |
| `/animation_free` uploads (e.g. 148303, 148394) | File names match the [Meteocons](https://github.com/basmilius/weather-icons) set (MIT, Bas Milius), so the uploader is probably not the author (files not compared). If ever wanted, take them from upstream with its MIT notice |

## Lottie Simple License (FL 9.13.21)

The licence requires distributed files to carry these terms. Text as published at
<https://lottiefiles.com/page/license>, retrieved 2026-12-08:

> Copyright © 2021 Design Barn Inc.
>
> Permission is hereby granted, free of charge, to any person obtaining a copy of the public animation files available
> for download at the LottieFiles site (“Files”) to download, reproduce, modify, publish, distribute, publicly display,
> and publicly digitally perform such Files, including for commercial purposes, provided that any display, publication,
> performance, or distribution of Files must contain (and be subject to) the same terms and conditions of this license.
> Modifications to Files are deemed derivative works and must also be expressly distributed under the same terms and
> conditions of this license. You may not purport to impose any additional or different terms or conditions on, or apply
> any technical measures that restrict exercise of, the rights granted under this license. This license does not include
> the right to collect or compile Files from LottieFiles to replicate or develop a similar or competing service.
>
> Use of Files without attributing the creator(s) of the Files is permitted under this license, though attribution is
> strongly encouraged. If attributions are included, such attributions should be visible to the end user.
>
> FILES ARE PROVIDED “AS IS”, WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE
> WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. EXCEPT TO THE EXTENT REQUIRED BY
> APPLICABLE LAW, IN NO EVENT WILL THE CREATOR(S) OF FILES OR DESIGN BARN, INC. BE LIABLE ON ANY LEGAL THEORY FOR ANY
> SPECIAL, INCIDENTAL, CONSEQUENTIAL, PUNITIVE, OR EXEMPLARY DAMAGES ARISING OUT OF THIS LICENSE OR THE USE OF SUCH
> FILES.
