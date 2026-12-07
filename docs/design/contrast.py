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
    ]
    return rows


# Reported for transparency, no target: these never carry information on their own.
DECORATIVE = [
    ("outlineVariant", "surface", "dividers"),
    ("surfaceContainerHigh", "surface", "skeleton block, tile fill"),
    ("secondaryContainer", "surface", "banner fill, nav indicator"),
    ("hazardCautionContainer", "surface", "badge fill (border is hazard colour)"),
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


def worst(foreground, backgrounds, theme):
    return min((ratio(TOKENS[foreground][theme], TOKENS[bg][theme]), bg) for bg in backgrounds)


def main():
    assert round(ratio("#000000", "#FFFFFF"), 2) == 21.0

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
        light, dark = (floor2(ratio(TOKENS[fg][t], TOKENS[bg][t])) for t in (0, 1))
        print(f"| `{fg}` | `{bg}` | {use} | {light} | {dark} |")

    print(f"\nChecked {checked} theme/foreground/background combinations; failing rows: {len(failures)}.")
    for failure in failures:
        print("FAIL", failure, file=sys.stderr)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
