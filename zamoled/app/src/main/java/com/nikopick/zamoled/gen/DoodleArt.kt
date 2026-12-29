package com.nikopick.zamoled.gen

import android.graphics.Color
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import kotlin.math.sqrt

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
 * Evenly packed spots, all the same size: the placement chat-app backgrounds use. Each spot keeps at least [r] * 2 from
 * every other, darts are thrown until the page is full, and the rotation is free.
 */
internal fun Scene.evenSpots(r: Float): List<Spot> {
    val cell = r * 2f / 1.4142f
    val cols = (w / cell).toInt() + 4
    val rows = (h / cell).toInt() + 4
    val grid = arrayOfNulls<Spot>(cols * rows)
    val out = ArrayList<Spot>()
    val active = ArrayList<Spot>()
    fun fits(x: Float, y: Float): Boolean {
        val gx = (x / cell).toInt() + 1
        val gy = (y / cell).toInt() + 1
        for (dy in -2..2) for (dx in -2..2) {
            val i = (gy + dy) * cols + gx + dx
            if (i < 0 || i >= grid.size) continue
            val p = grid[i] ?: continue
            val ex = p.x - x; val ey = p.y - y
            if (ex * ex + ey * ey < 4f * r * r) return false
        }
        return true
    }
    fun add(x: Float, y: Float) {
        val sp = Spot(x, y, 1f, f(-180f, 180f), (x / w + y / h) / 2f, Spot.MID)
        grid[((y / cell).toInt() + 1) * cols + (x / cell).toInt() + 1] = sp
        out.add(sp); active.add(sp)
    }
    // Bridson's method: grow outward from a seed point, so the whole page fills with no clumps and no holes.
    add(f(0f, w), f(0f, h))
    while (active.isNotEmpty() && out.size < 3000) {
        val k = i(0, active.size)
        val p = active[k]
        var placed = false
        repeat(24) {
            if (placed) return@repeat
            val a = f(0f, TAU)
            val d = r * 2f * f(1f, 1.35f)
            val x = p.x + kotlin.math.cos(a) * d
            val y = p.y + kotlin.math.sin(a) * d
            if (x < -r || x > w + r || y < -r || y > h + r) return@repeat
            if (fits(x, y)) { add(x, y); placed = true }
        }
        if (!placed) active.removeAt(k)
    }
    return out
}

/**
 * The chat-background look: line doodles in one even weight, packed close, and a soft gradient of the palette's colours
 * showing through the lines only, so the screen around them stays pure black. [icons] picks what is drawn.
 */
internal fun Scene.chatPattern(icons: List<(Pen) -> Unit>, line: Float, fillMarks: Boolean) {
    val r = 44f / sqrt(density.coerceAtLeast(0.4f))
    val spots = evenSpots(r)
    val layer = canvas.saveLayer(-10f, -10f, w + 10f, h + 10f, null)
    var order = icons.shuffled(rnd)
    var n = 0
    for (p in spots) {
        // About one spot in six is a tiny mark instead of a doodle, as in the real patterns.
        if (fillMarks && chance(0.16f)) { filler(p.x, p.y, Color.WHITE, line, 255, 1.4f); continue }
        if (n == order.size) { order = icons.shuffled(rnd); n = 0 }
        val icon = order[n++]
        val size = r * 0.86f
        unit(p.x, p.y, size, p.rot * 0.35f) { icon(Pen(this, Color.WHITE, line / size, null)) }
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

/** Chat Pattern: the doodle backgrounds of chat apps. Even line doodles packed edge to edge, lit by a soft colour gradient. */
object ChatPattern : Style("doodle_chat", "Chat Pattern", Category.DOODLE) {
    override val autoPalettes = listOf("hue", "aurora", "sakura", "sunset", "candy", "ocean", "violet", "cyber")
    override val bloom: Float get() = 0f
    // It has its own even packing, so the Arrangement row has nothing to offer.
    override val arrangements: List<DoodleLayout>? get() = null

    override fun draw(s: Scene) = s.chatPattern(Doodles.icons, 3f, true)
}
