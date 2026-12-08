#!/usr/bin/env bash
# Rebuilds the two bundled fonts in core/designsystem/src/main/res/font/ from the pinned google/fonts commit (W-021).
# Provenance, licences and the role table: core/designsystem/fonts/README.md, docs/design/VISUAL_DIRECTION.md §2.
#
# Usage: core/designsystem/fonts/subset-fonts.sh <python-with-fonttools>
#   e.g. python3 -m venv "$TMPDIR/ft" && "$TMPDIR/ft/bin/pip" install fonttools==4.56.0
#        core/designsystem/fonts/subset-fonts.sh "$TMPDIR/ft/bin/python"
# Output is byte-for-byte reproducible: SOURCE_DATE_EPOCH pins the `head` timestamps.
set -euo pipefail

PY="${1:?python interpreter with fonttools 4.56.0}"
COMMIT=1179807583d55291a13604e30b6affd988d08bb4 # google/fonts main, 2026-12-07T22:30:05Z
BASE="https://raw.githubusercontent.com/google/fonts/${COMMIT}/ofl"
FRAUNCES_SHA=177ff6c0f14e5550a3c624247cd1189611d4eb65d000b14944c63d967958abbb
INTER_SHA=29160a80ff49ddcab2c97711247e08b1fab27a484a329ce8b813d820dc559031
export SOURCE_DATE_EPOCH=1796682605 # the commit time above

# Basic Latin, Latin-1, Latin Extended-A (Croatian č ć đ š ž), and the typographic marks the copy uses:
# figure/thin/narrow spaces, dashes, quotes, bullet, ellipsis, primes, guillemets, €, ™, ↗, minus sign.
UNICODES="U+0020-007E,U+00A0-00FF,U+0100-017F,U+0131,U+0152-0153,U+02C6,U+02DA,U+02DC,U+2007,U+2009,U+200A,\
U+2010-2014,U+2018-201E,U+2022,U+2026,U+202F,U+2032,U+2033,U+2039,U+203A,U+20AC,U+2122,U+2197,U+2212"

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/src/main/res/font"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

fetch() { curl -sSfL -o "$WORK/$2" "$BASE/$1"; }
fetch "fraunces/Fraunces%5BSOFT,WONK,opsz,wght%5D.ttf" Fraunces.ttf
fetch "inter/Inter%5Bopsz,wght%5D.ttf" Inter.ttf
echo "$FRAUNCES_SHA  $WORK/Fraunces.ttf" | shasum -a 256 -c -
echo "$INTER_SHA  $WORK/Inter.ttf" | shasum -a 256 -c -

# Keep only the axis ranges the TOKENS §5 roles use. Out-of-range defaults are clamped, so the static fallback
# (no variation settings applied) is Fraunces 600 / opsz 20 / SOFT 50 and Inter 400 / opsz 14.
"$PY" -I -m fontTools.varLib.instancer "$WORK/Fraunces.ttf" wght=300:600 opsz=20:144 SOFT=50:100 WONK=0 \
  -o "$WORK/Fraunces-limited.ttf"
"$PY" -I -m fontTools.varLib.instancer "$WORK/Inter.ttf" wght=400:600 opsz=14 -o "$WORK/Inter-limited.ttf"

subset() {
  "$PY" -I -m fontTools.subset "$1" --unicodes="$UNICODES" --layout-features='*' --output-file="$2"
}
subset "$WORK/Fraunces-limited.ttf" "$OUT/skwirl_fraunces.ttf"
subset "$WORK/Inter-limited.ttf" "$OUT/skwirl_inter.ttf"

ls -l "$OUT"
shasum -a 256 "$OUT"/*.ttf
