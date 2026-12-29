package com.nikopick.zamoled.gen

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Christmas wallpapers, part B: seven pitch-black festive pictures ported from the art director's drafts.
 * Everything is drawn from Scene.rnd, so a seed gives the same picture at any size. The drafts were 360 wide;
 * X scales the canvas so the code below still reads in draft units (x 0..360, y in a 780-high draft frame).
 * The top fifth and bottom tenth stay (nearly) empty for the launcher clock and dock.
 */

/** Seven Christmas styles, registered by the Christmas category. */
val christmasStylesB: List<Style> = listOf(
    ChristmasFallingGold, ChristmasBaubles, ChristmasSnowGlobe, ChristmasRibbon,
    ChristmasAuroraRidge, ChristmasBokeh, ChristmasMoonForest,
)


private abstract class XStyle(id: String, name: String) : Style(id, name, Category.CHRISTMAS) {
    override val minBlack: Float get() = 0f
    override val bloom: Float get() = 0.8f

    /** The arrangements this picture really draws differently. Only these are offered, so every chip changes it. */
    abstract val offers: List<DoodleLayout>
    override val arrangements: List<DoodleLayout>? get() = offers

    /** Scenes with one fixed composition offer it mirrored instead of a drift. */
    open val mirrors: Boolean get() = false
    override fun arrangementLabel(layout: DoodleLayout): String = when {
        mirrors && layout == DoodleLayout.SCATTER -> "Classic"
        mirrors && layout == DoodleLayout.DIAGONAL -> "Mirror"
        layout == DoodleLayout.DIAGONAL -> "Drift"
        layout == DoodleLayout.RINGS -> "Ring"
        else -> layout.label
    }

    // Auto picks exactly as it did before these styles had their own lists, so saved favourites keep their look.
    override fun resolveLayout(layoutId: String, seed: Long): DoodleLayout {
        val l = DoodleLayout.byId(layoutId)
        if (l != DoodleLayout.AUTO && l in offers) return l
        val old = DoodleLayout.CHRISTMAS.filter { it != DoodleLayout.AUTO }
        return old[(seed xor 0x9E3779B9L).toULong().mod(old.size.toUInt()).toInt()]
    }
}

private val MIRRORED = listOf(DoodleLayout.AUTO, DoodleLayout.SCATTER, DoodleLayout.DIAGONAL)

private val GOLD0 = 0xFFFFD34D.toInt()
private val TEAL0 = 0xFF3DF5D0.toInt()
private val RED0 = 0xFFFF6B6B.toInt()
private val GREEN0 = 0xFF4ADE80.toInt()
private val ICE0 = 0xFFBFE8FF.toInt()
private const val WHITE = Color.WHITE
private const val BLACK = Color.BLACK

private fun xmix(a: Int, b: Int, t: Float): Int = ColorUtils.blendARGB(a, b, t.coerceIn(0f, 1f))
private fun xal(c: Int, a: Float): Int = withAlpha(c, (a * 255f).toInt())

/** Drawing helpers in draft units. Every y argument below is already a real coordinate; wrap draft y values in [y]. */
private class X(val s: Scene) {
    val cv: Canvas = s.canvas
    val sc = s.w / 360f
    val H = s.h / sc
    val variant = when (s.layout) {
        DoodleLayout.DIAGONAL -> 1
        DoodleLayout.WAVE -> 2
        DoodleLayout.RINGS, DoodleLayout.SPIRAL -> 3
        else -> 0
    }

    fun y(d: Float) = d * H / 780f

    /** The palette colour nearest in hue to a drafted colour, so Gold, Ice, Holly, Teal and Mixed each recolour the picture. */
    private fun role(hue: Float, drafted: Int, reach: Float = 360f): Int {
        var best = -1
        var bd = 999f
        val hsv = FloatArray(3)
        for ((i, c) in s.palette.colors.withIndex()) {
            Color.colorToHSV(c, hsv)
            if (hsv[1] < 0.12f) continue
            val d = abs(hsv[0] - hue).let { if (it > 180f) 360f - it else it }
            if (d < bd) { bd = d; best = i }
        }
        return if (best < 0 || bd > reach) drafted else s.palette.colors[best]
    }

    val gold = role(45f, GOLD0)
    val teal = role(168f, TEAL0)
    val red = role(355f, RED0)
    val green = role(140f, GREEN0)
    val ice = role(200f, ICE0, 70f)

    fun begin() { cv.save(); cv.scale(sc, sc) }

    /** Mirror the composition left to right when Mirror was picked in the Arrangement row. Call right after [begin]. */
    fun mirror() {
        if (s.layoutPicked && s.layout == DoodleLayout.DIAGONAL) { cv.translate(360f, 0f); cv.scale(-1f, 1f) }
    }
    fun end() { cv.restore() }

    fun fill(c: Int, a: Float = 1f, blur: Float = 0f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = xal(c, a)
        if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }

    fun line(c: Int, w: Float, a: Float = 1f, blur: Float = 0f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = xal(c, a); style = Paint.Style.STROKE; strokeWidth = w
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }

    /** Radial gradient paint; stops are (position, argb). */
    fun rad(cx: Float, cy: Float, r: Float, vararg st: Pair<Float, Int>, blur: Float = 0f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(cx, cy, max(r, 0.01f), IntArray(st.size) { st[it].second }, FloatArray(st.size) { st[it].first }, Shader.TileMode.CLAMP)
        if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }

    fun vert(y0: Float, y1: Float, vararg st: Pair<Float, Int>): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, y0, 0f, y1, IntArray(st.size) { st[it].second }, FloatArray(st.size) { st[it].first }, Shader.TileMode.CLAMP)
    }

    fun disc(cx: Float, cy: Float, r: Float, c: Int, a: Float = 1f, blur: Float = 0f) = cv.drawCircle(cx, cy, r, fill(c, a, blur))

    /** A soft round glow: opaque-ish centre fading to nothing at the edge. */
    fun soft(cx: Float, cy: Float, r: Float, c: Int, a: Float) =
        cv.drawCircle(cx, cy, r, rad(cx, cy, r, 0f to xal(c, a), 0.5f to xal(c, a * 0.55f), 1f to xal(c, 0f)))

    fun sparkle(px: Float, py: Float, r: Float, c: Int = WHITE, glow: Int = 0, op: Float = 1f, squash: Float = 0.14f) {
        val k = r * squash
        val p = Path().apply {
            moveTo(px, py - r); quadTo(px + k, py - k, px + r, py)
            quadTo(px + k, py + k, px, py + r); quadTo(px - k, py + k, px - r, py)
            quadTo(px - k, py - k, px, py - r); close()
        }
        if (glow != 0) soft(px, py, r * 1.1f, glow, 0.6f * op)
        cv.drawPath(p, fill(c, op))
        cv.drawCircle(px, py, max(0.6f, r * 0.1f), fill(WHITE, op))
    }

    fun specks(n: Int, y0: Float, y1: Float, amax: Float, cols: List<Int>, rmax: Float = 1f) {
        repeat(s.count(n)) {
            val px = s.f(4f, 356f); val py = s.f(y0, y1); val r = s.f(0.3f, rmax)
            val c = cols[s.rnd.nextInt(cols.size)]; val a = s.f(0.12f, amax)
            cv.drawCircle(px, py, r, fill(c, a))
        }
    }

    /** Falling snow: crisp dots, or soft blurred discs when [soft]. */
    fun snow(n: Int, y0: Float, y1: Float, rmin: Float, rmax: Float, aLo: Float, aHi: Float, soft: Boolean = false, cols: List<Int> = listOf(WHITE, ice)) {
        repeat(s.count(n)) {
            val px = s.f(-4f, 364f); val py = s.f(y0, y1); val r = s.f(rmin, rmax)
            val c = cols[s.rnd.nextInt(cols.size)]; val a = s.f(aLo, aHi)
            if (soft) soft(px, py, r, c, a) else cv.drawCircle(px, py, r, fill(c, a))
        }
    }

    /** A pine as a filled silhouette: gradient body from [top] to [bottom], rim light down the left edge. */
    fun pine(px: Float, yb: Float, h: Float, w: Float, top: Int, bottom: Int, rim: Int, rimA: Float, tiers: Int = 7, rimW: Float = 0.8f) {
        val l = ArrayList<FloatArray>()
        l.add(floatArrayOf(px, yb - h))
        for (i in 0 until tiers) {
            val yB = yb - h + h * (i + 1) / tiers
            val wi = w * (i + 1.2f) / (tiers + 0.2f) * s.f(0.9f, 1.1f)
            l.add(floatArrayOf(px - wi, yB + h * 0.02f))
            l.add(floatArrayOf(px - wi * 0.45f, yB - h / tiers * 0.18f))
        }
        l.add(floatArrayOf(px - w * 0.06f, yb))
        val body = Path()
        body.moveTo(l[0][0], l[0][1])
        for (i in 1 until l.size) body.lineTo(l[i][0], l[i][1])
        for (i in l.size - 1 downTo 0) body.lineTo(2 * px - l[i][0], l[i][1])
        body.close()
        cv.drawPath(body, vert(yb - h, yb, 0f to top, 0.5f to xmix(top, bottom, 0.82f), 1f to bottom))
        if (rimA > 0f) {
            // moonlight from the left: the left half of the tree catches a soft tint that fades toward the ground
            val e = Path(); e.moveTo(l[0][0], l[0][1])
            for (i in 1 until l.size) e.lineTo(l[i][0], l[i][1])
            e.lineTo(px, yb); e.close()
            cv.drawPath(e, vert(yb - h, yb, 0f to xal(rim, rimA * 0.55f), 0.6f to xal(rim, rimA * 0.18f), 1f to xal(rim, 0f)))
        }
    }
}

// ---------------------------------------------------------------- Falling Gold

private object ChristmasFallingGold : XStyle("christmas-falling-gold", "Falling Gold") {
    override val offers: List<DoodleLayout> get() = listOf(DoodleLayout.AUTO, DoodleLayout.SCATTER, DoodleLayout.DIAGONAL, DoodleLayout.WAVE, DoodleLayout.RINGS, DoodleLayout.SPIRAL)
    override val autoPalettes: List<String>? = listOf("gold", "gold", "xmas", "ice")
    override fun draw(s: Scene) {
        val x = X(s)
        x.begin()
        val cv = x.cv
        val gold = x.gold
        val lite = xmix(gold, WHITE, 0.55f)
        val dark = xmix(gold, BLACK, 0.35f)
        val y0 = x.y(236f)
        val y1 = x.y(668f)
        x.specks(40, 6f, x.H - 6f, 0.45f, listOf(gold, WHITE, WHITE))

        // glitter along a curve; the arrangement picks the curve
        fun curveX(t: Float): Float = when (x.variant) {
            1 -> 60f + 240f * t + 40f * sin(t * 6f)
            2 -> 180f + 95f * sin(t * 6.3f)
            3 -> 180f + 130f * sin(t * PI.toFloat()) * (if (s.layout == DoodleLayout.SPIRAL) -1f else 1f)
            else -> 300f - 240f * t + 40f * sin(t * 6f)
        }
        class P(val x: Float, val y: Float, val z: Float)
        val pts = ArrayList<P>()
        repeat(s.count(200)) {
            val t = s.f()
            val px = (curveX(t) + s.gauss() * 120f).coerceIn(-6f, 366f)
            val py = (y0 + t * (y1 - y0) + s.gauss() * x.y(75f)).coerceIn(y0 - x.y(10f), y1)
            pts.add(P(px, py, s.f()))
        }
        val far = pts.filter { it.z < 0.55f }
        val mid = pts.filter { it.z in 0.55f..0.9f }
        val near = pts.filter { it.z > 0.9f }

        fun glit(px: Float, py: Float, sz: Float, rot: Float, a: Float, blur: Float) {
            cv.save(); cv.translate(px, py); cv.rotate(rot)
            val full = Path().apply { moveTo(0f, -sz * 1.25f); lineTo(sz * 0.8f, 0f); lineTo(0f, sz * 1.25f); lineTo(-sz * 0.8f, 0f); close() }
            val lit = Path().apply { moveTo(0f, -sz * 1.25f); lineTo(-sz * 0.8f, 0f); lineTo(0f, sz * 1.25f); lineTo(sz * 0.1f, 0f); close() }
            cv.drawPath(full, x.fill(dark, a, blur))
            cv.drawPath(lit, x.fill(lite, a * 0.95f, blur))
            cv.restore()
        }
        for (p in far) glit(p.x, p.y, s.f(1.8f, 3f), s.f(0f, 180f), s.f(0.3f, 0.7f) * 0.7f, 1.6f)
        for (p in mid) glit(p.x, p.y, s.f(1.4f, 3.6f), s.f(0f, 180f), s.f(0.6f, 1f), 0f)
        val nSpark = s.count(16)
        for (p in mid.take(nSpark)) x.sparkle(p.x.coerceIn(10f, 350f), p.y, s.f(4f, 8f), lite, gold, 0.95f)
        val nDisc = s.count(10)
        for (p in near.take(nDisc)) {
            val r = s.f(8f, 17f)
            cv.drawCircle(p.x, p.y, r, x.rad(p.x, p.y, r, 0f to xal(gold, 0.30f), 0.7f to xal(gold, 0.5f), 0.92f to xal(lite, 0.85f), 1f to xal(gold, 0f), blur = 1.6f))
        }
        for (p in near.drop(nDisc).take(s.count(4))) x.sparkle(p.x.coerceIn(14f, 346f), p.y, 12f, WHITE, gold, 1f)
        repeat(s.count(10)) {
            x.disc(s.f(10f, 350f), s.f(y0, y1), s.f(0.8f, 1.6f), if (s.chance(0.5f)) x.teal else x.ice, 0.7f)
        }
        x.end()
    }
}

// ---------------------------------------------------------------- Glass Baubles

private object ChristmasBaubles : XStyle("christmas-glass-baubles", "Glass Baubles") {
    override val offers: List<DoodleLayout> get() = listOf(DoodleLayout.AUTO, DoodleLayout.SCATTER, DoodleLayout.DIAGONAL, DoodleLayout.WAVE)
    override val autoPalettes: List<String>? = listOf("xmas", "xmas", "ice", "gold", "holly")
    override val bloom: Float get() = 0.55f
    private fun bauble(x: X, px: Float, py: Float, r: Float, base: Int, stringFrom: Float) {
        val cv = x.cv
        val light = xmix(base, WHITE, 0.5f)
        val deep = xmix(base, BLACK, 0.8f)
        val rim = xmix(base, WHITE, 0.7f)
        val cap = x.gold
        if (stringFrom >= 0f) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 0.9f
                shader = LinearGradient(0f, stringFrom, 0f, py - r - 9f, xal(0xFF9AA0B0.toInt(), 0f), xal(0xFF9AA0B0.toInt(), 0.7f), Shader.TileMode.CLAMP)
            }
            cv.drawLine(px, stringFrom, px, py - r - 9f, p)
        }
        x.disc(px, py, r * 1.0f, base, 0.12f, 7f)
        cv.drawCircle(px, py, r, x.rad(px - r * 0.14f, py - r * 0.2f, r * 1.12f,
            0f to WHITE, 0.1f to light, 0.5f to base, 0.86f to deep, 1f to BLACK))
        // rim light, lower right, and the bounce light inside
        val rr = r - 1.4f
        cv.drawArc(RectF(px - rr, py - rr, px + rr, py + rr), -5f, 105f, false, x.line(rim, 2.2f, 0.85f, 0.6f))
        cv.drawOval(RectF(px + r * 0.25f - r * 0.45f, py + r * 0.62f - r * 0.17f, px + r * 0.25f + r * 0.45f, py + r * 0.62f + r * 0.17f), x.fill(rim, 0.5f, 2f))
        // softbox reflection and specular dot
        cv.save(); cv.rotate(-28f, px - r * 0.45f, py - r * 0.4f)
        cv.drawRoundRect(RectF(px - r * 0.62f, py - r * 0.52f, px - r * 0.22f, py - r * 0.24f), r * 0.07f, r * 0.07f, x.fill(WHITE, 0.9f))
        cv.restore()
        cv.drawCircle(px + r * 0.3f, py - r * 0.5f, max(0.7f, r * 0.06f), x.fill(WHITE))
        // gold cap and loop
        val capRect = RectF(px - r * 0.22f, py - r - r * 0.17f, px + r * 0.22f, py - r + r * 0.03f)
        cv.drawRoundRect(capRect, 2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(capRect.left, 0f, capRect.right, 0f, intArrayOf(xmix(cap, WHITE, 0.6f), cap, xmix(cap, BLACK, 0.6f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        })
        cv.drawCircle(px, py - r - r * 0.24f, r * 0.1f, x.line(cap, 1.6f))
    }

    override fun draw(s: Scene) {
        val x = X(s)
        x.begin()
        val cv = x.cv
        x.specks(60, 6f, x.H - 6f, 0.55f, listOf(WHITE, x.ice, WHITE, x.teal))
        // far, blurred baubles for depth
        val farCols = listOf(xmix(x.red, BLACK, 0.4f), xmix(x.green, BLACK, 0.3f), xmix(x.gold, BLACK, 0.5f))
        val far = listOf(floatArrayOf(40f, 420f, 22f), floatArrayOf(330f, 470f, 26f), floatArrayOf(320f, 650f, 20f))
        for ((i, f) in far.withIndex()) {
            val px = f[0] + s.f(-8f, 8f); val py = x.y(f[1] + s.f(-14f, 14f)); val r = f[2]
            cv.drawCircle(px, py, r, x.rad(px - r * 0.14f, py - r * 0.2f, r * 1.15f, 0f to xal(WHITE, 0.7f), 0.2f to farCols[i], 0.9f to BLACK, blur = 2f).apply { alpha = 190 })
            cv.drawLine(px, 0f, px, py - r - 6f, x.line(0xFF6A7080.toInt(), 0.7f, 0.3f))
        }
        val big = listOf(
            floatArrayOf(98f, 520f, 50f, 0f), floatArrayOf(245f, 410f, 42f, 1f),
            floatArrayOf(215f, 575f, 33f, 2f), floatArrayOf(305f, 300f, 22f, 3f),
        )
        val bases = listOf(xmix(x.red, 0xFFC21F36.toInt(), 0.35f), xmix(x.teal, 0xFF0C9A87.toInt(), 0.45f), xmix(x.gold, 0xFFC48A10.toInt(), 0.45f), xmix(x.green, 0xFF0F8A50.toInt(), 0.4f))
        // the arrangement nudges the hang; big ones are drawn largest-first so smaller ones sit in front
        val shift = if (x.variant == 1) 1f else if (x.variant == 2) -1f else 0f
        for (f in big) {
            val px = (f[0] + s.f(-12f, 12f) + shift * 10f).coerceIn(f[2] + 6f, 354f - f[2])
            val py = x.y(f[1] + s.f(-18f, 18f))
            bauble(x, px, py, f[2], bases[f[3].toInt()], x.y(230f))
        }
        // extra small ones as Detail rises
        val slots = listOf(floatArrayOf(48f, 330f, 15f), floatArrayOf(160f, 665f, 13f), floatArrayOf(338f, 395f, 13f))
        for ((i, f) in slots.withIndex().take(s.count(1) - 1 + if (s.density > 1.2f) 1 else 0).map { it.index to it.value }) {
            bauble(x, f[0] + s.f(-6f, 6f), x.y(f[1] + s.f(-10f, 10f)), f[2], bases[(i + 1) % 4], x.y(260f))
        }
        for (f in listOf(floatArrayOf(150f, 380f, 6f), floatArrayOf(60f, 440f, 4f), floatArrayOf(300f, 560f, 5f), floatArrayOf(140f, 660f, 4f), floatArrayOf(260f, 255f, 4f)))
            x.sparkle(f[0] + s.f(-10f, 10f), x.y(f[1]) + s.f(-14f, 14f), f[2], WHITE, x.ice, 0.85f)
        x.snow(16, x.y(240f), x.y(680f), 0.8f, 1.8f, 0.4f, 0.9f)
        x.end()
    }
}

// ---------------------------------------------------------------- Snow Globe Night

private object ChristmasSnowGlobe : XStyle("christmas-snow-globe", "Snow Globe Night") {
    override val offers: List<DoodleLayout> get() = MIRRORED
    override val mirrors: Boolean get() = true
    override val autoPalettes: List<String>? = listOf("xmas", "gold", "ice", "holly")
    override val bloom: Float get() = 0.6f
    override fun draw(s: Scene) {
        val x = X(s)
        x.begin()
        x.mirror()
        val cv = x.cv
        val cx = 180f
        val cy = x.y(445f)
        val r = 108f
        val teal = x.teal
        val gold = x.gold
        val green = x.green
        x.specks(70, 6f, x.H - 6f, 0.55f, listOf(WHITE, x.ice, WHITE, teal))
        cv.save(); cv.translate(cx, cy); cv.scale(0.78f, 0.78f); cv.translate(-cx, -cy)
        // glass rim glow, faint tint near the edge
        cv.drawCircle(cx, cy, r, x.line(teal, 8f, 0.3f, 7f))
        cv.drawCircle(cx, cy, r, x.rad(cx, cy, r, 0f to xal(0xFF0B3A55.toInt(), 0f), 0.85f to xal(xmix(teal, BLACK, 0.4f), 0f), 0.97f to xal(xmix(teal, WHITE, 0.2f), 0.28f), 1f to xal(xmix(teal, WHITE, 0.2f), 0.5f)))
        cv.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.4f
            shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, intArrayOf(WHITE, xal(teal, 0.8f), xal(xmix(teal, BLACK, 0.5f), 0.5f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        })
        // warm light behind the tree
        cv.drawOval(RectF(cx - 60f, cy + 20f - 75f, cx + 60f, cy + 20f + 75f), x.rad(cx, cy + 20f, 70f, 0f to xal(gold, 0.55f), 1f to xal(gold, 0f)))
        // inside the dome
        cv.save()
        val dome = Path().apply { addCircle(cx, cy, r - 1.5f, Path.Direction.CW) }
        cv.clipPath(dome)
        val mound = Path().apply {
            moveTo(cx - r - 4f, cy + 78f); quadTo(cx, cy + 40f, cx + r + 4f, cy + 78f)
            lineTo(cx + r + 4f, cy + r + 10f); lineTo(cx - r - 4f, cy + r + 10f); close()
        }
        cv.drawPath(mound, x.vert(cy + 50f, cy + r, 0f to WHITE, 0.5f to xmix(x.ice, WHITE, 0.3f), 1f to xmix(x.ice, BLACK, 0.5f)))
        // the tree: four filled tiers with a lit left half, fairy lights and a star
        val ty = cy + 64f
        val tiers = listOf(floatArrayOf(22f, 30f), floatArrayOf(32f, 36f), floatArrayOf(42f, 40f), floatArrayOf(52f, 44f))
        val treeTop = ty - 124f
        val dk = xmix(green, BLACK, 0.55f)
        cv.drawRect(cx - 4f, ty - 4f, cx + 4f, ty + 8f, x.fill(xmix(gold, BLACK, 0.65f)))
        for ((i, t) in tiers.withIndex()) {
            val top = treeTop + i * 28f
            val tri = Path().apply { moveTo(cx, top); lineTo(cx - t[0], top + t[1]); lineTo(cx + t[0], top + t[1]); close() }
            cv.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(cx - t[0], 0f, cx + t[0], 0f, intArrayOf(xmix(green, WHITE, 0.35f), green, dk), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            })
            cv.drawLine(cx - t[0], top + t[1], cx + t[0] * 0.2f, top + t[1] - 3f, x.line(0xFFE8FFF0.toInt(), 0.9f, 0.7f))
        }
        val lampCols = listOf(x.red, gold, teal, WHITE)
        repeat(s.count(10)) {
            val k = s.i(0, tiers.size)
            val top = treeTop + k * 28f
            val t = s.f(0.25f, 0.95f)
            val px = cx + (s.f(-1f, 1f)) * tiers[k][0] * t
            val py = top + tiers[k][1] * t
            val c = lampCols[s.rnd.nextInt(lampCols.size)]
            x.disc(px, py, 3.4f, c, 0.35f, 2.5f)
            x.disc(px, py, 1.7f, c)
        }
        x.sparkle(cx, treeTop - 6f, 12f, xmix(gold, WHITE, 0.6f), gold, 1f)
        // snow inside
        repeat(s.count(75)) {
            val a = s.f(0f, TAU); val d = sqrt(s.f()) * (r - 8f)
            val px = cx + d * cos(a); val py = cy + d * sin(a) * 0.98f
            val rr = s.f(0.6f, 2f); val aa = s.f(0.4f, 1f)
            if (py < cy + 80f) x.disc(px, py, rr, WHITE, aa)
        }
        cv.restore()
        // glass highlights over everything
        val hl = RectF(cx - r + 12f, cy - r + 12f, cx + r - 12f, cy + r - 12f)
        cv.drawArc(hl, 200f, 55f, false, x.line(WHITE, 5f, 0.85f, 0.6f))
        val h2 = RectF(cx - r + 8f, cy - r + 8f, cx + r - 8f, cy + r - 8f)
        cv.drawArc(h2, -52f, 26f, false, x.line(WHITE, 2.4f, 0.7f))
        // gold base
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - 112f, 0f, cx + 112f, 0f, intArrayOf(xmix(gold, WHITE, 0.45f), gold, xmix(gold, BLACK, 0.65f)), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
        }
        val base = Path().apply {
            moveTo(cx - 96f, cy + 100f); quadTo(cx, cy + 124f, cx + 96f, cy + 100f)
            lineTo(cx + 112f, cy + 150f); quadTo(cx, cy + 162f, cx - 112f, cy + 150f); close()
        }
        cv.drawPath(base, bg)
        cv.drawPath(Path().apply { moveTo(cx - 96f, cy + 100f); quadTo(cx, cy + 124f, cx + 96f, cy + 100f) }, x.line(xmix(gold, WHITE, 0.8f), 1.6f, 0.9f))
        cv.drawRoundRect(RectF(cx - 118f, cy + 150f, cx + 118f, cy + 159f), 4f, 4f, x.vert(cy + 150f, cy + 159f, 0f to xmix(gold, WHITE, 0.7f), 1f to xmix(gold, BLACK, 0.35f)))
        cv.drawOval(RectF(cx - 130f, cy + 172f - 9f, cx + 130f, cy + 172f + 9f), x.fill(gold, 0.5f, 8f))
        cv.restore()
        x.snow(14, x.y(240f), x.y(680f), 0.6f, 1.6f, 0.3f, 0.8f)
        x.end()
    }
}

// ---------------------------------------------------------------- Northern Ribbon

private object ChristmasRibbon : XStyle("christmas-northern-ribbon", "Northern Ribbon") {
    override val offers: List<DoodleLayout> get() = listOf(DoodleLayout.AUTO, DoodleLayout.SCATTER, DoodleLayout.DIAGONAL)
    override val autoPalettes: List<String>? = listOf("teal", "ice", "teal", "holly")
    override val bloom: Float get() = 0.45f
    private fun ribbon(x: X, ph: Float, yOff: Float, thick: Float, alpha: Float, c1: Int, c2: Int, c3: Int, mirror: Boolean) {
        val cv = x.cv
        val n = 90
        val top = ArrayList<FloatArray>(); val bot = ArrayList<FloatArray>()
        for (i in 0..n) {
            val t = i / n.toFloat()
            var px = -30f + 420f * t
            val py = 585f - 330f * t + 70f * sin(t * 6.3f + ph) + 20f * sin(t * 17f + ph) + yOff
            val th = (8f + 40f * Math.pow(abs(sin(t * 5.2f + ph * 0.7f)).toDouble(), 0.8).toFloat() + 8f * sin(t * 13f)) * thick
            var qx = px + 6f * sin(t * 7f)
            if (mirror) { px = 360f - px; qx = 360f - qx }
            top.add(floatArrayOf(px, x.y(py - th * 0.5f - 4f * sin(t * 9f))))
            bot.add(floatArrayOf(qx, x.y(py + th * 0.5f)))
        }
        val shader = LinearGradient(0f, 0f, 360f, 0f,
            intArrayOf(xal(c1, 0.9f), xal(c2, 0.9f), xal(c3, 0.95f), xal(c1, 0.9f), xal(xmix(c1, WHITE, 0.85f), 0.8f)),
            floatArrayOf(0f, 0.35f, 0.62f, 0.85f, 1f), Shader.TileMode.CLAMP)
        fun poly(sh: Float): Path = Path().apply {
            for (i in 0..n) {
                val a = top[i]; val b = bot[i]
                val mx = (a[0] + b[0]) / 2f; val my = (a[1] + b[1]) / 2f
                val px = mx + (a[0] - mx) * sh; val py = my + (a[1] - my) * sh
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            for (i in n downTo 0) {
                val a = top[i]; val b = bot[i]
                val mx = (a[0] + b[0]) / 2f; val my = (a[1] + b[1]) / 2f
                lineTo(mx + (b[0] - mx) * sh, my + (b[1] - my) * sh)
            }
            close()
        }
        fun p(a: Float, blur: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader; this.alpha = (a * alpha * 255f).toInt().coerceIn(0, 255)
            if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        cv.drawPath(poly(1.05f), p(0.3f, 10f))
        for ((sh, a, bl) in listOf(Triple(0.9f, 0.5f, 4f), Triple(0.62f, 0.75f, 2f), Triple(0.34f, 0.95f, 1f), Triple(0.12f, 1f, 0.5f)))
            cv.drawPath(poly(sh), p(a, bl))
        val edge = Path().apply { for (i in 0..n) { val b = bot[i]; if (i == 0) moveTo(b[0], b[1]) else lineTo(b[0], b[1]) } }
        cv.drawPath(edge, x.line(xmix(c3, WHITE, 0.85f), 1.2f, 0.85f * alpha, 0.6f))
        // silk strands between the two edges
        val strands = x.s.count(14)
        for (j in 0 until strands) {
            val u = (j + 0.5f) / strands
            val sp = Path()
            for (i in 0..n) {
                val a = top[i]; val b = bot[i]
                val px = a[0] + (b[0] - a[0]) * u; val py = a[1] + (b[1] - a[1]) * u
                if (i == 0) sp.moveTo(px, py) else sp.lineTo(px, py)
            }
            cv.drawPath(sp, x.line(if (j % 3 == 0) WHITE else if (j % 3 == 1) c2 else c3, 0.5f, 0.35f * alpha))
        }
    }

    override fun draw(s: Scene) {
        val x = X(s)
        x.begin()
        val ph = s.f(0f, TAU)
        x.specks(50, 6f, x.H - 6f, 0.5f, listOf(WHITE, x.ice, WHITE, x.teal))
        val mirror = x.variant == 1
        ribbon(x, ph + 1.7f, -70f, 0.45f, 0.5f, x.ice, x.teal, x.green, mirror)
        ribbon(x, ph, 0f, 0.7f, 1f, x.teal, x.green, x.ice, mirror)
        x.snow(30, x.y(236f), x.y(690f), 0.5f, 1.2f, 0.3f, 0.75f)
        x.snow(22, x.y(236f), x.y(690f), 1.6f, 2.8f, 0.5f, 0.95f, soft = true)
        x.snow(6, x.y(260f), x.y(650f), 6f, 11f, 0.25f, 0.5f, soft = true)
        x.specks(18, x.y(690f), x.H - 4f, 0.3f, listOf(WHITE, x.ice), 0.7f)
        x.end()
    }
}

// ---------------------------------------------------------------- Aurora Ridge

private object ChristmasAuroraRidge : XStyle("christmas-aurora-ridge", "Aurora Ridge") {
    override val offers: List<DoodleLayout> get() = MIRRORED
    override val mirrors: Boolean get() = true
    override val autoPalettes: List<String>? = listOf("ice", "teal", "ice", "holly")
    override val bloom: Float get() = 0.4f
    override fun draw(s: Scene) {
        val x = X(s)
        x.begin()
        x.mirror()
        val cv = x.cv
        val ph1 = s.f(0f, TAU); val ph2 = s.f(0f, TAU); val ph3 = s.f(0f, TAU)
        x.specks(70, 6f, x.y(520f), 0.75f, listOf(WHITE, x.ice, WHITE, x.teal))
        repeat(3) { x.sparkle(s.f(30f, 330f), x.y(s.f(60f, 200f)), s.f(3f, 5f), x.ice, x.teal, 0.8f) }

        fun ridgeY(px: Float, y0: Float, amp: Float, ph: Float) =
            x.y(y0 + amp * sin(px / 70f + ph) + amp * 0.5f * sin(px / 29f + ph * 2f) + amp * 0.3f * sin(px / 13f + ph * 3f))

        // curtain: a row of thin vertical rays, brighter toward the lower edge, drawn three times (haze, body, fine).
        // Its lower edge sits just behind the far ridge, so the ridge cuts it cleanly.
        val cols = ArrayList<Pair<Paint, RectF>>()
        val step = 2.6f / sqrt(s.density)
        var px = -2f
        while (px < 362f) {
            val yb = ridgeY(px, 520f, 24f, ph1) + x.y(6f)
            val n = (0.5f + 0.5f * sin(px / 16f + ph3)) * (0.45f + 0.55f * sin(px / 47f + ph1).let { it * it }) * s.f(0.6f, 1f)
            val h = x.y(12f + 175f * Math.pow(n.toDouble(), 2.1).toFloat())
            val u = px / 360f
            val c = if (u < 0.36f) xmix(x.green, x.teal, u / 0.36f * 0.6f) else if (u < 0.64f) xmix(x.green, x.gold, 0.35f) else xmix(x.teal, x.ice, 0.2f)
            val tip = xmix(c, WHITE, 0.85f)
            val a = 0.3f + 0.7f * n
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, yb - h, 0f, yb, intArrayOf(xal(c, 0f), xal(c, 0.45f * a), xal(c, a), xal(tip, a)), floatArrayOf(0f, 0.45f, 0.85f, 1f), Shader.TileMode.CLAMP)
            }
            cols.add(p to RectF(px, yb - h, px + step * 0.95f, yb))
            px += step
        }
        for ((blur, a) in listOf(14f to 0.25f, 2f to 1f, 0.3f to 0.5f)) {
            for ((p, r) in cols) {
                p.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
                p.alpha = (a * 255).toInt()
                cv.drawRect(r, p)
            }
        }

        // three ridges, each filled; the rim carries the colour, the body falls to black
        fun ridge(y0: Float, amp: Float, ph: Float, rim: Int, bodyTop: Int, fade: Float) {
            val path = Path()
            var q = -4f
            path.moveTo(q, ridgeY(q, y0, amp, ph))
            while (q < 366f) { q += 6f; path.lineTo(q, ridgeY(q, y0, amp, ph)) }
            cv.drawPath(path, x.line(rim, 5f, 0.25f, 4f))
            val body = Path(path); body.lineTo(366f, x.H); body.lineTo(-4f, x.H); body.close()
            cv.drawPath(body, x.vert(x.y(y0 - amp * 1.5f), x.y(y0 + fade), 0f to bodyTop, 1f to BLACK))
            cv.drawPath(path, x.line(rim, 0.9f, 0.85f))
        }
        val tint = xmix(x.green, WHITE, 0.3f)
        // far ridge with many small trees, spread evenly with jitter so they do not clump
        ridge(520f, 24f, ph1, xmix(x.teal, x.green, 0.3f), xmix(x.green, BLACK, 0.95f), 50f)
        run {
            val n = s.count(26)
            for (i in 0 until n) {
                val tx = (i + s.f(0.1f, 0.9f)) * 372f / n - 6f
                x.pine(tx, ridgeY(tx, 520f, 24f, ph1) + x.y(22f), s.f(26f, 44f), s.f(6f, 10f), xmix(x.green, BLACK, 0.85f), BLACK, tint, 0.5f, 6)
            }
        }
        ridge(615f, 12f, ph2, x.green, xmix(x.green, BLACK, 0.96f), 40f)
        run {
            val n = s.count(13)
            for (i in 0 until n) {
                val tx = (i + s.f(0.15f, 0.85f)) * 380f / n - 10f
                x.pine(tx, ridgeY(tx, 615f, 12f, ph2) + x.y(14f), s.f(46f, 76f), s.f(10f, 16f), xmix(x.green, BLACK, 0.8f), BLACK, tint, 0.7f, 7)
            }
        }
        // near row: tall, richer trees with a lit left half, and a few warm lights
        ridge(672f, 8f, ph3, xmix(x.green, WHITE, 0.2f), xmix(x.green, BLACK, 0.96f), 30f)
        run {
            val n = s.count(7)
            for (i in 0 until n) {
                val tx = (i + s.f(0.2f, 0.8f)) * 390f / n - 15f
                val h = s.f(70f, 120f); val w = s.f(15f, 24f)
                val yb = ridgeY(tx, 672f, 8f, ph3) + x.y(10f)
                x.pine(tx, yb, h, w, xmix(x.green, BLACK, 0.74f), BLACK, tint, 0.7f, 8)
                if (s.chance(0.7f)) {
                    val ly = yb - h * s.f(0.2f, 0.85f)
                    val lx = tx + s.f(-0.3f, 0.3f) * w * 0.6f
                    x.disc(lx, ly, 3f, x.gold, 0.35f, 2.5f)
                    x.disc(lx, ly, 1.3f, xmix(x.gold, WHITE, 0.5f))
                }
            }
        }
        x.snow(14, x.y(560f), x.y(690f), 0.5f, 1.1f, 0.25f, 0.6f)
        x.specks(24, x.y(700f), x.H - 4f, 0.3f, listOf(WHITE, x.ice), 0.7f)
        x.end()
    }

    private fun pine(x: X, px: Float, yb: Float, h: Float, w: Float, top: Int, bottom: Int, rim: Int, rimA: Float, tiers: Int, rimW: Float = 0.8f) =
        x.pine(px, yb, h, w, top, bottom, rim, rimA, tiers, rimW)
}

// ---------------------------------------------------------------- Bokeh Lights

private object ChristmasBokeh : XStyle("christmas-bokeh-lights", "Bokeh Lights") {
    override val offers: List<DoodleLayout> get() = listOf(DoodleLayout.AUTO, DoodleLayout.SCATTER, DoodleLayout.DIAGONAL, DoodleLayout.WAVE, DoodleLayout.RINGS)
    override val autoPalettes: List<String>? = listOf("xmas", "ice", "gold", "teal", "holly")
    override fun draw(s: Scene) {
        val x = X(s)
        x.begin()
        val cv = x.cv
        val cols = listOf(x.gold, x.gold, x.teal, x.red, WHITE, xmix(x.gold, x.red, 0.4f), x.teal)
        x.specks(30, 8f, x.H - 8f, 0.45f, listOf(x.gold, WHITE, x.teal), 0.8f)
        val y0 = x.y(250f); val y1 = x.y(660f)
        // positions follow the arrangement: scatter, diagonal band, wave band or ring
        fun pos(): FloatArray = when (x.variant) {
            1 -> { val t = s.f(); floatArrayOf(20f + 320f * t + s.gauss() * 55f, y1 - (y1 - y0) * t + s.gauss() * x.y(60f)) }
            2 -> { val px = s.f(5f, 355f); floatArrayOf(px, (y0 + y1) / 2f + sin(px / 52f) * x.y(95f) + s.gauss() * x.y(55f)) }
            3 -> { val a = s.f(0f, TAU); val d = 120f + s.gauss() * 40f; floatArrayOf(180f + d * cos(a), (y0 + y1) / 2f + d * sin(a) * x.H / 780f * 1.45f) }
            else -> floatArrayOf(s.f(5f, 355f), s.f(y0 - x.y(10f), y1 + x.y(20f)))
        }.also { it[0] = it[0].coerceIn(-10f, 370f); it[1] = it[1].coerceIn(y0 - x.y(20f), y1 + x.y(30f)) }

        // a filled out-of-focus disc: even body, a slightly brighter soft edge, then nothing
        fun disc(px: Float, py: Float, r: Float, c: Int, blur: Float, op: Float) {
            cv.drawCircle(px, py, r, x.rad(px, py, r, 0f to xal(c, 0.45f * op), 0.72f to xal(c, 0.58f * op), 0.9f to xal(c, 0.82f * op), 1f to xal(c, 0f), blur = blur))
        }
        repeat(s.count(3)) { val p = pos(); disc(p[0], p[1], s.f(24f, 38f), cols[s.rnd.nextInt(cols.size)], 4f, s.f(0.7f, 1f)) }
        repeat(s.count(8)) { val p = pos(); disc(p[0], p[1], s.f(8f, 18f), cols[s.rnd.nextInt(cols.size)], 1f, s.f(0.55f, 1f)) }
        repeat(s.count(12)) { val p = pos(); x.disc(p[0], p[1], s.f(1.2f, 3f), cols[s.rnd.nextInt(cols.size)], s.f(0.5f, 1f)) }
        // sharp lights in focus, with hot cores
        val sharp = listOf(x.gold to 30f, x.teal to 26f, x.red to 22f, WHITE to 16f)
        for ((c, r) in sharp) {
            val p = pos()
            x.disc(p[0], p[1], r * 1.2f, c, 0.3f, 8f)
            cv.drawCircle(p[0], p[1], r, x.rad(p[0] - r * 0.1f, p[1] - r * 0.12f, r,
                0f to xal(WHITE, 0.95f), 0.25f to xal(c, 0.95f), 0.85f to xal(c, 0.8f), 0.97f to xal(xmix(c, WHITE, 0.3f), 0.9f), 1f to xal(c, 0f)))
            cv.drawOval(RectF(p[0] - r * 0.55f, p[1] - r * 0.52f, p[0] - r * 0.15f, p[1] - r * 0.28f), x.fill(WHITE, 0.7f, 0.6f))
        }
        x.end()
    }
}

// ---------------------------------------------------------------- Moon Forest

private object ChristmasMoonForest : XStyle("christmas-moon-forest", "Moon Forest") {
    override val offers: List<DoodleLayout> get() = MIRRORED
    override val mirrors: Boolean get() = true
    override val autoPalettes: List<String>? = listOf("ice", "ice", "teal", "gold")
    override val bloom: Float get() = 0.4f
    override fun draw(s: Scene) {
        val x = X(s)
        x.begin()
        x.mirror()
        val cv = x.cv
        val ice = x.ice
        val mx = s.f(215f, 290f)
        val my = x.y(s.f(300f, 345f))
        val blue = xmix(ice, 0xFF2870C0.toInt(), 0.5f)
        x.specks(60, 6f, x.y(560f), 0.6f, listOf(WHITE, ice, WHITE, x.teal))
        cv.drawCircle(mx, my, 85f, x.rad(mx, my, 85f, 0f to xal(xmix(ice, WHITE, 0.5f), 0.4f), 0.25f to xal(ice, 0.14f), 0.55f to xal(blue, 0.04f), 1f to xal(blue, 0f)))
        x.disc(mx, my, 46f, xmix(ice, WHITE, 0.3f), 0.55f, 8f)
        cv.drawCircle(mx, my, 32f, x.rad(mx - 5f, my - 6f, 28f, 0f to WHITE, 0.65f to xmix(ice, WHITE, 0.7f), 1f to xmix(ice, BLACK, 0.2f)))
        repeat(7) {
            val a = s.f(0f, TAU); val d = s.f(0f, 20f)
            x.disc(mx + d * cos(a), my + d * sin(a), s.f(2f, 6f), xmix(ice, BLACK, 0.3f), 0.3f)
        }
        cv.drawCircle(mx, my, 32f, x.line(WHITE, 1f, 0.5f))
        // mist between the rows
        cv.drawRect(0f, x.y(565f), 360f, x.y(635f), x.vert(x.y(565f), x.y(635f), 0f to xal(blue, 0f), 0.55f to xal(xmix(ice, blue, 0.4f), 0.09f), 1f to xal(blue, 0f)).apply { maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL) })

        val rimFar = xmix(ice, blue, 0.4f)
        fun row(y0: Float, n0: Int, hmin: Float, hmax: Float, top: Int, rim: Int, op: Float, tiers: Int) {
            val n = s.count(n0)
            // stratified across the width so the trees spread out instead of clumping
            for (i in 0 until n) {
                val tx = (i + s.f(0.1f, 0.9f)) * 380f / n - 10f
                val h = s.f(hmin, hmax)
                x.pine(tx, x.y(y0) + s.f(-4f, 4f), h, h * s.f(0.2f, 0.28f), top, BLACK, rim, op, tiers, 0.7f)
            }
        }
        row(612f, 11, 52f, 96f, xmix(blue, BLACK, 0.87f), rimFar, 0.55f, 7)
        x.snow(40, x.y(280f), x.y(620f), 0.5f, 1.3f, 0.3f, 0.8f)
        row(640f, 5, 84f, 134f, xmix(blue, BLACK, 0.82f), xmix(ice, WHITE, 0.2f), 0.7f, 8)
        row(668f, 4, 130f, 190f, xmix(blue, BLACK, 0.76f), xmix(ice, WHITE, 0.3f), 0.85f, 8)
        x.snow(16, x.y(240f), x.y(650f), 1.8f, 3.4f, 0.5f, 0.9f, soft = true)
        x.snow(5, x.y(280f), x.y(600f), 5f, 9f, 0.3f, 0.55f, soft = true)
        x.specks(20, x.y(700f), x.H - 4f, 0.3f, listOf(WHITE, ice), 0.7f)
        x.end()
    }
}
