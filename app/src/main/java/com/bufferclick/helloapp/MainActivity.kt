package com.bufferclick.helloapp

import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * And% — by Buffer.
 *
 * You make ⚡ Energy. Then it turns out there are six other currencies,
 * a 200-upgrade skill tree, and five different ways to delete your
 * progress for profit. The UI stays tiny. The math does not.
 */
class MainActivity : AppCompatActivity() {

    // ----- generators: 8 tiers, each builds the tier below it -----
    private val names = arrayOf("Tap Coil", "Dynamo", "Turbine", "Fusion Cell", "Plasma Loom", "Antimatter Fan", "Stellar Forge", "Buffer Core")
    private val baseCost = doubleArrayOf(10.0, 80.0, 720.0, 8_600.0, 95_000.0, 1_100_000.0, 15_000_000.0, 220_000_000.0)
    private val baseRate = doubleArrayOf(1.0, 0.60, 0.50, 0.42, 0.36, 0.30, 0.26, 0.22)
    private val amount = DoubleArray(8)
    private val bought = IntArray(8)

    // ----- the seven currencies (they all feed each other) -----
    private var units = 0.0        // ⚡ Energy, the main one
    private var sparks = 0.0       // ✧ from crits & pulses
    private var genes = 0.0        // ⌬ from New Life
    private var souls = 0.0        // ◉ from Rebirth
    private var stars = 0.0        // ✦ from Ascension
    private var eons = 0.0         // ⌛ from Transcendence
    private var loops = 0.0        // ∞ from the Buffer Loop

    // ----- run / lifetime bookkeeping -----
    private var runUnits = 0.0
    private var runGenes = 0.0
    private var runSouls = 0.0
    private var runStars = 0.0
    private var runEons = 0.0
    private var lifetimeUnits = 0.0
    private var totalTaps = 0L
    private val totalResets = LongArray(5)
    private var playTime = 0.0

    // ----- transient nonsense -----
    private var heat = 0.0
    private var nextPulseAt = 60.0
    private var pulseUntil = -1.0
    private var lastEvent = "the machine is listening"
    private var knownAchievements = 0
    private var tickCount = 0L

    // ----- skill tree -----
    private val ownedUpgrades = BooleanArray(200)
    private var selectedUpgrade = -1

    private val achievementThresholds = doubleArrayOf(1e3, 1e5, 1e7, 1e9, 1e11, 1e13, 1e15, 1e18, 1e21, 1e24)

    private lateinit var prefs: SharedPreferences
    private lateinit var unitsText: TextView
    private lateinit var subText: TextView
    private lateinit var currenciesText: TextView
    private lateinit var eventText: TextView
    private lateinit var statusText: TextView
    private lateinit var tapButton: Button
    private lateinit var buyButton: Button
    private lateinit var gameScreen: LinearLayout
    private lateinit var treeScreen: LinearLayout
    private lateinit var resetScreen: ScrollView
    private lateinit var treeView: SkillTreeView
    private lateinit var treeCurrencyText: TextView
    private lateinit var detailText: TextView
    private lateinit var upgradeBuyButton: Button
    private val resetInfoTexts = ArrayList<TextView>()
    private val resetButtons = ArrayList<Button>()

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
            lastEvent = "while you were gone: +${format(offlineGain)} ⚡ (after temporal tax)"
        }
        knownAchievements = achievements()
        refreshUi()

        // Loading screen for a moment, because Buffer has standards.
        handler.postDelayed({
            findViewById<View>(android.R.id.content).let { /* splash swap below */ }
            splashDone()
        }, 1800)
    }

    private lateinit var splashLayout: LinearLayout
    private lateinit var mainLayout: LinearLayout
    private fun splashDone() {
        splashLayout.visibility = View.GONE
        mainLayout.visibility = View.VISIBLE
        handler.post(ticker)
        Toast.makeText(this, "And% — by Buffer", Toast.LENGTH_SHORT).show()
    }

    override fun onPause() {
        save()
        super.onPause()
    }

    // ================= helpers =================

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun gradientBg(c1: Int, c2: Int, c3: Int) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR, intArrayOf(c1, c2, c3)
    )

    private fun rounded(color: Int, radius: Int = 18) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    private fun vibrantButton(text: String, bg: GradientDrawable, size: Float = 16f) = Button(this).apply {
        this.text = text; textSize = size; setTextColor(Color.WHITE); background = bg
        typeface = Typeface.DEFAULT_BOLD
    }

    // ================= UI =================

    private fun buildUi() {
        val rootFrame = FrameLayout(this)
        buildMain(rootFrame)
        buildSplash(rootFrame)
        setContentView(rootFrame)
    }

    private fun buildSplash(root: FrameLayout) {
        splashLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = gradientBg(Color.rgb(255, 45, 149), Color.rgb(124, 58, 237), Color.rgb(6, 182, 212))
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        splashLayout.addView(TextView(this).apply {
            text = "&%"; textSize = 96f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
        })
        splashLayout.addView(TextView(this).apply {
            text = "And%"; textSize = 34f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
        })
        splashLayout.addView(TextView(this).apply {
            text = "by Buffer"; textSize = 16f; setTextColor(Color.rgb(230, 220, 255)); gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(28))
        })
        splashLayout.addView(ProgressBar(this))
        splashLayout.addView(TextView(this).apply {
            text = "LOADING THE PERCENTIVERSE…"; textSize = 12f
            setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, dp(18), 0, 0)
        })
        root.addView(splashLayout, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildMain(root: FrameLayout) {
        mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = gradientBg(Color.rgb(24, 8, 54), Color.rgb(40, 10, 80), Color.rgb(6, 20, 60))
            setPadding(dp(16), dp(14), dp(16), dp(10))
        }

        val content = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        buildGameScreen(content)
        buildTreeScreen(content)
        buildResetScreen(content)
        mainLayout.addView(content)

        // bottom nav: GAME / TREE / RESETS
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        val navNames = arrayOf("⚡ GAME", "🌳 TREE", "♻ RESETS")
        for (i in navNames.indices) {
            nav.addView(vibrantButton(navNames[i],
                gradientBg(Color.rgb(255, 45, 149), Color.rgb(124, 58, 237), Color.rgb(6, 182, 212)), 14f).apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) }
                setOnClickListener { showScreen(i) }
            })
        }
        mainLayout.addView(nav)
        mainLayout.addView(TextView(this).apply {
            text = "And% · by Buffer"; textSize = 10f; setTextColor(Color.argb(140, 255, 255, 255))
            gravity = Gravity.CENTER; setPadding(0, dp(5), 0, 0)
        })
        root.addView(mainLayout, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showScreen(i: Int) {
        gameScreen.visibility = if (i == 0) View.VISIBLE else View.GONE
        treeScreen.visibility = if (i == 1) View.VISIBLE else View.GONE
        resetScreen.visibility = if (i == 2) View.VISIBLE else View.GONE
        if (i == 1) treeView.refreshState()
        refreshUi()
    }

    private fun buildGameScreen(content: FrameLayout) {
        gameScreen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        gameScreen.addView(TextView(this).apply {
            text = "And%"; textSize = 20f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(255, 214, 10)); gravity = Gravity.CENTER
        })
        unitsText = TextView(this).apply {
            textSize = 44f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        gameScreen.addView(unitsText)
        subText = TextView(this).apply {
            textSize = 15f; setTextColor(Color.rgb(140, 240, 255)); gravity = Gravity.CENTER
        }
        gameScreen.addView(subText)
        currenciesText = TextView(this).apply {
            textSize = 14f; typeface = Typeface.MONOSPACE; setTextColor(Color.rgb(255, 170, 220))
            gravity = Gravity.CENTER; setPadding(0, dp(6), 0, 0)
        }
        gameScreen.addView(currenciesText)
        eventText = TextView(this).apply {
            textSize = 13f; setTextColor(Color.rgb(255, 196, 0)); gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        gameScreen.addView(eventText)

        tapButton = vibrantButton("⚡ TAP ⚡",
            gradientBg(Color.rgb(255, 45, 149), Color.rgb(255, 120, 40), Color.rgb(255, 214, 10)), 38f).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f).apply { setMargins(0, dp(22), 0, dp(22)) }
            setOnClickListener { onTap() }
        }
        gameScreen.addView(tapButton)

        buyButton = vibrantButton("BUY",
            gradientBg(Color.rgb(6, 182, 212), Color.rgb(59, 130, 246), Color.rgb(124, 58, 237)), 16f).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2)
            setOnClickListener { buyBest() }
        }
        gameScreen.addView(buyButton)

        statusText = TextView(this).apply {
            textSize = 13f; typeface = Typeface.MONOSPACE; setTextColor(Color.argb(170, 255, 255, 255))
            gravity = Gravity.CENTER; setPadding(0, dp(14), 0, 0)
        }
        gameScreen.addView(statusText)
        content.addView(gameScreen, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildTreeScreen(content: FrameLayout) {
        treeScreen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(TextView(this).apply {
            text = "🌳 SKILL TREE · 200"; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        for ((label, action) in listOf("−" to { treeView.zoomBy(0.75f) }, "+" to { treeView.zoomBy(1.33f) }, "⌂" to { treeView.resetView() })) {
            top.addView(vibrantButton(label, gradientBg(Color.rgb(60, 40, 120), Color.rgb(90, 50, 160), Color.rgb(60, 40, 120)), 17f).apply {
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(42)).apply { setMargins(dp(3), 0, dp(3), 0) }
                setOnClickListener { action() }
            })
        }
        treeScreen.addView(top)

        treeCurrencyText = TextView(this).apply {
            textSize = 12.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.rgb(255, 170, 220))
            setPadding(0, dp(5), 0, dp(5))
        }
        treeScreen.addView(treeCurrencyText)

        val frame = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        treeView = SkillTreeView(this).apply {
            owned = ownedUpgrades
            canAfford = { u -> currencyOf(u.currency) >= u.cost }
            prereqMet = { u -> u.prereq < 0 || ownedUpgrades[u.prereq] }
            onNodeSelected = { id -> selectedUpgrade = id; refreshTreeDetail() }
        }
        frame.addView(treeView, FrameLayout.LayoutParams(-1, -1))

        // SIDE SHORTCUTS: one button per group, tap to fly there
        val sidebarScroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(96), -1, Gravity.END)
        }
        val sidebar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(4))
            background = rounded(Color.argb(150, 12, 8, 34), 12)
        }
        for (g in SkillTreeData.groups.indices) {
            val group = SkillTreeData.groups[g]
            sidebar.addView(Button(this).apply {
                text = "${group.symbol}\n${group.name}"; textSize = 10f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(group.color); background = rounded(Color.argb(200, 26, 20, 56), 10)
                layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { setMargins(0, 0, 0, dp(5)) }
                setOnClickListener { treeView.focusGroup(g) }
            })
        }
        sidebarScroll.addView(sidebar)
        frame.addView(sidebarScroll)
        treeScreen.addView(frame)

        detailText = TextView(this).apply {
            textSize = 13.5f; setTextColor(Color.WHITE); setPadding(dp(6), dp(8), dp(6), dp(4))
            text = "Drag to pan · pinch to zoom · tap a node"
        }
        treeScreen.addView(detailText)
        upgradeBuyButton = vibrantButton("BUY UPGRADE",
            gradientBg(Color.rgb(34, 197, 94), Color.rgb(6, 182, 212), Color.rgb(59, 130, 246)), 16f).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2)
            setOnClickListener { buySelectedUpgrade() }
        }
        treeScreen.addView(upgradeBuyButton)
        content.addView(treeScreen, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildResetScreen(content: FrameLayout) {
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(10))
        }
        inner.addView(TextView(this).apply {
            text = "♻ RESETS — delete progress, keep the power"; textSize = 17f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); setPadding(0, 0, 0, dp(8))
        })
        val layers = arrayOf(
            Triple("🧬 NEW LIFE", "Reset ⚡, generators & ✧. Gain ⌬ Genes.", Color.rgb(80, 255, 140)),
            Triple("◉ REBIRTH", "Also resets ⌬ Genes. Gain ◉ Souls.", Color.rgb(190, 120, 255)),
            Triple("✦ ASCENSION", "Also resets ◉ Souls. Gain ✦ Stars.", Color.rgb(255, 170, 40)),
            Triple("⌛ TRANSCENDENCE", "Also resets ✦ Stars. Gain ⌛ Eons.", Color.rgb(80, 220, 255)),
            Triple("∞ BUFFER LOOP", "Resets EVERYTHING below. Gain ∞ Loops. By Buffer.", Color.rgb(255, 80, 200))
        )
        for (layer in layers.indices) {
            val (title, desc, color) = layers[layer]
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(Color.argb(210, 26, 18, 58), 16)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) }
            }
            card.addView(TextView(this).apply {
                text = title; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(color)
            })
            card.addView(TextView(this).apply {
                text = desc; textSize = 13f; setTextColor(Color.rgb(210, 205, 235))
                setPadding(0, dp(3), 0, dp(3))
            })
            val info = TextView(this).apply { textSize = 13f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE) }
            resetInfoTexts.add(info)
            card.addView(info)
            val btn = vibrantButton(title.substring(2), gradientBg(color, color, Color.rgb(20, 12, 48)), 15f).apply {
                setTextColor(Color.rgb(14, 8, 30))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) }
                val l = layer
                setOnClickListener { doReset(l) }
            }
            resetButtons.add(btn)
            card.addView(btn)
            inner.addView(card)
        }
        resetScreen = ScrollView(this).apply {
            visibility = View.GONE
            addView(inner)
        }
        content.addView(resetScreen, FrameLayout.LayoutParams(-1, -1))
    }

    // ================= screens refresh =================

    private fun refreshUi() {
        if (!::unitsText.isInitialized) return
        unitsText.text = "⚡ ${format(units)}"
        subText.text = "${format(unitsPerSecond())} ⚡/s  ·  tap +${format(clickValue())}"
        currenciesText.text = currencyLine()
        eventText.text = if (pulseUntil > playTime) "✦ GOLDEN PULSE ×3 ✦" else lastEvent

        val best = bestBuyIndex()
        buyButton.text = if (best >= 0) "BUY ${names[best]} · ${format(cost(best))} ⚡"
            else "BUY · need ${format(cost(cheapestIndex()))} ⚡"

        val resonance = resonanceValue()
        statusText.text = "⚛${format(amount.sum())}  ♨${heat.toInt()}%  ∿×${"%.2f".format(resonance)}" +
            "  ✦${achievements()}  🌳${totalOwned()}/200  ♻${totalResets.sum()}"

        if (::treeCurrencyText.isInitialized) {
            treeCurrencyText.text = currencyLine()
            refreshTreeDetail()
        }
        for (layer in resetInfoTexts.indices) {
            resetInfoTexts[layer].text = resetInfo(layer)
            resetButtons[layer].text = resetButtonLabel(layer)
        }
    }

    private fun currencyLine(): String =
        "✧${format(sparks)}  ⌬${format(genes)}  ◉${format(souls)}  ✦${format(stars)}  ⌛${format(eons)}  ∞${format(loops)}"

    private fun refreshTreeDetail() {
        if (!::detailText.isInitialized) return
        treeView.selectedId = selectedUpgrade
        if (selectedUpgrade < 0) {
            detailText.text = "Drag to pan · pinch to zoom · tap a node  (${totalOwned()}/200 owned)"
            upgradeBuyButton.text = "BUY UPGRADE"
            return
        }
        val u = SkillTreeData.upgrades[selectedUpgrade]
        val g = SkillTreeData.groups[u.group]
        val state = when {
            ownedUpgrades[u.id] -> "OWNED ✓"
            u.prereq >= 0 && !ownedUpgrades[u.prereq] -> "LOCKED — finish the node before it"
            currencyOf(u.currency) < u.cost -> "need ${format(u.cost - currencyOf(u.currency))} more"
            else -> "READY"
        }
        detailText.text = "${g.symbol} ${u.name}  ·  ${g.name} group\n" +
            "+16% to EVERYTHING · ${g.bonus}\n" +
            "Cost: ${format(u.cost)} ${Cur.SYMBOLS[u.currency]} ${Cur.NAMES[u.currency]}  ·  $state"
        upgradeBuyButton.text = when {
            ownedUpgrades[u.id] -> "OWNED ✓"
            else -> "BUY · ${format(u.cost)} ${Cur.SYMBOLS[u.currency]}"
        }
    }

    // ================= the machine =================

    private fun tick(dt: Double) {
        playTime += dt
        heat = max(0.0, heat - 5.0 * dt)
        if (playTime >= nextPulseAt) {
            pulseUntil = playTime + 15.0 + groupCount(5) * 0.3
            nextPulseAt = playTime + max(35.0, 90.0 + Random.nextDouble(0.0, 90.0) - groupCount(5) * 1.5)
        }
        if (pulseUntil > playTime) sparks += dt * (0.15 + 0.03 * groupCount(1)) // pulses rain ✧

        val rates = effectiveRates()
        val snap = amount.copyOf()
        for (i in 7 downTo 1) amount[i - 1] += snap[i] * rates[i] * dt
        addUnits(snap[0] * rates[0] * dt)

        if (++tickCount % 50L == 0L) save()
        refreshUi()
    }

    private fun groupCount(g: Int): Int = (g * 20 until g * 20 + 20).count { ownedUpgrades[it] }
    private fun totalOwned(): Int = ownedUpgrades.count { it }

    private fun resonanceValue(): Double =
        1.0 + (0.18 + 0.006 * groupCount(8)) * sin(playTime / 47.0) + 0.06 * sin(playTime / 9.3)

    private fun effectiveRates(): DoubleArray {
        val global = globalMultiplier()
        return DoubleArray(8) { i ->
            val milestone = 2.0.pow((bought[i] / 10).toDouble())
            val nextTierSynergy = if (i < 7) 1.0 + min(amount[i + 1], 5_000.0) * 0.002
                else 1.0 + loops * 0.02 + genes * 0.005
            val harmonic = 1.0 + 0.02 * ((bought.sum() + i * 7) % 5)
            baseRate[i] * milestone * nextTierSynergy * harmonic * global
        }
    }

    private fun globalMultiplier(): Double {
        val currencySynergy = (1.0 + genes * 0.04) * (1.0 + souls * 0.07) * (1.0 + stars * 0.10) *
            (1.0 + eons * 0.15) * (1.0 + loops * 0.25) * (1.0 + sparks * 0.005)
        val treeMult = 1.16.pow(totalOwned().toDouble()) *
            1.10.pow(groupCount(0).toDouble()) * 1.12.pow(groupCount(6).toDouble()) *
            1.15.pow(groupCount(9).toDouble()) // BUFFER group hits different
        val achievementMult = 1.0 + achievements() * 0.07
        val heatFactor = if (heat <= 70.0) 1.0 + heat * 0.003
            else max(0.35 + min(0.4, groupCount(7) * 0.02), 1.21 - (heat - 70.0) * (0.012 - min(0.006, groupCount(7) * 0.0004)))
        val pulseFactor = if (pulseUntil > playTime) 3.0 else 1.0
        return currencySynergy * treeMult * achievementMult * resonanceValue() * heatFactor * pulseFactor
    }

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

    private fun clickValue(): Double =
        (1.0 + unitsPerSecond() * 0.02) * (1.0 + genes * 0.3 + loops * 0.5) * globalMultiplier()

    private fun onTap() {
        totalTaps++
        heat = min(150.0 + groupCount(7) * 5.0, heat + 0.8)
        val critChance = 0.08 + 0.003 * groupCount(1) + min(loops, 200.0) * 0.0005
        val crit = Random.nextDouble() < critChance
        val critMult = if (crit) 7.0 + genes * 0.1 + 0.25 * groupCount(1) else 1.0
        val gain = clickValue() * critMult
        addUnits(gain)
        if (crit) {
            val sparkGain = 1.0 + Random.nextDouble(0.0, 2.0) + groupCount(1) * 0.1
            sparks += sparkGain
            lastEvent = "✖ CRIT ×${format(critMult)}  (+${format(gain)} ⚡, +${format(sparkGain)} ✧)"
        }
        tapButton.animate().scaleX(0.96f).scaleY(0.96f).setDuration(50)
            .withEndAction { tapButton.animate().scaleX(1f).scaleY(1f).setDuration(80).start() }.start()
        refreshUi()
    }

    // ================= generators =================

    private fun cost(i: Int): Double = baseCost[i] * 1.15.pow(bought[i].toDouble())
    private fun cheapestIndex(): Int = (0..7).minByOrNull { cost(it) } ?: 0

    private fun bestBuyIndex(): Int {
        var best = -1; var bestScore = 0.0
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
            Toast.makeText(this, "Need ${format(cost(cheapestIndex()) - units)} more ⚡", Toast.LENGTH_SHORT).show()
            return
        }
        units -= cost(best)
        amount[best] += 1.0
        bought[best]++
        lastEvent = if (bought[best] % 10 == 0) "⛭ ${names[best]} output DOUBLED (×${bought[best]})"
            else "⚙ ${names[best]} installed · ×${bought[best]}"
        save(); refreshUi()
    }

    // ================= skill tree buying =================

    private fun currencyOf(c: Int): Double = when (c) {
        Cur.ENERGY -> units; Cur.SPARKS -> sparks; Cur.GENES -> genes
        Cur.SOULS -> souls; Cur.STARS -> stars; Cur.EONS -> eons; else -> loops
    }

    private fun spendCurrency(c: Int, value: Double) {
        when (c) {
            Cur.ENERGY -> units -= value; Cur.SPARKS -> sparks -= value; Cur.GENES -> genes -= value
            Cur.SOULS -> souls -= value; Cur.STARS -> stars -= value; Cur.EONS -> eons -= value
            else -> loops -= value
        }
    }

    private fun buySelectedUpgrade() {
        if (selectedUpgrade < 0) return
        val u = SkillTreeData.upgrades[selectedUpgrade]
        if (ownedUpgrades[u.id]) return
        if (u.prereq >= 0 && !ownedUpgrades[u.prereq]) {
            Toast.makeText(this, "Locked — buy the node before it first", Toast.LENGTH_SHORT).show(); return
        }
        if (currencyOf(u.currency) < u.cost) {
            Toast.makeText(this, "Need ${format(u.cost - currencyOf(u.currency))} more ${Cur.NAMES[u.currency]}", Toast.LENGTH_SHORT).show(); return
        }
        spendCurrency(u.currency, u.cost)
        ownedUpgrades[u.id] = true
        treeView.owned = ownedUpgrades
        treeView.refreshState()
        lastEvent = "🌳 ${u.name} awakened (+16% everything)"
        save(); refreshUi()
    }

    // ================= resets: 5 layers of beautiful destruction =================

    private fun newLifeGain(): Long =
        if (units < 1e5) 0 else floor(sqrt(units / 1e5) * (1.0 + souls * 0.08 + stars * 0.04) * 1.2.pow(groupCount(2).toDouble()) * (1.0 + loops * 0.1)).toLong()

    private fun rebirthGain(): Long =
        if (runGenes < 30) 0 else floor(sqrt(runGenes / 30.0) * (1.0 + stars * 0.08) * 1.2.pow(groupCount(3).toDouble()) * (1.0 + loops * 0.1)).toLong()

    private fun ascensionGain(): Long =
        if (runSouls < 25) 0 else floor(sqrt(runSouls / 25.0) * (1.0 + eons * 0.08) * 1.2.pow(groupCount(4).toDouble()) * (1.0 + loops * 0.1)).toLong()

    private fun transcendenceGain(): Long =
        if (runStars < 20) 0 else floor(sqrt(runStars / 20.0) * (1.0 + loops * 0.12) * 1.2.pow(groupCount(5).toDouble())).toLong()

    private fun bufferLoopGain(): Long =
        if (runEons < 12) 0 else floor(sqrt(runEons / 12.0) * 1.25.pow((groupCount(6) + groupCount(9)).toDouble())).toLong()

    private fun resetInfo(layer: Int): String = when (layer) {
        0 -> "Have: ${format(units)} ⚡ · Gain: +${newLifeGain()} ⌬ · Done ×${totalResets[0]}"
        1 -> "⌬ this life: ${format(runGenes)}/30 · Gain: +${rebirthGain()} ◉ · Done ×${totalResets[1]}"
        2 -> "◉ this rebirth: ${format(runSouls)}/25 · Gain: +${ascensionGain()} ✦ · Done ×${totalResets[2]}"
        3 -> "✦ this ascension: ${format(runStars)}/20 · Gain: +${transcendenceGain()} ⌛ · Done ×${totalResets[3]}"
        else -> "⌛ this transcendence: ${format(runEons)}/12 · Gain: +${bufferLoopGain()} ∞ · Done ×${totalResets[4]}"
    }

    private fun resetButtonLabel(layer: Int): String = when (layer) {
        0 -> if (newLifeGain() >= 1) "NEW LIFE · +${newLifeGain()} ⌬" else "NEW LIFE · needs 100K ⚡"
        1 -> if (rebirthGain() >= 1) "REBIRTH · +${rebirthGain()} ◉" else "REBIRTH · needs 30 ⌬"
        2 -> if (ascensionGain() >= 1) "ASCENSION · +${ascensionGain()} ✦" else "ASCENSION · needs 25 ◉"
        3 -> if (transcendenceGain() >= 1) "TRANSCENDENCE · +${transcendenceGain()} ⌛" else "TRANSCENDENCE · needs 20 ✦"
        else -> if (bufferLoopGain() >= 1) "BUFFER LOOP · +${bufferLoopGain()} ∞" else "BUFFER LOOP · needs 12 ⌛"
    }

    private fun wipeRun(clearGenes: Boolean = false, clearSouls: Boolean = false, clearStars: Boolean = false, clearEons: Boolean = false) {
        units = 0.0; runUnits = 0.0; heat = 0.0; sparks = 0.0
        amount.fill(0.0); bought.fill(0)
        if (clearGenes) { genes = 0.0; runGenes = 0.0 }
        if (clearSouls) { souls = 0.0; runSouls = 0.0 }
        if (clearStars) { stars = 0.0; runStars = 0.0 }
        if (clearEons) { eons = 0.0; runEons = 0.0 }
    }

    private fun doReset(layer: Int) {
        when (layer) {
            0 -> { val g = newLifeGain(); if (g < 1) { toastNeed("100K ⚡ this run"); return }
                genes += g; runGenes += g; totalResets[0]++; wipeRun(); lastEvent = "🧬 NEW LIFE. +$g ⌬ remain." }
            1 -> { val g = rebirthGain(); if (g < 1) { toastNeed("30 ⌬ this life"); return }
                souls += g; runSouls += g; totalResets[1]++; wipeRun(clearGenes = true); lastEvent = "◉ REBIRTH. +$g ◉ remain." }
            2 -> { val g = ascensionGain(); if (g < 1) { toastNeed("25 ◉ this rebirth"); return }
                stars += g; runStars += g; totalResets[2]++; wipeRun(clearGenes = true, clearSouls = true); lastEvent = "✦ ASCENSION. +$g ✦ remain." }
            3 -> { val g = transcendenceGain(); if (g < 1) { toastNeed("20 ✦ this ascension"); return }
                eons += g; runEons += g; totalResets[3]++; wipeRun(clearGenes = true, clearSouls = true, clearStars = true); lastEvent = "⌛ TRANSCENDENCE. +$g ⌛ remain." }
            else -> { val g = bufferLoopGain(); if (g < 1) { toastNeed("12 ⌛ this transcendence"); return }
                loops += g; totalResets[4]++; wipeRun(clearGenes = true, clearSouls = true, clearStars = true, clearEons = true); lastEvent = "∞ BUFFER LOOP. +$g ∞ remain. Buffer approves." }
        }
        save(); refreshUi()
    }

    private fun toastNeed(what: String) =
        Toast.makeText(this, "Not yet — needs $what", Toast.LENGTH_SHORT).show()

    // ================= bookkeeping =================

    private fun achievements(): Int = achievementThresholds.count { lifetimeUnits >= it }

    private fun addUnits(x: Double) {
        if (x <= 0.0) return
        units += x; runUnits += x; lifetimeUnits += x
        val now = achievements()
        if (now > knownAchievements) {
            knownAchievements = now
            lastEvent = "✦ milestone $now — the machine notices (+7% forever)"
            Toast.makeText(this, lastEvent, Toast.LENGTH_SHORT).show()
        }
    }

    private fun format(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "∞"
        if (v < 1000.0) return if (v == floor(v)) v.toLong().toString() else "%.1f".format(v)
        val suffixes = arrayOf("K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc")
        var value = v; var tier = -1
        while (value >= 1000.0 && tier < suffixes.lastIndex) { value /= 1000.0; tier++ }
        return if (tier <= suffixes.lastIndex && value < 1000.0) "%.2f%s".format(value, suffixes[tier])
            else "%.2e".format(v)
    }

    // ================= save / load =================

    private fun save() {
        if (!::prefs.isInitialized) return
        prefs.edit()
            .putString("units", units.toString()).putString("runUnits", runUnits.toString())
            .putString("lifetimeUnits", lifetimeUnits.toString()).putString("playTime", playTime.toString())
            .putString("sparks", sparks.toString()).putString("genes", genes.toString())
            .putString("souls", souls.toString()).putString("stars", stars.toString())
            .putString("eons", eons.toString()).putString("loops", loops.toString())
            .putString("runGenes", runGenes.toString()).putString("runSouls", runSouls.toString())
            .putString("runStars", runStars.toString()).putString("runEons", runEons.toString())
            .putLong("totalTaps", totalTaps)
            .putString("totalResets", totalResets.joinToString(","))
            .putString("amount", amount.joinToString(","))
            .putString("bought", bought.joinToString(","))
            .putString("upgrades", ownedUpgrades.indices.filter { ownedUpgrades[it] }.joinToString(","))
            .putLong("lastSeen", System.currentTimeMillis())
            .apply()
    }

    private fun load(): Double {
        fun str(key: String): Double = prefs.getString(key, "0")?.toDoubleOrNull() ?: 0.0
        units = str("units"); runUnits = str("runUnits"); lifetimeUnits = str("lifetimeUnits"); playTime = str("playTime")
        sparks = str("sparks"); genes = str("genes"); souls = str("souls"); stars = str("stars"); eons = str("eons"); loops = str("loops")
        if (genes == 0.0) genes = str("darkMatter") // migrate the old prestige currency
        runGenes = str("runGenes"); runSouls = str("runSouls"); runStars = str("runStars"); runEons = str("runEons")
        totalTaps = prefs.getLong("totalTaps", 0)
        prefs.getString("totalResets", null)?.split(",")?.forEachIndexed { i, s -> if (i < 5) totalResets[i] = s.toLongOrNull() ?: 0 }
        prefs.getString("amount", null)?.split(",")?.forEachIndexed { i, s -> if (i < 8) amount[i] = s.toDoubleOrNull() ?: 0.0 }
        prefs.getString("bought", null)?.split(",")?.forEachIndexed { i, s -> if (i < 8) bought[i] = s.toIntOrNull() ?: 0 }
        prefs.getString("upgrades", null)?.split(",")?.forEach { s -> s.toIntOrNull()?.let { if (it in 0..199) ownedUpgrades[it] = true } }
        knownAchievements = achievements()

        val lastSeen = prefs.getLong("lastSeen", 0L)
        if (lastSeen == 0L) return 0.0
        val capHours = min(24.0, 8.0 + groupCount(5) * 0.5)
        val elapsedSec = min((System.currentTimeMillis() - lastSeen) / 1000.0, capHours * 3600.0)
        if (elapsedSec < 60.0) return 0.0
        val offlineRate = min(0.85, 0.35 + groupCount(5) * 0.01)
        return unitsPerSecond() * elapsedSec * offlineRate
    }
}
