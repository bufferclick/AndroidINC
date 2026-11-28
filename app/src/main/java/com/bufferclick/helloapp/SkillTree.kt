package com.bufferclick.helloapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Currency indices used everywhere. */
object Cur {
    const val ENERGY = 0
    const val SPARKS = 1
    const val GENES = 2
    const val SOULS = 3
    const val STARS = 4
    const val EONS = 5
    const val LOOPS = 6
    val SYMBOLS = arrayOf("⚡", "✧", "⌬", "◉", "✦", "⌛", "∞")
    val NAMES = arrayOf("Energy", "Sparks", "Genes", "Souls", "Stars", "Eons", "Loops")
}

data class GroupDef(
    val name: String,
    val symbol: String,
    val color: Int,
    val currency: Int,
    val bonus: String
)

data class UpgradeDef(
    val id: Int,
    val group: Int,
    val name: String,
    val currency: Int,
    val cost: Double,
    val prereq: Int,
    val x: Float,
    val y: Float
)

/**
 * THE GIANT TREE: 10 groups x 20 upgrades = 200 upgrades.
 * Generated, because hand-writing 200 upgrades is how Buffer stays sane.
 * Each group is 4 branches of 5; a branch unlocks after the previous
 * branch is finished, and every upgrade also gives +16% to EVERYTHING.
 */
object SkillTreeData {
    val groups = arrayOf(
        GroupDef("VOLT", "⚡", Color.rgb(255, 214, 10), Cur.ENERGY, "Energy production & tap power"),
        GroupDef("EMBER", "✧", Color.rgb(255, 90, 60), Cur.SPARKS, "Crit chance, crit size & Spark flow"),
        GroupDef("GENE", "⌬", Color.rgb(80, 255, 140), Cur.GENES, "New Life (⌬) gains"),
        GroupDef("SOUL", "◉", Color.rgb(190, 120, 255), Cur.SOULS, "Rebirth (◉) gains"),
        GroupDef("STAR", "✦", Color.rgb(255, 170, 40), Cur.STARS, "Ascension (✦) gains"),
        GroupDef("CHRONO", "⌛", Color.rgb(80, 220, 255), Cur.EONS, "Offline earnings & Pulse timing"),
        GroupDef("LOOP", "∞", Color.rgb(255, 80, 200), Cur.LOOPS, "Raw power. Loops feed everything"),
        GroupDef("PYRO", "♨", Color.rgb(255, 120, 20), Cur.ENERGY, "Heat capacity & heat forgiveness"),
        GroupDef("WAVE", "∿", Color.rgb(60, 255, 220), Cur.SPARKS, "Resonance amplitude"),
        GroupDef("BUFFER", "β", Color.rgb(140, 160, 255), Cur.LOOPS, "By Buffer. Suspiciously strong")
    )

    private val prefixes = arrayOf("Primed", "Hidden", "Radiant", "Forbidden")
    private val nouns = arrayOf(
        arrayOf("Coil", "Circuit", "Dynamo", "Capacitor", "Overcharge"),
        arrayOf("Spark", "Kindling", "Flare", "Wildfire", "Supernova"),
        arrayOf("Helix", "Codon", "Genome", "Mutation", "Apex Gene"),
        arrayOf("Echo", "Vessel", "Lantern", "Choir", "Eternity"),
        arrayOf("Comet", "Nebula", "Quasar", "Zenith", "Big Bang"),
        arrayOf("Pendulum", "Hourglass", "Paradox", "Relic", "Heat Death"),
        arrayOf("Cycle", "Recursion", "Ouroboros", "Fixed Point", "Percent Singularity"),
        arrayOf("Ember Bed", "Furnace", "Plasma Vent", "Core Tap", "Sun Thief"),
        arrayOf("Ripple", "Harmonic", "Standing Wave", "Resonator", "Perfect Pitch"),
        arrayOf("Signature", "Watermark", "Initials", "Master Key", "The Percent Throne")
    )

    private fun costFor(group: Int, index: Int): Double {
        val g = groups[group]
        return when (g.currency) {
            Cur.ENERGY -> 400.0 * 6.0.pow(group.toDouble()) * 2.15.pow(index.toDouble())
            Cur.SPARKS -> 8.0 * (group + 1) * 1.75.pow(index.toDouble())
            Cur.GENES, Cur.SOULS, Cur.STARS, Cur.EONS -> 4.0 * 1.8.pow(index.toDouble())
            else -> 3.0 * 1.85.pow(index.toDouble()) // LOOPS
        }
    }

    val upgrades: List<UpgradeDef> = run {
        val list = ArrayList<UpgradeDef>(200)
        for (g in groups.indices) {
            val centerX = 600f + (g % 5) * 1150f
            val centerY = 650f + (g / 5) * 1750f
            for (i in 0 until 20) {
                val branch = i / 5
                val depth = i % 5
                val angle = Math.toRadians(-90.0 + branch * 90.0 + g * 13.0)
                val radius = 120.0 + depth * 92.0
                val x = centerX + (cos(angle) * radius).toFloat()
                val y = centerY + (sin(angle) * radius * 0.85).toFloat()
                val prereq = when {
                    depth > 0 -> g * 20 + i - 1
                    branch > 0 -> g * 20 + (branch - 1) * 5 + 4
                    else -> -1
                }
                list.add(
                    UpgradeDef(
                        id = g * 20 + i,
                        group = g,
                        name = "${prefixes[branch]} ${nouns[g][depth]}",
                        currency = groups[g].currency,
                        cost = costFor(g, i),
                        prereq = prereq,
                        x = x, y = y
                    )
                )
            }
        }
        list
    }

    fun groupCenter(g: Int): Pair<Float, Float> =
        Pair(600f + (g % 5) * 1150f, 650f + (g / 5) * 1750f)
}

/** A pannable, pinch-zoomable canvas of all 200 nodes. */
class SkillTreeView(context: Context) : View(context) {

    var owned = BooleanArray(200)
    var selectedId = -1
    var canAfford: (UpgradeDef) -> Boolean = { false }
    var prereqMet: (UpgradeDef) -> Boolean = { false }
    var onNodeSelected: (Int) -> Unit = {}

    private var offsetX = 0f
    private var offsetY = 0f
    private var scaleF = 0.5f

    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(90, 255, 255, 255); strokeWidth = 3f; style = Paint.Style.STROKE
    }
    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255) }

    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = false

    private val scaleDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                zoomBy(detector.scaleFactor, detector.focusX, detector.focusY)
                return true
            }
        })

    init { setBackgroundColor(Color.rgb(10, 6, 26)) }

    fun refreshState() = invalidate()

    fun zoomBy(factor: Float, focusX: Float = width / 2f, focusY: Float = height / 2f) {
        val old = scaleF
        scaleF = (scaleF * factor).coerceIn(0.15f, 2.4f)
        offsetX = focusX - (focusX - offsetX) * (scaleF / old)
        offsetY = focusY - (focusY - offsetY) * (scaleF / old)
        invalidate()
    }

    fun focusGroup(g: Int) {
        if (width == 0) { post { focusGroup(g) }; return }
        val (cx, cy) = SkillTreeData.groupCenter(g)
        scaleF = 0.62f
        offsetX = width / 2f - cx * scaleF
        offsetY = height / 2f - cy * scaleF
        invalidate()
    }

    fun resetView() {
        if (width == 0) { post { resetView() }; return }
        scaleF = 0.34f
        offsetX = width / 2f - 2900f * scaleF
        offsetY = height / 2f - 1450f * scaleF
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x; lastY = event.y; downX = event.x; downY = event.y; moved = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount == 1 && !scaleDetector.isInProgress) {
                    val dx = event.x - lastX; val dy = event.y - lastY
                    if (Math.abs(event.x - downX) + Math.abs(event.y - downY) > 14f) moved = true
                    if (moved) { offsetX += dx; offsetY += dy; invalidate() }
                }
                lastX = event.x; lastY = event.y
            }
            MotionEvent.ACTION_UP -> {
                if (!moved) {
                    val wx = (event.x - offsetX) / scaleF
                    val wy = (event.y - offsetY) / scaleF
                    var best = -1; var bestDist = 52f / scaleF + 30f
                    for (u in SkillTreeData.upgrades) {
                        val d = sqrt((u.x - wx) * (u.x - wx) + (u.y - wy) * (u.y - wy))
                        if (d < bestDist) { bestDist = d; best = u.id }
                    }
                    if (best >= 0) { selectedId = best; onNodeSelected(best); invalidate() }
                }
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // starfield-ish dots, deterministic
        for (i in 0 until 90) {
            val x = ((i * 733) % 6000).toFloat(); val y = ((i * 391) % 3000).toFloat()
            canvas.drawCircle(offsetX + x * scaleF, offsetY + y * scaleF, 2f, dotPaint)
        }
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scaleF, scaleF)

        // edges
        for (u in SkillTreeData.upgrades) {
            if (u.prereq >= 0) {
                val p = SkillTreeData.upgrades[u.prereq]
                edgePaint.color = if (owned[u.id]) SkillTreeData.groups[u.group].color
                    else Color.argb(70, 255, 255, 255)
                canvas.drawLine(p.x, p.y, u.x, u.y, edgePaint)
            }
        }
        // group labels
        for (g in SkillTreeData.groups.indices) {
            val (cx, cy) = SkillTreeData.groupCenter(g)
            labelPaint.color = SkillTreeData.groups[g].color
            labelPaint.textSize = 46f
            canvas.drawText("${SkillTreeData.groups[g].symbol} ${SkillTreeData.groups[g].name}", cx, cy + 16f, labelPaint)
        }
        // nodes
        for (u in SkillTreeData.upgrades) {
            val group = SkillTreeData.groups[u.group]
            val isOwned = owned[u.id]
            val isAvailable = prereqMet(u)
            nodePaint.style = Paint.Style.FILL
            nodePaint.color = when {
                isOwned -> group.color
                isAvailable && canAfford(u) -> Color.rgb(46, 40, 84)
                isAvailable -> Color.rgb(34, 30, 62)
                else -> Color.rgb(20, 18, 38)
            }
            canvas.drawCircle(u.x, u.y, 30f, nodePaint)
            ringPaint.color = when {
                u.id == selectedId -> Color.WHITE
                isOwned -> group.color
                isAvailable -> group.color
                else -> Color.argb(80, 255, 255, 255)
            }
            ringPaint.strokeWidth = if (u.id == selectedId) 7f else 3f
            canvas.drawCircle(u.x, u.y, 30f, ringPaint)
            labelPaint.color = if (isOwned) Color.rgb(16, 10, 30) else Color.WHITE
            labelPaint.textSize = 24f
            canvas.drawText(group.symbol, u.x, u.y + 9f, labelPaint)
        }
        canvas.restore()
    }
}
