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
# Launcher/splash sky (kept in step with drawable/ic_launcher_background.xml): top, bottom, warm glow (centre, radius).
SKY_TOP, SKY_BOTTOM, SKY_GLOW = (62, 142, 219), (150, 200, 243), (255, 226, 181)
GLOW_X, GLOW_Y, GLOW_R, GLOW_MAX = 0.78, 0.2, 0.45, 0.85
# Platform splash without an icon background: 288 dp canvas, content inside a 192 dp circle (we draw the sky disc).
SPLASH_SIZES = [("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)]
SPLASH_DP, SPLASH_DISC_DP = 288, 192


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


def sky(size):
    """The launcher sky as an RGB array; the vector background approximates the glow falloff with four stops."""
    yy, xx = np.mgrid[0:size, 0:size] / size
    g = np.array(SKY_TOP) + (np.array(SKY_BOTTOM) - np.array(SKY_TOP)) * yy[..., None]
    r = np.sqrt((xx - GLOW_X) ** 2 + (yy - GLOW_Y) ** 2) / GLOW_R
    w = np.clip(1 - r, 0, 1)[..., None] ** 1.6 * GLOW_MAX
    return g * (1 - w) + np.array(SKY_GLOW) * w


def splash(path, out):
    """Splash icon: the launcher composition (72 dp visible) scaled into the 192 dp disc, sky included."""
    _, src, box, _ = next(isolate(path, ["welcome", "rain", "hot", "cold"], ()))
    cx, cy = ICON_CX - box[0], ICON_CY - box[1]
    for density, k in SPLASH_SIZES:
        size, disc = round(SPLASH_DP * k), round(SPLASH_DISC_DP * k)
        s = ICON_SCALE / 4 * k * SPLASH_DISC_DP / 72
        big = src.resize((round(src.width * s), round(src.height * s)), Image.LANCZOS)
        art = Image.fromarray(np.dstack([sky(disc), np.full((disc, disc), 255)]).astype(np.uint8), "RGBA")
        art.alpha_composite(big, (round(disc / 2 - cx * s), round(disc / 2 - cy * s)))
        ss = 4  # anti-aliased disc edge
        mask = Image.new("L", (disc * ss, disc * ss), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, disc * ss - 1, disc * ss - 1), fill=255)
        art.putalpha(mask.resize((disc, disc), Image.LANCZOS))
        canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        canvas.alpha_composite(art, ((size - disc) // 2, (size - disc) // 2))
        canvas.save(os.path.join(out, f"splash_icon_{density}.png"))


def main():
    sheet1, sheet2, out = sys.argv[1:4]
    os.makedirs(out, exist_ok=True)
    split_poses(sheet1, ["sunny", "windy", "snow", "ice", "cloudy"], 1.0, SNOW_PATCHES, out)
    split_poses(sheet2, ["welcome", "rain", "hot", "cold"], SHEET2_SCALE, (), out)
    launcher(sheet2, out)
    splash(sheet2, out)


if __name__ == "__main__":
    main()
