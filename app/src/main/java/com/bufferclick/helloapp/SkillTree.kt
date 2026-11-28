package com.bufferclick.helloapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Currency indices used everywhere. Plain text names, no symbols. */
object Cur {
    const val ENERGY = 0
    const val SPARKS = 1
    const val GENES = 2
    const val SOULS = 3
    const val STARS = 4
    const val EONS = 5
    const val LOOPS = 6
    val NAMES = arrayOf("Energy", "Sparks", "Genes", "Souls", "Stars", "Eons", "Loops")
    val SHORT = arrayOf("Energy", "Sparks", "Genes", "Souls", "Stars", "Eons", "Loops")
}

data class GroupDef(
    val name: String,
    val currency: Int,
    val bonus: String
)

data class UpgradeDef(
    val id: Int,
    val group: Int,
    val name: String,
    val currency: Int,
    val baseCost: Double,
    val prereq: Int,
    val x: Float,
    val y: Float
) {
    fun costAt(level: Int): Double = baseCost * 1.62.pow(level.toDouble())
    companion object { const val MAX_LEVEL = 10 }
}

private data class Pt(val x: Float, val y: Float)

/**
 * THE TREE: 10 groups x 40 upgrades = 400 upgrades, 10 levels each.
 * Every group's nodes are laid out in the shape of that group's logo:
 * VOLT is a bolt, LOOP is an infinity loop, WAVE is a sine wave, and so on.
 */
object SkillTreeData {
    val groups = arrayOf(
        GroupDef("VOLT", Cur.ENERGY, "Energy production"),
        GroupDef("EMBER", Cur.SPARKS, "Golden Pulse strength and Spark flow"),
        GroupDef("GENE", Cur.GENES, "New Life gains"),
        GroupDef("SOUL", Cur.SOULS, "Rebirth gains"),
        GroupDef("STAR", Cur.STARS, "Ascension gains"),
        GroupDef("CHRONO", Cur.EONS, "Golden Pulse timing"),
        GroupDef("LOOP", Cur.LOOPS, "Raw production power"),
        GroupDef("PYRO", Cur.ENERGY, "High-tier Dimension output"),
        GroupDef("WAVE", Cur.SPARKS, "Resonance amplitude"),
        GroupDef("BUFFER", Cur.LOOPS, "Made by Buffer. Stronger than it should be")
    )

    private val nouns = arrayOf(
        arrayOf("Coil", "Circuit", "Dynamo", "Capacitor", "Overcharge"),
        arrayOf("Kindling", "Flare", "Wildfire", "Supernova", "Afterglow"),
        arrayOf("Helix", "Codon", "Genome", "Mutation", "Apex"),
        arrayOf("Echo", "Vessel", "Lantern", "Choir", "Eternity"),
        arrayOf("Comet", "Nebula", "Quasar", "Zenith", "Big Bang"),
        arrayOf("Pendulum", "Hourglass", "Paradox", "Relic", "Timeless"),
        arrayOf("Cycle", "Recursion", "Ouroboros", "Fixed Point", "Singularity"),
        arrayOf("Furnace", "Plasma Vent", "Core Tap", "Sun Thief", "Meltdown"),
        arrayOf("Ripple", "Harmonic", "Standing Wave", "Resonator", "Perfect Pitch"),
        arrayOf("Signature", "Watermark", "Initials", "Master Key", "Percent Throne")
    )
    private val marks = arrayOf("", " II", " III", " IV", " V", " VI", " VII", " VIII")

    private fun baseCostFor(group: Int, index: Int): Double {
        val g = groups[group]
        return when (g.currency) {
            Cur.ENERGY -> 400.0 * 6.0.pow(group.toDouble()) * 1.55.pow(index.toDouble())
            Cur.SPARKS -> 8.0 * (group + 1) * 1.45.pow(index.toDouble())
            Cur.GENES, Cur.SOULS, Cur.STARS, Cur.EONS -> 4.0 * 1.42.pow(index.toDouble())
            else -> 3.0 * 1.45.pow(index.toDouble())
        }
    }

    // ---- logo shapes, as strokes in normalized [-1, 1] space ----
    private fun circle(cx: Float, cy: Float, r: Float, n: Int = 48): List<Pt> =
        (0..n).map { val a = it * 2.0 * Math.PI / n; Pt(cx + (cos(a) * r).toFloat(), cy + (sin(a) * r).toFloat()) }

    private fun polygon(points: List<Pt>): List<Pt> = points + points.first()

    private fun shapeStrokes(group: Int): List<List<Pt>> = when (group) {
        0 -> listOf(polygon(listOf( // VOLT: lightning bolt
            Pt(0.28f, -1f), Pt(-0.38f, 0.18f), Pt(-0.02f, 0.18f), Pt(-0.28f, 1f), Pt(0.42f, -0.14f), Pt(0.02f, -0.14f)
        )))
        1 -> listOf(polygon((0 until 8).map { i -> // EMBER: four-point spark
            val a = i * Math.PI / 4; val r = if (i % 2 == 0) 1.0f else 0.28f
            Pt((cos(a) * r).toFloat(), (sin(a) * r).toFloat())
        }))
        2 -> listOf( // GENE: hexagon ring
            polygon((0 until 6).map { val a = it * Math.PI / 3; Pt((cos(a) * 0.95).toFloat(), (sin(a) * 0.95).toFloat()) }),
            circle(0f, 0f, 0.42f)
        )
        3 -> listOf(circle(0f, 0f, 0.95f), circle(0f, 0f, 0.38f)) // SOUL: ring and core
        4 -> listOf(polygon((0 until 10).map { i -> // STAR: five-point star
            val a = -Math.PI / 2 + i * Math.PI / 5; val r = if (i % 2 == 0) 1.0f else 0.45f
            Pt((cos(a) * r).toFloat(), (sin(a) * r).toFloat())
        }))
        5 -> listOf(polygon(listOf( // CHRONO: hourglass
            Pt(-0.8f, -1f), Pt(0.8f, -1f), Pt(-0.8f, 1f), Pt(0.8f, 1f)
        )))
        6 -> listOf((0..72).map { // LOOP: infinity / lemniscate
            val t = it * 2.0 * Math.PI / 72
            Pt(sin(t).toFloat(), (sin(t) * cos(t) * 1.4).toFloat())
        })
        7 -> listOf(-0.6f, 0f, 0.6f).map { x -> // PYRO: three heat waves
            (0..40).map { i -> val y = -1f + i * 0.05f; Pt(x + (sin(y * 5.0) * 0.13).toFloat(), y) }
        }
        8 -> listOf((0..72).map { // WAVE: one long sine
            val x = -1f + it * (2f / 72f); Pt(x, (sin(x * 6.0) * 0.55).toFloat())
        })
        else -> listOf( // BUFFER: the letter B
            listOf(Pt(-0.55f, -1f), Pt(-0.55f, 1f)),
            (0..32).map { val t = Math.PI * it / 32; Pt((-0.55 + 0.62 * sin(t)).toFloat(), (-0.5 - 0.5 * cos(t)).toFloat()) },
            (0..32).map { val t = Math.PI * it / 32; Pt((-0.55 + 0.72 * sin(t)).toFloat(), (0.5 - 0.5 * cos(t)).toFloat()) }
        )
    }

    const val PER_GROUP = 40
    const val WORLD_W = 15200f
    const val WORLD_H = 5800f

    fun groupCenter(g: Int): Pair<Float, Float> =
        Pair(1500f + (g % 5) * 2800f, 1400f + (g / 5) * 2700f)

    val upgrades: List<UpgradeDef> = run {
        val list = ArrayList<UpgradeDef>(groups.size * PER_GROUP)
        for (g in groups.indices) {
            val (cx, cy) = groupCenter(g)
            val strokes = shapeStrokes(g)
            // sample PER_GROUP nodes along the strokes, weighted by length
            val dense = ArrayList<Pair<Pt, Int>>()
            for ((si, stroke) in strokes.withIndex()) {
                for (i in 0 until stroke.size - 1) {
                    val a = stroke[i]; val b = stroke[i + 1]
                    val len = sqrt((b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y))
                    val steps = maxOf(2, (len * 60).toInt())
                    for (s in 0 until steps) {
                        val t = s.toFloat() / steps
                        dense.add(Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t) to si)
                    }
                }
            }
            // sample the shape, then relax: cards push each other apart
            // while springs pull them back to the logo outline
            val xs = FloatArray(PER_GROUP)
            val ys = FloatArray(PER_GROUP)
            val anchorX = FloatArray(PER_GROUP)
            val anchorY = FloatArray(PER_GROUP)
            val strokeOf = IntArray(PER_GROUP)
            for (k in 0 until PER_GROUP) {
                val idx = (dense.size * k / PER_GROUP).coerceAtMost(dense.size - 1)
                val (pt, si) = dense[idx]
                anchorX[k] = cx + pt.x * 1180f
                anchorY[k] = cy + pt.y * 1080f
                xs[k] = anchorX[k]; ys[k] = anchorY[k]; strokeOf[k] = si
            }
            val minDx = 172f; val minDy = 100f
            repeat(500) {
                for (i in 0 until PER_GROUP) {
                    xs[i] += (anchorX[i] - xs[i]) * 0.04f
                    ys[i] += (anchorY[i] - ys[i]) * 0.04f
                }
                for (i in 0 until PER_GROUP) {
                    for (j in i + 1 until PER_GROUP) {
                        val dx = xs[j] - xs[i]; val dy = ys[j] - ys[i]
                        val ox = minDx - kotlin.math.abs(dx); val oy = minDy - kotlin.math.abs(dy)
                        if (ox > 0f && oy > 0f) {
                            if (ox < oy) {
                                val push = ox / 2f * if (dx >= 0f) 1f else -1f
                                xs[i] -= push; xs[j] += push
                            } else {
                                val push = oy / 2f * if (dy >= 0f) 1f else -1f
                                ys[i] -= push; ys[j] += push
                            }
                        }
                    }
                            }
            repeat(1200) {
                for (i in 0 until PER_GROUP) {
                    for (j in i + 1 until PER_GROUP) {
                        val dx = xs[j] - xs[i]; val dy = ys[j] - ys[i]
                        val ox = minDx - kotlin.math.abs(dx); val oy = minDy - kotlin.math.abs(dy)
                        if (ox > 0f && oy > 0f) {
                            if (ox < oy) {
                                val push = ox / 2f * if (dx >= 0f) 1f else -1f
                                xs[i] -= push; xs[j] += push
                            } else {
                                val push = oy / 2f * if (dy >= 0f) 1f else -1f
                                ys[i] -= push; ys[j] += push
                            }
                        }
                    }
                }
            }
            for (k in 0 until PER_GROUP) {
                val prereq = when {
                    k == 0 -> -1
                    strokeOf[k] == strokeOf[k - 1] -> g * PER_GROUP + k - 1
                    else -> g * PER_GROUP
                }
                val noun = nouns[g][k % nouns[g].size]
                list.add(
                    UpgradeDef(
                        id = g * PER_GROUP + k,
                        group = g,
                        name = noun + marks[(k / nouns[g].size) % marks.size],
                        currency = groups[g].currency,
                        baseCost = baseCostFor(g, k),
                        prereq = prereq,
                        x = xs[k],
                        y = ys[k]
                    )
                )
            }
        list
    }
}

/**
 * Pannable, pinch-zoomable tree of upgrade cards.
 * Green card = pressing buys. Red card = pressing does nothing.
 * Pan/zoom tracks individual pointers so lifting a finger mid-pinch
 * never makes the view jump.
 */
class SkillTreeView(context: Context) : View(context) {

    var levels = IntArray(SkillTreeData.groups.size * SkillTreeData.PER_GROUP)
    var canAfford: (UpgradeDef) -> Boolean = { false }
    var prereqMet: (UpgradeDef) -> Boolean = { false }
    var priceText: (UpgradeDef) -> String = { "" }
    var onNodePressed: (Int) -> Unit = {}

    private var offsetX = 0f
    private var offsetY = 0f
    private var scaleF = 0.4f
    private var laidOut = false

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var activePointerId = -1
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var dragging = false
    private var pinching = false
    private var suppressTap = false

    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(80, 255, 255, 255); strokeWidth = 3f; style = Paint.Style.STROKE
    }
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.WHITE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; color = Color.WHITE
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 255, 255, 255) }

    private val scaleDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                pinching = true; suppressTap = true; dragging = false
                return true
            }
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                zoomBy(detector.scaleFactor, detector.focusX, detector.focusY)
                return true
            }
            override fun onScaleEnd(detector: ScaleGestureDetector) { pinching = false }
        })

    init { setBackgroundColor(Color.BLACK) }

    fun refreshState() = invalidate()

    fun zoomBy(factor: Float, focusX: Float = width / 2f, focusY: Float = height / 2f) {
        val old = scaleF
        scaleF = (scaleF * factor).coerceIn(0.12f, 2.6f)
        offsetX = focusX - (focusX - offsetX) * (scaleF / old)
        offsetY = focusY - (focusY - offsetY) * (scaleF / old)
        invalidate()
    }

    fun focusGroup(g: Int) {
        if (width == 0) return
        val (cx, cy) = SkillTreeData.groupCenter(g)
        scaleF = 0.48f
        offsetX = width / 2f - cx * scaleF
        offsetY = height / 2f - cy * scaleF
        invalidate()
    }

    fun resetView() {
        if (width == 0) return
        scaleF = minOf(width / SkillTreeData.WORLD_W, height / SkillTreeData.WORLD_H) * 0.98f
        offsetX = (width - SkillTreeData.WORLD_W * scaleF) / 2f
        offsetY = (height - SkillTreeData.WORLD_H * scaleF) / 2f
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!laidOut && w > 0 && h > 0) { laidOut = true; resetView() }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                lastX = event.x; lastY = event.y
                downX = event.x; downY = event.y
                downTime = event.eventTime
                dragging = false; suppressTap = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // second finger arrived: the scale detector owns the gesture now
                suppressTap = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!pinching && event.pointerCount == 1) {
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx >= 0) {
                        val x = event.getX(idx); val y = event.getY(idx)
                        if (!dragging && (abs(x - downX) > touchSlop || abs(y - downY) > touchSlop)) dragging = true
                        if (dragging) {
                            offsetX += x - lastX; offsetY += y - lastY
                            invalidate()
                        }
                        lastX = x; lastY = y
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                // one finger lifted mid-gesture: hand control to the remaining
                // finger AT ITS CURRENT POSITION so the view does not jump
                if (event.pointerCount == 2) {
                    val lifted = event.getPointerId(event.actionIndex)
                    val remaining = if (event.getPointerId(0) == lifted) 1 else 0
                    activePointerId = event.getPointerId(remaining)
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx >= 0) { lastX = event.getX(idx); lastY = event.getY(idx) }
                    downX = lastX; downY = lastY
                }
            }
            MotionEvent.ACTION_UP -> {
                val quick = event.eventTime - downTime < 500
                if (!suppressTap && !dragging && quick && event.pointerCount == 1) {
                    val wx = (event.x - offsetX) / scaleF
                    val wy = (event.y - offsetY) / scaleF
                    for (u in SkillTreeData.upgrades) {
                        if (abs(u.x - wx) <= NODE_W / 2f && abs(u.y - wy) <= NODE_H / 2f) {
                            onNodePressed(u.id)
                            break
                        }
                    }
                }
                activePointerId = -1; dragging = false; pinching = false
            }
            MotionEvent.ACTION_CANCEL -> {
                activePointerId = -1; dragging = false; pinching = false
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (i in 0 until 90) {
            val x = ((i * 733) % 15200).toFloat(); val y = ((i * 391) % 5800).toFloat()
            canvas.drawCircle(offsetX + x * scaleF, offsetY + y * scaleF, 2f, dotPaint)
        }
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scaleF, scaleF)

        for (u in SkillTreeData.upgrades) {
            if (u.prereq >= 0) {
                val p = SkillTreeData.upgrades[u.prereq]
                edgePaint.color = if (levels[u.id] > 0) Color.WHITE else Color.argb(70, 255, 255, 255)
                canvas.drawLine(p.x, p.y, u.x, u.y, edgePaint)
            }
        }
        for (g in SkillTreeData.groups.indices) {
            val (cx, cy) = SkillTreeData.groupCenter(g)
            labelPaint.textSize = 52f
            canvas.drawText(SkillTreeData.groups[g].name, cx, cy - 1240f, labelPaint)
            labelPaint.textSize = 30f
            canvas.drawText(SkillTreeData.groups[g].bonus, cx, cy - 1190f, labelPaint)
        }
        for (u in SkillTreeData.upgrades) {
            val level = levels[u.id]
            val maxed = level >= UpgradeDef.MAX_LEVEL
            val buyable = !maxed && prereqMet(u) && canAfford(u)
            cardPaint.color = when {
                maxed -> Color.WHITE
                buyable -> Color.rgb(21, 128, 61)   // green: pressing buys
                else -> Color.rgb(153, 27, 27)      // red: not buyable
            }
            val rect = RectF(u.x - NODE_W / 2f, u.y - NODE_H / 2f, u.x + NODE_W / 2f, u.y + NODE_H / 2f)
            canvas.drawRect(rect, cardPaint)
            borderPaint.color = if (maxed) Color.WHITE else Color.argb(160, 255, 255, 255)
            canvas.drawRect(rect, borderPaint)

            textPaint.color = if (maxed) Color.BLACK else Color.WHITE
            textPaint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            textPaint.textSize = 21f
            canvas.drawText(fitName(u.name), u.x, u.y - 16f, textPaint)
            textPaint.typeface = android.graphics.Typeface.DEFAULT
            textPaint.textSize = 20f
            canvas.drawText("$level/${UpgradeDef.MAX_LEVEL}", u.x, u.y + 10f, textPaint)
            textPaint.textSize = 18f
            canvas.drawText(if (maxed) "MAX" else priceText(u), u.x, u.y + 34f, textPaint)
        }
        canvas.restore()
    }

    private fun fitName(name: String): String =
        if (name.length <= 13) name else name.substring(0, 12) + "."

    companion object {
        const val NODE_W = 158f
        const val NODE_H = 86f
    }
}

/** The Percent Dial: a needle sweeping 0-100%, a green target zone. Rectangles only. */
class PercentDialView(context: Context) : View(context) {
    var percent = 0.0
    var targetLow = 70.0
    var targetHigh = 85.0

    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE; strokeWidth = 3f }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val zone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(21, 128, 61) }
    private val needle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 38, 38); strokeWidth = 5f }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; typeface = android.graphics.Typeface.DEFAULT_BOLD }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 6f
        val w = width - pad * 2
        val zx = pad + (targetLow / 100.0 * w).toFloat()
        val zw = ((targetHigh - targetLow) / 100.0 * w).toFloat()
        canvas.drawRect(zx, pad, zx + zw, height - pad, zone)
        val fw = (percent / 100.0 * w).toFloat()
        fill.color = Color.argb(70, 255, 255, 255)
        canvas.drawRect(pad, pad, pad + fw, height - pad, fill)
        val nx = pad + fw
        canvas.drawLine(nx, 0f, nx, height.toFloat(), needle)
        canvas.drawRect(pad, pad, width - pad, height - pad, border)
        txt.textSize = height * 0.52f
        val label = "${percent.toInt()}%"
        canvas.drawText(label, pad + 14f, height * 0.72f, txt)
    }
}
