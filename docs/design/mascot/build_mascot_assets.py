#!/usr/bin/env python3
"""Build Skwirl's Android mascot, launcher and splash assets from the owner-approved illustration sheets.

Reproducible: `python3 build_mascot_assets.py <five-weather-sheet.png> <four-poses-sheet.png> <out-dir>`
Needs Pillow, numpy and scipy (a throwaway venv is fine). Writes RGBA PNGs; `cwebp` converts them afterwards
(see README.md next to this script). The source sheets stay untouched in `source/`.

Matting: the sheets are flat illustrations on paper white. Every pixel reachable from the sheet border through light
pixels is background; it gets a smoothstep alpha on its "ink" amount and its colour is un-blended from white, so
anti-aliased outlines, the ground shadow and the ice puddle stay soft on any background. Interior whites (eyes,
highlights) are enclosed by linework and stay opaque.
"""

import os
import sys

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage as ndi
from scipy.spatial import ConvexHull

T_LO, T_HI = 5, 42  # paper-white ink ramp (0..255 distance from white)
CANVAS = (460, 600)  # shared pose canvas, sheet-1 scale: every pose stands on the same baseline
BASE_MARGIN = 8
SHEET2_SCALE = 0.765  # sheet 2 is drawn ~1.31x larger; match sheet-1 body height (cap to feet = 403 px)
# White snow resting on the acorn cap touches the outline; fill those patches as solid convex shapes (sheet-1 px).
SNOW_PATCHES = [(783, 310, 862, 352), (746, 378, 770, 400)]
ICON_SIZES = [("mdpi", 108), ("hdpi", 162), ("xhdpi", 216), ("xxhdpi", 324), ("xxxhdpi", 432)]
# Launcher bust: welcome pose scale and the source point (sheet-2 px) placed at the 108 dp canvas centre.
ICON_SCALE, ICON_CX, ICON_CY = 0.76, 262, 388
# Platform splash without an icon background: 288 dp canvas, content inside a 192 dp circle.
SPLASH_SIZES = [("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)]
SPLASH_DP, SPLASH_DISC_DP = 288, 192
# Splash scene in dp from the disc centre (+y down). The planet is a large circle whose top is the hill.
PLANET_CY, PLANET_R, MASCOT_DP, MASCOT_DX, MASCOT_SINK = 156, 104, 126, -6, 5
PLANET_DAY = ((86, 176, 72, 255), (150, 214, 110, 255), (64, 146, 62, 255))  # hill, lit rim, shade
PLANET_NIGHT = ((44, 104, 78, 255), (78, 142, 104, 255), (32, 82, 64, 255))
ACORNS = [(-44, 70), (34, 76), (56, 66)]
ACORN_CAP, ACORN_NUT = (120, 72, 36, 255), (214, 140, 62, 255)
SUN, SUN_COLOUR, SUN_GLOW = (60, -48, 14), (255, 214, 102, 255), (255, 236, 170)
CLOUD, CLOUD_COLOUR = [(-62, -22, 9), (-51, -27, 12), (-39, -21, 9), (-52, -18, 9)], (255, 255, 255, 235)
MOON, MOON_COLOUR = (60, -48, 13), (255, 240, 200, 255)
STARS, STAR_COLOUR = [(-58, -34, 1.6), (-36, -62, 1.2), (14, -74, 1.4), (70, -12, 1.2), (-72, 4, 1.0)], (255, 248, 225, 255)


def matte(rgb, protect=()):
    a = rgb.astype(np.float32)
    d = 255 - a.min(axis=2)
    light = d < T_HI
    lab, _ = ndi.label(light)
    border = np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))
    bg = np.isin(lab, border[border > 0])
    # Large enclosed paper-white gaps (between a held prop and the body) are background too; eye highlights are small.
    for i, sl in enumerate(ndi.find_objects(lab)):
        if sl is None or (i + 1) in border:
            continue
        comp = lab[sl] == i + 1
        if comp.sum() > 1500 and np.median(d[sl][comp]) < 8:
            bg[sl] |= comp
    near = ndi.binary_dilation(bg, iterations=1)
    alpha = np.ones(d.shape, np.float32)
    ramp = np.clip((d - T_LO) / (T_HI - T_LO), 0, 1)
    ramp = ramp * ramp * (3 - 2 * ramp)
    alpha[near] = np.minimum(alpha[near], ramp[near])
    alpha[bg & (d <= T_LO)] = 0
    for x0, y0, x1, y1 in protect:
        box = alpha[y0:y1, x0:x1]
        pts = np.argwhere(box > 0.5)
        hull = ConvexHull(pts)
        mask = Image.new("L", (x1 - x0, y1 - y0), 0)
        ImageDraw.Draw(mask).polygon([tuple(p[::-1]) for p in pts[hull.vertices]], fill=255)
        box[np.asarray(mask) > 0] = 1.0
    safe = np.maximum(alpha, 1e-3)[..., None]
    col = np.clip((a - (1 - alpha[..., None]) * 255) / safe, 0, 255)
    return np.dstack([col, alpha * 255]).astype(np.uint8), alpha


def isolate(path, names, protect):
    """Yield (name, native RGBA crop, crop box, body slice) for each pose on a sheet."""
    rgba, alpha = matte(np.asarray(Image.open(path).convert("RGB")), protect)
    solid = alpha > 0.08
    lab, n = ndi.label(solid, structure=np.ones((3, 3)))
    sizes = ndi.sum(solid, lab, range(1, n + 1))
    objs = ndi.find_objects(lab)
    bodies = sorted([i for i in range(n) if sizes[i] > 60000], key=lambda i: objs[i][1].start)
    assert len(bodies) == len(names), (path, len(bodies))

    def owner(i):
        cx = (objs[i][1].start + objs[i][1].stop) / 2

        def dist(b):
            bs = objs[b][1]
            return 0 if bs.start <= cx <= bs.stop else min(abs(cx - bs.start), abs(cx - bs.stop))

        return min(bodies, key=dist)

    owners = {i: owner(i) for i in range(n) if sizes[i] >= 6}
    for name, b in zip(names, bodies):
        keep = np.isin(lab, [i + 1 for i, o in owners.items() if o == b])
        keep = ndi.binary_dilation(keep, iterations=2)
        pose = rgba.copy()
        pose[..., 3] = np.where(keep, pose[..., 3], 0)
        ys, xs = np.nonzero(pose[..., 3] > 2)
        box = (xs.min(), ys.min(), xs.max() + 1, ys.max() + 1)
        yield name, Image.fromarray(pose).crop(box), box, objs[b]


def split_poses(path, names, scale, protect, out):
    for name, img, box, bsl in isolate(path, names, protect):
        if scale != 1.0:
            img = img.resize((round(img.width * scale), round(img.height * scale)), Image.LANCZOS)
        body_cx = ((bsl[1].start + bsl[1].stop) / 2 - box[0]) * scale
        feet = (bsl[0].stop - box[1]) * scale
        canvas = Image.new("RGBA", CANVAS, (0, 0, 0, 0))
        ox, oy = round(CANVAS[0] / 2 - body_cx), round(CANVAS[1] - BASE_MARGIN - feet)
        assert ox >= 0 and oy >= 0 and ox + img.width <= CANVAS[0], (name, ox, oy, img.size)
        canvas.alpha_composite(img, (ox, oy))
        canvas.save(os.path.join(out, f"mascot_{name}.png"))
        print(f"pose {name}: crop {tuple(int(v) for v in box)} scale {scale} at {(ox, oy)}")


def launcher(path, out):
    _, src, box, _ = next(isolate(path, ["welcome", "rain", "hot", "cold"], ()))
    cx, cy = ICON_CX - box[0], ICON_CY - box[1]
    for density, size in ICON_SIZES:
        s = ICON_SCALE * size / 432  # the scale is authored at xxxhdpi (4 px per dp)
        big = src.resize((round(src.width * s), round(src.height * s)), Image.LANCZOS)
        fg = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        fg.paste(big, (round(size / 2 - cx * s), round(size / 2 - cy * s)), big)
        fg.save(os.path.join(out, f"launcher_fg_{density}.png"))
        # Themed icon: a one-colour stencil; dark linework, pupils and mouth are cut out so the face stays readable.
        a = np.asarray(fg).astype(np.float32)
        lum = 0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]
        cut = np.clip((150 - lum) / 70, 0, 1)
        mono = np.zeros_like(a)
        mono[..., :3] = 255
        mono[..., 3] = a[..., 3] * (1 - cut)
        Image.fromarray(mono.astype(np.uint8)).save(os.path.join(out, f"launcher_mono_{density}.png"))


def splash(out):
    """Splash icon (V-002): the full Welcome pose waving from the top of a tiny grassy planet, sun or moon behind.

    The platform masks a background-less splash icon to a 192 dp circle on a 288 dp canvas and shows it on
    `windowSplashScreenBackground`. Only the planet, the sky props and the mascot are drawn; the sky itself is the
    window colour, so the circle edge is invisible except where it rounds the planet off. Day and night variants.
    """
    pose = Image.open(os.path.join(out, "mascot_welcome.png"))
    for night in (False, True):
        for density, k in SPLASH_SIZES:
            ss = 3  # supersampling for the drawn shapes
            px = k * ss  # pixels per dp while drawing
            size, disc = round(SPLASH_DP * k), round(SPLASH_DISC_DP * k)
            d = disc * ss
            art = Image.new("RGBA", (d, d), (0, 0, 0, 0))
            draw = ImageDraw.Draw(art)
            c = d / 2

            def circle(cx, cy, r, fill):
                draw.ellipse((c + (cx - r) * px, c + (cy - r) * px, c + (cx + r) * px, c + (cy + r) * px), fill=fill)

            if night:
                circle(*MOON, MOON_COLOUR)
                circle(MOON[0] + 7, MOON[1] - 5, MOON[2] * 0.86, (0, 0, 0, 0))  # crescent bite
                for x, y, r in STARS:
                    circle(x, y, r, STAR_COLOUR)
            else:
                for i in range(12, 0, -1):  # soft glow rings
                    circle(SUN[0], SUN[1], SUN[2] * (1 + i * 0.09), SUN_GLOW + (round(70 * (1 - i / 12) ** 2),))
                circle(*SUN, SUN_COLOUR)
                for x, y, r in CLOUD:
                    circle(x, y, r, CLOUD_COLOUR)
            hill, rim, dark = PLANET_NIGHT if night else PLANET_DAY
            circle(0, PLANET_CY, PLANET_R + 3, rim)  # lit rim
            circle(0, PLANET_CY + 2, PLANET_R, hill)
            circle(-34, PLANET_CY + 30, PLANET_R * 0.72, dark)  # shade on the far side
            for x, y in ACORNS:  # nut, cap, stalk
                draw.ellipse((c + (x - 3.2) * px, c + (y - 1) * px, c + (x + 3.2) * px, c + (y + 6.5) * px), fill=ACORN_NUT)
                draw.chord((c + (x - 4) * px, c + (y - 3.5) * px, c + (x + 4) * px, c + (y + 3) * px), 180, 360, fill=ACORN_CAP)
                draw.rectangle((c + (x - 0.5) * px, c + (y - 5) * px, c + (x + 0.5) * px, c + (y - 3) * px), fill=ACORN_CAP)
            art = art.resize((disc, disc), Image.LANCZOS)

            # Mascot: canvas scaled so cap-to-feet is MASCOT_DP, feet on the hill top.
            s = MASCOT_DP * k / 403
            big = pose.resize((round(pose.width * s), round(pose.height * s)), Image.LANCZOS)
            feet = (CANVAS[1] - BASE_MARGIN) * s
            hill_top = disc / 2 + (PLANET_CY - PLANET_R + MASCOT_SINK) * k  # shadow sits on the grass
            art.alpha_composite(big, (round(disc / 2 - big.width / 2 + MASCOT_DX * k), round(hill_top - feet)))

            mask = Image.new("L", (d, d), 0)
            ImageDraw.Draw(mask).ellipse((0, 0, d - 1, d - 1), fill=255)
            alpha = np.minimum(np.asarray(art)[..., 3], np.asarray(mask.resize((disc, disc), Image.LANCZOS)))
            art.putalpha(Image.fromarray(alpha))
            canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
            canvas.alpha_composite(art, ((size - disc) // 2, (size - disc) // 2))
            canvas.save(os.path.join(out, f"splash_icon{'_night' if night else ''}_{density}.png"))


def main():
    sheet1, sheet2, out = sys.argv[1:4]
    os.makedirs(out, exist_ok=True)
    split_poses(sheet1, ["sunny", "windy", "snow", "ice", "cloudy"], 1.0, SNOW_PATCHES, out)
    split_poses(sheet2, ["welcome", "rain", "hot", "cold"], SHEET2_SCALE, (), out)
    launcher(sheet2, out)
    splash(out)


if __name__ == "__main__":
    main()
