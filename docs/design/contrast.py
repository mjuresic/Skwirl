#!/usr/bin/env python3
"""Skwirl colour tokens and WCAG 2.x contrast check (D-003).

This file is the source of truth for the hex values in docs/design/TOKENS.md.
Run from the repository root:  python3 docs/design/contrast.py
Prints the Markdown tables pasted into TOKENS.md; exits 1 if any required pair is below target.
Standard library only.
"""

import sys

# token: (light, dark)
TOKENS = {
    # Material 3 roles
    "primary": ("#8A4B0F", "#FFB779"),
    "onPrimary": ("#FFFFFF", "#4C2700"),
    "primaryContainer": ("#FFDCC0", "#6B3A07"),
    "onPrimaryContainer": ("#301400", "#FFDCC0"),
    "secondary": ("#4A5A70", "#B7C7E0"),
    "onSecondary": ("#FFFFFF", "#213145"),
    "secondaryContainer": ("#D6E2F5", "#37475D"),
    "onSecondaryContainer": ("#0F1C2E", "#D6E2F5"),
    "tertiary": ("#1F5F8B", "#96CCF8"),
    "onTertiary": ("#FFFFFF", "#003352"),
    "tertiaryContainer": ("#CDE5FF", "#004A74"),
    "onTertiaryContainer": ("#001D32", "#CDE5FF"),
    "error": ("#A8101F", "#FFB4AB"),
    "onError": ("#FFFFFF", "#690005"),
    "errorContainer": ("#F9DEDC", "#93000A"),
    "onErrorContainer": ("#410E0B", "#FFDAD6"),
    "background": ("#F8F9FC", "#0F131A"),
    "onBackground": ("#171C26", "#E2E5EC"),
    "surface": ("#F8F9FC", "#0F131A"),
    "onSurface": ("#171C26", "#E2E5EC"),
    "surfaceVariant": ("#E0E4EC", "#3A4150"),
    "onSurfaceVariant": ("#424A59", "#C2C8D3"),
    "surfaceDim": ("#D8DBE2", "#0F131A"),
    "surfaceBright": ("#F8F9FC", "#353A45"),
    "surfaceContainerLowest": ("#FFFFFF", "#0A0D13"),
    "surfaceContainerLow": ("#F2F4F8", "#171B23"),
    "surfaceContainer": ("#ECEEF3", "#1B2029"),
    "surfaceContainerHigh": ("#E6E9EF", "#262A34"),
    "surfaceContainerHighest": ("#E0E4EC", "#30353F"),
    "outline": ("#656D7C", "#9199A8"),
    "outlineVariant": ("#C2C8D3", "#424A59"),
    "inverseSurface": ("#2C313B", "#E2E5EC"),
    "inverseOnSurface": ("#EFF1F6", "#2C313B"),
    "inversePrimary": ("#FFB779", "#8A4B0F"),
    "surfaceTint": ("#8A4B0F", "#FFB779"),
    "scrim": ("#000000", "#000000"),
    # Hazard severity (extended colours)
    "hazardLow": ("#00605A", "#6FD8CE"),
    "hazardLowContainer": ("#C4ECE6", "#00504A"),
    "onHazardLowContainer": ("#00201E", "#C4ECE6"),
    "hazardCaution": ("#665200", "#EBCB45"),
    "hazardCautionContainer": ("#FFE580", "#524300"),
    "onHazardCautionContainer": ("#201A00", "#FFE89A"),
    "hazardHigh": ("#A8101F", "#FFA9A3"),
    "hazardHighContainer": ("#FFDAD7", "#8C0F1B"),
    "onHazardHighContainer": ("#410006", "#FFDAD7"),
    "hazardUnknown": ("#565265", "#C8C2DB"),
    "hazardUnknownContainer": ("#E5E0F2", "#454154"),
    "onHazardUnknownContainer": ("#1C192B", "#E5E0F2"),
    # Daily temperature range bar
    "rangeTrack": ("#7F8795", "#69717F"),
    "rangeFill": ("#5A2E00", "#FFD9B8"),
    "rangeMarkerCore": ("#171C26", "#FFFFFF"),
    "rangeMarkerRing": ("#F8F9FC", "#0F131A"),
}

SURFACES = [
    "background",
    "surface",
    "surfaceDim",
    "surfaceBright",
    "surfaceContainerLowest",
    "surfaceContainerLow",
    "surfaceContainer",
    "surfaceContainerHigh",
    "surfaceContainerHighest",
    "surfaceVariant",
]
HAZARDS = ["Low", "Caution", "High", "Unknown"]
# Range bars sit only on these.
BAR_SURFACES = ["surface", "surfaceContainerLow"]

# --- Visual direction v2 (VISUAL_DIRECTION.md) -------------------------------------------------------------------
# Printed in their own tables, not in "Token values": ColorTokensTest matches every 3-column token row in TOKENS.md
# against Color.kt, so these join that test only when W-009 adds them to Kotlin (and extends the test).

# token: (light, dark)
EXTRA_TOKENS = {
    # Foreground on the atmosphere band. Fixed per theme (not per condition), so status-bar icons follow the theme.
    "heroOn": ("#14181F", "#F6F3EE"),
    "heroOnVariant": ("#363E4C", "#C9CFD9"),
    "heroAccent": ("#8A4B0F", "#FFB779"),  # = primary; degree glyph and focus ring on the atmosphere
    # Content sheet and its tiles. Each must equal an existing surface so every "all surfaces" text pair carries over.
    "sheet": ("#FFFFFF", "#171B23"),  # = surfaceContainerLowest (light) / surfaceContainerLow (dark)
    "tile": ("#F2F4F8", "#262A34"),  # = surfaceContainerLow (light) / surfaceContainerHigh (dark)
    "sheetEdge": ("#FFFFFF", "#2A303B"),  # 1 dp top hairline, decorative
    # Hourly chart
    "chartTempLine": ("#8A4B0F", "#FFB779"),  # = primary: temperature is always acorn
    "chartPrecipBar": ("#2C6E9E", "#7DBFF0"),
    "chartGrid": ("#E3E6EC", "#2C323D"),  # baseline and hour ticks, decorative
}

# Condition x daypart gradient stops: (light, dark). The bottom stop is always `background`.
# Geometry: vertical linear top (0) -> mid (0.55) -> background (1.0) over the atmosphere box; optional radial glow
# centred at (85 % width, 0), radius 70 % of width, fading to the linear gradient underneath.
ATMOSPHERES = {
    "clear": {
        "day": {"top": ("#A6CFF4", "#163E6B"), "mid": ("#D5E8F8", "#132E4B"), "glow": ("#FFE2B5", "#215287")},
        "night": {"top": ("#BCC1E8", "#151B42"), "mid": ("#DEE0F3", "#11162E"), "glow": ("#E9E6FB", "#2A3060")},
    },
    "partlyCloudy": {
        "day": {"top": ("#B6CEE6", "#24425F"), "mid": ("#DBE5F0", "#172B40"), "glow": ("#FBE6C8", "#2A4C6D")},
        "night": {"top": ("#C2C5DE", "#1C2241"), "mid": ("#E0E2EE", "#141A2F"), "glow": None},
    },
    "cloudy": {
        "day": {"top": ("#C4CBD5", "#2E3946"), "mid": ("#E1E5EB", "#1D252F"), "glow": None},
        "night": {"top": ("#C7CAD7", "#20242F"), "mid": ("#E2E4EB", "#171B24"), "glow": None},
    },
    "fog": {
        "day": {"top": ("#D6D8DB", "#363B42"), "mid": ("#E9EAEC", "#23272D"), "glow": None},
        "night": {"top": ("#D2D3DA", "#25282E"), "mid": ("#E6E7EB", "#1A1D23"), "glow": None},
    },
    "rain": {
        "day": {"top": ("#AFC0D3", "#1F3651"), "mid": ("#D7DFE9", "#152438"), "glow": None},
        "night": {"top": ("#B3BAD2", "#16223B"), "mid": ("#D9DCE9", "#11192B"), "glow": None},
    },
    "snow": {
        "day": {"top": ("#DAE5F2", "#2F4962"), "mid": ("#EDF2F8", "#1E3042"), "glow": None},
        "night": {"top": ("#D3D8EB", "#202B42"), "mid": ("#E8EAF4", "#171F30"), "glow": None},
    },
    "thunderstorm": {
        "day": {"top": ("#BAB3D0", "#352E52"), "mid": ("#DCD9E8", "#221D36"), "glow": None},
        "night": {"top": ("#B4ACCD", "#241B3D"), "mid": ("#D9D5E7", "#19142B"), "glow": None},
    },
    "unknown": {
        "day": {"top": ("#E0E4EC", "#30353F"), "mid": ("#ECEEF3", "#1B2029"), "glow": None},
        "night": {"top": ("#E0E4EC", "#30353F"), "mid": ("#ECEEF3", "#1B2029"), "glow": None},
    },
}
# (foreground, minimum, use) checked over every sampled colour of every atmosphere.
ATMOSPHERE_FOREGROUNDS = [
    ("heroOn", 4.5, "temperature, condition, feels-like, H/L, place, app bar icons"),
    ("heroOnVariant", 4.5, "local time, provenance"),
    ("heroAccent", 3.0, "degree glyph (decorative), focus ring"),
]
SAMPLES = 24  # interpolation steps per gradient segment

TEXT = 4.5
GRAPHIC = 3.0


def required_pairs():
    """(foreground, [backgrounds], minimum, use). A row reports the worst background."""
    rows = []
    for role in ("Primary", "Secondary", "Tertiary", "Error"):
        low = role.lower()
        rows.append((f"on{role}", [low], TEXT, f"text/icon on filled {low}"))
        rows.append((f"on{role}Container", [f"{low}Container"], TEXT, f"text/icon on {low} container"))
    rows += [
        ("onBackground", ["background"], TEXT, "body text"),
        ("onSurface", SURFACES, TEXT, "body text, values"),
        ("onSurfaceVariant", SURFACES, TEXT, "secondary text, icons"),
        ("primary", SURFACES, TEXT, "text button, link, focus ring, control"),
        ("secondary", SURFACES, TEXT, "secondary emphasis text"),
        ("tertiary", SURFACES, TEXT, "precipitation icon and %"),
        ("error", SURFACES, TEXT, "inline error text"),
        ("outline", SURFACES, GRAPHIC, "field and control borders"),
        ("inverseOnSurface", ["inverseSurface"], TEXT, "snackbar text"),
        ("inversePrimary", ["inverseSurface"], TEXT, "snackbar action"),
    ]
    for h in HAZARDS:
        rows += [
            (f"hazard{h}", SURFACES, TEXT, f"{h.upper()} icon, label, badge border"),
            (f"hazard{h}", [f"hazard{h}Container"], GRAPHIC, f"{h.upper()} icon inside badge"),
            (f"onHazard{h}Container", [f"hazard{h}Container"], TEXT, f"{h.upper()} badge text"),
        ]
    rows += [
        ("rangeFill", ["rangeTrack"], GRAPHIC, "bar against track"),
        ("rangeFill", BAR_SURFACES, GRAPHIC, "bar against screen"),
        ("rangeTrack", BAR_SURFACES, GRAPHIC, "track against screen"),
        ("rangeMarkerCore", ["rangeMarkerRing"], GRAPHIC, "marker dot inside ring"),
        ("rangeMarkerRing", ["rangeFill"], GRAPHIC, "marker ring against bar"),
        ("rangeMarkerRing", ["rangeTrack"], GRAPHIC, "marker ring against track"),
        ("rangeMarkerCore", BAR_SURFACES, GRAPHIC, "marker dot against screen"),
        # Visual direction v2: data on the content sheet
        ("rangeFill", ["sheet"], GRAPHIC, "range bar against sheet"),
        ("rangeTrack", ["sheet"], GRAPHIC, "range track against sheet"),
        ("rangeMarkerCore", ["sheet"], GRAPHIC, "marker dot against sheet"),
        ("chartTempLine", ["sheet"], GRAPHIC, "hourly temperature curve"),
        ("chartPrecipBar", ["sheet"], GRAPHIC, "precipitation probability bar"),
        # The now-marker is a `sheet`-coloured ring around a `rangeMarkerCore` dot (dot vs ring = dot vs sheet, above).
        ("sheet", ["chartTempLine"], GRAPHIC, "now-marker ring against curve"),
    ]
    return rows


# Reported for transparency, no target: these never carry information on their own.
DECORATIVE = [
    ("outlineVariant", "surface", "dividers"),
    ("surfaceContainerHigh", "surface", "skeleton block, tile fill"),
    ("secondaryContainer", "surface", "banner fill, nav indicator"),
    ("hazardCautionContainer", "surface", "badge fill (border is hazard colour)"),
    ("sheet", "background", "sheet against screen ground"),
    ("tile", "sheet", "detail tile fill"),
    ("sheetEdge", "sheet", "sheet top hairline"),
    ("chartGrid", "sheet", "chart baseline and ticks"),
]


def luminance(hex_colour):
    channels = [int(hex_colour[i : i + 2], 16) / 255 for i in (1, 3, 5)]
    r, g, b = [c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in channels]
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def ratio(a, b):
    high, low = sorted((luminance(a), luminance(b)), reverse=True)
    return (high + 0.05) / (low + 0.05)


def floor2(value):
    """Truncate so a printed value never rounds up past a threshold."""
    return f"{int(value * 100) / 100:.2f}"


def colour(name, theme):
    return (TOKENS[name] if name in TOKENS else EXTRA_TOKENS[name])[theme]


def worst(foreground, backgrounds, theme):
    return min((ratio(colour(foreground, theme), colour(bg, theme)), bg) for bg in backgrounds)


def mix(a, b, t):
    """sRGB interpolation, as Android gradients interpolate (unpremultiplied, gamma-encoded, opaque stops)."""
    ca = [int(a[i : i + 2], 16) for i in (1, 3, 5)]
    cb = [int(b[i : i + 2], 16) for i in (1, 3, 5)]
    return "#" + "".join(f"{round(x + (y - x) * t):02X}" for x, y in zip(ca, cb))


def atmosphere_samples(stops, theme):
    """Every colour the atmosphere can show: the linear top -> mid -> background ramp, and the glow blended into it."""
    top, mid = stops["top"][theme], stops["mid"][theme]
    bottom = TOKENS["background"][theme]
    steps = [i / SAMPLES for i in range(SAMPLES + 1)]
    linear = [mix(top, mid, t) for t in steps] + [mix(mid, bottom, t) for t in steps]
    if stops["glow"] is None:
        return linear
    glow = stops["glow"][theme]
    return linear + [mix(glow, under, t) for under in (top, mid, bottom) for t in steps]


def check_consistency():
    for name in ("sheet", "tile"):
        for theme in (0, 1):
            value = EXTRA_TOKENS[name][theme]
            assert any(TOKENS[s][theme] == value for s in SURFACES), f"{name} must equal an existing surface"
    for name in ("heroAccent", "chartTempLine"):
        assert EXTRA_TOKENS[name] == TOKENS["primary"], f"{name} must equal primary"


def main():
    assert round(ratio("#000000", "#FFFFFF"), 2) == 21.0
    check_consistency()

    print("### Token values\n")
    print("| Token | Light | Dark |")
    print("|---|---|---|")
    for name, (light, dark) in TOKENS.items():
        print(f"| `{name}` | `{light}` | `{dark}` |")

    print("\n### Required pairs\n")
    print("For multi-background rows the ratio is the lowest across the set; its background is named.\n")
    print("| Foreground | Background | Use | Min | Light | Dark | Result |")
    print("|---|---|---|---|---|---|---|")
    failures = []
    checked = 0
    for fg, backgrounds, minimum, use in required_pairs():
        results = [worst(fg, backgrounds, theme) for theme in (0, 1)]
        checked += 2 * len(backgrounds)
        ok = all(value >= minimum for value, _ in results)
        if not ok:
            failures.append((fg, backgrounds, minimum, results))
        if len(backgrounds) == 1:
            label = f"`{backgrounds[0]}`"
            cells = [floor2(value) for value, _ in results]
        else:
            label = "all surfaces" if backgrounds == SURFACES else " / ".join(f"`{b}`" for b in backgrounds)
            cells = [f"{floor2(value)} ({bg})" for value, bg in results]
        verdict = "pass" if ok else "**FAIL**"
        print(f"| `{fg}` | {label} | {use} | {minimum} | {cells[0]} | {cells[1]} | {verdict} |")

    print("\n\"All surfaces\" = " + ", ".join(f"`{s}`" for s in SURFACES) + ".")

    print("\n### Decorative pairs (no target)\n")
    print("| Foreground | Background | Use | Light | Dark |")
    print("|---|---|---|---|---|")
    for fg, bg, use in DECORATIVE:
        light, dark = (floor2(ratio(colour(fg, t), colour(bg, t))) for t in (0, 1))
        print(f"| `{fg}` | `{bg}` | {use} | {light} | {dark} |")

    print("\n### Visual direction tokens\n")
    print("Not yet in Color.kt (W-009). `sheet` and `tile` equal existing surfaces, so every \"all surfaces\" pair applies.\n")
    print("| Token | Light | Dark | Note |")
    print("|---|---|---|---|")
    for name, (light, dark) in EXTRA_TOKENS.items():
        same = [f"`{s}`" for s in TOKENS if TOKENS[s] == (light, dark)][:2]
        if not same:
            for t, part in ((0, "light"), (1, "dark")):
                match = next((s for s in SURFACES if TOKENS[s][t] == (light, dark)[t]), None)
                if match:
                    same.append(f"`{match}` ({part})")
        note = "= " + ", ".join(same) if same else "new"
        print(f"| `{name}` | `{light}` | `{dark}` | {note} |")

    print("\n### Atmosphere gradient stops\n")
    print("Bottom stop is `background`. A glow is a radial gradient from the colour to the same colour at alpha 0.\n")
    print("| Condition | Daypart | Stop | Light | Dark |")
    print("|---|---|---|---|---|")
    for condition, parts in ATMOSPHERES.items():
        for part, stops in parts.items():
            for stop in ("top", "mid", "glow"):
                if stops[stop] is not None:
                    light, dark = stops[stop]
                    print(f"| {condition} | {part} | {stop} | `{light}` | `{dark}` |")

    print("\n### Atmosphere foreground contrast\n")
    print(f"Lowest ratio over {SAMPLES + 1} samples per gradient segment (stops, ramps and glow blends), light / dark.\n")
    header = " | ".join(f"`{fg}` ≥ {minimum}" for fg, minimum, _ in ATMOSPHERE_FOREGROUNDS)
    print(f"| Condition | Daypart | {header} | Result |")
    print("|---|---|" + "---|" * len(ATMOSPHERE_FOREGROUNDS) + "---|")
    for condition, parts in ATMOSPHERES.items():
        for part, stops in parts.items():
            cells, ok = [], True
            for fg, minimum, _ in ATMOSPHERE_FOREGROUNDS:
                values = []
                for theme in (0, 1):
                    samples = atmosphere_samples(stops, theme)
                    checked += len(samples)
                    values.append(min(ratio(EXTRA_TOKENS[fg][theme], s) for s in samples))
                if min(values) < minimum:
                    ok = False
                    failures.append((fg, condition, part, minimum, values))
                cells.append(" / ".join(floor2(v) for v in values))
            verdict = "pass" if ok else "**FAIL**"
            print(f"| {condition} | {part} | " + " | ".join(cells) + f" | {verdict} |")
    print("\nUses: " + "; ".join(f"`{fg}` {use}" for fg, _, use in ATMOSPHERE_FOREGROUNDS) + ".")

    print(f"\nChecked {checked} theme/foreground/background combinations; failing rows: {len(failures)}.")
    for failure in failures:
        print("FAIL", failure, file=sys.stderr)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
