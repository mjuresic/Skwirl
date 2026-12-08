# Bundled fonts (W-021)

Two subset variable fonts ship in `core/designsystem/src/main/res/font/`. Both are licensed under the **SIL Open Font
License 1.1** with **no Reserved Font Name** (the copyright line in each `OFL-*.txt` names none), so subsetting and
axis instancing under the original family name are allowed. The licence texts here are copied unchanged from the source
commit, and the fonts must be listed in the in-app open-source notices (W-018).

| Shipped file | Family · authors | Source file at `google/fonts` commit | Source SHA-256 | Shipped size · SHA-256 |
|---|---|---|---|---|
| `skwirl_fraunces.ttf` | Fraunces · The Fraunces Project Authors (Undercase Type: Phaedra Charles, Flavia Zimbardi) | [`ofl/fraunces/Fraunces[SOFT,WONK,opsz,wght].ttf`](https://github.com/google/fonts/blob/1179807583d55291a13604e30b6affd988d08bb4/ofl/fraunces/Fraunces%5BSOFT,WONK,opsz,wght%5D.ttf) (360,440 B) | `177ff6c0f14e5550a3c624247cd1189611d4eb65d000b14944c63d967958abbb` | 231,908 B · `c5983b6076b53a51b8cb87b04a5ae67e43d3e75521bb4506204079fbf84a604a` |
| `skwirl_inter.ttf` | Inter · The Inter Project Authors (Rasmus Andersson) | [`ofl/inter/Inter[opsz,wght].ttf`](https://github.com/google/fonts/blob/1179807583d55291a13604e30b6affd988d08bb4/ofl/inter/Inter%5Bopsz,wght%5D.ttf) (876,576 B) | `29160a80ff49ddcab2c97711247e08b1fab27a484a329ce8b813d820dc559031` | 154,864 B · `9b45f82ea52c3952df6dfe05e2cd623901587de64a5c04c07d14e68b4ad483bf` |

Total shipped: **386,772 B** (budget ≤ ~450 KB, VISUAL_DIRECTION §2). Licences: [`OFL-Fraunces.txt`](OFL-Fraunces.txt)
(SHA-256 `bdf4c228…ced833b`), [`OFL-Inter.txt`](OFL-Inter.txt) (SHA-256 `5b9321a4…988fd58c57`), from the same commit.

Commit `1179807583d55291a13604e30b6affd988d08bb4` was `google/fonts` `main` on 2026-12-08 (committed 2026-12-07T22:30:05Z).
The last commits touching the two directories before it: `ofl/fraunces` `4024282d` (2026-02-27), `ofl/inter` `dbfdcd6c`
(2026-12-02).

## What was changed from the source

1. **Axis ranges** (`fontTools.varLib.instancer`), limited to what the TOKENS §5 roles use:
   - Fraunces: `wght 300–600`, `opsz 20–144`, `SOFT 50–100`, `WONK` pinned to 0 (drops the "wonky" alternates). Upright only.
   - Inter: `wght 400–600`, `opsz` pinned to 14 (the text design; TOKENS §5 sets no Inter `opsz`).
   - Defaults outside a kept range are clamped, so with no variation settings the fonts render as Fraunces 600 / opsz 20 /
     SOFT 50 (the `titleLarge` look) and Inter 400.
2. **Character set** (`fontTools.subset`, all OpenType layout features kept, incl. Inter `tnum`, `case`, `ss01`, `cv01–14`):
   Basic Latin, Latin-1, Latin Extended-A (Croatian č ć đ š ž) and `– — ‘ ’ “ ” • … ′ ″ ‹ › € ™ ↗ −` plus figure, thin,
   hair and narrow no-break spaces. Fraunces has no `↗` glyph in its source; that mark only appears in Inter text.

## Rebuild

```bash
python3 -m venv "$TMPDIR/ft" && "$TMPDIR/ft/bin/pip" install fonttools==4.56.0
core/designsystem/fonts/subset-fonts.sh "$TMPDIR/ft/bin/python"
```

The script downloads both sources at the pinned commit, checks their SHA-256, and writes byte-identical output
(`SOURCE_DATE_EPOCH` fixes the `head` timestamps). Verified twice on 2026-12-08 with fontTools 4.56.0 and Python 3.15.2.
