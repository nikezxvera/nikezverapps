package com.nikopick.zamoled.gen

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The Art world: designs that come from art and graphic design rather than from things. Each one is a single bold
 * composition with crisp edges, set on pure black so most of the screen stays off.
 */

/** Mandala: rings of petals, scallops and beads turning around one centre, drawn in fine even lines with a few filled accents. */
object Mandala : Style("art_mandala", "Mandala", Category.ART) {
    override val autoPalettes = listOf("gold", "sakura", "aurora", "violet", "cyan", "sunset", "mono")
    override val bloom: Float get() = 0.5f

    override fun draw(s: Scene) {
        val cx = s.cx
        val cy = s.h * 0.44f
        val outer = s.w * 0.46f
        val rings = (5 + (s.density * 2.5f).toInt()).coerceIn(5, 10)
        val fold = intArrayOf(8, 10, 12, 16)[s.i(0, 4)]
        val line = 3.1f
        var r = outer * 0.1f
        // Centre: a small filled flower.
        petals(s, cx, cy, 0f, r, fold / 2, s.color(0), line, true)
        s.canvas.drawCircle(cx, cy, r * 0.32f, s.fill(lighten(s.color(1), 0.3f)))
        val step = (outer - r) / rings
        for (k in 0 until rings) {
            val r0 = r
            val r1 = r + step
            val col = s.grad(k / (rings - 1f).coerceAtLeast(1f))
            val n = fold * (1 + k / 3)
            val offset = if (k % 2 == 0) 0f else 180f / n
            when ((k + s.i(0, 3)) % 4) {
                0 -> petals(s, cx, cy, r0, r1, n, col, line, k % 3 == 1, offset)
                1 -> scallops(s, cx, cy, r0, r1, n, col, line, offset)
                2 -> beads(s, cx, cy, (r0 + r1) / 2, step * 0.22f, n, col, line, offset)
                else -> spikes(s, cx, cy, r0, r1, n, col, line, offset)
            }
            s.canvas.drawCircle(cx, cy, r1, s.stroke(col, line * 0.7f, 150))
            r = r1
        }
        // A sprinkle of dots past the last ring, fading out.
        repeat(fold * 3) { i ->
            val a = i * TAU / (fold * 3)
            val d = outer + s.w * 0.04f + (i % 2) * s.w * 0.025f
            s.dot(cx + cos(a) * d, cy + sin(a) * d, if (i % 2 == 0) 2.6f else 1.6f, s.grad((i % 3) / 2f), 220)
        }
    }

    private fun petals(s: Scene, cx: Float, cy: Float, r0: Float, r1: Float, n: Int, col: Int, line: Float, filled: Boolean, offset: Float = 0f) {
        val half = TAU / n * 0.42f
        for (i in 0 until n) {
            val a = i * TAU / n + offset * TAU / 360f
            val p = Path()
            p.moveTo(cx + cos(a - half) * r0, cy + sin(a - half) * r0)
            p.quadTo(cx + cos(a - half) * r1 * 0.95f, cy + sin(a - half) * r1 * 0.95f, cx + cos(a) * r1, cy + sin(a) * r1)
            p.quadTo(cx + cos(a + half) * r1 * 0.95f, cy + sin(a + half) * r1 * 0.95f, cx + cos(a + half) * r0, cy + sin(a + half) * r0)
            p.close()
            if (filled) s.canvas.drawPath(p, s.fill(darken(col, 0.45f)))
            s.canvas.drawPath(p, s.stroke(col, line))
            // a vein down the middle
            val mid = r0 + (r1 - r0) * 0.7f
            s.canvas.drawLine(cx + cos(a) * (r0 + (r1 - r0) * 0.2f), cy + sin(a) * (r0 + (r1 - r0) * 0.2f), cx + cos(a) * mid, cy + sin(a) * mid, s.stroke(col, line * 0.6f, 200))
        }
    }

    private fun scallops(s: Scene, cx: Float, cy: Float, r0: Float, r1: Float, n: Int, col: Int, line: Float, offset: Float) {
        val rad = (r1 - r0) * 0.5f
        for (i in 0 until n) {
            val a = i * TAU / n + offset * TAU / 360f
            val mx = cx + cos(a) * (r0 + rad)
            val my = cy + sin(a) * (r0 + rad)
            val box = RectF(mx - rad, my - rad, mx + rad, my + rad)
            s.canvas.drawArc(box, a * 360f / TAU - 90f, 180f, false, s.stroke(col, line))
            s.dot(mx, my, line * 0.9f, col)
        }
    }

    private fun beads(s: Scene, cx: Float, cy: Float, r: Float, size: Float, n: Int, col: Int, line: Float, offset: Float) {
        for (i in 0 until n * 2) {
            val a = i * TAU / (n * 2) + offset * TAU / 360f
            val x = cx + cos(a) * r
            val y = cy + sin(a) * r
            if (i % 2 == 0) {
                s.canvas.drawCircle(x, y, size, s.fill(darken(col, 0.4f)))
                s.canvas.drawCircle(x, y, size, s.stroke(col, line))
            } else s.dot(x, y, size * 0.35f, col)
        }
    }

    private fun spikes(s: Scene, cx: Float, cy: Float, r0: Float, r1: Float, n: Int, col: Int, line: Float, offset: Float) {
        val p = Path()
        for (i in 0..n * 2) {
            val a = i * TAU / (n * 2) + offset * TAU / 360f
            val rr = if (i % 2 == 0) r0 else r1
            if (i == 0) p.moveTo(cx + cos(a) * rr, cy + sin(a) * rr) else p.lineTo(cx + cos(a) * rr, cy + sin(a) * rr)
        }
        s.canvas.drawPath(p, s.stroke(col, line))
    }
}

/**
 * Ridgelines: stacked horizontal lines, each lifted into peaks near the middle, the way a pulsar's signal was once drawn.
 * Every line hides the ones behind it, so the stack reads as a landscape of light.
 */
object Ridgelines : Style("art_ridges", "Ridgelines", Category.ART) {
    override val autoPalettes = listOf("mono", "cyan", "sunset", "aurora", "hue", "violet", "fire")
    override val bloom: Float get() = 0.55f

    override fun draw(s: Scene) {
        val lines = (34 * s.density).toInt().coerceIn(18, 70)
        val top = s.h * 0.3f
        val bottom = s.h * 0.86f
        val left = s.w * 0.1f
        val right = s.w * 0.9f
        val gap = (bottom - top) / lines
        val amp = gap * s.f(5f, 8f)
        val steps = 120
        val black = s.fill(Color.BLACK)
        for (k in 0 until lines) {
            val y0 = top + k * gap
            val p = Path()
            val fillP = Path()
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = left + (right - left) * t
                // Peaks only in the middle third, with noise for the jagged signal and a smooth envelope at the edges.
                val env = exp(-((t - 0.5f) * (t - 0.5f)) / 0.018f)
                val n = s.noise.fbm(t * 9f, k * 0.37f, 3)
                val lift = amp * env * (0.35f + abs(n) * 1.8f) + gap * 0.35f * abs(s.noise.at(t * 30f, k * 1.3f)) * (0.3f + env)
                val y = y0 - lift
                if (i == 0) { p.moveTo(x, y); fillP.moveTo(x, y) } else { p.lineTo(x, y); fillP.lineTo(x, y) }
            }
            fillP.lineTo(right, y0 + gap * 2f)
            fillP.lineTo(left, y0 + gap * 2f)
            fillP.close()
            s.canvas.drawPath(fillP, black)
            s.canvas.drawPath(p, s.stroke(s.grad(k / (lines - 1f)), 2.4f))
        }
    }
}

/**
 * Rose Window: a round stained-glass window. Panes of coloured glass in rings around a hub, each one held in black
 * lead, with light falling through the brightest panes.
 */
object RoseWindow : Style("art_rose_window", "Rose Window", Category.ART) {
    override val autoPalettes = listOf("graffiti", "hue", "candy", "cyber", "ocean", "sunset", "aurora")
    override val bloom: Float get() = 0.35f

    override fun draw(s: Scene) {
        val cx = s.cx
        val cy = s.h * 0.45f
        val outer = s.w * 0.44f
        val fold = intArrayOf(8, 12, 16)[s.i(0, 3)]
        val rings = (3 + (s.density * 1.5f).toInt()).coerceIn(3, 6)
        val lead = s.stroke(Color.BLACK, 6.5f)
        val frame = s.stroke(lighten(s.color(0), 0.5f), 3f, 200)
        val radii = FloatArray(rings + 1) { k -> outer * (0.16f + 0.84f * (k / rings.toFloat())) }
        // Hub
        s.canvas.drawCircle(cx, cy, radii[0], s.fill(glass(s, 0)))
        s.canvas.drawCircle(cx, cy, radii[0], lead)
        for (k in 0 until rings) {
            val n = fold * (if (k >= rings / 2) 2 else 1)
            val r0 = radii[k]
            val r1 = radii[k + 1]
            val twist = if (k % 2 == 1) 0.5f else 0f
            for (i in 0 until n) {
                val a0 = (i + twist) * TAU / n
                val a1 = (i + 1 + twist) * TAU / n
                val p = Path()
                if (k % 3 == 2) {
                    // pointed lancet panes
                    val am = (a0 + a1) / 2
                    p.moveTo(cx + cos(a0) * r0, cy + sin(a0) * r0)
                    p.lineTo(cx + cos(a0) * (r0 + (r1 - r0) * 0.55f), cy + sin(a0) * (r0 + (r1 - r0) * 0.55f))
                    p.quadTo(cx + cos(a0) * r1, cy + sin(a0) * r1, cx + cos(am) * r1, cy + sin(am) * r1)
                    p.quadTo(cx + cos(a1) * r1, cy + sin(a1) * r1, cx + cos(a1) * (r0 + (r1 - r0) * 0.55f), cy + sin(a1) * (r0 + (r1 - r0) * 0.55f))
                    p.lineTo(cx + cos(a1) * r0, cy + sin(a1) * r0)
                    p.close()
                } else {
                    p.arcTo(RectF(cx - r1, cy - r1, cx + r1, cy + r1), a0 * 360f / TAU, (a1 - a0) * 360f / TAU, true)
                    p.arcTo(RectF(cx - r0, cy - r0, cx + r0, cy + r0), a1 * 360f / TAU, -(a1 - a0) * 360f / TAU)
                    p.close()
                }
                s.canvas.drawPath(p, s.fill(glass(s, (i + k) % 3 + if (s.chance(0.15f)) 1 else 0)))
                s.canvas.drawPath(p, lead)
            }
        }
        s.canvas.drawCircle(cx, cy, outer + 6f, frame)
        s.canvas.drawCircle(cx, cy, outer + 16f, s.stroke(lighten(s.color(0), 0.5f), 1.6f, 140))
        // beads on the frame
        for (i in 0 until fold * 2) {
            val a = i * TAU / (fold * 2)
            s.dot(cx + cos(a) * (outer + 11f), cy + sin(a) * (outer + 11f), 2.4f, lighten(s.color(i % 3), 0.4f))
        }
    }

    private fun glass(s: Scene, k: Int): Int {
        val c = s.color(k)
        return if (k % 2 == 0) c else darken(c, 0.25f)
    }
}

/** Bauhaus: a poster of bold geometric tiles, quarter circles, half moons, triangles and rings, in a few flat colours. */
object Bauhaus : Style("art_bauhaus", "Bauhaus", Category.ART) {
    override val autoPalettes = listOf("sunset", "graffiti", "candy", "gold", "ocean", "lava")
    override val bloom: Float get() = 0f
    override val usesDetail: Boolean get() = true

    override fun draw(s: Scene) {
        val cols = if (s.density > 1.3f) 4 else 3
        val margin = s.w * 0.1f
        val size = (s.w - margin * 2) / cols
        val rows = min(((s.h * 0.62f) / size).toInt(), 6).coerceAtLeast(3)
        val top = s.h * 0.5f - rows * size / 2f + s.h * 0.04f
        val colors = s.palette.colors
        val cream = Color.rgb(240, 232, 216)
        var last = -1
        for (r in 0 until rows) for (c in 0 until cols) {
            // Leave a few tiles empty so the poster breathes.
            if (s.chance(0.14f)) continue
            val x = margin + c * size
            val y = top + r * size
            val pad = size * 0.06f
            val box = RectF(x + pad, y + pad, x + size - pad, y + size - pad)
            val main = colors[s.i(0, colors.size)]
            val other = if (s.chance(0.3f)) cream else colors[(colors.indexOf(main) + 1 + s.i(0, max(1, colors.size - 1))) % colors.size]
            var kind = s.i(0, 7)
            if (kind == last) kind = (kind + 1) % 7
            last = kind
            val rot = s.i(0, 4) * 90f
            s.canvas.save()
            s.canvas.rotate(rot, box.centerX(), box.centerY())
            val bw = box.width()
            when (kind) {
                0 -> { // quarter circle in a corner
                    s.canvas.drawRect(box, s.fill(darken(other, 0.55f)))
                    s.canvas.drawArc(RectF(box.left - bw, box.top - bw, box.left + bw, box.top + bw), 0f, 90f, true, s.fill(main))
                }
                1 -> { // half moon
                    s.canvas.drawArc(RectF(box.left, box.top, box.right, box.bottom), 180f, 180f, true, s.fill(main))
                    s.canvas.drawArc(RectF(box.left + bw * 0.25f, box.top + bw * 0.25f, box.right - bw * 0.25f, box.bottom - bw * 0.25f), 0f, 180f, true, s.fill(other))
                }
                2 -> { // triangle
                    val p = Path().apply { moveTo(box.left, box.bottom); lineTo(box.right, box.bottom); lineTo(box.left, box.top); close() }
                    s.canvas.drawPath(p, s.fill(main))
                    s.canvas.drawCircle(box.left + bw * 0.72f, box.top + bw * 0.28f, bw * 0.16f, s.fill(other))
                }
                3 -> { // ring with a dot
                    s.canvas.drawCircle(box.centerX(), box.centerY(), bw * 0.42f, s.stroke(main, bw * 0.14f).apply { strokeCap = Paint.Cap.BUTT })
                    s.canvas.drawCircle(box.centerX(), box.centerY(), bw * 0.12f, s.fill(other))
                }
                4 -> { // stripes
                    for (k in 0 until 4) s.canvas.drawRect(box.left, box.top + k * bw / 4f, box.right, box.top + k * bw / 4f + bw / 8f, s.fill(if (k % 2 == 0) main else other))
                }
                5 -> { // two quarter circles meeting
                    s.canvas.drawArc(RectF(box.left - bw * 0.5f, box.top - bw * 0.5f, box.left + bw * 0.5f, box.top + bw * 0.5f), 0f, 90f, true, s.fill(main))
                    s.canvas.drawArc(RectF(box.right - bw * 0.5f, box.bottom - bw * 0.5f, box.right + bw * 0.5f, box.bottom + bw * 0.5f), 180f, 90f, true, s.fill(other))
                }
                else -> { // full circle
                    s.canvas.drawCircle(box.centerX(), box.centerY(), bw * 0.48f, s.fill(main))
                    s.canvas.drawArc(RectF(box.left + bw * 0.02f, box.top + bw * 0.02f, box.right - bw * 0.02f, box.bottom - bw * 0.02f), 90f, 180f, true, s.fill(darken(main, 0.35f)))
                }
            }
            s.canvas.restore()
        }
        // a thin rule and a small title block under the poster, the way the posters were set
        val base = top + rows * size + s.h * 0.03f
        s.canvas.drawRect(margin, base, s.w - margin, base + 3f, s.fill(cream, 220))
        val t = s.textPaint(22f, cream, android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD), Paint.Align.LEFT)
        t.letterSpacing = 0.3f
        s.canvas.drawText(listOf("FORM", "LINE", "COLOUR", "BAUHAUS", "SHAPE")[s.i(0, 5)], margin, base + 34f, t)
        s.canvas.drawCircle(s.w - margin - 8f, base + 26f, 8f, s.fill(colors[0]))
    }
}

/**
 * Line Waves: a few hundred parallel lines bent around invisible stones, so the page looks like raked sand or a
 * fingerprint of light.
 */
object LineWaves : Style("art_waves", "Line Waves", Category.ART) {
    override val autoPalettes = listOf("mono", "cyan", "violet", "aurora", "sakura", "gold")
    override val bloom: Float get() = 0.45f

    override fun draw(s: Scene) {
        val lines = (52 * s.density).toInt().coerceIn(28, 96)
        val gap = s.h / lines
        val rings = 4
        // Stones, kept apart so their raked rings do not run into each other.
        val stones = ArrayList<FloatArray>()
        repeat(40) {
            if (stones.size >= 3) return@repeat
            val r = s.f(s.w * 0.05f, s.w * 0.09f)
            val x = s.f(s.w * 0.22f, s.w * 0.78f)
            val y = s.f(s.h * 0.25f, s.h * 0.78f)
            val reach = r + gap * (rings + 1)
            if (stones.none { val dx = it[0] - x; val dy = it[1] - y; sqrt(dx * dx + dy * dy) < reach + it[3] + gap }) stones.add(floatArrayOf(x, y, r, reach))
        }
        for (k in 0..lines) {
            val baseY = k * gap
            val col = s.grad(k / lines.toFloat())
            val p = Path()
            var started = false
            var x = -10f
            while (x <= s.w + 10f) {
                val y = baseY + sin(x / s.w * TAU * 1.1f + k * 0.12f) * gap * 0.45f
                val inside = stones.any { val dx = x - it[0]; val dy = y - it[1]; dx * dx + dy * dy < it[3] * it[3] }
                if (inside) started = false else if (!started) { p.moveTo(x, y); started = true } else p.lineTo(x, y)
                x += 4f
            }
            s.canvas.drawPath(p, s.stroke(col, 1.9f, 235))
        }
        // Raked rings round each stone, then the stone itself.
        for (st in stones) {
            val col = s.grad(st[1] / s.h)
            for (j in 0 until rings) s.canvas.drawCircle(st[0], st[1], st[2] + gap * (j + 0.9f), s.stroke(col, 1.9f, 235))
            s.canvas.drawCircle(st[0], st[1], st[2] * 0.82f, s.fill(darken(col, 0.55f)))
            s.canvas.drawCircle(st[0], st[1], st[2] * 0.82f, s.stroke(col, 2.4f))
            s.canvas.drawArc(RectF(st[0] - st[2] * 0.55f, st[1] - st[2] * 0.55f, st[0] + st[2] * 0.55f, st[1] + st[2] * 0.55f), 200f, 60f, false, s.stroke(lighten(col, 0.4f), 2.4f, 200))
        }
    }
}

object ArtWorld {
    val styles: List<Style> = listOf(Mandala, RoseWindow, Ridgelines, LineWaves, Bauhaus)
}
