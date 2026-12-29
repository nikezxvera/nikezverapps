package com.nikopick.zamoled.gen

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** How a [Pen] puts a doodle on the page. */
enum class PenLook {
    /** Crisp vector line art or flat fills. */
    PLAIN,

    /** Gouache and ink: wobbling brush outlines, pigment that sits slightly off its outline, flecks in the paint. */
    PAINTED,

    /** The white die-cut border a sticker has: the doodle's silhouette, fattened. */
    DIECUT,

    /** The soft shadow a sticker throws on whatever is under it. */
    SHADOW,

    /** Chalk: broken, dusty strokes with coloured hatching standing in for fills. */
    CHALK,

    /** Cartoon: a flat fill under a clean, bold outline. No texture, no wobble. */
    COMIC,

    /**
     * Clean sticker art, the way modern doodle wallpapers are drawn: a flat fill, one crisp band of cel shade on the side
     * away from the light, a small gloss highlight toward it, and an even, bold outline. Every edge is sharp.
     */
    CLEAN,
}

/**
 * Draws doodles in a unit space (about -1..1). Outline mode gives line art in one ink colour;
 * filled mode gives flat cartoon stickers: pastel fills with an ink outline. The [look] changes
 * every shape the doodle is made of at once, so any icon can be a sticker, a gouache painting or a
 * chalk drawing without being redrawn.
 */
class Pen(
    private val s: Scene,
    ink: Int,
    width: Float,
    fills: IntArray?,
    alpha: Int = 255,
    glow: Float = 0f,
    /** Draw eyes and other "dark" details in ink, for white line art over black-filled shapes. */
    private val darkInk: Boolean = false,
    /** Light every filled shape as a volume instead of flooding it with a flat colour. */
    private val shaded: Boolean = false,
    val look: PenLook = PenLook.PLAIN,
) {
    val c: Canvas get() = s.canvas
    private val penAlpha = alpha
    private val lineW = width
    private val linePaint = s.stroke(ink, width, alpha)

    /** Soft halo drawn under the sharp line; blur radii follow the canvas scale. */
    private val glowPaint: Paint? = if (glow > 0f) s.stroke(ink, width * 2.6f, alpha * 3 / 5, glow) else null
    private val inkPaint = s.fill(ink, alpha)
    private val darkPaint = s.fill(Color.BLACK)
    private val fillPaints: List<Paint>? = fills?.map { s.fill(it, alpha) }
    val filled: Boolean get() = fillPaints != null

    private val fillColors: IntArray? = fills

    private fun fp(i: Int): Paint? {
        val f = fillPaints ?: return null
        return if (i < 0) null else f[i % f.size]
    }

    /** The fill for a shape of this size: a lit volume when shaded, the flat colour otherwise. */
    private fun fp(i: Int, box: RectF): Paint? {
        if (!shaded) return fp(i)
        val cols = fillColors ?: return null
        if (i < 0) return null
        return Shade.volume(box, cols[i % cols.size])
    }

    // ---- hand-made looks ----

    private val wobble = DiscretePathEffect(0.1f, 0.011f)
    private val wobbleFine = DiscretePathEffect(0.07f, 0.007f)
    private val dust = DiscretePathEffect(0.09f, 0.018f)

    private val brushLine = s.stroke(ink, width * 1.05f, alpha).apply { pathEffect = wobble }
    private val brushBleed = s.stroke(ink, width * 0.5f, alpha * 5 / 12).apply { pathEffect = wobbleFine }
    private val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(250, 247, 240)
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = width * 4.6f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 0, 0, 0)
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = width * 4.6f
        strokeJoin = Paint.Join.ROUND
        maskFilter = BlurMaskFilter(width * 1.2f, BlurMaskFilter.Blur.NORMAL)
    }
    private val chalkLine = s.stroke(ink, width * 1.25f, alpha * 9 / 10).apply { pathEffect = dust }
    private val chalkEdge = s.stroke(ink, width * 0.55f, alpha * 5 / 9).apply { pathEffect = wobbleFine }
    private val chalkHaze = s.stroke(ink, width * 2.4f, alpha / 10, width * 1.2f)

    private fun shape(p: Path, fill: Int, closed: Boolean = true) {
        when (look) {
            PenLook.PLAIN -> Unit
            PenLook.SHADOW -> {
                c.save()
                c.translate(lineW * 0.9f, lineW * 1.6f)
                c.drawPath(p, shadowPaint)
                c.restore()
            }
            PenLook.DIECUT -> c.drawPath(p, cutPaint)
            PenLook.PAINTED -> painted(p, fill, closed)
            PenLook.CHALK -> chalked(p, fill, closed)
            PenLook.COMIC -> comic(p, fill, closed)
            PenLook.CLEAN -> clean(p, fill, closed)
        }
    }

    private fun painted(p: Path, fill: Int, closed: Boolean) {
        val colors = fillColors
        if (closed && colors != null && fill >= 0) {
            val col = colors[fill % colors.size]
            val box = RectF()
            p.computeBounds(box, true)
            // Pigment never lands exactly inside the outline, which is most of what makes it look painted.
            c.save()
            c.translate(lineW * 0.3f, lineW * 0.2f)
            val paint = if (shaded) Shade.volume(box, col) else s.fill(col)
            paint.pathEffect = wobble
            c.drawPath(p, paint)
            c.restore()
            // Flecks where the paint is thinner or thicker.
            c.save()
            c.clipPath(p)
            repeat(9) {
                val x = s.f(box.left, box.right)
                val y = s.f(box.top, box.bottom)
                val light = s.chance(0.5f)
                c.drawCircle(x, y, s.f(0.012f, 0.04f), s.fill(if (light) lighten(col, 0.5f) else darken(col, 0.4f), 70))
            }
            c.restore()
        }
        c.drawPath(p, brushLine)
        c.drawPath(p, brushBleed)
    }

    private val comicLine = s.stroke(ink, width * 1.15f, alpha)

    private fun comic(p: Path, fill: Int, closed: Boolean) {
        val colors = fillColors
        if (closed && colors != null && fill >= 0) c.drawPath(p, s.fill(colors[fill % colors.size]))
        c.drawPath(p, comicLine)
    }

    private val cleanLine = s.stroke(ink, width * 1.2f, alpha)
    private val glossPaint = s.stroke(Color.WHITE, width * 1.1f, alpha * 3 / 4)

    private fun clean(p: Path, fill: Int, closed: Boolean) {
        val colors = fillColors
        if (closed && colors != null && fill >= 0) {
            val col = colors[fill % colors.size]
            val box = RectF()
            p.computeBounds(box, true)
            val size = maxOf(box.width(), box.height())
            // Cel shade: the shape in a deeper tone, then the shape again in its own colour, nudged toward the light.
            // What is left uncovered is one clean crescent of shade along the far edge.
            c.drawPath(p, s.fill(darken(col, 0.3f), penAlpha))
            c.save()
            c.clipPath(p)
            c.translate(-size * 0.09f, -size * 0.09f)
            c.drawPath(p, s.fill(col, penAlpha))
            c.restore()
            // A gloss highlight: a short curved stroke near the top-left of larger shapes.
            if (size > lineW * 9f) {
                c.save()
                c.clipPath(p)
                val rx = box.width() * 0.5f
                val ry = box.height() * 0.5f
                val hl = RectF(box.left + rx * 0.28f, box.top + ry * 0.28f, box.right - rx * 0.55f, box.bottom - ry * 0.55f)
                c.drawArc(hl, 190f, 60f, false, glossPaint)
                c.restore()
            }
        }
        c.drawPath(p, cleanLine)
    }

    private fun chalked(p: Path, fill: Int, closed: Boolean) {
        val colors = fillColors
        if (closed && colors != null && fill >= 0) {
            val col = colors[fill % colors.size]
            c.save()
            c.clipPath(p)
            val box = RectF()
            p.computeBounds(box, true)
            val paint = s.stroke(col, lineW * 0.8f, 120).apply { pathEffect = dust }
            var x = box.left - box.height()
            while (x < box.right) {
                c.drawLine(x, box.bottom, x + box.height(), box.top, paint)
                x += lineW * 3.2f
            }
            c.restore()
        }
        c.drawPath(p, chalkHaze)
        c.drawPath(p, chalkLine)
        c.drawPath(p, chalkEdge)
    }

    private val handMade: Boolean get() = look != PenLook.PLAIN

    /** True on the pass that draws the doodle's real detail (not its shadow or die-cut border). */
    val detailed: Boolean get() = look == PenLook.PAINTED || look == PenLook.PLAIN || look == PenLook.CHALK || look == PenLook.COMIC || look == PenLook.CLEAN

    /** The outline width in this pen's unit space. */
    val lw: Float get() = lineW
    private val marksDetail: Boolean get() = look == PenLook.PAINTED || look == PenLook.CHALK || look == PenLook.COMIC || look == PenLook.CLEAN

    fun path(p: Path, fill: Int = -1) {
        if (handMade) { shape(p, fill); return }
        val box = RectF()
        if (shaded && fill >= 0) p.computeBounds(box, true)
        fp(fill, box)?.let { c.drawPath(p, it) }
        glowPaint?.let { c.drawPath(p, it) }
        c.drawPath(p, linePaint)
    }

    fun circle(x: Float, y: Float, r: Float, fill: Int = -1) {
        if (handMade) { shape(Path().apply { addCircle(x, y, r, Path.Direction.CW) }, fill); return }
        fp(fill, RectF(x - r, y - r, x + r, y + r))?.let { c.drawCircle(x, y, r, it) }
        glowPaint?.let { c.drawCircle(x, y, r, it) }
        c.drawCircle(x, y, r, linePaint)
    }

    fun oval(l: Float, t: Float, r: Float, b: Float, fill: Int = -1) {
        if (handMade) { shape(Path().apply { addOval(RectF(l, t, r, b), Path.Direction.CW) }, fill); return }
        val rect = RectF(l, t, r, b)
        fp(fill, rect)?.let { c.drawOval(rect, it) }
        glowPaint?.let { c.drawOval(rect, it) }
        c.drawOval(rect, linePaint)
    }

    fun rrect(l: Float, t: Float, r: Float, b: Float, rad: Float, fill: Int = -1) {
        if (handMade) { shape(Path().apply { addRoundRect(RectF(l, t, r, b), rad, rad, Path.Direction.CW) }, fill); return }
        val rect = RectF(l, t, r, b)
        fp(fill, rect)?.let { c.drawRoundRect(rect, rad, rad, it) }
        glowPaint?.let { c.drawRoundRect(rect, rad, rad, it) }
        c.drawRoundRect(rect, rad, rad, linePaint)
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        if (handMade) { shape(Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, -1, false); return }
        glowPaint?.let { c.drawLine(x1, y1, x2, y2, it) }
        c.drawLine(x1, y1, x2, y2, linePaint)
    }

    fun arc(l: Float, t: Float, r: Float, b: Float, start: Float, sweep: Float) {
        if (handMade) { shape(Path().apply { arcTo(RectF(l, t, r, b), start, sweep, false) }, -1, false); return }
        glowPaint?.let { c.drawArc(RectF(l, t, r, b), start, sweep, false, it) }
        c.drawArc(RectF(l, t, r, b), start, sweep, false, linePaint)
    }

    fun poly(vararg pts: Float, fill: Int = -1, close: Boolean = true) {
        val p = Path()
        p.moveTo(pts[0], pts[1])
        var i = 2
        while (i + 1 < pts.size) {
            p.lineTo(pts[i], pts[i + 1])
            i += 2
        }
        if (close) p.close()
        if (close) path(p, fill) else if (handMade) shape(p, -1, false) else c.drawPath(p, linePaint)
    }

    fun dot(x: Float, y: Float, r: Float) {
        if (!handMade || marksDetail) c.drawCircle(x, y, r, inkPaint)
    }

    /** Eyes and noses: black on a filled sticker, ink on line art. */
    fun darkDot(x: Float, y: Float, r: Float) {
        if (!handMade || marksDetail) c.drawCircle(x, y, r, if (filled && !darkInk) darkPaint else inkPaint)
    }

    /** Always black: highlights cut into ink, or holes. */
    fun blackDot(x: Float, y: Float, r: Float) {
        if (!handMade || marksDetail) c.drawCircle(x, y, r, darkPaint)
    }

    /** Parallel hatching clipped to [shape]. */
    fun hatch(shape: Path, spacing: Float, angle: Float) {
        if (handMade && !marksDetail) return
        c.save()
        c.clipPath(shape)
        c.rotate(angle)
        var x = -3f
        while (x < 3f) {
            c.drawLine(x, -3f, x, 3f, linePaint)
            x += spacing
        }
        c.restore()
    }

    fun darkOval(l: Float, t: Float, r: Float, b: Float) {
        if (!handMade || marksDetail) c.drawOval(RectF(l, t, r, b), if (filled && !darkInk) darkPaint else inkPaint)
    }
}

/** Runs [block] with the canvas moved so (x, y) is the origin and one unit equals [size]. */
inline fun Scene.unit(x: Float, y: Float, size: Float, rot: Float, block: () -> Unit) {
    canvas.save()
    canvas.translate(x, y)
    canvas.rotate(rot)
    canvas.scale(size, size)
    block()
    canvas.restore()
}

/** The doodle library: everyday comic icons. */
object Doodles {
    val icons: List<(Pen) -> Unit> = listOf(
        ::star, ::heart, ::spiral, ::planet, ::bolt, ::cloud, ::flower, ::smiley, ::note, ::moon,
        ::sparkle, ::gem, ::ghost, ::skull, ::cat, ::paw, ::controller, ::dice, ::glasses, ::atom,
        ::rainbow, ::guitar, ::peace, ::wifi, ::octopus, ::spider, ::iceCream, ::coffee, ::rocket, ::ufo,
        ::comet, ::mushroom, ::headphones, ::pizza, ::eye, ::crown, ::cassette, ::alien, ::bone, ::sun,
        ::cactus, ::donut, ::lollipop, ::balloon, ::paperPlane, ::leaf, ::cherries, ::camera,
        ::envelope, ::bulb, ::cupcake, ::umbrella, ::butterfly, ::fish, ::boba, ::key,
    )

    /**
     * Icons that read well with a little face on them, and where the face sits (x, y in unit space, size).
     * The Kawaii style puts a face on these; other icons are drawn as they are.
     */
    val faces: Map<Int, FloatArray> = mapOf(
        0 to floatArrayOf(0f, 0.08f, 0.8f), 1 to floatArrayOf(0f, -0.05f, 0.9f), 3 to floatArrayOf(0f, 0f, 0.6f),
        5 to floatArrayOf(0f, 0.02f, 0.8f), 9 to floatArrayOf(-0.42f, 0.1f, 0.6f), 26 to floatArrayOf(0f, -0.42f, 0.7f),
        27 to floatArrayOf(0f, 0.25f, 0.7f), 30 to floatArrayOf(0.5f, -0.5f, 0.5f), 31 to floatArrayOf(0f, 0.35f, 0.5f),
        33 to floatArrayOf(0f, -0.05f, 0.6f), 39 to floatArrayOf(0f, 0.02f, 0.75f), 40 to floatArrayOf(0f, -0.3f, 0.4f),
        43 to floatArrayOf(0f, -0.3f, 0.8f), 49 to floatArrayOf(0f, -0.45f, 0.7f), 50 to floatArrayOf(0f, 0.45f, 0.6f),
        54 to floatArrayOf(0f, 0.05f, 0.6f),
    )

    /** A small kawaii face: two dark eyes with a catchlight, a tiny smile and two blush marks. Size 0 means the icon already has one. */
    fun face(p: Pen, x: Float, y: Float, k: Float) {
        if (k <= 0f || !p.detailed) return
        val e = 0.1f * k
        val gap = 0.24f * k
        p.blackDot(x - gap, y, e)
        p.blackDot(x + gap, y, e)
        p.c.drawCircle(x - gap - e * 0.35f, y - e * 0.35f, e * 0.38f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        p.c.drawCircle(x + gap - e * 0.35f, y - e * 0.35f, e * 0.38f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val blush = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 255, 120, 150) }
        p.c.drawOval(RectF(x - gap * 1.85f, y + e * 1.1f, x - gap * 1.05f, y + e * 2.2f), blush)
        p.c.drawOval(RectF(x + gap * 1.05f, y + e * 1.1f, x + gap * 1.85f, y + e * 2.2f), blush)
        val mouth = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; style = android.graphics.Paint.Style.STROKE; strokeWidth = e * 0.55f; strokeCap = android.graphics.Paint.Cap.ROUND
        }
        p.c.drawArc(RectF(x - e * 1.1f, y + e * 0.2f, x + e * 1.1f, y + e * 1.8f), 20f, 140f, false, mouth)
    }

    /** A shuffled run through every icon, so a wallpaper uses many different doodles and never repeats one next to itself. */
    fun deck(s: Scene, from: List<Int> = icons.indices.toList()): () -> Int {
        var order = from.shuffled(s.rnd)
        var n = 0
        return {
            if (n == order.size) { val last = order.last(); order = from.shuffled(s.rnd); if (order.size > 1 && order[0] == last) order = order.drop(1) + order[0]; n = 0 }
            order[n++]
        }
    }

    val count: Int get() = icons.size

    /** Draws icon [index] centred at (x, y). [width] is the stroke width in canvas units. */
    fun draw(
        s: Scene, index: Int, x: Float, y: Float, size: Float, rot: Float,
        ink: Int, width: Float, fills: IntArray? = null, alpha: Int = 255, glow: Float = 0f,
        shaded: Boolean = true,
    ) {
        s.unit(x, y, size, rot) {
            val pen = Pen(s, ink, width / size, fills, alpha, if (glow > 0f) glow / size else 0f, shaded = shaded && fills != null)
            icons[index % icons.size](pen)
        }
    }

    fun starPath(points: Int, outer: Float, inner: Float): Path {
        val p = Path()
        for (k in 0 until points * 2) {
            val r = if (k % 2 == 0) outer else inner
            val a = -PI / 2 + k * PI / points
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }

    private fun star(p: Pen) = p.path(starPath(5, 1f, 0.45f), 1)

    private fun heart(p: Pen) {
        val h = Path()
        h.moveTo(0f, 0.85f)
        h.cubicTo(-1.4f, -0.05f, -0.65f, -1.05f, 0f, -0.4f)
        h.cubicTo(0.65f, -1.05f, 1.4f, -0.05f, 0f, 0.85f)
        h.close()
        p.path(h, 0)
    }

    private fun spiral(p: Pen) {
        val path = Path()
        for (k in 0..60) {
            val t = k / 60f
            val a = t * TAU * 2.5f
            if (k == 0) path.moveTo(cos(a) * t, sin(a) * t) else path.lineTo(cos(a) * t, sin(a) * t)
        }
        p.path(path)
    }

    private fun planet(p: Pen) {
        p.c.save()
        p.c.rotate(-20f)
        p.arc(-1.05f, -0.3f, 1.05f, 0.3f, 180f, 180f)
        p.circle(0f, 0f, 0.55f, 3)
        p.arc(-1.05f, -0.3f, 1.05f, 0.3f, 0f, 180f)
        p.c.restore()
    }

    private fun bolt(p: Pen) = p.poly(0.25f, -1f, -0.45f, 0.12f, 0.02f, 0.12f, -0.22f, 1f, 0.5f, -0.22f, 0.05f, -0.22f, fill = 1)

    private fun cloud(p: Pen) {
        val path = Path()
        path.moveTo(-0.55f, 0.37f)
        path.arcTo(RectF(-0.87f, -0.27f, -0.23f, 0.37f), 90f, 180f, false)
        path.arcTo(RectF(-0.45f, -0.65f, 0.45f, 0.25f), 200f, 140f, false)
        path.arcTo(RectF(0.15f, -0.35f, 0.85f, 0.35f), 250f, 200f, false)
        path.close()
        p.path(path, 4)
    }

    private fun flower(p: Pen) {
        for (k in 0 until 5) {
            p.c.save()
            p.c.rotate(k * 72f)
            p.oval(-0.26f, -1f, 0.26f, -0.28f, 0)
            p.c.restore()
        }
        p.circle(0f, 0f, 0.28f, 1)
    }

    private fun smiley(p: Pen) {
        p.circle(0f, 0f, 1f, 1)
        p.darkDot(-0.35f, -0.25f, 0.1f)
        p.darkDot(0.35f, -0.25f, 0.1f)
        p.arc(-0.55f, -0.4f, 0.55f, 0.55f, 20f, 140f)
    }

    private fun note(p: Pen) {
        p.darkOval(-0.85f, 0.45f, -0.3f, 0.85f)
        p.darkOval(0.15f, 0.25f, 0.7f, 0.65f)
        p.oval(-0.85f, 0.45f, -0.3f, 0.85f)
        p.oval(0.15f, 0.25f, 0.7f, 0.65f)
        p.line(-0.32f, 0.62f, -0.32f, -0.7f)
        p.line(0.68f, 0.42f, 0.68f, -0.9f)
        p.poly(-0.32f, -0.7f, 0.68f, -0.9f, 0.68f, -0.62f, -0.32f, -0.42f, fill = 2)
    }

    private fun moon(p: Pen) {
        val path = Path()
        path.arcTo(RectF(-1f, -1f, 1f, 1f), 70f, 220f, true)
        path.arcTo(RectF(-0.5f, -0.95f, 1.4f, 0.95f), 263f, -167f, false)
        path.close()
        p.path(path, 1)
    }

    private fun sparkle(p: Pen) {
        val path = Path()
        path.moveTo(0f, -1f)
        path.quadTo(0f, 0f, 1f, 0f)
        path.quadTo(0f, 0f, 0f, 1f)
        path.quadTo(0f, 0f, -1f, 0f)
        path.quadTo(0f, 0f, 0f, -1f)
        path.close()
        p.path(path, 4)
    }

    private fun gem(p: Pen) {
        p.poly(-0.9f, -0.3f, -0.5f, -0.75f, 0.5f, -0.75f, 0.9f, -0.3f, 0f, 0.9f, fill = 4)
        p.line(-0.9f, -0.3f, 0.9f, -0.3f)
        p.poly(-0.5f, -0.75f, -0.25f, -0.3f, 0f, 0.9f, close = false)
        p.poly(0.5f, -0.75f, 0.25f, -0.3f, 0f, 0.9f, close = false)
        p.poly(-0.25f, -0.3f, 0f, -0.75f, 0.25f, -0.3f, close = false)
    }

    private fun ghost(p: Pen) {
        val path = Path()
        path.moveTo(-0.7f, 0.8f)
        path.lineTo(-0.7f, -0.1f)
        path.arcTo(RectF(-0.7f, -0.8f, 0.7f, 0.6f), 180f, 180f, false)
        path.lineTo(0.7f, 0.8f)
        path.lineTo(0.47f, 0.6f)
        path.lineTo(0.23f, 0.8f)
        path.lineTo(0f, 0.6f)
        path.lineTo(-0.23f, 0.8f)
        path.lineTo(-0.47f, 0.6f)
        path.close()
        p.path(path, 4)
        p.darkDot(-0.25f, -0.15f, 0.09f)
        p.darkDot(0.25f, -0.15f, 0.09f)
        p.oval(-0.1f, 0.05f, 0.1f, 0.25f)
    }

    private fun skull(p: Pen) {
        p.rrect(-0.38f, 0.25f, 0.38f, 0.78f, 0.12f, 4)
        p.circle(0f, -0.2f, 0.72f, 4)
        p.darkOval(-0.45f, -0.35f, -0.1f, 0f)
        p.darkOval(0.1f, -0.35f, 0.45f, 0f)
        p.poly(0f, 0.08f, -0.09f, 0.26f, 0.09f, 0.26f, fill = 0)
        for (x in floatArrayOf(-0.19f, 0f, 0.19f)) p.line(x, 0.52f, x, 0.78f)
    }

    private fun cat(p: Pen) {
        p.poly(-0.78f, -0.1f, -0.66f, -0.95f, -0.18f, -0.48f, fill = 1)
        p.poly(0.78f, -0.1f, 0.66f, -0.95f, 0.18f, -0.48f, fill = 1)
        p.oval(-0.82f, -0.55f, 0.82f, 0.8f, 1)
        p.darkDot(-0.32f, 0.02f, 0.09f)
        p.darkDot(0.32f, 0.02f, 0.09f)
        p.poly(-0.09f, 0.22f, 0.09f, 0.22f, 0f, 0.33f, fill = 0)
        p.arc(-0.2f, 0.2f, 0f, 0.5f, 0f, 180f)
        p.arc(0f, 0.2f, 0.2f, 0.5f, 0f, 180f)
        for (sgn in floatArrayOf(-1f, 1f)) {
            p.line(sgn * 0.35f, 0.3f, sgn * 1.05f, 0.18f)
            p.line(sgn * 0.35f, 0.38f, sgn * 1.05f, 0.45f)
        }
    }

    private fun paw(p: Pen) {
        p.oval(-0.52f, -0.05f, 0.52f, 0.75f, 0)
        p.circle(-0.65f, -0.3f, 0.2f, 0)
        p.circle(-0.23f, -0.68f, 0.2f, 0)
        p.circle(0.23f, -0.68f, 0.2f, 0)
        p.circle(0.65f, -0.3f, 0.2f, 0)
    }

    private fun controller(p: Pen) {
        val wire = Path()
        wire.moveTo(0f, -0.45f)
        wire.quadTo(0.05f, -0.8f, 0.35f, -0.95f)
        p.path(wire)
        p.rrect(-0.98f, -0.45f, 0.98f, 0.5f, 0.42f, 3)
        p.rrect(-0.72f, -0.07f, -0.3f, 0.09f, 0.03f)
        p.rrect(-0.59f, -0.2f, -0.43f, 0.22f, 0.03f)
        p.circle(0.42f, -0.1f, 0.1f, 0)
        p.circle(0.66f, 0.1f, 0.1f, 1)
    }

    private fun dice(p: Pen) {
        p.rrect(-0.8f, -0.8f, 0.8f, 0.8f, 0.24f, 4)
        for ((x, y) in listOf(-0.4f to -0.4f, 0.4f to -0.4f, 0f to 0f, -0.4f to 0.4f, 0.4f to 0.4f)) p.darkDot(x, y, 0.12f)
    }

    private fun glasses(p: Pen) {
        p.rrect(-0.98f, -0.35f, -0.12f, 0.32f, 0.28f, 3)
        p.rrect(0.12f, -0.35f, 0.98f, 0.32f, 0.28f, 3)
        val bridge = Path()
        bridge.moveTo(-0.12f, -0.12f)
        bridge.quadTo(0f, -0.3f, 0.12f, -0.12f)
        p.path(bridge)
        p.line(-0.98f, -0.25f, -1.1f, -0.42f)
        p.line(0.98f, -0.25f, 1.1f, -0.42f)
    }

    private fun atom(p: Pen) {
        for (r in floatArrayOf(0f, 60f, 120f)) {
            p.c.save()
            p.c.rotate(r)
            p.oval(-1f, -0.34f, 1f, 0.34f)
            p.c.restore()
        }
        p.circle(0f, 0f, 0.15f, 0)
    }

    private fun rainbow(p: Pen) {
        val radii = floatArrayOf(0.95f, 0.75f, 0.55f)
        for (r in radii) p.arc(-r, 0.35f - r, r, 0.35f + r, 180f, 180f)
        p.circle(-0.78f, 0.38f, 0.2f, 4)
        p.circle(-0.55f, 0.42f, 0.16f, 4)
        p.circle(0.78f, 0.38f, 0.2f, 4)
        p.circle(0.55f, 0.42f, 0.16f, 4)
    }

    private fun guitar(p: Pen) {
        p.rrect(-0.09f, -1.0f, 0.09f, -0.2f, 0.03f, 4)
        p.rrect(-0.15f, -1.18f, 0.15f, -0.95f, 0.06f, 0)
        val body = Path()
        body.addCircle(0f, 0.45f, 0.5f, Path.Direction.CW)
        val upper = Path()
        upper.addCircle(0f, -0.08f, 0.37f, Path.Direction.CW)
        body.op(upper, Path.Op.UNION)
        p.path(body, 1)
        p.circle(0f, 0.18f, 0.14f)
        p.line(-0.03f, -1f, -0.03f, 0.62f)
        p.line(0.03f, -1f, 0.03f, 0.62f)
        p.line(-0.22f, 0.62f, 0.22f, 0.62f)
    }

    private fun peace(p: Pen) {
        p.circle(0f, 0f, 0.88f, 2)
        p.line(0f, -0.88f, 0f, 0.88f)
        p.line(0f, 0.05f, -0.62f, 0.62f)
        p.line(0f, 0.05f, 0.62f, 0.62f)
    }

    private fun wifi(p: Pen) {
        for (r in floatArrayOf(0.32f, 0.62f, 0.92f)) p.arc(-r, 0.6f - r, r, 0.6f + r, 225f, 90f)
        p.dot(0f, 0.6f, 0.11f)
    }

    private fun octopus(p: Pen) {
        for (k in 0 until 4) {
            val x = -0.45f + 0.3f * k
            val dir = if (k < 2) -1f else 1f
            val t = Path()
            t.moveTo(x, 0.2f)
            t.cubicTo(x, 0.7f, x + dir * 0.35f, 0.75f, x + dir * 0.25f, 0.5f)
            p.path(t)
        }
        val head = Path()
        head.moveTo(-0.6f, 0.25f)
        head.arcTo(RectF(-0.6f, -0.95f, 0.6f, 0.65f), 180f, 180f, false)
        head.close()
        p.path(head, 3)
        p.darkDot(-0.22f, -0.15f, 0.08f)
        p.darkDot(0.22f, -0.15f, 0.08f)
        p.arc(-0.15f, -0.05f, 0.15f, 0.15f, 20f, 140f)
    }

    private fun spider(p: Pen) {
        for (sgn in floatArrayOf(-1f, 1f)) for (i in 0 until 4) {
            p.poly(
                sgn * 0.3f, -0.18f + 0.13f * i,
                sgn * 0.72f, -0.62f + 0.28f * i,
                sgn * 0.98f, -0.2f + 0.3f * i,
                close = false,
            )
        }
        p.circle(0f, 0f, 0.45f, 0)
        p.circle(-0.15f, -0.08f, 0.1f, 4)
        p.circle(0.15f, -0.08f, 0.1f, 4)
        p.darkDot(-0.15f, -0.06f, 0.05f)
        p.darkDot(0.15f, -0.06f, 0.05f)
        p.arc(-0.18f, 0f, 0.18f, 0.28f, 20f, 140f)
    }

    private fun iceCream(p: Pen) {
        p.poly(-0.42f, -0.1f, 0.42f, -0.1f, 0f, 1f, fill = 1)
        p.line(-0.25f, 0.2f, 0.2f, 0.5f)
        p.line(0.25f, 0.2f, -0.2f, 0.5f)
        p.circle(0f, -0.42f, 0.5f, 3)
        p.circle(0f, -0.98f, 0.13f, 0)
    }

    private fun coffee(p: Pen) {
        p.arc(0.3f, -0.05f, 0.85f, 0.45f, -90f, 180f)
        p.poly(-0.55f, -0.2f, 0.55f, -0.2f, 0.42f, 0.72f, -0.42f, 0.72f, fill = 4)
        for (x in floatArrayOf(-0.2f, 0.15f)) {
            val st = Path()
            st.moveTo(x, -0.35f)
            st.cubicTo(x - 0.2f, -0.55f, x + 0.2f, -0.7f, x, -0.95f)
            p.path(st)
        }
    }

    private fun rocket(p: Pen) {
        val flame = Path()
        flame.moveTo(-0.18f, 0.58f)
        flame.quadTo(0f, 1.25f, 0.18f, 0.58f)
        flame.close()
        p.path(flame, 1)
        p.poly(-0.32f, 0.15f, -0.65f, 0.68f, -0.3f, 0.55f, fill = 0)
        p.poly(0.32f, 0.15f, 0.65f, 0.68f, 0.3f, 0.55f, fill = 0)
        val body = Path()
        body.moveTo(0f, -1f)
        body.cubicTo(0.48f, -0.6f, 0.44f, 0.2f, 0.32f, 0.58f)
        body.lineTo(-0.32f, 0.58f)
        body.cubicTo(-0.44f, 0.2f, -0.48f, -0.6f, 0f, -1f)
        body.close()
        p.path(body, 4)
        p.circle(0f, -0.3f, 0.17f, 4)
    }

    private fun ufo(p: Pen) {
        val dome = Path()
        dome.moveTo(-0.42f, -0.12f)
        dome.arcTo(RectF(-0.42f, -0.7f, 0.42f, 0.14f), 180f, 180f, false)
        dome.close()
        p.path(dome, 4)
        p.oval(-1f, -0.25f, 1f, 0.3f, 3)
        for (x in floatArrayOf(-0.55f, 0f, 0.55f)) p.circle(x, 0.04f, 0.07f, 1)
    }

    private fun comet(p: Pen) {
        for ((dx, len) in listOf(-0.12f to 1.3f, 0f to 1.6f, 0.12f to 1.2f)) {
            p.line(0.45f + dx, -0.45f - dx, 0.45f + dx - len * 0.7f, -0.45f - dx + len * 0.7f)
        }
        p.circle(0.5f, -0.5f, 0.3f, 2)
    }

    private fun mushroom(p: Pen) {
        p.rrect(-0.3f, -0.15f, 0.3f, 0.8f, 0.15f, 4)
        val cap = Path()
        cap.moveTo(-0.9f, -0.05f)
        cap.arcTo(RectF(-0.9f, -0.85f, 0.9f, 0.75f), 180f, 180f, false)
        cap.close()
        p.path(cap, 0)
        p.circle(-0.4f, -0.35f, 0.12f, 4)
        p.circle(0.15f, -0.55f, 0.1f, 4)
        p.circle(0.5f, -0.25f, 0.1f, 4)
    }

    private fun headphones(p: Pen) {
        p.arc(-0.8f, -0.9f, 0.8f, 0.7f, 180f, 180f)
        p.rrect(-0.98f, -0.1f, -0.58f, 0.65f, 0.18f, 3)
        p.rrect(0.58f, -0.1f, 0.98f, 0.65f, 0.18f, 3)
    }

    private fun pizza(p: Pen) {
        p.poly(0f, 0.95f, -0.72f, -0.6f, 0.72f, -0.6f, fill = 1)
        p.rrect(-0.85f, -0.85f, 0.85f, -0.55f, 0.15f, 0)
        p.circle(-0.2f, -0.25f, 0.13f, 0)
        p.circle(0.2f, -0.05f, 0.11f, 0)
        p.circle(0f, 0.38f, 0.1f, 0)
    }

    private fun eye(p: Pen) {
        val almond = Path()
        almond.moveTo(-1f, 0f)
        almond.quadTo(0f, -0.9f, 1f, 0f)
        almond.quadTo(0f, 0.9f, -1f, 0f)
        almond.close()
        p.path(almond, 4)
        p.circle(0f, 0f, 0.34f, 3)
        p.darkDot(0f, 0f, 0.14f)
        for (x in floatArrayOf(-0.5f, 0f, 0.5f)) p.line(x, -0.45f + kotlin.math.abs(x) * 0.25f, x * 1.2f, -0.72f + kotlin.math.abs(x) * 0.2f)
    }

    private fun crown(p: Pen) {
        p.poly(-0.85f, 0.5f, -0.85f, -0.4f, -0.42f, 0.05f, 0f, -0.62f, 0.42f, 0.05f, 0.85f, -0.4f, 0.85f, 0.5f, fill = 1)
        p.line(-0.85f, 0.3f, 0.85f, 0.3f)
        for (x in floatArrayOf(-0.85f, 0f, 0.85f)) p.circle(x, if (x == 0f) -0.62f else -0.4f, 0.09f, 0)
    }

    private fun cassette(p: Pen) {
        p.rrect(-0.98f, -0.62f, 0.98f, 0.62f, 0.1f, 3)
        p.rrect(-0.75f, -0.45f, 0.75f, 0.12f, 0.06f, 4)
        p.circle(-0.38f, -0.17f, 0.15f)
        p.circle(0.38f, -0.17f, 0.15f)
        p.poly(-0.55f, 0.62f, -0.42f, 0.3f, 0.42f, 0.3f, 0.55f, 0.62f, close = false)
    }

    private fun alien(p: Pen) {
        val head = Path()
        head.moveTo(0f, -0.95f)
        head.cubicTo(0.95f, -0.95f, 0.75f, 0.4f, 0f, 0.92f)
        head.cubicTo(-0.75f, 0.4f, -0.95f, -0.95f, 0f, -0.95f)
        head.close()
        p.path(head, 2)
        for (sgn in floatArrayOf(-1f, 1f)) {
            p.c.save()
            p.c.rotate(sgn * 28f, sgn * 0.3f, -0.05f)
            p.darkOval(sgn * 0.3f - 0.2f, -0.18f, sgn * 0.3f + 0.2f, 0.08f)
            p.c.restore()
        }
        p.line(-0.1f, 0.5f, 0.1f, 0.5f)
    }

    private fun bone(p: Pen) {
        val b = Path()
        b.addRect(-0.7f, -0.13f, 0.7f, 0.13f, Path.Direction.CW)
        for ((x, y) in listOf(-0.72f to -0.17f, -0.72f to 0.17f, 0.72f to -0.17f, 0.72f to 0.17f)) {
            val k = Path()
            k.addCircle(x, y, 0.2f, Path.Direction.CW)
            b.op(k, Path.Op.UNION)
        }
        p.path(b, 4)
    }

    private fun cactus(p: Pen) {
        p.poly(-0.55f, 0.55f, 0.55f, 0.55f, 0.42f, 1f, -0.42f, 1f, fill = 1)
        val arms = Path().apply {
            addRoundRect(RectF(-0.22f, -0.95f, 0.22f, 0.6f), 0.22f, 0.22f, Path.Direction.CW)
            val l = Path().apply { addRoundRect(RectF(-0.68f, -0.45f, -0.4f, 0.12f), 0.14f, 0.14f, Path.Direction.CW) }
            val lj = Path().apply { addRoundRect(RectF(-0.68f, -0.02f, -0.1f, 0.22f), 0.12f, 0.12f, Path.Direction.CW) }
            val r = Path().apply { addRoundRect(RectF(0.4f, -0.7f, 0.68f, -0.05f), 0.14f, 0.14f, Path.Direction.CW) }
            val rj = Path().apply { addRoundRect(RectF(0.1f, -0.2f, 0.68f, 0.04f), 0.12f, 0.12f, Path.Direction.CW) }
            op(l, Path.Op.UNION); op(lj, Path.Op.UNION); op(r, Path.Op.UNION); op(rj, Path.Op.UNION)
        }
        p.path(arms, 0)
        p.line(0f, -0.6f, 0f, -0.35f)
        p.line(0f, 0.05f, 0f, 0.3f)
    }

    private fun donut(p: Pen) {
        val ring = Path().apply { addCircle(0f, 0f, 0.92f, Path.Direction.CW); addCircle(0f, 0f, 0.3f, Path.Direction.CCW) }
        p.path(ring, 3)
        val icing = Path().apply {
            moveTo(-0.78f, 0.05f)
            cubicTo(-0.9f, -0.75f, 0.85f, -0.95f, 0.8f, 0.0f)
            cubicTo(0.7f, 0.35f, 0.5f, 0.1f, 0.35f, 0.35f)
            cubicTo(0.15f, 0.6f, -0.2f, 0.4f, -0.4f, 0.5f)
            cubicTo(-0.6f, 0.6f, -0.7f, 0.35f, -0.78f, 0.05f)
            addCircle(0f, 0f, 0.3f, Path.Direction.CCW)
        }
        p.path(icing, 0)
        for ((x, y, a) in listOf(Triple(-0.45f, -0.4f, 30f), Triple(0.1f, -0.62f, -20f), Triple(0.5f, -0.3f, 60f), Triple(-0.55f, 0.15f, -50f), Triple(0.45f, 0.18f, 10f))) {
            p.c.save(); p.c.rotate(a, x, y); p.line(x - 0.08f, y, x + 0.08f, y); p.c.restore()
        }
    }

    private fun lollipop(p: Pen) {
        p.rrect(-0.06f, 0.2f, 0.06f, 1f, 0.05f, 4)
        p.circle(0f, -0.32f, 0.62f, 0)
        val sw = Path()
        for (k in 0..50) {
            val t = k / 50f
            val a = t * TAU * 2.2f
            val r = 0.55f * t
            if (k == 0) sw.moveTo(0f, -0.32f) else sw.lineTo(cos(a) * r, -0.32f + sin(a) * r)
        }
        p.path(sw)
    }

    private fun balloon(p: Pen) {
        val str = Path().apply { moveTo(0f, 0.55f); cubicTo(0.25f, 0.7f, -0.25f, 0.85f, 0.05f, 1.05f) }
        p.path(str)
        val b = Path().apply {
            moveTo(0f, 0.5f)
            cubicTo(-0.95f, 0.1f, -0.75f, -1f, 0f, -1f)
            cubicTo(0.75f, -1f, 0.95f, 0.1f, 0f, 0.5f)
            close()
        }
        p.path(b, 2)
        p.poly(-0.1f, 0.6f, 0.1f, 0.6f, 0f, 0.48f, fill = 2)
    }

    private fun paperPlane(p: Pen) {
        p.poly(-1f, -0.05f, 1f, -0.7f, -0.2f, 0.2f, fill = 3)
        p.poly(-0.2f, 0.2f, 1f, -0.7f, 0.1f, 0.75f, fill = 4)
        p.poly(-0.2f, 0.2f, 0f, 0.55f, 0.1f, 0.35f, fill = 0)
    }

    private fun leaf(p: Pen) {
        val l = Path().apply {
            moveTo(-0.75f, 0.75f)
            cubicTo(-0.9f, -0.3f, 0.1f, -0.95f, 0.85f, -0.85f)
            cubicTo(0.95f, -0.1f, 0.3f, 0.9f, -0.75f, 0.75f)
            close()
        }
        p.path(l, 1)
        p.line(-0.95f, 0.95f, 0.55f, -0.55f)
        for (t in floatArrayOf(-0.35f, 0f, 0.3f)) {
            p.line(t, -t, t - 0.05f, -t - 0.3f)
            p.line(t, -t, t + 0.3f, -t + 0.05f)
        }
    }

    private fun cherries(p: Pen) {
        val stems = Path().apply { moveTo(-0.45f, 0.35f); quadTo(-0.2f, -0.4f, 0.25f, -0.85f); moveTo(0.45f, 0.45f); quadTo(0.4f, -0.3f, 0.25f, -0.85f) }
        p.path(stems)
        p.c.save(); p.c.rotate(-25f, 0.4f, -0.8f); p.oval(0.25f, -0.95f, 0.85f, -0.65f, 1); p.c.restore()
        p.circle(-0.48f, 0.55f, 0.38f, 0)
        p.circle(0.45f, 0.62f, 0.36f, 0)
    }

    private fun camera(p: Pen) {
        p.rrect(-0.35f, -0.72f, 0.2f, -0.45f, 0.06f, 4)
        p.rrect(-0.98f, -0.55f, 0.98f, 0.7f, 0.2f, 3)
        p.circle(0f, 0.08f, 0.45f, 4)
        p.circle(0f, 0.08f, 0.26f, 0)
        p.circle(0.68f, -0.3f, 0.08f, 1)
    }

    private fun envelope(p: Pen) {
        p.rrect(-0.98f, -0.62f, 0.98f, 0.62f, 0.1f, 4)
        p.poly(-0.98f, -0.55f, 0f, 0.15f, 0.98f, -0.55f, close = false)
        val h = Path().apply {
            moveTo(0f, 0.5f)
            cubicTo(-0.4f, 0.25f, -0.25f, 0.0f, 0f, 0.15f)
            cubicTo(0.25f, 0.0f, 0.4f, 0.25f, 0f, 0.5f)
            close()
        }
        p.path(h, 0)
    }

    private fun bulb(p: Pen) {
        p.rrect(-0.28f, 0.42f, 0.28f, 0.85f, 0.08f, 4)
        p.line(-0.28f, 0.57f, 0.28f, 0.57f)
        p.line(-0.28f, 0.71f, 0.28f, 0.71f)
        val g = Path().apply {
            moveTo(-0.3f, 0.42f)
            cubicTo(-0.35f, 0.1f, -0.75f, -0.1f, -0.72f, -0.45f)
            cubicTo(-0.68f, -1.05f, 0.68f, -1.05f, 0.72f, -0.45f)
            cubicTo(0.75f, -0.1f, 0.35f, 0.1f, 0.3f, 0.42f)
            close()
        }
        p.path(g, 1)
        p.poly(-0.15f, 0.42f, -0.15f, 0.05f, 0f, -0.15f, 0.15f, 0.05f, 0.15f, 0.42f, close = false)
    }

    private fun cupcake(p: Pen) {
        p.poly(-0.68f, 0.05f, 0.68f, 0.05f, 0.48f, 0.95f, -0.48f, 0.95f, fill = 0)
        for (x in floatArrayOf(-0.3f, 0f, 0.3f)) p.line(x * 1.2f, 0.1f, x, 0.9f)
        val top = Path().apply {
            moveTo(-0.78f, 0.1f)
            cubicTo(-1f, -0.2f, -0.7f, -0.5f, -0.45f, -0.4f)
            cubicTo(-0.5f, -0.85f, 0.15f, -0.95f, 0.2f, -0.55f)
            cubicTo(0.5f, -0.75f, 0.95f, -0.45f, 0.78f, 0.1f)
            close()
        }
        p.path(top, 3)
        p.circle(0.05f, -0.82f, 0.13f, 1)
    }

    private fun umbrella(p: Pen) {
        val handle = Path().apply { moveTo(0f, -0.1f); lineTo(0f, 0.75f); arcTo(RectF(-0.3f, 0.6f, 0f, 0.9f), 0f, 180f, false) }
        p.path(handle)
        val canopy = Path().apply {
            moveTo(-1f, -0.1f)
            cubicTo(-0.95f, -0.95f, 0.95f, -0.95f, 1f, -0.1f)
            quadTo(0.83f, -0.28f, 0.66f, -0.1f)
            quadTo(0.5f, -0.28f, 0.33f, -0.1f)
            quadTo(0.16f, -0.28f, 0f, -0.1f)
            quadTo(-0.16f, -0.28f, -0.33f, -0.1f)
            quadTo(-0.5f, -0.28f, -0.66f, -0.1f)
            quadTo(-0.83f, -0.28f, -1f, -0.1f)
            close()
        }
        p.path(canopy, 2)
        p.line(0f, -0.72f, 0f, -0.86f)
    }

    private fun butterfly(p: Pen) {
        for (sgn in floatArrayOf(-1f, 1f)) {
            val up = Path().apply { moveTo(0f, -0.1f); cubicTo(sgn * 0.4f, -1f, sgn * 1.1f, -0.85f, sgn * 0.9f, -0.2f); cubicTo(sgn * 0.8f, 0.05f, sgn * 0.3f, 0.05f, 0f, -0.1f); close() }
            val dn = Path().apply { moveTo(0f, 0.05f); cubicTo(sgn * 0.6f, 0f, sgn * 0.85f, 0.65f, sgn * 0.45f, 0.72f); cubicTo(sgn * 0.2f, 0.75f, sgn * 0.05f, 0.4f, 0f, 0.05f); close() }
            p.path(up, 0)
            p.path(dn, 1)
            p.circle(sgn * 0.55f, -0.45f, 0.1f, 4)
        }
        p.rrect(-0.08f, -0.42f, 0.08f, 0.6f, 0.08f, 3)
        p.arc(-0.35f, -0.95f, -0.02f, -0.4f, 270f, 90f)
        p.arc(0.02f, -0.95f, 0.35f, -0.4f, 180f, 90f)
    }

    private fun fish(p: Pen) {
        p.poly(0.55f, 0f, 1f, -0.45f, 0.92f, 0f, 1f, 0.45f, fill = 1)
        val b = Path().apply { moveTo(-0.95f, 0f); cubicTo(-0.6f, -0.7f, 0.35f, -0.65f, 0.62f, 0f); cubicTo(0.35f, 0.65f, -0.6f, 0.7f, -0.95f, 0f); close() }
        p.path(b, 0)
        p.arc(-0.35f, -0.4f, 0.15f, 0.4f, 300f, 120f)
        p.darkDot(-0.55f, -0.08f, 0.08f)
    }

    private fun boba(p: Pen) {
        p.line(0.1f, -0.7f, 0.3f, -1.05f)
        p.poly(-0.55f, -0.45f, 0.55f, -0.45f, 0.42f, 0.95f, -0.42f, 0.95f, fill = 3)
        p.rrect(-0.65f, -0.62f, 0.65f, -0.4f, 0.08f, 0)
        for ((x, y) in listOf(-0.22f to 0.75f, 0.05f to 0.8f, 0.25f to 0.7f, -0.05f to 0.58f, -0.25f to 0.52f, 0.2f to 0.5f)) p.darkDot(x, y, 0.08f)
    }

    private fun key(p: Pen) {
        val k = Path().apply {
            addCircle(-0.5f, 0f, 0.42f, Path.Direction.CW)
            val shaft = Path().apply { addRoundRect(RectF(-0.15f, -0.1f, 0.98f, 0.1f), 0.06f, 0.06f, Path.Direction.CW) }
            val t1 = Path().apply { addRect(0.55f, 0f, 0.7f, 0.35f, Path.Direction.CW) }
            val t2 = Path().apply { addRect(0.8f, 0f, 0.95f, 0.28f, Path.Direction.CW) }
            op(shaft, Path.Op.UNION); op(t1, Path.Op.UNION); op(t2, Path.Op.UNION)
            val hole = Path().apply { addCircle(-0.55f, 0f, 0.16f, Path.Direction.CW) }
            op(hole, Path.Op.DIFFERENCE)
        }
        p.path(k, 1)
    }

    private fun sun(p: Pen) {
        for (k in 0 until 8) {
            val a = k * TAU / 8f
            p.line(cos(a) * 0.62f, sin(a) * 0.62f, cos(a) * 0.98f, sin(a) * 0.98f)
        }
        p.circle(0f, 0f, 0.45f, 1)
    }
}

/** Small filler marks used between doodles: squiggles, zigzags, rings, dots and symbols. */
/**
 * A tiny mark for the gaps between doodles, drawn at (x, y) and [k] times its natural size. The kinds come from
 * hand-drawn doodle sheets: sparkles, hearts, bolts, cloud puffs, coils, hatch patches and dot clusters.
 */
internal fun Scene.filler(x: Float, y: Float, color: Int, width: Float, alpha: Int, k: Float = 1f) {
    val paint = stroke(color, width / k.coerceAtLeast(0.3f), alpha)
    canvas.save()
    canvas.translate(x, y)
    canvas.rotate(f(-180f, 180f))
    canvas.scale(k, k)
    when (i(0, 14)) {
        0 -> canvas.drawCircle(0f, 0f, f(4f, 8f), paint)
        1 -> dot(0f, 0f, f(2f, 3.5f), color, alpha)
        2 -> {
            val p = Path()
            p.moveTo(-18f, 0f)
            for (n in 1..6) p.lineTo(-18f + n * 6f, if (n % 2 == 0) 0f else -6f)
            canvas.drawPath(p, paint)
        }
        3 -> {
            val p = Path()
            p.moveTo(-20f, 0f)
            p.cubicTo(-10f, -12f, 0f, 12f, 10f, 0f)
            p.cubicTo(15f, -6f, 18f, -6f, 22f, 0f)
            canvas.drawPath(p, paint)
        }
        4 -> {
            val r = f(5f, 9f)
            canvas.drawLine(-r, 0f, r, 0f, paint)
            canvas.drawLine(0f, -r, 0f, r, paint)
        }
        5 -> {
            // four-point sparkle
            val r = f(8f, 13f)
            val p = Path()
            p.moveTo(0f, -r); p.quadTo(0f, 0f, r, 0f); p.quadTo(0f, 0f, 0f, r); p.quadTo(0f, 0f, -r, 0f); p.quadTo(0f, 0f, 0f, -r)
            canvas.drawPath(p, paint)
        }
        6 -> {
            // heart outline
            val r = f(7f, 11f)
            val p = Path()
            p.moveTo(0f, r * 0.9f)
            p.cubicTo(-r * 1.6f, -r * 0.2f, -r * 0.6f, -r * 1.3f, 0f, -r * 0.4f)
            p.cubicTo(r * 0.6f, -r * 1.3f, r * 1.6f, -r * 0.2f, 0f, r * 0.9f)
            canvas.drawPath(p, paint)
        }
        7 -> {
            // lightning bolt
            val r = f(9f, 13f)
            val p = Path()
            p.moveTo(r * 0.3f, -r); p.lineTo(-r * 0.5f, r * 0.1f); p.lineTo(r * 0.1f, r * 0.1f); p.lineTo(-r * 0.3f, r)
            canvas.drawPath(p, paint)
        }
        8 -> {
            // cloud puff: three bumps on a flat base
            val r = f(5f, 7f)
            val p = Path()
            p.moveTo(-r * 2.2f, r * 0.8f)
            p.cubicTo(-r * 3.2f, -r * 0.6f, -r * 1.2f, -r * 1.8f, -r * 0.5f, -r * 0.6f)
            p.cubicTo(0f, -r * 2.2f, r * 1.8f, -r * 1.6f, r * 1.4f, -r * 0.2f)
            p.cubicTo(r * 3f, -r * 0.4f, r * 2.8f, r * 0.8f, r * 2f, r * 0.8f)
            p.close()
            canvas.drawPath(p, paint)
        }
        9 -> {
            // coil: a small loose spiral
            val p = Path()
            var a = 0f
            var rad = 1.5f
            p.moveTo(0f, 0f)
            while (a < 9f) { a += 0.35f; rad += 0.55f; p.lineTo(cos(a) * rad, sin(a) * rad) }
            canvas.drawPath(p, paint)
        }
        10 -> {
            // hatch patch: three short parallel strokes
            for (n in -1..1) canvas.drawLine(-9f + n * 3f, -8f, 3f + n * 3f, 8f, paint)
        }
        11 -> {
            // dot cluster
            dot(-6f, 2f, 2.4f, color, alpha); dot(2f, -5f, 2.8f, color, alpha); dot(7f, 4f, 2.2f, color, alpha)
        }
        12 -> {
            // tiny flower: five petals round a centre
            for (n in 0 until 5) {
                val a = n * 2f * PI.toFloat() / 5f
                canvas.drawCircle(cos(a) * 6f, sin(a) * 6f, 3.6f, paint)
            }
            dot(0f, 0f, 2.2f, color, alpha)
        }
        else -> {
            val symbols = arrayOf("π", "Ω", "zZz", "42", "♪", "∞", "✦", "♥", "?!", "★")
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                this.alpha = alpha
                textSize = f(16f, 24f)
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(symbols[i(0, symbols.size)], 0f, tp.textSize / 3f, tp)
        }
    }
    canvas.restore()
}

// ---------- Styles ----------

/** Loose scatter of line-art doodles in the palette colours. */
object DoodleScatter : Style("doodle_scatter", "Doodle Scatter", Category.DOODLE) {
    override fun draw(s: Scene) {
        for (p in s.spots(s.layout, 150f)) {
            if (p.kind == Spot.FILL) {
                s.filler(p.x, p.y, s.anyColor(), 2.4f, 200, p.scale * 1.8f)
            } else if (s.chance(0.92f)) {
                Doodles.draw(s, s.i(0, Doodles.count), p.x, p.y, s.f(24f, 42f) * p.scale, p.rot, s.anyColor(), 3f * p.scale.coerceIn(0.7f, 1.6f))
            }
        }
    }
}

/** Dense doodle wallpaper with a colour sweep across the screen, like a sticker-covered wall. */
object DoodlePattern : Style("doodle_pattern", "Doodle Wall", Category.DOODLE) {
    override val autoPalettes = listOf("hue", "hue", "aurora", "ocean", "violet", "sunset", "cyan")

    override fun draw(s: Scene) {
        val diagonal = s.chance(0.5f)
        for (p in s.spots(s.layout, 92f)) {
            val t = if (diagonal) (p.x / s.w + (1f - p.y / s.h)) / 2f else p.t
            val color = s.grad(t)
            if (p.kind == Spot.FILL) {
                s.filler(p.x, p.y, color, 1.8f, 190, p.scale * 1.5f)
            } else if (s.chance(0.9f)) {
                Doodles.draw(s, s.i(0, Doodles.count), p.x, p.y, s.f(20f, 30f) * p.scale, p.rot, color, 2.3f, alpha = 235)
            }
        }
    }
}

/** One big glowing doodle orbited by small ones. */
object DoodleSpotlight : Style("doodle_spotlight", "Doodle Spotlight", Category.DOODLE) {
    override fun draw(s: Scene) {
        val x = s.cx
        val y = s.h * s.f(0.38f, 0.5f)
        val orbit = s.f(300f, 360f)
        // Satellites follow the chosen arrangement, but never cover the hero doodle.
        for (p in s.spots(s.layout, 150f)) {
            val dx = p.x - x
            val dy = p.y - y
            if (dx * dx + dy * dy < (orbit - 60f) * (orbit - 60f)) continue
            if (p.kind == Spot.FILL) { s.filler(p.x, p.y, s.anyColor(), 2f, 190, p.scale * 1.4f); continue }
            Doodles.draw(s, s.i(0, Doodles.count), p.x, p.y, s.f(12f, 24f) * p.scale, p.rot, s.anyColor(), 2.4f, alpha = 210)
        }
        val dash = s.stroke(s.color(1), 2f, 70).apply { pathEffect = DashPathEffect(floatArrayOf(6f, 14f), 0f) }
        s.canvas.drawCircle(x, y, orbit, dash)
        Doodles.draw(s, s.i(0, Doodles.count), x, y, s.f(170f, 220f), s.f(-12f, 12f), s.color(0), 6f, glow = 16f)
    }
}

/** Flat pastel doodle stickers with white outlines. */
object DoodleStickers : Style("doodle_stickers", "Doodle Stickers", Category.DOODLE) {
    override val autoPalettes = listOf("candy", "candy", "sakura", "sunset", "ocean", "aurora")

    override fun draw(s: Scene) {
        val fills = s.palette.colors
        for (p in s.spots(s.layout, 175f)) {
            if (p.kind == Spot.FILL) {
                s.filler(p.x, p.y, Color.WHITE, 2f, 200, p.scale * 1.7f)
            } else if (s.chance(0.9f)) {
                // Rotate the fill order so neighbours differ.
                val shift = s.i(0, fills.size)
                val rotated = IntArray(fills.size) { fills[(it + shift) % fills.size] }
                Doodles.draw(s, s.i(0, Doodles.count), p.x, p.y, s.f(34f, 52f) * p.scale, p.rot, Color.WHITE, 3.2f, rotated)
            }
        }
    }
}

/** Cartoon outer space: astronaut pets, banded planets, rockets, satellites and comets. */
object SpaceDoodles : Style("space_doodles", "Space Doodles", Category.DOODLE) {
    override val autoPalettes = listOf("candy", "candy", "candy", "sakura", "ocean")

    private const val INK = Color.WHITE

    override fun draw(s: Scene) {
        val pal = s.palette.colors
        // Background texture: dots, sparkles, swirls and motion lines.
        repeat(s.count(260)) {
            val c = if (s.chance(0.7f)) Color.WHITE else s.anyColor()
            s.dot(s.f(0f, s.w), s.f(0f, s.h), s.f(1f, 3.4f), c, s.i(150, 256))
        }
        repeat(s.count(26)) { motionLines(s, s.f(0f, s.w), s.f(0f, s.h)) }

        val cell = 230f / sqrt(s.density)
        for (p in s.spots(s.layout, 230f)) {
            val x = p.x
            val y = p.y
            val sc = p.scale
            val rot = p.rot + s.f(-12f, 12f)
            when (s.i(0, 21)) {
                11, 12 -> alien(s, x, y, s.f(40f, 56f) * sc, rot, pal)
                13 -> robot(s, x, y, s.f(38f, 52f) * sc, rot, pal)
                14 -> moonFace(s, x, y, s.f(40f, 58f) * sc, rot)
                15 -> sunShades(s, x, y, s.f(34f, 48f) * sc, pal)
                16 -> starFriend(s, x, y, s.f(40f, 56f) * sc, rot)
                17 -> spaceCat(s, x, y, s.f(40f, 54f) * sc, rot, pal)
                18 -> squid(s, x, y, s.f(38f, 54f) * sc, rot, pal)
                19 -> spaceDog(s, x, y, s.f(40f, 54f) * sc, rot, pal)
                20 -> planetFace(s, x, y, s.f(42f, 66f) * sc, pal)
                0, 1 -> bandedPlanet(s, x, y, s.f(42f, 80f) * sc, pal)
                2 -> craterPlanet(s, x, y, s.f(40f, 70f) * sc, pal)
                3 -> ringPlanet(s, x, y, s.f(30f, 48f) * sc, pal)
                4 -> astronaut(s, x, y, s.f(55f, 72f) * sc, rot, s.i(0, 3), pal)
                5 -> Doodles.draw(s, 28, x, y, s.f(40f, 60f) * sc, p.rot + s.f(-50f, 50f), INK, 3.2f, pal) // rocket
                6 -> Doodles.draw(s, 29, x, y, s.f(42f, 60f) * sc, rot, INK, 3.2f, pal) // ufo
                7 -> satellite(s, x, y, s.f(44f, 60f) * sc, rot)
                8 -> comet(s, x, y, s.f(60f, 110f) * sc, s.anyColor())
                9 -> starburst(s, x, y, s.f(26f, 42f) * sc, pal)
                else -> dotCluster(s, x, y, pal)
            }
            if (s.chance(0.6f)) sparkle(s, x + s.f(-cell / 2f, cell / 2f), y + s.f(-cell / 2f, cell / 2f))
        }
    }

    private fun sparkle(s: Scene, x: Float, y: Float) {
        val r = s.f(6f, 12f)
        val p = s.stroke(Color.WHITE, 2f, 230)
        for (k in 0 until 4) {
            val a = k * PI.toFloat() / 4f
            s.canvas.drawLine(x - cos(a) * r, y - sin(a) * r, x + cos(a) * r, y + sin(a) * r, p)
        }
    }

    private fun motionLines(s: Scene, x: Float, y: Float) {
        val p = s.stroke(Color.WHITE, 1.8f, s.i(120, 230))
        s.canvas.save()
        s.canvas.rotate(s.f(0f, 360f), x, y)
        if (s.chance(0.3f)) {
            // Zigzag lightning line.
            val path = Path()
            path.moveTo(x - 50f, y)
            for (k in 1..5) path.lineTo(x - 50f + k * 20f, y + if (k % 2 == 0) 0f else -22f)
            s.canvas.drawPath(path, p)
        } else {
            for (k in 0 until s.i(2, 4)) {
                val path = Path()
                val o = k * 9f
                path.moveTo(x - 50f, y + o)
                path.cubicTo(x - 20f, y - 25f + o, x + 15f, y + 25f + o, x + 50f, y + o)
                s.canvas.drawPath(path, p)
            }
        }
        s.canvas.restore()
    }

    private fun bandedPlanet(s: Scene, x: Float, y: Float, r: Float, pal: IntArray) {
        val base = pal[s.i(0, pal.size)]
        val band = pal[s.i(0, pal.size)]
        val clip = Path()
        clip.addCircle(x, y, r, Path.Direction.CW)
        s.canvas.drawCircle(x, y, r, s.fill(base))
        s.canvas.save()
        s.canvas.clipPath(clip)
        val tilt = s.f(-25f, 25f)
        s.canvas.rotate(tilt, x, y)
        for (k in 0 until s.i(2, 4)) {
            val by = y - r + (k + 0.5f) * 2f * r / 3f + s.f(-8f, 8f)
            val wave = Path()
            wave.moveTo(x - r * 1.2f, by)
            var wx = x - r * 1.2f
            while (wx < x + r * 1.2f) {
                wave.quadTo(wx + r * 0.15f, by - r * 0.12f, wx + r * 0.3f, by)
                wave.quadTo(wx + r * 0.45f, by + r * 0.12f, wx + r * 0.6f, by)
                wx += r * 0.6f
            }
            s.canvas.drawPath(wave, s.stroke(if (k % 2 == 0) band else Color.WHITE, r * 0.16f))
        }
        s.canvas.restore()
        s.canvas.drawCircle(x, y, r, s.stroke(INK, 3f))
        // Orbit squiggles around the planet.
        if (s.chance(0.6f)) {
            val p = s.stroke(pal[s.i(0, pal.size)], 2.4f, 220)
            val gap = r * 1.25f
            s.canvas.drawArc(RectF(x - gap, y - gap, x + gap, y + gap), 200f, 50f, false, p)
            s.canvas.drawArc(RectF(x - gap, y - gap, x + gap, y + gap), 20f, 50f, false, p)
        }
    }

    private fun craterPlanet(s: Scene, x: Float, y: Float, r: Float, pal: IntArray) {
        val base = pal[s.i(0, pal.size)]
        val spot = pal[s.i(0, pal.size)]
        s.canvas.drawCircle(x, y, r, s.fill(base))
        val clip = Path()
        clip.addCircle(x, y, r, Path.Direction.CW)
        s.canvas.save()
        s.canvas.clipPath(clip)
        repeat(s.i(3, 6)) {
            val a = s.f(0f, TAU)
            val d = s.f(0f, r * 0.8f)
            s.canvas.drawOval(
                RectF(x + cos(a) * d - r * 0.25f, y + sin(a) * d - r * 0.18f, x + cos(a) * d + r * 0.25f, y + sin(a) * d + r * 0.18f),
                s.fill(spot),
            )
        }
        s.canvas.restore()
        s.canvas.drawCircle(x, y, r, s.stroke(INK, 3f))
    }

    private fun ringPlanet(s: Scene, x: Float, y: Float, r: Float, pal: IntArray) {
        val ring = s.stroke(pal[s.i(0, pal.size)], 3.5f)
        val rect = RectF(x - r * 2f, y - r * 0.5f, x + r * 2f, y + r * 0.5f)
        val tilt = s.f(-25f, 25f)
        s.canvas.save()
        s.canvas.rotate(tilt, x, y)
        s.canvas.drawArc(rect, 180f, 180f, false, ring)
        s.canvas.drawCircle(x, y, r, s.fill(pal[s.i(0, pal.size)]))
        s.canvas.drawCircle(x, y, r, s.stroke(INK, 3f))
        s.canvas.drawArc(rect, 0f, 180f, false, ring)
        s.canvas.restore()
    }

    // ---- characters ----

    private val DARK = Color.rgb(28, 22, 40)

    /** Runs [body] with the origin at (x, y), rotated, so characters can be drawn around (0, 0). */
    private inline fun at(s: Scene, x: Float, y: Float, rot: Float, body: () -> Unit) {
        s.canvas.save(); s.canvas.translate(x, y); s.canvas.rotate(rot); body(); s.canvas.restore()
    }

    private fun eyes(s: Scene, gap: Float, y: Float, r: Float, color: Int = DARK) {
        for (side in intArrayOf(-1, 1)) {
            s.canvas.drawCircle(side * gap, y, r, s.fill(color))
            s.canvas.drawCircle(side * gap - r * 0.3f, y - r * 0.3f, r * 0.36f, s.fill(Color.WHITE))
        }
    }

    private fun smile(s: Scene, y: Float, w: Float, color: Int = DARK) {
        s.canvas.drawArc(RectF(-w, y - w * 0.55f, w, y + w * 0.55f), 15f, 150f, false, s.stroke(color, 3f))
    }

    private fun alien(s: Scene, x: Float, y: Float, r: Float, rot: Float, pal: IntArray) {
        val skin = pal[s.i(0, pal.size)]
        at(s, x, y, rot) {
            for (side in intArrayOf(-1, 1)) {
                s.canvas.drawLine(side * r * 0.3f, -r * 0.7f, side * r * 0.55f, -r * 1.2f, s.stroke(INK, 3f))
                s.canvas.drawCircle(side * r * 0.55f, -r * 1.25f, r * 0.12f, s.fill(pal[s.i(0, pal.size)]))
                s.canvas.drawCircle(side * r * 0.55f, -r * 1.25f, r * 0.12f, s.stroke(INK, 3f))
            }
            s.canvas.drawOval(RectF(-r * 0.4f, r * 0.35f, r * 0.4f, r * 1.1f), s.fill(darken(skin, 0.15f)))
            s.canvas.drawOval(RectF(-r * 0.4f, r * 0.35f, r * 0.4f, r * 1.1f), s.stroke(INK, 3f))
            s.canvas.drawOval(RectF(-r * 0.8f, -r * 0.8f, r * 0.8f, r * 0.55f), s.fill(skin))
            s.canvas.drawOval(RectF(-r * 0.8f, -r * 0.8f, r * 0.8f, r * 0.55f), s.stroke(INK, 3f))
            for (side in intArrayOf(-1, 1)) {
                val eye = Path().apply { addOval(RectF(side * r * 0.36f - r * 0.2f, -r * 0.4f, side * r * 0.36f + r * 0.2f, r * 0.12f), Path.Direction.CW) }
                s.canvas.save(); s.canvas.rotate(side * 18f, side * r * 0.36f, -r * 0.14f)
                s.canvas.drawPath(eye, s.fill(DARK)); s.canvas.restore()
                s.canvas.drawCircle(side * r * 0.3f, -r * 0.3f, r * 0.06f, s.fill(Color.WHITE))
            }
            smile(s, r * 0.28f, r * 0.14f)
        }
    }

    private fun robot(s: Scene, x: Float, y: Float, r: Float, rot: Float, pal: IntArray) {
        val shell = pal[s.i(0, pal.size)]
        val led = pal[s.i(0, pal.size)]
        at(s, x, y, rot) {
            s.canvas.drawLine(0f, -r * 0.75f, 0f, -r * 1.1f, s.stroke(INK, 3f))
            s.canvas.drawCircle(0f, -r * 1.16f, r * 0.1f, s.fill(Color.rgb(255, 90, 100)))
            s.canvas.drawRoundRect(RectF(-r * 0.85f, r * 0.55f, r * 0.85f, r * 1.2f), r * 0.15f, r * 0.15f, s.fill(darken(shell, 0.2f)))
            s.canvas.drawRoundRect(RectF(-r * 0.85f, r * 0.55f, r * 0.85f, r * 1.2f), r * 0.15f, r * 0.15f, s.stroke(INK, 3f))
            for (side in intArrayOf(-1, 1)) {
                s.canvas.drawCircle(side * r * 0.9f, -r * 0.1f, r * 0.14f, s.fill(darken(shell, 0.3f)))
                s.canvas.drawCircle(side * r * 0.9f, -r * 0.1f, r * 0.14f, s.stroke(INK, 3f))
            }
            s.canvas.drawRoundRect(RectF(-r * 0.8f, -r * 0.75f, r * 0.8f, r * 0.6f), r * 0.22f, r * 0.22f, s.fill(shell))
            s.canvas.drawRoundRect(RectF(-r * 0.8f, -r * 0.75f, r * 0.8f, r * 0.6f), r * 0.22f, r * 0.22f, s.stroke(INK, 3f))
            for (side in intArrayOf(-1, 1)) {
                s.canvas.drawRoundRect(RectF(side * r * 0.36f - r * 0.2f, -r * 0.4f, side * r * 0.36f + r * 0.2f, r * 0.02f), r * 0.06f, r * 0.06f, s.fill(DARK))
                s.canvas.drawRect(side * r * 0.36f - r * 0.12f, -r * 0.3f, side * r * 0.36f + r * 0.12f, -r * 0.1f, s.fill(led))
            }
            for (k in 0 until 4) s.canvas.drawLine(-r * 0.3f + k * r * 0.2f, r * 0.18f, -r * 0.3f + k * r * 0.2f, r * 0.4f, s.stroke(DARK, 3f))
        }
    }

    private fun moonFace(s: Scene, x: Float, y: Float, r: Float, rot: Float) {
        at(s, x, y, rot) {
            val moon = Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }
            val bite = Path().apply { addCircle(r * 0.55f, -r * 0.2f, r * 0.85f, Path.Direction.CW) }
            moon.op(bite, Path.Op.DIFFERENCE)
            s.canvas.drawPath(moon, s.fill(Color.rgb(255, 232, 150)))
            s.canvas.drawPath(moon, s.stroke(INK, 3f))
            s.canvas.drawArc(RectF(-r * 0.62f, -r * 0.1f, -r * 0.22f, r * 0.2f), 10f, 160f, false, s.stroke(DARK, 3f))
            s.canvas.drawCircle(-r * 0.62f, r * 0.34f, r * 0.12f, s.fill(Color.rgb(255, 150, 160), 200))
            smile(s, r * 0.36f, r * 0.12f)
            val z = s.textPaint(r * 0.5f, INK, Typeface.DEFAULT_BOLD)
            s.canvas.drawText("z", r * 0.95f, -r * 0.55f, z)
            s.canvas.drawText("z", r * 1.2f, -r * 0.9f, s.textPaint(r * 0.34f, INK, Typeface.DEFAULT_BOLD))
        }
    }

    private fun sunShades(s: Scene, x: Float, y: Float, r: Float, pal: IntArray) {
        at(s, x, y, s.f(-15f, 15f)) {
            val ray = Color.rgb(255, 196, 60)
            for (k in 0 until 12) {
                val a = k * TAU / 12f
                val tri = Path().apply {
                    moveTo(cos(a - 0.14f) * r, sin(a - 0.14f) * r); lineTo(cos(a) * r * 1.42f, sin(a) * r * 1.42f); lineTo(cos(a + 0.14f) * r, sin(a + 0.14f) * r); close()
                }
                s.canvas.drawPath(tri, s.fill(ray)); s.canvas.drawPath(tri, s.stroke(INK, 2.4f))
            }
            s.canvas.drawCircle(0f, 0f, r, s.fill(Color.rgb(255, 214, 90)))
            s.canvas.drawCircle(0f, 0f, r, s.stroke(INK, 3f))
            s.canvas.drawRoundRect(RectF(-r * 0.7f, -r * 0.3f, -r * 0.05f, r * 0.12f), r * 0.1f, r * 0.1f, s.fill(DARK))
            s.canvas.drawRoundRect(RectF(r * 0.05f, -r * 0.3f, r * 0.7f, r * 0.12f), r * 0.1f, r * 0.1f, s.fill(DARK))
            s.canvas.drawLine(-r * 0.05f, -r * 0.2f, r * 0.05f, -r * 0.2f, s.stroke(DARK, 3f))
            smile(s, r * 0.28f, r * 0.3f)
        }
    }

    private fun starFriend(s: Scene, x: Float, y: Float, r: Float, rot: Float) {
        at(s, x, y, rot) {
            val star = Path()
            for (k in 0 until 10) {
                val rr = if (k % 2 == 0) r else r * 0.5f
                val a = -PI.toFloat() / 2f + k * PI.toFloat() / 5f
                if (k == 0) star.moveTo(cos(a) * rr, sin(a) * rr) else star.lineTo(cos(a) * rr, sin(a) * rr)
            }
            star.close()
            s.canvas.drawPath(star, s.fill(Color.rgb(255, 224, 90)))
            s.canvas.drawPath(star, s.stroke(INK, 3.2f))
            eyes(s, r * 0.2f, -r * 0.05f, r * 0.09f)
            smile(s, r * 0.1f, r * 0.14f)
            s.canvas.drawCircle(-r * 0.38f, r * 0.12f, r * 0.07f, s.fill(Color.rgb(255, 140, 150), 200))
            s.canvas.drawCircle(r * 0.38f, r * 0.12f, r * 0.07f, s.fill(Color.rgb(255, 140, 150), 200))
        }
    }

    private fun helmet(s: Scene, r: Float) {
        s.canvas.drawCircle(0f, 0f, r * 1.12f, s.fill(Color.WHITE, 40))
        s.canvas.drawCircle(0f, 0f, r * 1.12f, s.stroke(INK, 3.2f))
        s.canvas.drawArc(RectF(-r * 0.9f, -r * 0.9f, r * 0.9f, r * 0.9f), 200f, 50f, false, s.stroke(Color.WHITE, 3f, 200))
    }

    private fun spaceCat(s: Scene, x: Float, y: Float, r: Float, rot: Float, pal: IntArray) {
        val fur = pal[s.i(0, pal.size)]
        at(s, x, y, rot) {
            for (side in intArrayOf(-1, 1)) {
                val ear = Path().apply { moveTo(side * r * 0.25f, -r * 0.55f); lineTo(side * r * 0.62f, -r * 0.98f); lineTo(side * r * 0.72f, -r * 0.3f); close() }
                s.canvas.drawPath(ear, s.fill(fur)); s.canvas.drawPath(ear, s.stroke(INK, 3f))
            }
            s.canvas.drawOval(RectF(-r * 0.8f, -r * 0.7f, r * 0.8f, r * 0.62f), s.fill(fur))
            s.canvas.drawOval(RectF(-r * 0.8f, -r * 0.7f, r * 0.8f, r * 0.62f), s.stroke(INK, 3f))
            eyes(s, r * 0.32f, -r * 0.12f, r * 0.11f)
            s.canvas.drawCircle(0f, r * 0.08f, r * 0.06f, s.fill(Color.rgb(255, 140, 160)))
            for (side in intArrayOf(-1, 1)) for (k in -1..1) s.canvas.drawLine(side * r * 0.5f, r * 0.12f + k * r * 0.08f, side * r * 1.0f, r * 0.05f + k * r * 0.2f, s.stroke(INK, 2f, 200))
            helmet(s, r)
        }
    }

    private fun spaceDog(s: Scene, x: Float, y: Float, r: Float, rot: Float, pal: IntArray) {
        val fur = pal[s.i(0, pal.size)]
        at(s, x, y, rot) {
            for (side in intArrayOf(-1, 1)) {
                s.canvas.drawOval(RectF(side * r * 0.62f - r * 0.2f, -r * 0.6f, side * r * 0.62f + r * 0.2f, r * 0.3f), s.fill(darken(fur, 0.3f)))
                s.canvas.drawOval(RectF(side * r * 0.62f - r * 0.2f, -r * 0.6f, side * r * 0.62f + r * 0.2f, r * 0.3f), s.stroke(INK, 3f))
            }
            s.canvas.drawOval(RectF(-r * 0.65f, -r * 0.65f, r * 0.65f, r * 0.62f), s.fill(fur))
            s.canvas.drawOval(RectF(-r * 0.65f, -r * 0.65f, r * 0.65f, r * 0.62f), s.stroke(INK, 3f))
            s.canvas.drawOval(RectF(-r * 0.28f, r * 0.0f, r * 0.28f, r * 0.4f), s.fill(Color.rgb(255, 240, 225)))
            eyes(s, r * 0.28f, -r * 0.2f, r * 0.1f)
            s.canvas.drawOval(RectF(-r * 0.09f, r * 0.02f, r * 0.09f, r * 0.14f), s.fill(DARK))
            s.canvas.drawOval(RectF(-r * 0.07f, r * 0.26f, r * 0.07f, r * 0.5f), s.fill(Color.rgb(255, 120, 150)))
            helmet(s, r * 1.05f)
        }
    }

    private fun squid(s: Scene, x: Float, y: Float, r: Float, rot: Float, pal: IntArray) {
        val body = pal[s.i(0, pal.size)]
        at(s, x, y, rot) {
            for (k in -2..2) {
                val p = Path().apply {
                    moveTo(k * r * 0.3f, r * 0.2f)
                    cubicTo(k * r * 0.3f + r * 0.2f, r * 0.7f, k * r * 0.3f - r * 0.25f, r * 0.9f, k * r * 0.3f, r * 1.4f)
                }
                s.canvas.drawPath(p, s.stroke(INK, r * 0.22f + 6f)); s.canvas.drawPath(p, s.stroke(body, r * 0.22f))
            }
            val head = Path().apply { moveTo(-r * 0.8f, r * 0.2f); cubicTo(-r * 0.8f, -r * 1.2f, r * 0.8f, -r * 1.2f, r * 0.8f, r * 0.2f); close() }
            s.canvas.drawPath(head, s.fill(body)); s.canvas.drawPath(head, s.stroke(INK, 3f))
            eyes(s, r * 0.3f, -r * 0.12f, r * 0.13f)
            smile(s, r * 0.05f, r * 0.14f)
            repeat(3) { s.canvas.drawCircle(s.f(-r * 0.5f, r * 0.5f), s.f(-r * 0.7f, -r * 0.3f), r * 0.06f, s.fill(Color.WHITE, 150)) }
        }
    }

    private fun planetFace(s: Scene, x: Float, y: Float, r: Float, pal: IntArray) {
        val base = pal[s.i(0, pal.size)]
        s.canvas.drawCircle(x, y, r, s.fill(base))
        s.canvas.drawCircle(x, y, r, s.stroke(INK, 3f))
        s.canvas.drawArc(RectF(x - r * 1.6f, y - r * 0.4f, x + r * 1.6f, y + r * 0.4f), 0f, 180f, false, s.stroke(INK, 3f))
        at(s, x, y, 0f) { eyes(s, r * 0.3f, -r * 0.1f, r * 0.11f); smile(s, r * 0.12f, r * 0.22f) }
        s.canvas.drawArc(RectF(x - r * 1.6f, y - r * 0.4f, x + r * 1.6f, y + r * 0.4f), 180f, 180f, false, s.stroke(INK, 3f))
    }

    private fun satellite(s: Scene, x: Float, y: Float, size: Float, rot: Float) {
        s.unit(x, y, size, rot) {
            val p = Pen(s, INK, 3f / size, intArrayOf(Color.BLACK))
            for (sgn in floatArrayOf(-1f, 1f)) {
                p.line(sgn * 0.2f, 0f, sgn * 0.35f, 0f)
                p.rrect(sgn * 0.35f, -0.28f, sgn * 1.05f, 0.28f, 0.02f, 0)
                p.line(sgn * 0.7f, -0.28f, sgn * 0.7f, 0.28f)
                p.line(sgn * 0.35f, 0f, sgn * 1.05f, 0f)
            }
            p.rrect(-0.2f, -0.35f, 0.2f, 0.35f, 0.05f, 0)
            p.arc(-0.25f, -0.85f, 0.25f, -0.35f, 0f, 180f)
            p.line(0f, -0.6f, 0f, -0.82f)
            p.dot(0f, -0.85f, 0.06f)
        }
    }

    private fun comet(s: Scene, x: Float, y: Float, len: Float, color: Int) {
        val a = s.f(0f, TAU)
        val dx = cos(a)
        val dy = sin(a)
        val tail = Path()
        tail.moveTo(x - dy * 9f, y + dx * 9f)
        tail.lineTo(x - dx * len, y - dy * len)
        tail.lineTo(x + dy * 9f, y - dx * 9f)
        tail.close()
        s.canvas.drawPath(tail, s.fill(color, 200))
        s.canvas.drawLine(x, y, x - dx * len * 0.8f, y - dy * len * 0.8f, s.stroke(Color.WHITE, 2f, 220))
        s.canvas.drawCircle(x, y, 10f, s.fill(color))
        s.canvas.drawCircle(x, y, 10f, s.stroke(INK, 2.4f))
    }

    private fun starburst(s: Scene, x: Float, y: Float, r: Float, pal: IntArray) {
        s.unit(x, y, r, s.f(0f, 30f)) {
            s.canvas.drawPath(Doodles.starPath(12, 1f, 0.55f), s.fill(pal[0]))
            s.canvas.drawCircle(0f, 0f, 0.28f, s.fill(pal[pal.size - 1]))
        }
        val p = s.stroke(pal[0], 2f, 200)
        for (k in 0 until 6) {
            val a = k * TAU / 6f + 0.3f
            s.canvas.drawLine(x + cos(a) * r * 1.25f, y + sin(a) * r * 1.25f, x + cos(a) * r * 1.6f, y + sin(a) * r * 1.6f, p)
        }
    }

    private fun dotCluster(s: Scene, x: Float, y: Float, pal: IntArray) {
        val tilt = s.f(0f, PI.toFloat())
        val c = pal[s.i(0, pal.size)]
        val c2 = pal[s.i(0, pal.size)]
        for (row in -2..2) for (col in -5..5) {
            if (s.chance(0.25f)) continue
            val lx = col * 11f
            val ly = row * 11f + if (col % 2 == 0) 0f else 5.5f
            if ((lx / 60f) * (lx / 60f) + (ly / 24f) * (ly / 24f) > 1f) continue
            val px = x + lx * cos(tilt) - ly * sin(tilt)
            val py = y + lx * sin(tilt) + ly * cos(tilt)
            s.dot(px, py, 4f, if (s.chance(0.7f)) c else c2)
        }
    }

    /** A pet astronaut: 0 cat, 1 dog, 2 bunny. */
    private fun astronaut(s: Scene, x: Float, y: Float, size: Float, rot: Float, kind: Int, pal: IntArray) {
        val fur = when (kind) {
            0 -> Color.rgb(142, 142, 150)
            1 -> Color.rgb(245, 194, 122)
            else -> Color.rgb(242, 242, 242)
        }
        val ear = when (kind) {
            0 -> Color.rgb(110, 110, 118)
            1 -> Color.rgb(183, 121, 79)
            else -> Color.rgb(244, 160, 170)
        }
        s.unit(x, y, size, rot) {
            val p = Pen(s, INK, 3f / size, intArrayOf(fur, ear, pal[0], pal[pal.size - 1], Color.BLACK))
            // Jetpack and flame.
            val flame = Path()
            flame.moveTo(0.55f, 0.15f)
            flame.quadTo(1.35f, 0.05f, 1.15f, -0.25f)
            flame.quadTo(0.95f, -0.05f, 0.55f, -0.15f)
            flame.close()
            p.path(flame, 2)
            p.rrect(0.25f, -0.3f, 0.62f, 0.25f, 0.08f, 3)
            // Body and legs.
            for (lx in floatArrayOf(-0.45f, -0.2f, 0.15f, 0.4f)) p.rrect(lx, 0.45f, lx + 0.18f, 0.85f, 0.09f, 0)
            p.oval(-0.65f, -0.05f, 0.6f, 0.7f, 0)
            if (kind == 2) {
                p.oval(-0.38f, -1.45f, -0.12f, -0.65f, 0)
                p.oval(0.12f, -1.45f, 0.38f, -0.65f, 0)
            }
            // Helmet glass, face, then the helmet rim.
            p.circle(0f, -0.35f, 0.62f, 4)
            if (kind == 0) {
                p.poly(-0.4f, -0.4f, -0.35f, -0.8f, -0.1f, -0.6f, fill = 0)
                p.poly(0.4f, -0.4f, 0.35f, -0.8f, 0.1f, -0.6f, fill = 0)
            }
            p.oval(-0.42f, -0.7f, 0.42f, 0.0f, 0)
            if (kind == 1) {
                p.oval(-0.52f, -0.62f, -0.25f, -0.15f, 1)
                p.oval(0.25f, -0.62f, 0.52f, -0.15f, 1)
                p.oval(-0.18f, -0.32f, 0.18f, -0.08f, 0)
            }
            p.darkDot(-0.17f, -0.4f, 0.06f)
            p.darkDot(0.17f, -0.4f, 0.06f)
            p.oval(-0.06f, -0.3f, 0.06f, -0.22f, 1)
            if (kind == 0) {
                p.line(-0.15f, -0.25f, -0.45f, -0.3f)
                p.line(0.15f, -0.25f, 0.45f, -0.3f)
            }
            p.arc(-0.6f, -0.97f, 0.6f, 0.27f, 200f, 60f)
            p.rrect(-0.55f, 0.12f, 0.55f, 0.32f, 0.1f)
        }
    }
}
