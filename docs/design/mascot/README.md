# Skwirl mascot (V-001)

The official, owner-approved Skwirl mascot: a warm orange squirrel with an acorn cap and a yellow backpack. The owner
supplied the two illustration sheets in `source/` and approved them as the mascot. Tone: happy, warm and a little funny,
but professional. These sheets replace the provisional D-005 vector mark everywhere: in-app, on the launcher icon and on
the splash.

## Sources (kept unchanged)

| File | Poses (left to right) | Size | SHA-256 |
|---|---|---|---|
| `source/skwirl-mascot-sheet-weather.png` | Sunny, Windy, Snow, Ice, Cloudy | 1672 × 941 | `8fc0753e7320f751eb3ea8c70bb15bd29bf77157c3944dc764f9d28ae5ddaabc` |
| `source/skwirl-mascot-sheet-poses.png` | Welcome, Rain, Hot, Cold | 1672 × 941 | `45d6e16c8880a176da7a540ffd13542f372b9372633a709f7c1c694dd51c20f3` |

Never edit these sheets. Derive every app asset from them with `build_mascot_assets.py`.

## Shipped assets

| Asset | Location | Format |
|---|---|---|
| 9 poses (`welcome`, `sunny`, `windy`, `snow`, `ice`, `cloudy`, `rain`, `hot`, `cold`) | `core/designsystem/src/main/res/drawable-nodpi/skwirl_mascot_<pose>.webp` | 460 × 600 RGBA WebP, q 88, lossless-quality alpha |
| Launcher foreground (adaptive, 108 dp) | `app/src/main/res/mipmap-<density>/ic_launcher_foreground.webp` | RGBA WebP q 90, mdpi … xxxhdpi |
| Launcher monochrome (themed icon) | `app/src/main/res/mipmap-<density>/ic_launcher_monochrome.webp` | Lossless WebP, white stencil |
| Launcher background | `app/src/main/res/drawable/ic_launcher_background.xml` | Vector sky gradient with a warm glow |
| Splash icon (288 dp canvas, 192 dp disc; V-002) | `app/src/main/res/drawable-<density>/splash_icon.webp`, night variant in `drawable-night-<density>/` | RGBA WebP q 90, mdpi … xxxhdpi |
| Splash wordmark "Skwirl" (200 × 80 dp branding image; V-002) | `app/src/main/res/drawable/splash_wordmark.xml` | VectorDrawable, one path per letter, fill `@color/splash_wordmark` |

Every pose shares one 460 × 600 canvas, with the feet on the same baseline 8 px above the bottom edge and the body
centred. Poses therefore swap in place (`Crossfade`) without the layout moving. `SKWIRL_MASCOT_ASPECT` in
`SkwirlMascot.kt` is that canvas ratio.

## Rebuild

```bash
python3 -m venv /tmp/mascot-venv && /tmp/mascot-venv/bin/pip install pillow numpy scipy
/tmp/mascot-venv/bin/python docs/design/mascot/build_mascot_assets.py \
  docs/design/mascot/source/skwirl-mascot-sheet-weather.png docs/design/mascot/source/skwirl-mascot-sheet-poses.png /tmp/mascot-out
# poses
for p in welcome sunny windy snow ice cloudy rain hot cold; do
  cwebp -q 88 -alpha_q 100 -m 6 -sharp_yuv -exact /tmp/mascot-out/mascot_$p.png \
    -o core/designsystem/src/main/res/drawable-nodpi/skwirl_mascot_$p.webp
done
# launcher and splash
for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  cwebp -q 90 -alpha_q 100 -m 6 -sharp_yuv -exact /tmp/mascot-out/launcher_fg_$d.png -o app/src/main/res/mipmap-$d/ic_launcher_foreground.webp
  cwebp -lossless -exact /tmp/mascot-out/launcher_mono_$d.png -o app/src/main/res/mipmap-$d/ic_launcher_monochrome.webp
  cwebp -q 90 -alpha_q 100 -m 6 -sharp_yuv -exact /tmp/mascot-out/splash_icon_$d.png -o app/src/main/res/drawable-$d/splash_icon.webp
  cwebp -q 90 -alpha_q 100 -m 6 -sharp_yuv -exact /tmp/mascot-out/splash_icon_night_$d.png -o app/src/main/res/drawable-night-$d/splash_icon.webp
done
# splash wordmark (needs fontTools in the venv)
/tmp/mascot-venv/bin/pip install fonttools
/tmp/mascot-venv/bin/python docs/design/mascot/build_wordmark.py \
  core/designsystem/src/main/res/font/skwirl_fraunces.ttf app/src/main/res/drawable/splash_wordmark.xml
```

The script is deterministic: the same sheets give byte-identical PNGs.

- **Matting.** The sheets are flat illustrations on paper white. Background is the light area connected to the sheet
  border, plus large enclosed paper-white gaps. Its alpha follows a smoothstep on the ink amount, and the colour is
  un-blended from white, so outlines, the ground shadow and the ice puddle stay soft on any background. Small enclosed
  whites (eyes, highlights) stay opaque. Snow that rests on the acorn cap touches the outline, so two hand-picked
  patches are filled as convex shapes (`SNOW_PATCHES`).
- **Isolation.** Each pose is the largest connected body on its sheet. Smaller props (sun, cloud, snowflakes, wind
  lines) belong to the nearest body.
- **Scale.** Sheet 2 is drawn about 1.31× larger than sheet 1, so it is scaled by 0.765 to match (cap to feet = 403 px).
- **Launcher.** A bust of the Welcome pose (`ICON_SCALE`, `ICON_CX`, `ICON_CY`) on the sky gradient. The ears and wave
  sit inside the 66 dp safe zone.
- **Splash (V-002).** The owner wanted the whole squirrel, not the round icon. The splash shows the full Welcome pose
  waving from the top of a tiny grassy planet with acorns. By day there is a sun and a cloud; at night, a crescent
  moon and stars (`splash()`, `PLANET_*`, `SUN`, `MOON`, `STARS`). The platform masks a background-less splash icon to
  a 192 dp circle, so the scene is drawn inside that circle on a transparent ground. The sky is the splash background
  itself (`@color/splash_background`: day blue `#4FA8F2`, night navy `#16234D`), so the circle edge never shows. The
  wordmark below it is set in Fraunces by `build_wordmark.py`. It is ink `#0B1A40` on day blue (6.6:1) and cream
  `#FFF0C8` on navy (13.4:1). The platform caps the icon at 192 dp, so the bigger scene is the welcome meadow in the
  app (see Motion).
  - The exit (`SplashExit.kt`) is a 220 ms hop and grow of the icon under a 260 ms fade. It starts when the first frame
    is ready, so it adds no wait before the app can be used. It is skipped when animations are off.
  - Mobbin references checked for splash composition: Duolingo, Yazio, Octopus Energy, Keeta, Wolt and Yami (a
    mascot or brand art centred on a brand-colour field, with the wordmark low).


## Pose selection (deterministic)

`mascotPoseFor` in `feature/weather/.../dashboard/MascotPoseSelector.kt` applies these rules in order (tests:
`MascotPoseSelectorTest`):

1. Freezing drizzle or freezing rain → Ice.
2. Snow or snow showers → Snow.
3. Drizzle, rain, showers or thunderstorm → Ice at or below 0 °C (air temperature), otherwise Rain.
4. Gusts ≥ 50 km/h or wind ≥ 30 km/h → Windy.
5. Felt temperature ≥ 28 °C, by day only → Hot.
6. Felt temperature ≤ 3 °C → Cold.
7. Clear or partly cloudy, by day only → Sunny.
8. Overcast or fog → Cloudy.
9. Anything else (a clear night, an unknown code) → Welcome.

Each pose has a short EN/HR line (`weather_mascot_*`). The dashboard shows it as a speech bubble, and TalkBack reads it.
The artwork itself is decorative.

## Where it appears

| Place | Pose | Size |
|---|---|---|
| Dashboard hero, standing on the sheet's top edge (current conditions only; not with large text) | weather-aware | 140 dp compact, 184 dp medium/expanded |
| Welcome (no place) | Welcome, standing on the welcome meadow (V-002) | 228 dp in a 240 dp scene (if the viewport has room and text is not large) |
| Search idle | Welcome | 136 dp |
| Search with no results | Cloudy | 136 dp |
| Launcher icon, themed icon | Welcome bust | platform sizes |
| Splash | Welcome, full body on a tiny planet | 192 dp platform disc |

## Motion

- **Entrance.** A 300 ms fade and an 8 dp rise, once per place.
- **Pose change.** A crossfade (`motionStandard`).
- **Idle.** Each new pose gets one 4.8 s idle and then holds still, so it needs no pause control under WCAG 2.2.2. The
  idle is a breath bob for every pose, plus a sway for Windy, a lean into the wave for Welcome, and a shiver for
  Cold and Ice.
- **Tap (V-003, dashboard only).** The hero mascot is a button ("Skwirl the squirrel", action "chat"). The first two
  taps get a reply each and a 280 ms squash. The third starts a short act: five lines, 1.8 s each, with one 900 ms
  hop and spin at the start. Then the weather remark comes back. A single reply gives way after 6 s. Under reduced
  motion the lines still play, without the squash or spin. The remark is a polite live region while the mascot
  chats, so TalkBack reads each line. See `MascotChatter.kt` and `MascotAntics.kt`.
- All motion runs in `graphicsLayer`, with no recomposition per frame. It pauses off screen and is skipped under
  reduced motion.

## Licence

Owner-supplied original artwork, approved by the owner for Skwirl (V-001, 2026-12-09). No third-party artwork. The
derived WebP assets and the build script are part of the Skwirl repository.
