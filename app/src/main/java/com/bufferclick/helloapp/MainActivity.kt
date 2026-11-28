package com.bufferclick.helloapp

import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * INCREMENTAL
 *
 * Deliberately absurd under the hood. Deliberately almost nothing on screen.
 *
 * Hidden systems (take a deep breath):
 *  - 8 generator tiers in a production cascade: every tier manufactures the
 *    tier below it, which manufactures the tier below IT, and so on, until
 *    tier 0 finally mints Units. Your "per second" is therefore a chain
 *    product of eight rates, not a number anything directly produces.
 *  - Every 10 owned of a tier doubles that tier (milestone multiplier).
 *  - Each tier is secretly boosted by how much of the NEXT tier you own.
 *  - A global multiplier made of: dark-matter scaling, prestige echoes,
 *    achievement drip, a two-frequency harmonic resonance (sine waves,
 *    because of course), a heat curve that rewards warm machines and
 *    punishes hot ones, and random Golden Pulses worth x3.
 *  - Taps feed the heat curve. Crits feed on your dark matter.
 *  - Prestige converts a logarithmic function of this run's output into
 *    Dark Matter, which feeds back into almost every other formula.
 *  - Offline earnings are taxed at 65% by "temporal friction".
 * Nobody is expected to understand any of this. Just press TAP.
 */
class MainActivity : AppCompatActivity() {

    // ----- generator definitions (the cascade) -----
    private val names = arrayOf("Cursor", "Servo", "Foundry", "Reactor", "Collider", "Dyson", "Oracle", "Monolith")
    private val baseCost = doubleArrayOf(10.0, 80.0, 720.0, 8_600.0, 95_000.0, 1_100_000.0, 15_000_000.0, 220_000_000.0)
    // tier 0: Units/sec each. tier i (i>0): generators of tier (i-1) per second each.
    private val baseRate = doubleArrayOf(1.0, 0.60, 0.50, 0.42, 0.36, 0.30, 0.26, 0.22)
    private val costGrowth = 1.15

    private val amount = DoubleArray(8)   // can be fractional: factories make factories, slowly
    private val bought = IntArray(8)      // only manual purchases raise prices / milestones

    // ----- currencies & lifetime stats -----
    private var units = 0.0
    private var runUnits = 0.0            // earned since last prestige
    private var lifetimeUnits = 0.0
    private var darkMatter = 0.0          // ◆ prestige currency
    private var totalTaps = 0L
    private var totalPrestiges = 0L
    private var playTime = 0.0            // seconds, drives the resonance

    // ----- transient nonsense -----
    private var heat = 0.0                // 0..150, taps heat, time cools
    private var nextPulseAt = 60.0
    private var pulseUntil = -1.0
    private var lastEvent = "the machine is listening"
    private var knownAchievements = 0
    private var tickCount = 0L

    private val achievementThresholds = doubleArrayOf(
        1e3, 1e5, 1e7, 1e9, 1e11, 1e13, 1e15, 1e18, 1e21, 1e24
    )

    private lateinit var prefs: SharedPreferences
    private lateinit var unitsText: TextView
    private lateinit var subText: TextView
    private lateinit var eventText: TextView
    private lateinit var statusText: TextView
    private lateinit var tapButton: Button
    private lateinit var buyButton: Button
    private lateinit var prestigeButton: Button

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            tick(0.1)
            handler.postDelayed(this, 100)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("incremental_save", MODE_PRIVATE)
        val offlineGain = load()
        buildUi()
        if (offlineGain > 0.0) {
            addUnits(offlineGain)
            lastEvent = "while you were gone: +${format(offlineGain)} (after 65% temporal tax)"
            Toast.makeText(this, lastEvent, Toast.LENGTH_LONG).show()
        }
        knownAchievements = achievements()
        refreshUi()
        handler.post(ticker)
    }

    override fun onPause() {
        save()
        super.onPause()
    }

    // ================= UI: almost nothing =================

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(40, 48, 40, 40)
        }

        unitsText = TextView(this).apply {
            textSize = 46f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(unitsText)

        subText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }
        root.addView(subText)

        eventText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(255, 196, 0))
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }
        root.addView(eventText)

        tapButton = Button(this).apply {
            text = "TAP"
            textSize = 40f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(28, 28, 28))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { setMargins(0, 36, 0, 36) }
            setOnClickListener { onTap() }
        }
        root.addView(tapButton)

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        buyButton = Button(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(28, 28, 28))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginEnd = 8 }
            setOnClickListener { buyBest() }
        }
        row.addView(buyButton)

        prestigeButton = Button(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(28, 28, 28))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = 8 }
            setOnClickListener { doPrestige() }
        }
        row.addView(prestigeButton)
        root.addView(row)

        statusText = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 22, 0, 0)
        }
        root.addView(statusText)

        setContentView(root)
    }

    private fun refreshUi() {
        unitsText.text = format(units)
        subText.text = "${format(unitsPerSecond())}/s  ·  tap +${format(clickValue())}"

        eventText.text = if (pulseUntil > playTime) "✦ GOLDEN PULSE ×3 ✦" else lastEvent

        val best = bestBuyIndex()
        buyButton.text = when {
            best >= 0 -> "BUY ${names[best]} · ${format(cost(best))}"
            else -> {
                val c = cheapestIndex()
                "BUY · need ${format(cost(c))}"
            }
        }

        val gain = prestigeGain()
        prestigeButton.text = if (gain >= 1) "◆ +$gain" else "◆ ${format(max(0.0, 1e6 - runUnits))} to go"

        val resonance = 1.0 + 0.18 * sin(playTime / 47.0) + 0.06 * sin(playTime / 9.3)
        statusText.text = "⚛${format(amount.sum())}  ♨${heat.toInt()}%  ∿×${"%.2f".format(resonance)}" +
            "  ✦${achievements()}  ◆${format(darkMatter)}  ⛭${bought.sum()}"
    }

    // ================= the machine =================

    private fun tick(dt: Double) {
        playTime += dt
        heat = max(0.0, heat - 5.0 * dt)

        if (playTime >= nextPulseAt) {
            pulseUntil = playTime + 15.0
            nextPulseAt = playTime + 90.0 + Random.nextDouble(0.0, 90.0)
        }

        // Cascade, top-down from a snapshot so newborn generators
        // don't produce in the same tick they were manufactured.
        val rates = effectiveRates()
        val snap = amount.copyOf()
        for (i in 7 downTo 1) {
            amount[i - 1] += snap[i] * rates[i] * dt
        }
        addUnits(snap[0] * rates[0] * dt)

        if (++tickCount % 50L == 0L) save()
        refreshUi()
    }

    private fun effectiveRates(): DoubleArray {
        val global = globalMultiplier()
        return DoubleArray(8) { i ->
            val milestone = 2.0.pow((bought[i] / 10).toDouble())      // ×2 per 10 bought
            val nextTierSynergy = if (i < 7) {
                1.0 + min(amount[i + 1], 5_000.0) * 0.002              // the tier above feeds this one
            } else {
                1.0 + darkMatter * 0.01                                // the top feeds on ◆ instead
            }
            val harmonic = 1.0 + 0.02 * ((bought.sum() + i * 7) % 5)   // nobody knows why this is here
            baseRate[i] * milestone * nextTierSynergy * harmonic * global
        }
    }

    private fun globalMultiplier(): Double {
        val darkMult = 1.0 + darkMatter * 0.25
        val echoMult = 1.0 + totalPrestiges * 0.10
        val achievementMult = 1.0 + achievements() * 0.07
        val resonance = 1.0 + 0.18 * sin(playTime / 47.0) + 0.06 * sin(playTime / 9.3)
        val heatFactor = if (heat <= 70.0) {
            1.0 + heat * 0.003                                          // warm is good
        } else {
            max(0.35, 1.21 - (heat - 70.0) * 0.012)                     // hot is bad
        }
        val pulseFactor = if (pulseUntil > playTime) 3.0 else 1.0
        return darkMult * echoMult * achievementMult * resonance * heatFactor * pulseFactor
    }

    /** Chain product: what a unit of tier i is ultimately worth in Units/sec. */
    private fun chainValue(tier: Int): Double {
        val rates = effectiveRates()
        var product = 1.0
        for (j in 0..tier) product *= rates[j]
        return product
    }

    private fun unitsPerSecond(): Double {
        var total = 0.0
        for (i in 0..7) total += amount[i] * chainValue(i)
        return total
    }

    private fun clickValue(): Double {
        val base = 1.0 + unitsPerSecond() * 0.02                       // taps skim 2% of production
        return base * (1.0 + darkMatter * 0.35) * globalMultiplier()
    }

    private fun onTap() {
        totalTaps++
        heat = min(150.0, heat + 0.8)
        val critChance = 0.08 + min(darkMatter, 200.0) * 0.0005
        val crit = Random.nextDouble() < critChance
        val critMult = if (crit) 7.0 + darkMatter * 0.1 else 1.0
        val gain = clickValue() * critMult
        addUnits(gain)
        if (crit) lastEvent = "✖ CRIT ×${format(critMult)}  (+${format(gain)})"
        tapButton.animate().scaleX(0.96f).scaleY(0.96f).setDuration(50)
            .withEndAction { tapButton.animate().scaleX(1f).scaleY(1f).setDuration(80).start() }
            .start()
        refreshUi()
    }

    // ================= buying & prestige =================

    private fun cost(i: Int): Double = baseCost[i] * costGrowth.pow(bought[i].toDouble())

    private fun cheapestIndex(): Int = (0..7).minByOrNull { cost(it) } ?: 0

    /** The "best" buy is the best eventual Units/sec per Unit spent. You just press BUY. */
    private fun bestBuyIndex(): Int {
        var best = -1
        var bestScore = 0.0
        for (i in 0..7) {
            val c = cost(i)
            if (c <= units) {
                val score = chainValue(i) / c
                if (score > bestScore) { bestScore = score; best = i }
            }
        }
        return best
    }

    private fun buyBest() {
        val best = bestBuyIndex()
        if (best < 0) {
            val c = cheapestIndex()
            Toast.makeText(this, "Need ${format(cost(c) - units)} more for a ${names[c]}", Toast.LENGTH_SHORT).show()
            return
        }
        units -= cost(best)
        amount[best] += 1.0
        bought[best]++
        lastEvent = if (bought[best] % 10 == 0) {
            "⛭ ${names[best]} output DOUBLED (×${bought[best]})"
        } else {
            "⚙ ${names[best]} installed · ×${bought[best]}"
        }
        save()
        refreshUi()
    }

    private fun prestigeGain(): Long {
        if (runUnits < 1e6) return 0
        return floor((log10(runUnits / 1e6) + 1.0).pow(1.7) * (1.0 + totalPrestiges * 0.04)).toLong()
    }

    private fun doPrestige() {
        val gain = prestigeGain()
        if (gain < 1) {
            Toast.makeText(this, "◆ awakens at ${format(1e6)} this run", Toast.LENGTH_SHORT).show()
            return
        }
        darkMatter += gain.toDouble()
        totalPrestiges++
        units = 0.0
        runUnits = 0.0
        heat = 0.0
        amount.fill(0.0)
        bought.fill(0)
        lastEvent = "◆ the loop collapses. +$gain ◆ remain."
        save()
        refreshUi()
    }

    // ================= bookkeeping =================

    private fun achievements(): Int = achievementThresholds.count { lifetimeUnits >= it }

    private fun addUnits(x: Double) {
        if (x <= 0.0) return
        units += x
        runUnits += x
        lifetimeUnits += x
        val now = achievements()
        if (now > knownAchievements) {
            knownAchievements = now
            lastEvent = "✦ milestone $now — the machine notices (+7% forever)"
            Toast.makeText(this, lastEvent, Toast.LENGTH_SHORT).show()
        }
    }

    private fun format(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "∞"
        if (v < 1000.0) {
            return if (v == floor(v)) v.toLong().toString() else "%.1f".format(v)
        }
        val suffixes = arrayOf("K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc")
        var value = v
        var tier = -1
        while (value >= 1000.0 && tier < suffixes.lastIndex) { value /= 1000.0; tier++ }
        return if (tier <= suffixes.lastIndex && value < 1000.0) {
            "%.2f%s".format(value, suffixes[tier])
        } else {
            "%.2e".format(v)
        }
    }

    // ================= save / load / offline =================

    private fun save() {
        prefs.edit()
            .putString("units", units.toString())
            .putString("runUnits", runUnits.toString())
            .putString("lifetimeUnits", lifetimeUnits.toString())
            .putString("darkMatter", darkMatter.toString())
            .putString("playTime", playTime.toString())
            .putLong("totalTaps", totalTaps)
            .putLong("totalPrestiges", totalPrestiges)
            .putString("amount", amount.joinToString(","))
            .putString("bought", bought.joinToString(","))
            .putLong("lastSeen", System.currentTimeMillis())
            .apply()
    }

    /** Returns offline earnings (already taxed), or 0. */
    private fun load(): Double {
        units = prefs.getString("units", "0")?.toDoubleOrNull() ?: 0.0
        runUnits = prefs.getString("runUnits", "0")?.toDoubleOrNull() ?: 0.0
        lifetimeUnits = prefs.getString("lifetimeUnits", "0")?.toDoubleOrNull() ?: 0.0
        darkMatter = prefs.getString("darkMatter", "0")?.toDoubleOrNull() ?: 0.0
        playTime = prefs.getString("playTime", "0")?.toDoubleOrNull() ?: 0.0
        totalTaps = prefs.getLong("totalTaps", 0)
        totalPrestiges = prefs.getLong("totalPrestiges", 0)
        prefs.getString("amount", null)?.split(",")?.forEachIndexed { i, s ->
            if (i < 8) amount[i] = s.toDoubleOrNull() ?: 0.0
        }
        prefs.getString("bought", null)?.split(",")?.forEachIndexed { i, s ->
            if (i < 8) bought[i] = s.toIntOrNull() ?: 0
        }
        knownAchievements = achievements()

        val lastSeen = prefs.getLong("lastSeen", 0L)
        if (lastSeen == 0L) return 0.0
        val elapsedSec = min((System.currentTimeMillis() - lastSeen) / 1000.0, 8.0 * 3600.0) // 8h cap
        if (elapsedSec < 60.0) return 0.0
        return unitsPerSecond() * elapsedSec * 0.35 // 65% lost to temporal friction
    }
}
