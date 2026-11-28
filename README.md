# AndroidINC — Incremental

A number. A button. Nothing else.

The screen contains exactly four things: the number, a `TAP` button, a `BUY` button, a `◆` button, and a line of cryptic symbols (`⚛ ♨ ∿ ✦ ◆ ⛭`) that is never explained in the app. Underneath that is an economy nobody asked to be this deep.

## How to play

1. Press **TAP**. The number goes up.
2. Press **BUY**. The game decides what you needed. It buys that.
3. Press **◆** when it lights up. Everything resets. This is good, somehow.
4. There is no step 4.

## What is actually happening (the complicated part)

| System | What it secretly does |
| --- | --- |
| **8-tier cascade** | There are 8 generator tiers (Cursor → Servo → Foundry → Reactor → Collider → Dyson → Oracle → Monolith). Tier *n* doesn't make Units — it manufactures tier *n−1*, which manufactures tier *n−2*, … down to tier 0, which makes Units. Your real income is a chain product of 8 rates. |
| **Milestones** | Every 10 of a tier bought doubles that tier's output. Forever. |
| **Next-tier synergy** | Each tier is boosted by how much of the tier *above* it you own. The top tier feeds on ◆ instead. |
| **Heat** | Tapping heats the machine. Warm (≤70%) is a bonus, hot is a compounding penalty, cooling takes time. Yes, spam-tapping eventually hurts. |
| **Harmonic resonance (∿)** | Global output is multiplied by two overlapping sine waves with periods of ~47s and ~9.3s. Production literally breathes. |
| **Golden Pulses** | Every 90–180 seconds, everything is worth ×3 for 15 seconds. Unannounced, except by vibes and one gold line of text. |
| **Crits** | Taps can crit (×7+). Crit chance and size scale with ◆. |
| **Achievements (✦)** | 10 lifetime thresholds, each worth a permanent +7% to everything. |
| **Prestige (◆)** | Reset your run for Dark Matter, computed from a logarithm of this run's output raised to the 1.7 power. ◆ then multiplies clicking, the top tier, and all production — which makes the next ◆ arrive faster. You see where this goes. |
| **Harmonic fudge factor** | There's a `1 + 0.02 × ((total bought + 7 × tier) mod 5)` term in the rate formula. Nobody knows why it's there. It is load-bearing. |
| **Offline earnings** | You earn while away, minus a 65% "temporal friction" tax, capped at 8 hours. |

The **BUY** button evaluates every affordable tier's *eventual* Units/sec (through the whole cascade) per Unit spent, and buys the winner. You are not meant to do this math. The button does it. Just press it.

Progress auto-saves and survives restarts.

## Building

GitHub Actions (`.github/workflows/android-release.yml`) builds `app-debug.apk` on pushes to `main`, on `v*` tags, or on manual dispatch, and uploads it as an artifact (and as a GitHub Release on `main`/tags). It's an unsigned debug APK — fine for testing, not for the Play Store.

Locally: open in Android Studio, or `./gradlew assembleDebug`.

## Features

- Absurdly complicated incremental game
- White number centered on a black background, huge button
- Built with Kotlin and questionable restraint
