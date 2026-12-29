package com.nikopick.zamoled.gen

import android.graphics.Color
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import kotlin.math.pow

/**
 * The hand-made Doodle world. The old doodles were thin vector icons; these are the same icons
 * put on the page the way a person would: painted, cut out and stuck down, or chalked.
 */

/** Gouache and ink outline only: the painted look on its own. */
fun Doodles.painted(s: Scene, index: Int, x: Float, y: Float, size: Float, rot: Float, fills: IntArray, ink: Int) {
    s.unit(x, y, size, rot) {
        icons[index % icons.size](Pen(s, ink, 3.6f / size, fills, shaded = true, look = PenLook.PAINTED))
    }
}

/** One sticker: a soft shadow, the white die-cut border, then the painted doodle on top. */
fun Doodles.sticker(s: Scene, index: Int, x: Float, y: Float, size: Float, rot: Float, fills: IntArray, ink: Int) {
    val w = 3.4f / size
    s.unit(x, y, size, rot) {
        val icon = icons[index % icons.size]
        icon(Pen(s, ink, w, fills, look = PenLook.SHADOW))
        icon(Pen(s, ink, w, fills, look = PenLook.DIECUT))
        icon(Pen(s, ink, w, fills, shaded = true, look = PenLook.PAINTED))
    }
}

/** Chalk on a blackboard: broken white strokes with coloured hatching. */
fun Doodles.chalked(s: Scene, index: Int, x: Float, y: Float, size: Float, rot: Float, fills: IntArray, ink: Int) {
    s.unit(x, y, size, rot) {
        icons[index % icons.size](Pen(s, ink, 3.2f / size, fills, look = PenLook.CHALK))
    }
}

private val STICKER_INK = Color.rgb(30, 22, 42)
private val CREAM = Color.rgb(246, 238, 222)

/** A blob of paint that ran off the brush. */
private fun Scene.dab(x: Float, y: Float, color: Int) {
    val r = f(3f, 9f)
    canvas.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        pathEffect = DiscretePathEffect(r * 0.9f, r * 0.35f)
    })
}

/** Die-cut stickers slapped over one another until the wall is covered: crisp clean art, white borders, a short shadow. */
object StickerBomb : Style("sticker_bomb", "Sticker Bomb", Category.DOODLE) {
    override val autoPalettes = listOf("candy", "candy", "sakura", "sunset", "ocean", "aurora", "graffiti")

    override fun draw(s: Scene) {
        val colors = s.palette.colors
        val next = Doodles.deck(s)
        // A shuffled order means overlaps differ from sticker to sticker, as they do on a real wall.
        for (p in s.spots(s.layout, 128f, size = 0.5f).shuffled(s.rnd)) {
            val shift = s.i(0, colors.size)
            val fills = IntArray(colors.size + 2) { k -> if (k < colors.size) colors[(k + shift) % colors.size] else if (k == colors.size) CREAM else Color.rgb(255, 214, 120) }
            val size = (if (p.kind == Spot.FILL) s.f(34f, 44f) else s.f(60f, 88f)) * p.scale
            val w = 3.2f / size
            val icon = Doodles.icons[next()]
            s.unit(p.x, p.y, size, p.rot + s.f(-12f, 12f)) {
                icon(Pen(s, STICKER_INK, w, fills, look = PenLook.SHADOW))
                icon(Pen(s, STICKER_INK, w, fills, look = PenLook.DIECUT))
                icon(Pen(s, STICKER_INK, w, fills, look = PenLook.CLEAN))
            }
        }
    }
}

/** Gouache: big painted shapes with cream outlines, specks of spilled paint between them. */
object Gouache : Style("gouache", "Gouache", Category.DOODLE) {
    override val autoPalettes = listOf("sunset", "candy", "sakura", "aurora", "ocean", "gold")

    override fun draw(s: Scene) {
        val colors = s.palette.colors
        val next = Doodles.deck(s)
        for (p in s.spots(s.layout, 176f, size = 0.36f)) {
            if (p.kind == Spot.FILL) {
                if (s.chance(0.55f)) s.dab(p.x, p.y, colors[s.i(0, colors.size)])
                else s.filler(p.x, p.y, CREAM, 2.6f, 210, p.scale * 1.6f)
            } else {
                val shift = s.i(0, colors.size)
                val fills = IntArray(colors.size + 1) { k -> if (k < colors.size) colors[(k + shift) % colors.size] else CREAM }
                Doodles.painted(s, next(), p.x, p.y, s.f(64f, 96f) * p.scale, p.rot, fills, CREAM)
            }
        }
    }
}

/** Chalk drawings: a wall of small chalked doodles with coloured shading. */
object Chalk : Style("chalk", "Chalk", Category.DOODLE) {
    override val autoPalettes = listOf("mono", "candy", "sakura", "ocean", "aurora", "sunset")

    override fun draw(s: Scene) {
        val colors = s.palette.colors
        val next = Doodles.deck(s)
        for (p in s.spots(s.layout, 138f, size = 0.36f)) {
            if (p.kind == Spot.FILL) {
                s.filler(p.x, p.y, Color.rgb(236, 234, 228), 2.4f, 190, p.scale * 1.6f)
                continue
            }
            val ink = if (s.chance(0.7f)) Color.rgb(244, 242, 236) else lighten(colors[s.i(0, colors.size)], 0.35f)
            val fills = IntArray(colors.size) { colors[(it + s.i(0, colors.size)) % colors.size] }
            Doodles.chalked(s, next(), p.x, p.y, s.f(48f, 70f) * p.scale, p.rot, fills, ink)
        }
    }
}

/**
 * Line Art: the classic doodle wallpaper. Every doodle in one ink with exactly the same line weight, whatever its size,
 * spread evenly with small marks in the gaps, like a chat background or a sketchbook page.
 */
object LineDoodle : Style("doodle_lines", "Line Art", Category.DOODLE) {
    override val autoPalettes = listOf("mono", "mono", "cyan", "sakura", "gold", "aurora", "violet")
    override val bloom: Float get() = 0.25f

    override fun draw(s: Scene) {
        val colors = s.palette.colors
        // One ink for the whole page, or two at most: that is what keeps a line pattern calm.
        val first = s.i(0, colors.size)
        val ink = lighten(colors[first], 0.25f)
        val second = if (s.chance(0.4f)) lighten(colors[(first + 1) % colors.size], 0.25f) else ink
        val next = Doodles.deck(s)
        val line = 3.4f
        for (p in s.spots(s.layout, 140f, size = 0.4f)) {
            val c = if (s.chance(0.22f)) second else ink
            if (p.kind == Spot.FILL) {
                s.filler(p.x, p.y, c, line, 235, p.scale * 1.5f)
            } else {
                val size = s.f(46f, 60f) * p.scale
                Doodles.draw(s, next(), p.x, p.y, size, p.rot, c, line, shaded = false)
            }
        }
    }
}

/** Kawaii: soft pastel stickers with little faces, spaced out on black with sparkles between them. */
object Kawaii : Style("doodle_kawaii", "Kawaii", Category.DOODLE) {
    override val autoPalettes = listOf("candy", "sakura", "candy", "ocean", "aurora", "violet")

    override fun draw(s: Scene) {
        val colors = s.palette.colors.map { lighten(it, 0.22f) }
        val faced = Doodles.faces.keys.toList()
        val pickFaced = Doodles.deck(s, faced)
        val pickAny = Doodles.deck(s)
        for (p in s.spots(s.layout, 150f, size = 0.4f)) {
            if (p.kind == Spot.FILL) {
                s.filler(p.x, p.y, lighten(colors[s.i(0, colors.size)], 0.3f), 2.6f, 230, p.scale * 1.5f)
                continue
            }
            // Mostly characters with faces, with a few plain objects between them.
            val index = if (s.chance(0.72f)) pickFaced() else pickAny()
            val shift = s.i(0, colors.size)
            val fills = IntArray(colors.size + 1) { k -> if (k < colors.size) colors[(k + shift) % colors.size] else CREAM }
            val size = s.f(56f, 74f) * p.scale
            val w = 3f / size
            val icon = Doodles.icons[index]
            s.unit(p.x, p.y, size, p.rot * 0.5f) {
                icon(Pen(s, STICKER_INK, w, fills, look = PenLook.DIECUT))
                val pen = Pen(s, STICKER_INK, w, fills, look = PenLook.CLEAN)
                icon(pen)
                Doodles.faces[index]?.let { Doodles.face(pen, it[0], it[1], it[2]) }
            }
        }
    }
}

/** Neon: doodles bent out of glowing tube, two or three colours, on black. */
object NeonDoodle : Style("doodle_neon", "Neon", Category.DOODLE) {
    override val autoPalettes = listOf("cyber", "cyan", "hue", "violet", "sakura", "acid")
    override val bloom: Float get() = 0.25f

    override fun draw(s: Scene) {
        val colors = s.palette.colors
        val next = Doodles.deck(s)
        for (p in s.spots(s.layout, 150f, size = 0.4f)) {
            val c = lighten(colors[s.i(0, colors.size)], 0.1f)
            if (p.kind == Spot.FILL) {
                s.filler(p.x, p.y, c, 2.6f, 230, p.scale * 1.5f)
            } else {
                val size = s.f(50f, 66f) * p.scale
                // The tube: a wide coloured glow, then a thin bright core, so every line reads as lit glass.
                val index = next()
                Doodles.draw(s, index, p.x, p.y, size, p.rot, c, 3.4f, glow = 4f, alpha = 170, shaded = false)
                Doodles.draw(s, index, p.x, p.y, size, p.rot, lighten(c, 0.6f), 1.5f, shaded = false)
            }
        }
    }
}

/**
 * Evenly packed spots of random size: the placement chat-app backgrounds use. A spot keeps clear of every other by the sum
 * of their radii, darts are thrown until the page is full, and sizes are drawn freely between [lo] and [hi], with a share
 * [big] of large ones, so no gap opens up and no two pages share a size mix. [Spot.scale] is the spot's size against [r].
 */
internal fun Scene.evenSpots(r: Float, lo: Float = 0.6f, hi: Float = 1.25f, big: Float = 0.1f, bigHi: Float = 2.3f): List<Spot> {
    // Two spots are never closer than 2 * lo * r, so a cell this size holds at most one of them.
    val cell = r * lo * 2f / 1.4142f
    val reach = kotlin.math.ceil(2f * bigHi * r / cell).toInt() + 1
    val cols = (w / cell).toInt() + 2 * reach + 4
    val rows = (h / cell).toInt() + 2 * reach + 4
    val grid = arrayOfNulls<Spot>(cols * rows)
    val out = ArrayList<Spot>()
    val active = ArrayList<Spot>()
    fun slot(x: Float, y: Float) = ((y / cell).toInt() + reach + 2) * cols + (x / cell).toInt() + reach + 2
    fun pick(): Float {
        if (chance(big)) return f(hi * 1.25f, bigHi)
        // Two dice: sizes lean to the middle of the range, but every size in it turns up.
        return lo + (hi - lo) * (f() + f()) / 2f
    }
    fun fits(x: Float, y: Float, k: Float): Boolean {
        val gx = (x / cell).toInt() + reach + 2
        val gy = (y / cell).toInt() + reach + 2
        for (dy in -reach..reach) for (dx in -reach..reach) {
            val i = (gy + dy) * cols + gx + dx
            if (i < 0 || i >= grid.size) continue
            val p = grid[i] ?: continue
            val ex = p.x - x; val ey = p.y - y
            val need = (p.scale + k) * r
            if (ex * ex + ey * ey < need * need) return false
        }
        return true
    }
    fun add(x: Float, y: Float, k: Float) {
        val sp = Spot(x, y, k, f(-180f, 180f), (x / w + y / h) / 2f, if (k > hi) Spot.HERO else Spot.MID)
        grid[slot(x, y)] = sp
        out.add(sp); active.add(sp)
    }
    // Bridson's method: grow outward from a seed point, so the whole page fills with no clumps and no holes.
    add(f(0f, w), f(0f, h), pick())
    while (active.isNotEmpty() && out.size < 4000) {
        val k = i(0, active.size)
        val p = active[k]
        var placed = false
        repeat(30) {
            if (placed) return@repeat
            val kn = pick()
            val a = f(0f, TAU)
            val d = (p.scale + kn) * r * f(1.02f, 1.3f)
            val x = p.x + kotlin.math.cos(a) * d
            val y = p.y + kotlin.math.sin(a) * d
            if (x < -r * kn || x > w + r * kn || y < -r * kn || y > h + r * kn) return@repeat
            if (fits(x, y, kn)) { add(x, y, kn); placed = true }
        }
        if (!placed) active.removeAt(k)
    }
    return out
}

/**
 * The chat-background look: line doodles in one even weight, packed close, and a soft gradient of the palette's colours
 * showing through the lines only, so the screen around them stays pure black. [icons] picks what is drawn.
 * Scatter packs them edge to edge in mixed sizes, as chat apps do; every other arrangement lays the same doodles out in its
 * own shape, so the Arrangement row changes this look like any other.
 */
internal fun Scene.chatPattern(icons: List<(Pen) -> Unit>, line: Float, fillMarks: Boolean) {
    // Each page rolls its own size mix: how far sizes spread, and how many big doodles stand out.
    val spread = f(0.35f, 0.75f)
    val lo = 1f - spread * 0.6f
    val hi = 1f + spread * 0.4f
    // Less detail means fewer, bigger doodles and more large ones; more detail packs in smaller ones.
    val d = density.coerceIn(0.4f, 1.8f)
    val big = (f(0.07f, 0.16f) * (1.35f - 0.35f * d)).coerceIn(0.04f, 0.22f)
    val bigHi = f(1.9f, 2.6f)
    val r = 44f / d.pow(0.6f)
    // Auto keeps the chat apps' own packing; a chip picked in the Arrangement row lays the doodles out its way.
    val even = !layoutPicked || layout == DoodleLayout.SCATTER
    // The other arrangements already shrink their spacing with Detail, so they get the density-free cell.
    val spots = if (even) evenSpots(r, lo, hi, big, bigHi) else spots(layout, 104f, size = 0.4f)
    val layer = canvas.saveLayer(-10f, -10f, w + 10f, h + 10f, null)
    var order = icons.shuffled(rnd)
    var n = 0
    for (p in spots) {
        if (p.kind == Spot.FILL) { filler(p.x, p.y, Color.WHITE, line, 255, 1.3f * p.scale.coerceAtLeast(0.6f)); continue }
        // The smallest spots often take a tiny mark instead of a doodle, as in the real patterns.
        if (even && fillMarks && p.scale < lo + (hi - lo) * 0.25f && chance(0.45f)) { filler(p.x, p.y, Color.WHITE, line, 255, 1.4f); continue }
        if (n == order.size) { order = icons.shuffled(rnd); n = 0 }
        val icon = order[n++]
        // Off the even packing, sizes still vary freely and now and then one doodle is drawn big.
        val k = if (even) p.scale else p.scale * f(0.75f, 1.25f) * (if (p.kind == Spot.HERO || chance(big * 0.6f)) f(1.3f, 1.7f) else 1f)
        val size = (if (even) r else 44f) * 0.86f * k
        // Chat patterns keep their doodles near upright, each one only tipped a little.
        unit(p.x, p.y, size, if (even) p.rot * 0.16f else p.rot + f(-12f, 12f)) { icon(Pen(this, Color.WHITE, line / size, null)) }
    }
    // The gradient: a tiny grid of palette colours, smoothly stretched over the page, kept only where the lines are.
    val gw = 3
    val gh = 4
    val px = IntArray(gw * gh) { lighten(palette.colors[(it + i(0, palette.colors.size)) % palette.colors.size], 0.12f) }
    val bmp = android.graphics.Bitmap.createBitmap(px, gw, gh, android.graphics.Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN) }
    canvas.drawBitmap(bmp, null, android.graphics.RectF(-w / (2f * (gw - 1)), -h / (2f * (gh - 1)), w + w / (2f * (gw - 1)), h + h / (2f * (gh - 1))), paint)
    canvas.restoreToCount(layer)
}

/** Doodle Wall (was Chat Pattern): line doodles of every size packed edge to edge, lit by a soft colour gradient. Id kept for favourites. */
object ChatPattern : Style("doodle_chat", "Doodle Wall", Category.DOODLE) {
    override val autoPalettes = listOf("hue", "aurora", "sakura", "sunset", "candy", "ocean", "violet", "cyber")
    override val bloom: Float get() = 0f

    override fun draw(s: Scene) = s.chatPattern(Doodles.icons, 3f, true)
}
