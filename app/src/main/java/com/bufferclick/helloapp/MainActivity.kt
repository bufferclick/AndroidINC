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
 * And% - by Buffer.
 *
 * Antimatter Dimensions in spirit: you do not tap. You buy Dimensions.
 * Dimension 1 makes Energy. Every Dimension above it makes more of the
 * Dimension below it. Then come the skill tree, the other currencies,
 * and five increasingly rude reset layers.
 *
 * Black and white. No emojis. The numbers are the decoration.
 */
class MainActivity : AppCompatActivity() {

    // ----- Dimensions: tier 0 makes Energy, tier i makes tier i-1 -----
    private val names = arrayOf("Tap Coil", "Dynamo", "Turbine", "Fusion Cell", "Plasma Loom", "Antimatter Fan", "Stellar Forge", "Buffer Core")
    private val baseCost = doubleArrayOf(10.0, 80.0, 720.0, 8_600.0, 95_000.0, 1_100_000.0, 15_000_000.0, 220_000_000.0)
    private val baseRate = doubleArrayOf(1.0, 0.60, 0.50, 0.42, 0.36, 0.30, 0.26, 0.22)
    private val amount = DoubleArray(8)
    private val bought = IntArray(8)

    // ----- seven currencies, all feeding each other -----
    private var units = 0.0        // Energy, the main one
    private var sparks = 0.0       // from Dimension 8 and Golden Pulses
    private var genes = 0.0        // from New Life
    private var souls = 0.0        // from Rebirth
    private var stars = 0.0        // from Ascension
    private var eons = 0.0         // from Transcendence
    private var loops = 0.0        // from the Buffer Loop

    private var runUnits = 0.0
    private var runGenes = 0.0
    private var runSouls = 0.0
    private var runStars = 0.0
    private var runEons = 0.0
    private var lifetimeUnits = 0.0
    private val totalResets = LongArray(5)
    private var playTime = 0.0

    private var nextPulseAt = 60.0
    private var pulseUntil = -1.0
    private var lastEvent = "Buy Dimension 1."
    private var knownAchievements = 0
    private var tickCount = 0L

    private val upgradeLevels = IntArray(SkillTreeData.groups.size * SkillTreeData.PER_GROUP)

    // ----- the Percent Dial, Surge, and Fusion (the new core loop) -----
    private var combo = 0
    private var bestCombo = 0
    private var comboExpiresAt = -1.0
    private var targetCenter = 80.0
    private var targetHalfWidth = 7.0
    private var surgeMeter = 0.0
    private var surgeUntil = -1.0
    private var cores = 0
    private val fuseLevels = IntArray(8)
    private var totalLocks = 0L
    private var perfectLocks = 0L
    private var totalFuses = 0L
    private var surgeActivations = 0L
    private val achievementThresholds = doubleArrayOf(1e3, 1e5, 1e7, 1e9, 1e11, 1e13, 1e15, 1e18, 1e21, 1e24)

    private lateinit var prefs: SharedPreferences
    private lateinit var splashLayout: LinearLayout
    private lateinit var mainLayout: LinearLayout
    private lateinit var unitsText: TextView
    private lateinit var subText: TextView
    private lateinit var currenciesText: TextView
    private lateinit var eventText: TextView
    private lateinit var statusText: TextView
    private lateinit var gameScreen: LinearLayout
    private lateinit var treeScreen: LinearLayout
    private lateinit var resetScreen: ScrollView
    private lateinit var treeView: SkillTreeView
    private lateinit var treeCurrencyText: TextView
    private lateinit var treeHintText: TextView
    private lateinit var fuseScreen: ScrollView
    private lateinit var statsScreen: ScrollView
    private lateinit var statsText: TextView
    private lateinit var dialView: PercentDialView
    private lateinit var dialInfoText: TextView
    private lateinit var lockButton: Button
    private lateinit var surgeButton: Button
    private lateinit var surgeInfoText: TextView
    private lateinit var buyMaxButton: Button
    private val fuseInfoTexts = ArrayList<TextView>()
    private val fuseButtons = ArrayList<Button>()
    private val dimInfoTexts = ArrayList<TextView>()
    private val dimButtons = ArrayList<Button>()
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
            lastEvent = "Offline: +${format(offlineGain)} Energy (full rate, no cap)"
        }
        knownAchievements = achievements()
        refreshUi()
        handler.postDelayed({ splashDone() }, 1600)
    }

    private fun splashDone() {
        splashLayout.visibility = View.GONE
        mainLayout.visibility = View.VISIBLE
        handler.post(ticker)
    }

    override fun onPause() {
        save()
        super.onPause()
    }

    // ================= helpers =================

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun outline(color: Int = Color.WHITE, fill: Int = Color.BLACK, radius: Int = 10, stroke: Int = 2) =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = 0f; setStroke(dp(stroke), color) // rectangles. only rectangles.
        }

    private fun fillRect(color: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = 0f; setStroke(dp(2), Color.WHITE)
    }

    private val greenBg by lazy { fillRect(Color.rgb(21, 128, 61)) }
    private val redBg by lazy { fillRect(Color.rgb(153, 27, 27)) }

    private fun plainButton(text: String, size: Float = 15f) = Button(this).apply {
        this.text = text; textSize = size; setTextColor(Color.WHITE)
        background = outline(); typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(6), dp(4), dp(6), dp(4))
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
            setBackgroundColor(Color.BLACK)
        }
        splashLayout.addView(TextView(this).apply {
            text = "&%"; textSize = 92f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
        })
        splashLayout.addView(TextView(this).apply {
            text = "And%"; textSize = 32f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
        })
        splashLayout.addView(TextView(this).apply {
            text = "by Buffer"; textSize = 15f; setTextColor(Color.GRAY); gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(30))
        })
        splashLayout.addView(TextView(this).apply {
            text = "LOADING"; textSize = 12f; setTextColor(Color.GRAY)
            gravity = Gravity.CENTER; setPadding(0, dp(16), 0, 0)
        })
        root.addView(splashLayout, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildMain(root: FrameLayout) {
        mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setBackgroundColor(Color.BLACK)
            setPadding(dp(14), dp(12), dp(14), dp(8))
        }
        val content = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        buildGameScreen(content)
        buildFuseScreen(content)
        buildTreeScreen(content)
        buildResetScreen(content)
        buildStatsScreen(content)
        mainLayout.addView(content)

        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        for ((i, label) in arrayOf("GAME", "FUSE", "TREE", "RESETS", "STATS").withIndex()) {
            nav.addView(plainButton(label, 14f).apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) }
                setOnClickListener { showScreen(i) }
            })
        }
        mainLayout.addView(nav)
        mainLayout.addView(TextView(this).apply {
            text = "And% - by Buffer"; textSize = 10f; setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER; setPadding(0, dp(5), 0, 0)
        })
        root.addView(mainLayout, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showScreen(i: Int) {
        gameScreen.visibility = if (i == 0) View.VISIBLE else View.GONE
        fuseScreen.visibility = if (i == 1) View.VISIBLE else View.GONE
        treeScreen.visibility = if (i == 2) View.VISIBLE else View.GONE
        resetScreen.visibility = if (i == 3) View.VISIBLE else View.GONE
        statsScreen.visibility = if (i == 4) View.VISIBLE else View.GONE
        if (i == 2) treeView.refreshState()
        refreshUi()
    }

    private fun buildGameScreen(content: FrameLayout) {
        gameScreen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        gameScreen.addView(TextView(this).apply {
            text = "ENERGY"; textSize = 13f; setTextColor(Color.GRAY)
            gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
        })
        unitsText = TextView(this).apply {
            textSize = 42f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        gameScreen.addView(unitsText)
        subText = TextView(this).apply {
            textSize = 15f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
        }
        gameScreen.addView(subText)
        currenciesText = TextView(this).apply {
            textSize = 12.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.GRAY)
            gravity = Gravity.CENTER; setPadding(0, dp(6), 0, 0)
        }
        gameScreen.addView(currenciesText)
        eventText = TextView(this).apply {
            textSize = 13f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }
        gameScreen.addView(eventText)
        dialInfoText = TextView(this).apply {
            textSize = 13f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4))
        }
        gameScreen.addView(dialInfoText)
        dialView = PercentDialView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(52))
        }
        gameScreen.addView(dialView)
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        lockButton = plainButton("LOCK", 20f).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f).apply { setMargins(0, 0, dp(5), 0) }
            setOnClickListener { doLock() }
        }
        actionRow.addView(lockButton)
        surgeButton = plainButton("SURGE", 20f).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f).apply { setMargins(dp(5), 0, 0, 0) }
            setOnClickListener { activateSurge() }
        }
        actionRow.addView(surgeButton)
        gameScreen.addView(actionRow)
        surgeInfoText = TextView(this).apply {
            textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(Color.GRAY)
            gravity = Gravity.CENTER; setPadding(0, dp(5), 0, 0)
        }
        gameScreen.addView(surgeInfoText)

        buyMaxButton = plainButton("BUY MAX - ALL DIMENSIONS", 14f).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(8), 0, dp(8)) }
            setOnClickListener { buyMaxAll() }
        }
        gameScreen.addView(buyMaxButton)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (i in names.indices) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = outline(Color.DKGRAY, Color.BLACK, 8, 1)
                setPadding(dp(12), dp(9), dp(9), dp(9))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(7)) }
            }
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            texts.addView(TextView(this).apply {
                text = "Dimension ${i + 1} - ${names[i]}"; textSize = 16f
                typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            })
            val info = TextView(this).apply {
                textSize = 12.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.GRAY)
            }
            dimInfoTexts.add(info)
            texts.addView(info)
            row.addView(texts)
            val btn = plainButton("BUY", 13f).apply {
                layoutParams = LinearLayout.LayoutParams(dp(118), -2)
                val idx = i
                setOnClickListener { buyDimensionPressed(idx) }
            }
            dimButtons.add(btn)
            row.addView(btn)
            list.addView(row)
        }
        gameScreen.addView(ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
            addView(list)
        })
        statusText = TextView(this).apply {
            textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0)
        }
        gameScreen.addView(statusText)
        content.addView(gameScreen, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildFuseScreen(content: FrameLayout) {
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(10))
        }
        inner.addView(TextView(this).apply {
            text = "FUSION"; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
        })
        inner.addView(TextView(this).apply {
            text = "Burn 10 of a Dimension. Get 1 Core and that Dimension is x1.5 stronger, forever. Each Core also multiplies ALL production by x1.2."
            textSize = 13f; setTextColor(Color.GRAY); setPadding(0, dp(4), 0, dp(10))
        })
        for (i in names.indices) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = outline(Color.DKGRAY, Color.BLACK, 0, 1)
                setPadding(dp(12), dp(9), dp(9), dp(9))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(7)) }
            }
            val info = TextView(this).apply {
                textSize = 13f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            fuseInfoTexts.add(info)
            row.addView(info)
            val btn = plainButton("FUSE", 13f).apply {
                layoutParams = LinearLayout.LayoutParams(dp(96), -2)
                val idx = i
                setOnClickListener { fuseDimension(idx) }
            }
            fuseButtons.add(btn)
            row.addView(btn)
            inner.addView(row)
        }
        fuseScreen = ScrollView(this).apply { visibility = View.GONE; addView(inner) }
        content.addView(fuseScreen, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildStatsScreen(content: FrameLayout) {
        statsText = TextView(this).apply {
            textSize = 14f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        statsScreen = ScrollView(this).apply { visibility = View.GONE; addView(statsText) }
        content.addView(statsScreen, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildTreeScreen(content: FrameLayout) {
        treeScreen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(TextView(this).apply {
            text = "SKILL TREE"; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        top.addView(plainButton("-", 17f).apply {
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(42)).apply { setMargins(dp(3), 0, dp(3), 0) }
            setOnClickListener { treeView.zoomBy(0.75f) }
        })
        top.addView(plainButton("+", 17f).apply {
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(42)).apply { setMargins(dp(3), 0, dp(3), 0) }
            setOnClickListener { treeView.zoomBy(1.33f) }
        })
        top.addView(plainButton("ALL", 12f).apply {
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(42)).apply { setMargins(dp(3), 0, dp(3), 0) }
            setOnClickListener { treeView.resetView() }
        })
        treeScreen.addView(top)

        treeCurrencyText = TextView(this).apply {
            textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(Color.GRAY)
            setPadding(0, dp(5), 0, dp(5))
        }
        treeScreen.addView(treeCurrencyText)

        val frame = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        treeView = SkillTreeView(this).apply {
            levels = upgradeLevels
            canAfford = { u ->
                upgradeLevels[u.id] < UpgradeDef.MAX_LEVEL && currencyOf(u.currency) >= u.costAt(upgradeLevels[u.id])
            }
            prereqMet = { u -> u.prereq < 0 || upgradeLevels[u.prereq] >= 1 }
            priceText = { u -> "${format(u.costAt(upgradeLevels[u.id]))} ${Cur.SHORT[u.currency]}" }
            onNodePressed = { id -> buyUpgrade(id) }
        }
        frame.addView(treeView, FrameLayout.LayoutParams(-1, -1))

        // side shortcuts: fly straight to a group
        val sidebarScroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(92), -1, Gravity.END)
        }
        val sidebar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            setBackgroundColor(Color.argb(170, 0, 0, 0))
        }
        for (g in SkillTreeData.groups.indices) {
            sidebar.addView(plainButton(SkillTreeData.groups[g].name, 10f).apply {
                layoutParams = LinearLayout.LayoutParams(-1, dp(46)).apply { setMargins(0, 0, 0, dp(5)) }
                setOnClickListener { treeView.focusGroup(g) }
            })
        }
        sidebarScroll.addView(sidebar)
        frame.addView(sidebarScroll)
        treeScreen.addView(frame)

        treeHintText = TextView(this).apply {
            textSize = 12f; setTextColor(Color.GRAY); setPadding(dp(2), dp(7), dp(2), 0)
            text = "Drag to move. Pinch or use + and - to zoom. Green card: pressing buys. Red card: cannot buy yet."
        }
        treeScreen.addView(treeHintText)
        content.addView(treeScreen, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildResetScreen(content: FrameLayout) {
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(10))
        }
        inner.addView(TextView(this).apply {
            text = "RESETS"; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(4))
        })
        inner.addView(TextView(this).apply {
            text = "Delete progress. Keep the power. Tree upgrades and achievements are permanent."
            textSize = 13f; setTextColor(Color.GRAY); setPadding(0, 0, 0, dp(10))
        })
        val layers = arrayOf(
            "NEW LIFE" to "Reset Energy, Dimensions and Sparks. Gain Genes.",
            "REBIRTH" to "Also resets Genes. Gain Souls.",
            "ASCENSION" to "Also resets Souls. Gain Stars.",
            "TRANSCENDENCE" to "Also resets Stars. Gain Eons.",
            "BUFFER LOOP" to "Resets everything below it. Gain Loops. By Buffer."
        )
        for (layer in layers.indices) {
            val (title, desc) = layers[layer]
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = outline(Color.DKGRAY, Color.BLACK, 8, 1)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) }
            }
            card.addView(TextView(this).apply {
                text = title; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            })
            card.addView(TextView(this).apply {
                text = desc; textSize = 13f; setTextColor(Color.GRAY); setPadding(0, dp(3), 0, dp(3))
            })
            val info = TextView(this).apply { textSize = 12.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.LTGRAY) }
            resetInfoTexts.add(info)
            card.addView(info)
            val btn = plainButton(title, 14f).apply {
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) }
                val l = layer
                setOnClickListener { doReset(l) }
            }
            resetButtons.add(btn)
            card.addView(btn)
            inner.addView(card)
        }
        resetScreen = ScrollView(this).apply { visibility = View.GONE; addView(inner) }
        content.addView(resetScreen, FrameLayout.LayoutParams(-1, -1))
    }

    // ================= refresh =================

    private fun refreshUi() {
        if (!::unitsText.isInitialized) return
        unitsText.text = format(units)
        subText.text = "${format(unitsPerSecond())} Energy per second"
        currenciesText.text = currencyLine()
        eventText.text = if (pulseUntil > playTime) "GOLDEN PULSE x3" else lastEvent
        statusText.text = "Dimensions ${format(amount.sum())} | Bought ${bought.sum()} | " +
            "Tree ${upgradeLevels.sum()}/${UpgradeDef.MAX_LEVEL * upgradeLevels.size} | Achievements ${achievements()}/10 | Resets ${totalResets.sum()}"

        val rates = effectiveRates()
        for (i in names.indices) {
            val milestoneMult = 2.0.pow((bought[i] / 10).toDouble())
            dimInfoTexts[i].text = if (i == 0) {
                "${format(amount[i])} | x${format(milestoneMult)} | ${format(amount[i] * rates[i])} Energy/s"
            } else {
                "${format(amount[i])} | x${format(milestoneMult)} | makes ${format(amount[i] * rates[i])} D${i}/s"
            }
            val c = cost(i)
            dimButtons[i].text = "BUY\n${format(c)}"
            dimButtons[i].background = if (c <= units) greenBg else redBg
            dimButtons[i].setTextColor(Color.WHITE)
        }

        if (::dialView.isInitialized) {
            val pct = dialPercent()
            dialView.percent = pct
            dialView.targetLow = targetCenter - targetHalfWidth
            dialView.targetHigh = targetCenter + targetHalfWidth
            dialView.invalidate()
            val inZone = kotlin.math.abs(pct - targetCenter) <= targetHalfWidth
            dialInfoText.text = "DIAL ${pct.toInt()}% | TARGET ${(targetCenter - targetHalfWidth).toInt()}-${(targetCenter + targetHalfWidth).toInt()}% | COMBO x$combo (+${combo * 8}%)"
            lockButton.background = if (inZone) greenBg else redBg
            val surgeActive = playTime < surgeUntil
            surgeInfoText.text = when {
                surgeActive -> "SURGE ACTIVE: x5 for ${max(0.0, surgeUntil - playTime).toInt()}s"
                else -> "SURGE ${surgeMeter.toInt()}/100 - fills from production and PERFECT locks"
            }
            surgeButton.background = if (surgeActive || surgeMeter >= 100.0) greenBg else redBg
            buyMaxButton.background = if (bestBuyIndex() >= 0) greenBg else redBg
        }
        for (i in fuseInfoTexts.indices) {
            fuseInfoTexts[i].text = "D${i + 1} ${names[i]}: ${format(amount[i])} owned | fused x${fuseLevels[i]} | Cores: $cores"
            fuseButtons[i].background = if (amount[i] >= 10.0) greenBg else redBg
        }
        if (::statsText.isInitialized) statsText.text = buildStats()

        if (::treeCurrencyText.isInitialized) {
            treeCurrencyText.text = currencyLine()
            treeHintText.text = "Drag to move. Pinch or use + and - to zoom. Green card: pressing buys. " +
                "Red card: cannot buy yet. Owned: ${upgradeLevels.sum()}/${UpgradeDef.MAX_LEVEL * upgradeLevels.size} levels"
            if (::treeView.isInitialized) treeView.refreshState()
        }
        for (layer in resetInfoTexts.indices) {
            resetInfoTexts[layer].text = resetInfo(layer)
            resetButtons[layer].text = resetButtonLabel(layer)
            resetButtons[layer].background = if (resetGain(layer) >= 1) greenBg else redBg
            resetButtons[layer].setTextColor(Color.WHITE)
        }
    }

    private fun currencyLine(): String =
        "Sparks ${format(sparks)} | Genes ${format(genes)} | Souls ${format(souls)} | " +
            "Stars ${format(stars)} | Eons ${format(eons)} | Loops ${format(loops)}"

    // ================= the machine (Antimatter Dimensions style) =================

    private fun tick(dt: Double) {
        playTime += dt
        if (combo > 0 && playTime > comboExpiresAt) combo = 0
        if (playTime >= surgeUntil) {
            surgeMeter = min(100.0, surgeMeter + dt * (0.4 + amount.sum() * 0.004))
        }
        if (playTime >= nextPulseAt) {
            pulseUntil = playTime + 15.0 + groupLevels(5) * 0.2
            nextPulseAt = playTime + max(35.0, 90.0 + Random.nextDouble(0.0, 90.0) - groupLevels(5) * 1.0)
        }
        // Sparks flow from the top Dimension, and rain during a pulse
        sparks += dt * (amount[7] * 0.10 + if (pulseUntil > playTime) 0.4 + 0.02 * groupLevels(1) else 0.0)

        val rates = effectiveRates()
        val snap = amount.copyOf()
        for (i in 7 downTo 1) amount[i - 1] += snap[i] * rates[i] * dt
        addUnits(snap[0] * rates[0] * dt)

        if (++tickCount % 50L == 0L) save()
        refreshUi()
    }

    private fun groupLevels(g: Int): Int =
        (g * SkillTreeData.PER_GROUP until g * SkillTreeData.PER_GROUP + SkillTreeData.PER_GROUP).sumOf { upgradeLevels[it] }

    private fun totalLevels(): Int = upgradeLevels.sum()

    private fun resonanceValue(): Double =
        1.0 + (0.18 + 0.004 * groupLevels(8)) * sin(playTime / 47.0) + 0.06 * sin(playTime / 9.3)

    private fun effectiveRates(): DoubleArray {
        val global = globalMultiplier()
        return DoubleArray(8) { i ->
            val milestone = 2.0.pow((bought[i] / 10).toDouble())
            val nextTierSynergy = if (i < 7) 1.0 + min(amount[i + 1], 5_000.0) * 0.002
                else 1.0 + loops * 0.02 + genes * 0.005
            val pyro = if (i >= 4) 1.06.pow(groupLevels(7).toDouble()) else 1.0
            val fusion = 1.5.pow(fuseLevels[i].toDouble())
            val harmonic = 1.0 + 0.02 * ((bought.sum() + i * 7) % 5)
            baseRate[i] * milestone * nextTierSynergy * pyro * fusion * harmonic * global
        }
    }

    private fun globalMultiplier(): Double {
        val currencySynergy = (1.0 + genes * 0.04) * (1.0 + souls * 0.07) * (1.0 + stars * 0.10) *
            (1.0 + eons * 0.15) * (1.0 + loops * 0.25) * (1.0 + sparks * 0.005)
        val treeMult = 1.025.pow(totalLevels().toDouble()) *
            1.02.pow(groupLevels(0).toDouble()) *
            1.03.pow(groupLevels(6).toDouble()) *
            1.04.pow(groupLevels(9).toDouble())
        val pulseFactor = (if (pulseUntil > playTime) 3.0 else 1.0) + groupLevels(1) * 0.01
        val comboFactor = 1.0 + combo * 0.08
        val surgeFactor = if (playTime < surgeUntil) 5.0 else 1.0
        val coresFactor = 1.2.pow(cores.toDouble())
        return currencySynergy * treeMult * (1.0 + achievements() * 0.07) * resonanceValue() * pulseFactor * comboFactor * surgeFactor * coresFactor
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

    // ================= Dimensions =================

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

    private fun buyDimension(i: Int): Boolean {
        val c = cost(i)
        if (c > units) return false
        units -= c
        amount[i] += 1.0
        bought[i]++
        if (bought[i] % 10 == 0) {
            sparks += 5.0
            lastEvent = "Dimension ${i + 1} output doubled (x${bought[i]} bought). +5 Sparks"
        }
        return true
    }

    private fun buyDimensionPressed(i: Int) {
        if (buyDimension(i)) { save(); refreshUi() }
    }

    private fun buyMaxAll() {
        var boughtAny = false
        var guard = 0
        while (guard++ < 2000) {
            val best = bestBuyIndex()
            if (best < 0 || !buyDimension(best)) break
            boughtAny = true
        }
        if (boughtAny) { lastEvent = "Bought everything worth buying."; save() }
        refreshUi()
    }

    // ================= the dial, surge, fusion =================

    private fun dialPercent(): Double = 50.0 + 50.0 * sin(playTime * 1.35)

    private fun doLock() {
        totalLocks++
        val pct = dialPercent()
        val dist = kotlin.math.abs(pct - targetCenter)
        when {
            dist <= targetHalfWidth -> {
                combo++
                if (combo > bestCombo) bestCombo = combo
                comboExpiresAt = playTime + 15.0
                perfectLocks++
                surgeMeter = min(100.0, surgeMeter + 25.0)
                val burst = max(10.0, unitsPerSecond() * 12.0 * (1.0 + combo * 0.2))
                addUnits(burst)
                lastEvent = "PERFECT LOCK. Combo x$combo. +${format(burst)} Energy"
            }
            dist <= targetHalfWidth * 2.5 -> {
                val burst = max(5.0, unitsPerSecond() * 4.0)
                addUnits(burst)
                lastEvent = "Close. +${format(burst)} Energy. Combo kept at x$combo"
            }
            else -> {
                combo = 0
                val burst = max(2.0, unitsPerSecond() * 1.0)
                addUnits(burst)
                lastEvent = "Miss. Combo lost. +${format(burst)} Energy"
            }
        }
        targetCenter = 15.0 + Random.nextDouble(0.0, 70.0)
        targetHalfWidth = max(3.5, 8.0 - combo * 0.4)
        save(); refreshUi()
    }

    private fun activateSurge() {
        if (playTime < surgeUntil || surgeMeter < 100.0) return
        surgeMeter = 0.0
        surgeUntil = playTime + 20.0
        surgeActivations++
        lastEvent = "SURGE. Everything x5 for 20 seconds."
        save(); refreshUi()
    }

    private fun fuseDimension(i: Int) {
        if (amount[i] < 10.0) return
        amount[i] -= 10.0
        fuseLevels[i]++
        cores++
        totalFuses++
        lastEvent = "Fused 10 D${i + 1}. Core gained. D${i + 1} is x1.5 stronger forever."
        save(); refreshUi()
    }

    private fun buildStats(): String {
        val mins = (playTime / 60).toLong()
        return "AND% - STATISTICS\nby Buffer\n\n" +
            "Energy (lifetime): ${format(lifetimeUnits)}\n" +
            "Energy per second: ${format(unitsPerSecond())}\n" +
            "Play time: ${mins} min\n\n" +
            "Dimensions bought: ${bought.sum()}\n" +
            "Dial locks: $totalLocks (perfect: $perfectLocks)\n" +
            "Best combo: x$bestCombo\n" +
            "Surges activated: $surgeActivations\n" +
            "Fusions: $totalFuses | Cores: $cores (x${format(1.2.pow(cores.toDouble()))} to everything)\n\n" +
            "Tree levels: ${upgradeLevels.sum()} / ${UpgradeDef.MAX_LEVEL * upgradeLevels.size}\n" +
            "Achievements: ${achievements()} / 10\n" +
            "Resets: New Life x${totalResets[0]} | Rebirth x${totalResets[1]} | Ascension x${totalResets[2]} | Transcendence x${totalResets[3]} | Buffer Loop x${totalResets[4]}\n\n" +
            "Currencies\nSparks ${format(sparks)}\nGenes ${format(genes)}\nSouls ${format(souls)}\nStars ${format(stars)}\nEons ${format(eons)}\nLoops ${format(loops)}"
    }

    // ================= skill tree =================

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

    /** Pressing a card buys one level. If it cannot be bought, nothing happens. */
    private fun buyUpgrade(id: Int) {
        val u = SkillTreeData.upgrades[id]
        val level = upgradeLevels[id]
        if (level >= UpgradeDef.MAX_LEVEL) return
        if (u.prereq >= 0 && upgradeLevels[u.prereq] < 1) return
        val price = u.costAt(level)
        if (currencyOf(u.currency) < price) return
        spendCurrency(u.currency, price)
        upgradeLevels[id]++
        lastEvent = "${u.name} level ${upgradeLevels[id]}/${UpgradeDef.MAX_LEVEL}"
        treeView.refreshState()
        save(); refreshUi()
    }

    // ================= resets =================

    private fun resetGain(layer: Int): Long = when (layer) {
        0 -> if (units < 1e5) 0 else floor(sqrt(units / 1e5) * (1.0 + souls * 0.08 + stars * 0.04) * 1.02.pow(groupLevels(2).toDouble()) * (1.0 + loops * 0.1)).toLong()
        1 -> if (runGenes < 30) 0 else floor(sqrt(runGenes / 30.0) * (1.0 + stars * 0.08) * 1.02.pow(groupLevels(3).toDouble()) * (1.0 + loops * 0.1)).toLong()
        2 -> if (runSouls < 25) 0 else floor(sqrt(runSouls / 25.0) * (1.0 + eons * 0.08) * 1.02.pow(groupLevels(4).toDouble()) * (1.0 + loops * 0.1)).toLong()
        3 -> if (runStars < 20) 0 else floor(sqrt(runStars / 20.0) * (1.0 + loops * 0.12) * 1.02.pow(groupLevels(5).toDouble())).toLong()
        else -> if (runEons < 12) 0 else floor(sqrt(runEons / 12.0) * 1.03.pow((groupLevels(6) + groupLevels(9)).toDouble())).toLong()
    }

    private fun resetInfo(layer: Int): String = when (layer) {
        0 -> "Energy now: ${format(units)} | Gain: +${resetGain(0)} Genes | Done x${totalResets[0]}"
        1 -> "Genes this life: ${format(runGenes)} / 30 | Gain: +${resetGain(1)} Souls | Done x${totalResets[1]}"
        2 -> "Souls this rebirth: ${format(runSouls)} / 25 | Gain: +${resetGain(2)} Stars | Done x${totalResets[2]}"
        3 -> "Stars this ascension: ${format(runStars)} / 20 | Gain: +${resetGain(3)} Eons | Done x${totalResets[3]}"
        else -> "Eons this transcendence: ${format(runEons)} / 12 | Gain: +${resetGain(4)} Loops | Done x${totalResets[4]}"
    }

    private fun resetButtonLabel(layer: Int): String {
        val names = arrayOf("NEW LIFE", "REBIRTH", "ASCENSION", "TRANSCENDENCE", "BUFFER LOOP")
        val gainNames = arrayOf("Genes", "Souls", "Stars", "Eons", "Loops")
        val g = resetGain(layer)
        return if (g >= 1) "${names[layer]} (+$g ${gainNames[layer]})" else names[layer]
    }

    private fun wipeRun(clearGenes: Boolean = false, clearSouls: Boolean = false, clearStars: Boolean = false, clearEons: Boolean = false) {
        units = 0.0; runUnits = 0.0; sparks = 0.0
        amount.fill(0.0); bought.fill(0)
        if (clearGenes) { genes = 0.0; runGenes = 0.0 }
        if (clearSouls) { souls = 0.0; runSouls = 0.0 }
        if (clearStars) { stars = 0.0; runStars = 0.0 }
        if (clearEons) { eons = 0.0; runEons = 0.0 }
    }

    private fun doReset(layer: Int) {
        val g = resetGain(layer)
        if (g < 1) return
        when (layer) {
            0 -> { genes += g; runGenes += g; totalResets[0]++; wipeRun(); lastEvent = "NEW LIFE. +$g Genes kept." }
            1 -> { souls += g; runSouls += g; totalResets[1]++; wipeRun(clearGenes = true); lastEvent = "REBIRTH. +$g Souls kept." }
            2 -> { stars += g; runStars += g; totalResets[2]++; wipeRun(clearGenes = true, clearSouls = true); lastEvent = "ASCENSION. +$g Stars kept." }
            3 -> { eons += g; runEons += g; totalResets[3]++; wipeRun(clearGenes = true, clearSouls = true, clearStars = true); lastEvent = "TRANSCENDENCE. +$g Eons kept." }
            else -> { loops += g; totalResets[4]++; wipeRun(clearGenes = true, clearSouls = true, clearStars = true, clearEons = true); lastEvent = "BUFFER LOOP. +$g Loops kept." }
        }
        save(); refreshUi()
    }

    // ================= bookkeeping =================

    private fun achievements(): Int = achievementThresholds.count { lifetimeUnits >= it }

    private fun addUnits(x: Double) {
        if (x <= 0.0) return
        units += x; runUnits += x; lifetimeUnits += x
        val now = achievements()
        if (now > knownAchievements) {
            knownAchievements = now
            lastEvent = "Achievement $now of 10 reached. Production +7% permanently."
            Toast.makeText(this, lastEvent, Toast.LENGTH_SHORT).show()
        }
    }

    private fun format(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "Infinity"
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
            .putString("totalResets", totalResets.joinToString(","))
            .putString("amount", amount.joinToString(","))
            .putString("bought", bought.joinToString(","))
            .putString("upgradeLevels", upgradeLevels.joinToString(","))
            .putInt("cores", cores)
            .putString("fuseLevels", fuseLevels.joinToString(","))
            .putLong("totalLocks", totalLocks).putLong("perfectLocks", perfectLocks)
            .putLong("totalFuses", totalFuses).putLong("surgeActivations", surgeActivations)
            .putLong("bestCombo", bestCombo.toLong())
            .putLong("lastSeen", System.currentTimeMillis())
            .apply()
    }

    /** Offline earnings: full production rate, no time cap, no tax. Like you never left. */
    private fun load(): Double {
        if (!prefs.contains("lastSeen")) { units = 10.0; return 0.0 } // fresh start: exactly one Dimension 1
        fun str(key: String): Double = prefs.getString(key, "0")?.toDoubleOrNull() ?: 0.0
        units = str("units"); runUnits = str("runUnits"); lifetimeUnits = str("lifetimeUnits"); playTime = str("playTime")
        sparks = str("sparks"); genes = str("genes"); souls = str("souls"); stars = str("stars"); eons = str("eons"); loops = str("loops")
        if (genes == 0.0) genes = str("darkMatter")
        runGenes = str("runGenes"); runSouls = str("runSouls"); runStars = str("runStars"); runEons = str("runEons")
        prefs.getString("totalResets", null)?.split(",")?.forEachIndexed { i, s -> if (i < 5) totalResets[i] = s.toLongOrNull() ?: 0 }
        prefs.getString("amount", null)?.split(",")?.forEachIndexed { i, s -> if (i < 8) amount[i] = s.toDoubleOrNull() ?: 0.0 }
        prefs.getString("bought", null)?.split(",")?.forEachIndexed { i, s -> if (i < 8) bought[i] = s.toIntOrNull() ?: 0 }
        prefs.getString("upgradeLevels", null)?.split(",")?.forEachIndexed { i, s ->
            if (i < upgradeLevels.size) upgradeLevels[i] = (s.toIntOrNull() ?: 0).coerceIn(0, UpgradeDef.MAX_LEVEL)
        }
        cores = prefs.getInt("cores", 0)
        prefs.getString("fuseLevels", null)?.split(",")?.forEachIndexed { i, s -> if (i < 8) fuseLevels[i] = s.toIntOrNull() ?: 0 }
        totalLocks = prefs.getLong("totalLocks", 0); perfectLocks = prefs.getLong("perfectLocks", 0)
        totalFuses = prefs.getLong("totalFuses", 0); surgeActivations = prefs.getLong("surgeActivations", 0)
        bestCombo = prefs.getLong("bestCombo", 0).toInt()
        knownAchievements = achievements()

        val lastSeen = prefs.getLong("lastSeen", 0L)
        if (lastSeen == 0L) return 0.0
        val elapsedSec = (System.currentTimeMillis() - lastSeen) / 1000.0
        if (elapsedSec < 60.0) return 0.0
        return unitsPerSecond() * elapsedSec
    }
}
