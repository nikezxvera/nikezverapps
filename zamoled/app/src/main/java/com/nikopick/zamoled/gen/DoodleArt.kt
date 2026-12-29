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
