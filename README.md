# And% — by Buffer

![icon](app/src/main/res/mipmap-xxxhdpi/ic_launcher.png)

You make **⚡ Energy**. That's it. That's the game.
(Then there are 6 other currencies, a 200-upgrade skill tree, and five ways to delete your progress.)

## What's on screen

Three tabs, no menus, no mercy:

- **⚡ GAME** — one huge vibrant TAP button, one BUY button that does the optimization math for you, every currency you own, and a cryptic status line.
- **🌳 TREE** — the GIANT skill tree (below).
- **♻ RESETS** — the reset layers (below).

## The GIANT skill tree

**200 upgrades · 10 groups · drag to pan · pinch (or +/−) to zoom.**

Side shortcut buttons fly you straight to a group: **VOLT ⚡ · EMBER ✧ · GENE ⌬ · SOUL ◉ · STAR ✦ · CHRONO ⌛ · LOOP ∞ · PYRO ♨ · WAVE ∿ · BUFFER β**.

Each group is 4 branches of 5 upgrades, chained so branches unlock in order. *Every* upgrade gives **+16% to everything**, plus its group's specialty (crits, heat forgiveness, resonance, offline earnings, reset gains…). The BUFFER group is by Buffer and is suspiciously strong.

## Currencies (all feeding each other)

| Currency | From | Feeds |
| --- | --- | --- |
| ⚡ Energy | TAP + generator cascade | everything basic, VOLT/PYRO upgrades |
| ✧ Sparks | crits, Golden Pulses | EMBER/WAVE upgrades, global multiplier |
| ⌬ Genes | 🧬 New Life | production, taps, GENE upgrades |
| ◉ Souls | ◉ Rebirth | Genes gains, SOUL upgrades, production |
| ✦ Stars | ✦ Ascension | Souls gains, STAR upgrades, production |
| ⌛ Eons | ⌛ Transcendence | Ascension gains, CHRONO upgrades, production |
| ∞ Loops | ∞ Buffer Loop | *everything*, LOOP/BUFFER upgrades |

Holding any currency boosts production — spending it on the tree boosts it more. Choose wisely, or don't. Just press TAP.

## Reset layers

1. **🧬 New Life** (100K ⚡) → ⌬ Genes
2. **◉ Rebirth** (30 ⌬ in a life) → ◉ Souls
3. **✦ Ascension** (25 ◉) → ✦ Stars
4. **⌛ Transcendence** (20 ✦) → ⌛ Eons
5. **∞ Buffer Loop** (12 ⌛) → ∞ Loops

Each layer wipes everything below it. Skill tree upgrades and achievements are forever.

## Still under the hood

8 generator tiers that manufacture each other, tap heat (spam = overheat), two-sine-wave harmonic resonance, random Golden Pulses (×3), crits, 10 permanent achievements, and offline earnings with a temporal tax. Loading screen included, because Buffer has standards.

## Get the APK

GitHub Actions builds **`AnyProcent.apk`** on pushes to `main`, `v*` tags, or manual dispatch — download the `AnyProcent` artifact from a run, or the file attached to a GitHub Release. Unsigned debug APK; fine for testing.
