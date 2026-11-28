# And% — by Buffer

Black and white. Rectangles only. Green means you can buy it. Red means you cannot. That rule applies to every button in the game.

## The new core loop

Dimensions still run underneath (Dimension 1 makes Energy, every higher Dimension makes more of the one below — Antimatter Dimensions style, no tapping). On top of that:

**THE PERCENT DIAL.** A needle sweeps 0–100% forever, back and forth. A green target zone sits somewhere on the dial. Hit **LOCK** with the needle inside the zone: PERFECT — you instantly gain 12 seconds of production, your combo rises (+8% production per combo level, for everything), and the Surge meter jumps. The catch: the target zone **shrinks as your combo grows**, moves after every lock, and your combo dies if you miss badly or wait 15 seconds. Near misses pay a little and keep the combo alive.

**SURGE.** Production and PERFECT locks fill the Surge meter. At 100, SURGE turns green: press it and **everything produces x5 for 20 seconds**.

**FUSION.** Burn 10 of any Dimension to create a Core: that Dimension becomes x1.5 stronger permanently, and every Core multiplies **all** production by x1.2. Fusing your Dimension 8 feels terrible and is correct.

These feed each other: combo speeds up Dimensions, Dimensions fill Surge, Surge buys Dimensions in bulk, surplus Dimensions become Cores, and all of it pushes you into the reset layers faster.

## Screens (bottom bar)

- **GAME** — Energy, the Dial, LOCK/SURGE, BUY MAX, and the 8 Dimension rows.
- **FUSE** — one Fusion button per Dimension (green at 10+ owned).
- **TREE** — 400 upgrades in 10 groups, 10 levels each, nodes laid out in each group's logo shape. Cards are placed with a separation pass so **cards never overlap**. Drag to pan, pinch to zoom, side buttons jump to a group. Each card: name, levels (e.g. 4/10), price. Green buys when pressed. Red does nothing. White is maxed.
- **RESETS** — New Life, Rebirth, Ascension, Transcendence, Buffer Loop. Each wipes everything below for a stronger currency. Tree and achievements are permanent.
- **STATS** — everything the game knows about you.

## Starting

You begin with exactly 10 Energy — precisely one Dimension 1. (A previous version began with 0 and an unbuyable 10-Energy Dimension. That was not a difficulty curve, it was a wall. Fixed.) PERFECT locks also pay a minimum burst, so the dial alone can restart a wiped run.

## Also running

Milestone doublings every 10 bought, next-tier synergy, two-frequency resonance, Golden Pulses (x3), crit-free Sparks from Dimension 8, 10 permanent achievements, 7 currencies, and offline earnings at full rate with no time cap.

## Get the APK

GitHub Actions builds **AnyProcent.apk** on pushes to `main`, `v*` tags, or manual dispatch — download the `AnyProcent` artifact from a run or from a GitHub Release. Unsigned debug APK; fine for testing.
