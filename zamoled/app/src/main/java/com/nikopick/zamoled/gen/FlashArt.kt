package com.nikopick.zamoled.gen

import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Doodle Wall's own drawings: hand-drawn line illustrations in the spirit of tattoo flash and sketchbook doodles (skulls,
 * roses, swallows, potions, moons with faces), drawn with inner detail rather than as simple icons. All original art.
 * Each is drawn in a 200 x 200 box around the origin and scaled into the usual doodle unit (-1..1).
 */
object FlashArt {
    private val cache = HashMap<String, Path>()

    /** An SVG path ("M x y C ... Z") in the 200 box, drawn with [p]. Supports M L H V C S Q T Z, upper and lower case. */
    private fun Pen.svg(d: String) {
        val src = synchronized(cache) { cache.getOrPut(d) { parse(d) } }
        path(Path(src))
    }

    private fun Pen.ring(x: Float, y: Float, r: Float) = circle(x / 100f, y / 100f, r / 100f)
    private fun Pen.seg(x1: Float, y1: Float, x2: Float, y2: Float) = line(x1 / 100f, y1 / 100f, x2 / 100f, y2 / 100f)
    private fun Pen.spot(x: Float, y: Float, r: Float) = darkDot(x / 100f, y / 100f, r / 100f)

    /** A small five-point star outline, for the sparkle around a drawing. */
    private fun Pen.star(x: Float, y: Float, r: Float) {
        val p = Path()
        for (n in 0 until 10) {
            val a = -PI / 2 + n * PI / 5
            val rr = if (n % 2 == 0) r else r * 0.45f
            val px = ((x + cos(a) * rr) / 100f).toFloat()
            val py = ((y + sin(a) * rr) / 100f).toFloat()
            if (n == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        path(p)
    }

    private fun parse(d: String): Path {
        val p = Path()
        val tokens = Regex("[MmLlHhVvCcSsQqTtZz]|-?(?:\\d+\\.?\\d*|\\.\\d+)(?:e-?\\d+)?").findAll(d).map { it.value }.toList()
        var i = 0
        var cmd = 'M'
        var x = 0f; var y = 0f
        var sx = 0f; var sy = 0f
        var lcx = 0f; var lcy = 0f
        var lastCubic = false; var lastQuad = false
        fun num(): Float = tokens[i++].toFloat()
        fun more() = i < tokens.size && tokens[i][0].let { !it.isLetter() }
        val k = 0.01f
        while (i < tokens.size) {
            val t = tokens[i]
            if (t[0].isLetter()) { cmd = t[0]; i++ }
            val rel = cmd.isLowerCase()
            val ox = if (rel) x else 0f
            val oy = if (rel) y else 0f
            when (cmd.uppercaseChar()) {
                'M' -> {
                    x = ox + num(); y = oy + num(); sx = x; sy = y
                    p.moveTo(x * k, y * k)
                    cmd = if (rel) 'l' else 'L'
                    lastCubic = false; lastQuad = false
                }
                'L' -> { x = ox + num(); y = oy + num(); p.lineTo(x * k, y * k); lastCubic = false; lastQuad = false }
                'H' -> { x = ox + num(); p.lineTo(x * k, y * k); lastCubic = false; lastQuad = false }
                'V' -> { y = oy + num(); p.lineTo(x * k, y * k); lastCubic = false; lastQuad = false }
                'C' -> {
                    val x1 = ox + num(); val y1 = oy + num()
                    val x2 = ox + num(); val y2 = oy + num()
                    x = ox + num(); y = oy + num()
                    p.cubicTo(x1 * k, y1 * k, x2 * k, y2 * k, x * k, y * k)
                    lcx = x2; lcy = y2; lastCubic = true; lastQuad = false
                }
                'S' -> {
                    val x1 = if (lastCubic) 2 * x - lcx else x
                    val y1 = if (lastCubic) 2 * y - lcy else y
                    val x2 = ox + num(); val y2 = oy + num()
                    x = ox + num(); y = oy + num()
                    p.cubicTo(x1 * k, y1 * k, x2 * k, y2 * k, x * k, y * k)
                    lcx = x2; lcy = y2; lastCubic = true; lastQuad = false
                }
                'Q' -> {
                    val x1 = ox + num(); val y1 = oy + num()
                    x = ox + num(); y = oy + num()
                    p.quadTo(x1 * k, y1 * k, x * k, y * k)
                    lcx = x1; lcy = y1; lastQuad = true; lastCubic = false
                }
                'T' -> {
                    val x1 = if (lastQuad) 2 * x - lcx else x
                    val y1 = if (lastQuad) 2 * y - lcy else y
                    x = ox + num(); y = oy + num()
                    p.quadTo(x1 * k, y1 * k, x * k, y * k)
                    lcx = x1; lcy = y1; lastQuad = true; lastCubic = false
                }
                'Z' -> { p.close(); x = sx; y = sy; lastCubic = false; lastQuad = false; if (more()) cmd = 'L' }
                else -> i++
            }
        }
        return p
    }

    private fun skull(p: Pen) {
        p.svg("M -55 8 C -72 -22 -62 -80 0 -82 C 62 -80 72 -22 55 8 C 48 20 42 26 40 38 L 38 52 C 30 60 -30 60 -38 52 L -40 38 C -42 26 -48 20 -55 8 Z")
        p.svg("M -42 -12 C -40 -32 -14 -32 -10 -14 C -8 2 -20 8 -30 6 C -40 4 -44 -2 -42 -12 Z")
        p.svg("M 42 -12 C 40 -32 14 -32 10 -14 C 8 2 20 8 30 6 C 40 4 44 -2 42 -12 Z")
        p.svg("M 0 12 L -9 28 C -4 26 4 26 9 28 Z")
        p.svg("M -38 52 C -36 82 36 82 38 52")
        p.svg("M -30 42 L 30 42 M -22 42 L -22 64 M -11 42 L -11 70 M 0 42 L 0 72 M 11 42 L 11 70 M 22 42 L 22 64")
        p.svg("M 22 -80 L 15 -64 L 26 -56 L 17 -42")
        p.svg("M -52 18 C -46 22 -42 28 -40 34 M 52 18 C 46 22 42 28 40 34")
        p.svg("M -30 -62 C -20 -68 -8 -70 4 -70")
    }

    private fun rose(p: Pen) {
        p.svg("M -10 -46 C 22 -60 58 -38 52 -6 C 48 20 24 36 0 40 C -28 42 -54 22 -52 -6 C -52 -30 -34 -46 -10 -46 Z")
        p.svg("M -6 -24 C 16 -32 32 -14 26 4 C 20 20 -4 24 -16 10 C -24 0 -16 -14 -2 -12 C 8 -10 10 2 2 6")
        p.svg("M -52 -6 C -42 -20 -32 -22 -18 -16 M 52 -6 C 44 -22 32 -26 20 -22 M 0 40 C 6 28 10 20 14 14 M -42 24 C -32 18 -24 14 -16 8 M -34 -40 C -28 -30 -24 -26 -16 -22")
        p.svg("M 2 40 C 0 60 -6 76 -12 96")
        p.svg("M -4 62 C -30 50 -52 58 -60 72 C -40 80 -18 76 -4 62 Z M -6 64 C -26 64 -42 68 -58 72")
        p.svg("M -6 80 C 18 70 40 74 52 86 C 32 94 10 90 -6 80 Z M -4 81 C 14 81 32 83 50 86")
        p.svg("M -9 86 L -18 82 M 0 52 L 8 48")
    }

    private fun swallow(p: Pen) {
        p.svg("M -78 -10 L -64 -18 C -46 -28 -22 -24 -6 -12 C 10 0 30 8 54 6 L 88 -14 L 66 12 L 92 24 L 54 24 C 24 26 -8 20 -28 10 C -48 2 -62 -2 -78 -10 Z")
        p.svg("M -22 -16 C -12 -52 10 -80 54 -92 C 34 -62 26 -40 18 -8")
        p.svg("M -12 -32 C 4 -42 16 -52 32 -62 M -2 -20 C 12 -28 22 -36 38 -44 M -16 -24 C -2 -50 16 -70 44 -84")
        p.svg("M -16 12 C -6 42 18 62 50 74 C 34 52 24 36 20 18")
        p.svg("M -6 24 C 8 34 20 46 32 56")
        p.svg("M -62 -4 C -42 8 -20 14 4 16")
        p.ring(-62f, -14f, 3f)
        p.svg("M -78 -10 L -86 -8")
    }

    private fun snake(p: Pen) {
        p.svg("M -60 62 C -92 32 -62 -12 -20 -2 C 22 8 50 -12 40 -40 C 32 -62 6 -62 -4 -50")
        p.svg("M -46 52 C -70 30 -50 6 -20 12 C 30 24 66 -6 54 -42 C 46 -74 4 -78 -14 -58")
        p.svg("M -4 -50 C -12 -42 -26 -40 -32 -50 C -36 -62 -24 -70 -14 -58")
        p.svg("M -60 62 C -54 74 -40 76 -36 66 L -46 52")
        p.svg("M -34 -54 L -46 -56 M -46 -56 L -54 -52 M -46 -56 L -54 -60")
        p.ring(-22f, -54f, 2.5f)
        p.svg("M -64 40 L -52 36 M -62 22 L -48 24 M -50 6 L -40 14 M -32 0 L -28 12 M -14 2 L -12 14 M 4 6 L 4 18 M 20 6 L 24 18 M 36 0 L 44 10 M 44 -14 L 56 -10 M 44 -30 L 56 -32 M 36 -46 L 44 -56 M 22 -56 L 22 -68")
    }

    private fun dagger(p: Pen) {
        p.svg("M 0 -96 L 12 -70 L 12 18 L -12 18 L -12 -70 Z M 0 -80 L 0 14")
        p.svg("M -40 20 C -30 12 30 12 40 20 C 30 30 -30 30 -40 20 Z")
        p.ring(-44f, 20f, 5f); p.ring(44f, 20f, 5f); p.ring(0f, 21f, 4f)
        p.svg("M -8 28 L -8 70 L 8 70 L 8 28 M -8 36 L 8 44 M -8 46 L 8 54 M -8 56 L 8 64")
        p.ring(0f, 80f, 10f)
        p.svg("M 18 -60 L 26 -66 M 18 -40 L 26 -40")
    }

    private fun potion(p: Pen) {
        p.svg("M -12 -40 L -12 -20 C -46 -10 -56 20 -46 46 C -36 72 36 72 46 46 C 56 20 46 -10 12 -20 L 12 -40")
        p.svg("M -16 -40 L 16 -40 M -14 -46 L 14 -46 L 14 -40 M -14 -46 L -14 -40")
        p.svg("M -10 -46 L -12 -66 C -6 -72 6 -72 12 -66 L 10 -46")
        p.svg("M -50 18 C -32 10 -16 26 0 18 C 16 10 32 26 50 18")
        p.ring(-16f, 36f, 6f); p.ring(12f, 46f, 4f); p.ring(22f, 30f, 3f)
        p.svg("M -34 0 C -40 10 -40 22 -36 30")
        p.ring(-20f, -80f, 4f); p.ring(-8f, -92f, 3f)
        p.star(30f, -70f, 8f)
    }

    private fun moon(p: Pen) {
        p.svg("M 22 -86 C -40 -80 -72 -30 -62 20 C -52 66 -6 92 42 82 C 0 72 -26 36 -22 0 C -18 -40 -4 -70 22 -86 Z")
        p.svg("M -20 -22 C -14 -26 -8 -26 -4 -20 M -15 -24 L -17 -30 M -10 -25 L -10 -31")
        p.svg("M -22 -6 C -18 2 -14 6 -10 4")
        p.svg("M -14 28 C -8 32 -2 32 2 28")
        p.ring(-6f, 12f, 5f)
        p.star(46f, -40f, 10f); p.star(60f, 14f, 7f); p.star(36f, 46f, 5f)
    }

    private fun sun(p: Pen) {
        p.ring(0f, 0f, 38f)
        val ray = Path()
        for (n in 0 until 12) {
            val a = n * PI / 6
            val a1 = a - 0.16; val a2 = a + 0.16
            val r0 = 44.0; val r1 = if (n % 2 == 0) 86.0 else 70.0
            ray.moveTo((cos(a1) * r0 / 100).toFloat(), (sin(a1) * r0 / 100).toFloat())
            ray.quadTo((cos(a - 0.1) * (r0 + r1) / 200).toFloat(), (sin(a - 0.1) * (r0 + r1) / 200).toFloat(), (cos(a) * r1 / 100).toFloat(), (sin(a) * r1 / 100).toFloat())
            ray.quadTo((cos(a + 0.1) * (r0 + r1) / 200).toFloat(), (sin(a + 0.1) * (r0 + r1) / 200).toFloat(), (cos(a2) * r0 / 100).toFloat(), (sin(a2) * r0 / 100).toFloat())
        }
        p.path(ray)
        p.svg("M -20 -10 C -16 -16 -8 -16 -4 -10 M 4 -10 C 8 -16 16 -16 20 -10")
        p.svg("M -14 12 C -6 22 6 22 14 12")
        p.ring(-24f, 6f, 4f); p.ring(24f, 6f, 4f)
    }

    private fun mushroom(p: Pen) {
        p.svg("M -62 0 C -62 -50 -26 -76 0 -76 C 26 -76 62 -50 62 0 C 40 8 -40 8 -62 0 Z")
        p.svg("M -40 4 L -32 12 M -20 6 L -16 14 M 20 6 L 16 14 M 40 4 L 32 12")
        p.svg("M -18 6 C -22 40 -26 60 -30 76 C -10 82 10 82 30 76 C 26 60 22 40 18 6")
        p.svg("M -30 -38 C -24 -46 -14 -44 -14 -36 C -14 -28 -26 -28 -30 -38 Z")
        p.ring(6f, -54f, 8f); p.ring(32f, -24f, 10f); p.ring(-8f, -18f, 5f); p.ring(-44f, -10f, 5f)
        p.svg("M 44 52 C 46 36 66 36 70 52 Z M 53 52 L 52 74 M 61 52 L 62 74")
        p.svg("M -50 80 L -46 68 M -42 82 L -40 66 M -60 82 L -62 72 M 76 80 L 80 70")
    }

    private fun crystals(p: Pen) {
        p.svg("M -14 62 L -20 -40 L 0 -84 L 20 -40 L 14 62 M 0 -84 L 0 62 M -20 -40 L 0 -28 L 20 -40")
        p.svg("M -24 62 L -56 2 L -48 -26 L -30 -10 L -19 40 M -48 -26 L -42 4 L -24 62")
        p.svg("M 19 62 L 52 -12 L 64 8 L 40 62 M 52 -12 L 50 22 L 30 62")
        p.svg("M -70 62 C -40 72 40 72 70 62")
        p.star(-60f, -54f, 8f); p.star(58f, -52f, 6f)
        p.svg("M 6 -60 L 10 -48 M -8 -20 L -6 0")
    }

    private fun key(p: Pen) {
        p.ring(0f, -60f, 24f)
        p.ring(0f, -70f, 7f); p.ring(-9f, -55f, 7f); p.ring(9f, -55f, 7f)
        p.svg("M -5 -36 L -5 72 M 5 -36 L 5 72 M -10 -30 L 10 -30 M -10 -22 L 10 -22")
        p.svg("M 5 42 L 26 42 L 26 52 L 18 52 L 18 60 L 26 60 L 26 72 L -5 72")
        p.ring(0f, -60f, 30f)
    }

    private fun lantern(p: Pen) {
        p.ring(0f, -84f, 8f)
        p.svg("M -30 -56 L -18 -74 L 18 -74 L 30 -56 Z")
        p.svg("M -30 -56 C -42 -10 -42 10 -30 46 M 30 -56 C 42 -10 42 10 30 46 M -12 -56 C -16 -10 -16 10 -12 46 M 12 -56 C 16 -10 16 10 12 46")
        p.svg("M -38 46 L 38 46 L 30 62 L -30 62 Z")
        p.svg("M 0 22 C -12 8 -8 -8 0 -22 C 8 -8 12 8 0 22 Z M 0 16 C -4 8 -2 2 0 -6 C 2 2 4 8 0 16")
        p.svg("M -50 -20 L -60 -24 M 50 -20 L 60 -24 M -52 10 L -64 12 M 52 10 L 64 12")
    }

    private fun candle(p: Pen) {
        p.svg("M -20 -20 L -20 70 C -10 76 10 76 20 70 L 20 -20")
        p.svg("M -20 -20 C -10 -26 10 -26 20 -20 L 20 -2 C 16 6 12 6 12 -4 L 12 -12 C 8 -4 4 4 0 -8 C -4 -14 -8 -2 -12 -14 C -14 -8 -18 0 -20 -6")
        p.svg("M 0 -24 L 0 -34")
        p.svg("M 0 -36 C -14 -50 -6 -70 0 -84 C 6 -70 14 -50 0 -36 Z M 0 -42 C -5 -50 -2 -60 0 -66")
        p.svg("M -26 -60 L -34 -64 M 26 -60 L 34 -64 M 0 -92 L 0 -98")
        p.svg("M -42 72 C -32 86 32 86 42 72 C 32 64 -32 64 -42 72 Z")
    }

    private fun bannerHeart(p: Pen) {
        p.svg("M 0 -22 C -20 -62 -76 -46 -60 0 C -50 30 -20 50 0 70 C 20 50 50 30 60 0 C 76 -46 20 -62 0 -22 Z")
        p.svg("M -46 -14 C -46 -28 -38 -36 -28 -38")
        p.svg("M -84 2 L -58 -10 L 58 -10 L 84 2 L 72 12 L 84 22 L 58 14 L -58 14 L -84 22 L -72 12 Z")
        p.svg("M -58 -10 L -58 14 M 58 -10 L 58 14")
        p.svg("M -44 2 C -30 -2 -16 6 0 2 C 16 -2 30 6 44 2")
        p.svg("M 10 -40 L 16 -30 L 8 -24")
    }

    private fun butterfly(p: Pen) {
        p.svg("M 0 -40 C 7 -20 7 30 0 52 C -7 30 -7 -20 0 -40 Z")
        p.svg("M -2 -38 C -10 -60 -20 -70 -30 -72 M 2 -38 C 10 -60 20 -70 30 -72")
        p.ring(-32f, -73f, 4f); p.ring(32f, -73f, 4f)
        p.svg("M -5 -18 C -40 -70 -92 -56 -82 -14 C -74 10 -40 10 -5 4 Z M 5 -18 C 40 -70 92 -56 82 -14 C 74 10 40 10 5 4 Z")
        p.svg("M -5 8 C -40 12 -72 32 -56 56 C -40 74 -14 52 -5 26 Z M 5 8 C 40 12 72 32 56 56 C 40 74 14 52 5 26 Z")
        p.ring(-50f, -26f, 11f); p.ring(50f, -26f, 11f); p.ring(-38f, 38f, 7f); p.ring(38f, 38f, 7f)
        p.svg("M -8 -8 C -30 -28 -50 -42 -72 -36 M 8 -8 C 30 -28 50 -42 72 -36 M -8 16 C -24 24 -40 34 -50 48 M 8 16 C 24 24 40 34 50 48")
    }

    private fun feather(p: Pen) {
        p.svg("M 44 -92 C 22 -40 -8 20 -46 92")
        p.svg("M 44 -92 C 74 -62 46 2 -18 60 C -14 48 -12 40 -16 34 C -40 26 -18 -46 44 -92 Z")
        val b = Path()
        for (n in 1..11) {
            val t = n / 12f
            val sx = 0.44f - t * 0.66f
            val sy = -0.92f + t * 1.4f
            b.moveTo(sx, sy); b.quadTo(sx + 0.16f, sy - 0.02f, sx + 0.24f - t * 0.06f, sy - 0.12f)
            if (n < 10) { b.moveTo(sx, sy); b.quadTo(sx - 0.1f, sy + 0.02f, sx - 0.18f + t * 0.04f, sy - 0.06f) }
        }
        p.path(b)
        p.svg("M 34 -52 L 46 -52 M -4 22 L 8 26")
    }

    private fun eye(p: Pen) {
        p.svg("M -82 0 C -40 -46 40 -46 82 0 C 40 46 -40 46 -82 0 Z")
        p.ring(0f, 0f, 26f); p.ring(0f, 0f, 11f); p.ring(8f, -8f, 4f)
        p.svg("M -60 -24 L -68 -36 M -36 -38 L -40 -52 M -12 -44 L -12 -58 M 12 -44 L 12 -58 M 36 -38 L 40 -52 M 60 -24 L 68 -36")
        p.svg("M -62 12 C -30 32 30 32 62 12")
        p.svg("M -18 10 L -24 16 M 0 24 L 0 18 M 18 10 L 24 16")
    }

    private fun anchor(p: Pen) {
        p.ring(0f, -80f, 10f)
        p.svg("M -5 -70 L -5 62 M 5 -70 L 5 62")
        p.svg("M -34 -54 L 34 -54 L 34 -44 L -34 -44 Z")
        p.svg("M -5 62 C -32 62 -56 46 -64 20 M 5 62 C 32 62 56 46 64 20 M -5 72 C -40 72 -70 50 -76 20 M 5 72 C 40 72 70 50 76 20")
        p.svg("M -64 20 L -84 26 L -76 20 L -72 6 Z M 64 20 L 84 26 L 76 20 L 72 6 Z")
        p.svg("M 0 -80 C -46 -62 -44 -16 -22 2 C 0 20 32 10 44 -12 C 52 -28 40 -40 28 -34")
    }

    private fun cherries(p: Pen) {
        p.ring(-26f, 42f, 24f); p.ring(26f, 52f, 24f)
        p.svg("M -38 32 C -40 38 -40 44 -36 50 M 14 42 C 12 48 12 54 16 60")
        p.svg("M -26 18 C -20 -20 0 -50 10 -66 M 26 28 C 26 -10 18 -40 10 -66")
        p.svg("M 10 -66 C 30 -88 62 -82 72 -72 C 52 -56 30 -56 10 -66 Z M 12 -66 C 32 -70 50 -72 70 -72")
    }

    private fun gem(p: Pen) {
        p.svg("M -62 -22 L -36 -54 L 36 -54 L 62 -22 L 0 64 Z")
        p.svg("M -62 -22 L 62 -22 M -36 -54 L -20 -22 L 0 -54 L 20 -22 L 36 -54 M -20 -22 L 0 64 L 20 -22")
        p.star(-64f, -66f, 9f); p.star(66f, 30f, 7f)
        p.svg("M 44 -72 L 50 -80 M 54 -64 L 62 -68")
    }

    private fun cauldron(p: Pen) {
        p.svg("M -60 -8 C -72 40 -40 72 0 72 C 40 72 72 40 60 -8")
        p.svg("M -68 -8 C -68 -20 68 -20 68 -8 C 68 4 -68 4 -68 -8 Z")
        p.svg("M -42 60 L -50 84 M 42 60 L 50 84 M -66 30 C -80 30 -80 10 -66 10 M 66 30 C 80 30 80 10 66 10")
        p.ring(-22f, -32f, 11f); p.ring(10f, -44f, 8f); p.ring(28f, -26f, 5f); p.ring(-4f, -66f, 5f); p.ring(16f, -78f, 3f)
        p.svg("M -40 -10 C -38 2 -32 4 -30 -6 M 30 -10 C 32 4 38 4 40 -8")
        p.svg("M -40 30 C -30 44 -18 52 -4 56")
    }

    private fun crown(p: Pen) {
        p.svg("M -60 40 L -72 -30 L -36 0 L 0 -52 L 36 0 L 72 -30 L 60 40 Z")
        p.svg("M -60 40 L 60 40 L 58 62 L -58 62 Z")
        p.ring(-30f, 51f, 6f); p.ring(0f, 51f, 7f); p.ring(30f, 51f, 6f)
        p.ring(-72f, -37f, 6f); p.ring(0f, -60f, 7f); p.ring(72f, -37f, 6f)
        p.svg("M 0 -20 L -8 -4 L 0 8 L 8 -4 Z M -48 14 L -40 22 M 48 14 L 40 22")
    }

    private fun book(p: Pen) {
        p.svg("M 0 -30 C -20 -46 -56 -46 -80 -36 L -80 46 C -56 36 -20 36 0 52 Z")
        p.svg("M 0 -30 C 20 -46 56 -46 80 -36 L 80 46 C 56 36 20 36 0 52 Z")
        p.svg("M -86 -30 L -86 52 C -56 42 -20 42 0 58 C 20 42 56 42 86 52 L 86 -30")
        p.svg("M -70 -22 C -50 -28 -30 -28 -10 -18 M -70 -8 C -50 -14 -30 -14 -10 -4 M -70 6 C -50 0 -30 0 -10 10 M -70 20 C -50 14 -30 14 -10 24")
        p.svg("M 10 -18 C 30 -28 50 -28 70 -22 M 10 -4 C 30 -14 50 -14 70 -8 M 10 10 C 26 2 40 2 52 4")
        p.svg("M 6 50 L 6 84 L 14 76 L 22 84 L 22 44")
        p.star(46f, 22f, 10f)
    }

    private fun chest(p: Pen) {
        p.svg("M -62 -10 L -62 -30 C -62 -62 62 -62 62 -30 L 62 -10 Z")
        p.svg("M -62 -10 L -62 52 L 62 52 L 62 -10 M -42 -55 L -42 52 M 42 -55 L 42 52")
        p.svg("M -11 -16 L 11 -16 L 11 10 L -11 10 Z M 0 -6 L 0 2")
        p.ring(0f, -8f, 3f)
        p.svg("M -62 20 L -42 20 M 42 20 L 62 20 M -42 20 L -11 20 M 11 20 L 42 20")
        p.spot(-52f, 0f, 2.5f); p.spot(52f, 0f, 2.5f); p.spot(-52f, 40f, 2.5f); p.spot(52f, 40f, 2.5f)
        p.ring(-20f, -70f, 7f); p.ring(4f, -72f, 7f); p.ring(26f, -66f, 6f)
    }

    private fun wingedHeart(p: Pen) {
        p.svg("M 0 -6 C -12 -30 -40 -20 -32 4 C -26 20 -10 30 0 40 C 10 30 26 20 32 4 C 40 -20 12 -30 0 -6 Z")
        p.svg("M -32 -6 C -54 -42 -92 -42 -96 -22 C -82 -20 -72 -12 -64 -6 C -80 -2 -88 8 -90 18 C -72 12 -58 10 -48 12 C -58 20 -62 30 -62 38 C -48 30 -38 20 -30 14")
        p.svg("M 32 -6 C 54 -42 92 -42 96 -22 C 82 -20 72 -12 64 -6 C 80 -2 88 8 90 18 C 72 12 58 10 48 12 C 58 20 62 30 62 38 C 48 30 38 20 30 14")
        p.svg("M -40 -16 C -56 -26 -70 -28 -84 -24 M 40 -16 C 56 -26 70 -28 84 -24")
    }

    private fun storm(p: Pen) {
        p.svg("M -60 0 C -82 0 -82 -36 -56 -36 C -56 -62 -16 -72 0 -46 C 16 -72 62 -62 56 -30 C 82 -30 82 0 60 0 Z")
        p.svg("M -40 -30 C -34 -40 -24 -44 -14 -42")
        p.svg("M -4 6 L -24 46 L -4 46 L -18 88 L 26 30 L 6 30 L 20 6")
        p.svg("M 44 18 C 40 28 48 28 44 18 Z M -48 22 C -52 32 -44 32 -48 22 Z M 58 44 C 54 54 62 54 58 44 Z")
    }

    private fun hourglass(p: Pen) {
        p.svg("M -48 -88 L 48 -88 L 48 -78 L -48 -78 Z M -48 88 L 48 88 L 48 78 L -48 78 Z")
        p.svg("M -40 -78 L -40 78 M 40 -78 L 40 78")
        p.svg("M -28 -78 C -28 -30 -5 -12 -5 0 C -5 12 -28 30 -28 78 M 28 -78 C 28 -30 5 -12 5 0 C 5 12 28 30 28 78")
        p.svg("M -22 -44 C -8 -38 8 -38 22 -44 M -26 76 C -18 54 18 54 26 76 M 0 2 L 0 56")
    }

    private fun cat(p: Pen) {
        p.svg("M -30 70 C -52 40 -46 0 -26 -14 C -36 -30 -40 -60 -32 -76 L -16 -56 C -6 -59 6 -59 16 -56 L 32 -76 C 40 -60 36 -30 26 -14 C 46 0 52 40 30 70 Z")
        p.svg("M 30 70 C 62 74 78 50 66 28")
        p.svg("M -18 -34 C -14 -38 -8 -38 -6 -34 M 6 -34 C 8 -38 14 -38 18 -34")
        p.svg("M -4 -24 L 4 -24 L 0 -19 Z M 0 -19 C -2 -14 -8 -14 -10 -16 M 0 -19 C 2 -14 8 -14 10 -16")
        p.svg("M -14 -22 L -40 -26 M -14 -18 L -40 -14 M 14 -22 L 40 -26 M 14 -18 L 40 -14")
        p.svg("M -16 70 L -16 50 M 16 70 L 16 50 M -26 -62 L -22 -52 M 26 -62 L 22 -52")
    }

    private fun dice(p: Pen) {
        p.svg("M 0 -62 L 56 -36 L 56 30 L 0 60 L -56 30 L -56 -36 Z M -56 -36 L 0 -10 L 56 -36 M 0 -10 L 0 60")
        p.spot(0f, -36f, 6f)
        p.spot(-38f, -8f, 5f); p.spot(-18f, 24f, 5f)
        p.spot(18f, 0f, 5f); p.spot(38f, -10f, 5f); p.spot(18f, 34f, 5f); p.spot(38f, 24f, 5f)
    }

    private fun horseshoe(p: Pen) {
        p.svg("M -50 62 C -78 0 -62 -72 0 -72 C 62 -72 78 0 50 62 L 30 62 C 50 0 40 -50 0 -50 C -40 -50 -50 0 -30 62 Z")
        for ((x, y) in listOf(-52f to 30f, -60f to -6f, -48f to -40f, 52f to 30f, 60f to -6f, 48f to -40f)) p.svg("M ${x - 2} ${y - 4} L ${x + 2} ${y - 4} L ${x + 2} ${y + 4} L ${x - 2} ${y + 4} Z")
        p.star(0f, 0f, 14f)
    }

    private fun ghost(p: Pen) {
        p.svg("M -46 72 L -46 -20 C -46 -76 46 -76 46 -20 L 46 72 L 30 56 L 15 72 L 0 56 L -15 72 L -30 56 Z")
        p.svg("M -26 -24 C -26 -36 -12 -36 -12 -24 C -12 -12 -26 -12 -26 -24 Z M 12 -24 C 12 -36 26 -36 26 -24 C 26 -12 12 -12 12 -24 Z")
        p.ring(0f, 6f, 8f)
        p.svg("M -46 0 C -62 -4 -72 -14 -76 -26 M 46 0 C 62 4 72 -2 80 -12")
        p.svg("M -36 -52 C -30 -60 -22 -62 -14 -62")
    }

    private fun planet(p: Pen) {
        p.ring(0f, 0f, 40f)
        p.svg("M -40 -8 C -86 2 -96 22 -60 22 C -30 22 30 6 60 -10 C 92 -28 86 -40 40 -30")
        p.svg("M -36 -18 C -12 -26 14 -26 38 -16 M -34 16 C -12 10 12 12 36 18")
        p.star(-62f, -56f, 9f); p.star(60f, 50f, 7f); p.star(70f, -62f, 5f)
        p.ring(-20f, 48f, 3f)
    }

    private fun flame(p: Pen) {
        p.svg("M 0 86 C -46 86 -62 50 -52 14 C -46 -6 -30 -16 -28 -42 C -10 -26 -8 -12 -6 0 C 0 -30 16 -62 6 -92 C 42 -62 62 -20 56 26 C 52 62 36 86 0 86 Z")
        p.svg("M 0 74 C -22 72 -26 50 -16 30 C -10 40 -4 42 0 40 C 0 24 10 10 16 0 C 30 26 32 60 0 74 Z")
        p.svg("M -40 -60 L -44 -72 M 40 -78 L 46 -88")
    }

    private fun plane(p: Pen) {
        p.svg("M -60 4 L 74 -52 L 22 54 L 2 18 Z M 74 -52 L 2 18 L -4 44 L 14 30")
        p.svg("M -66 22 L -74 32 M -80 42 L -84 52 M -86 62 L -86 72 M -84 82 L -80 90")
    }

    private fun wine(p: Pen) {
        p.svg("M -36 -72 L 36 -72 C 42 -22 22 10 0 12 C -22 10 -42 -22 -36 -72 Z")
        p.svg("M -37 -42 C -16 -36 16 -48 37 -42")
        p.svg("M 0 12 L 0 72 M -30 80 C -20 70 20 70 30 80 C 20 86 -20 86 -30 80 Z")
        p.svg("M 40 -50 C 36 -40 44 -40 40 -50 Z M 50 -30 C 46 -20 54 -20 50 -30 Z")
        p.svg("M -26 -62 C -28 -50 -26 -40 -22 -32")
    }

    private fun sprig(p: Pen) {
        p.svg("M -60 86 C -30 30 10 -20 62 -84")
        for ((x, y, s) in listOf(Triple(-46f, 56f, 1f), Triple(-26f, 22f, -1f), Triple(-6f, -6f, 1f), Triple(16f, -32f, -1f), Triple(38f, -58f, 1f))) {
            val dx = 30f * s
            p.svg("M $x $y C ${x + dx * 0.3f} ${y - 26} ${x + dx} ${y - 24} ${x + dx * 1.2f} ${y - 10} C ${x + dx * 0.8f} ${y + 4} ${x + dx * 0.3f} ${y + 4} $x $y Z")
        }
        p.ring(-40f, 30f, 6f); p.ring(-14f, 4f, 5f); p.ring(28f, -44f, 6f); p.ring(-60f, 70f, 5f)
    }

    private fun web(p: Pen) {
        val b = Path()
        val n = 8
        for (i in 0 until n) {
            val a = i * 2 * PI / n
            b.moveTo(0f, 0f); b.lineTo((cos(a) * 0.9).toFloat(), (sin(a) * 0.9).toFloat())
        }
        for (ring in 1..4) {
            val rr = ring * 0.2
            for (i in 0 until n) {
                val a1 = i * 2 * PI / n
                val a2 = (i + 1) * 2 * PI / n
                val am = (a1 + a2) / 2
                if (i == 0) b.moveTo((cos(a1) * rr).toFloat(), (sin(a1) * rr).toFloat())
                b.quadTo((cos(am) * rr * 0.82).toFloat(), (sin(am) * rr * 0.82).toFloat(), (cos(a2) * rr).toFloat(), (sin(a2) * rr).toFloat())
            }
        }
        p.path(b)
        p.svg("M 54 30 L 54 62")
        p.ring(54f, 70f, 8f)
        p.svg("M 46 66 L 38 60 M 46 72 L 38 78 M 62 66 L 70 60 M 62 72 L 70 78")
    }

    private fun envelope(p: Pen) {
        p.svg("M -76 -44 L 76 -44 L 76 50 L -76 50 Z M -76 -44 L 0 14 L 76 -44 M -76 50 L -22 -2 M 76 50 L 22 -2")
        p.svg("M 0 4 C -6 -8 -22 -2 -14 10 C -10 16 -4 20 0 24 C 4 20 10 16 14 10 C 22 -2 6 -8 0 4 Z")
        p.svg("M -60 -64 L -54 -54 M 60 -64 L 54 -54 M 0 -70 L 0 -58")
    }

    private fun bomb(p: Pen) {
        p.ring(-6f, 14f, 50f)
        p.svg("M 18 -32 L 30 -44 L 44 -30 L 32 -18")
        p.svg("M 37 -37 C 50 -56 46 -66 60 -74")
        p.svg("M 66 -78 L 82 -90 M 68 -72 L 86 -70 M 62 -84 L 64 -98 M 56 -78 L 46 -88")
        p.svg("M -36 -8 C -34 -20 -26 -26 -16 -28")
    }

    private fun snail(p: Pen) {
        p.svg("M -76 52 C -60 52 50 52 70 50 C 80 48 82 40 76 36 C 70 32 62 38 60 30")
        p.svg("M 60 30 C 62 -30 -40 -40 -50 10 C -56 40 -20 56 10 40 C 34 26 30 -6 6 -10 C -14 -12 -22 10 -8 18 C 0 22 8 14 4 8")
        p.svg("M 70 40 L 76 18 M 76 40 L 88 22")
        p.ring(76f, 16f, 3f); p.ring(89f, 20f, 3f)
    }

    private fun lips(p: Pen) {
        p.svg("M -72 0 C -50 -30 -24 -36 0 -22 C 24 -36 50 -30 72 0 C 50 34 -50 34 -72 0 Z")
        p.svg("M -72 0 C -40 6 40 6 72 0")
        p.svg("M -20 16 C -10 20 10 20 20 16")
        p.svg("M 34 -10 L 46 -16")
    }

    private fun shell(p: Pen) {
        p.svg("M -70 30 C -70 -40 70 -40 70 30 L 18 30 L 12 60 L -12 60 L -18 30 Z")
        p.svg("M 0 -22 L 0 30 M -20 -18 L -10 30 M 20 -18 L 10 30 M -42 -6 L -26 30 M 42 -6 L 26 30 M -60 10 L -44 30 M 60 10 L 44 30")
        p.svg("M -12 60 L 12 60 M -14 48 L 14 48")
    }

    val icons: List<(Pen) -> Unit> = listOf(
        ::skull, ::rose, ::swallow, ::snake, ::dagger, ::potion, ::moon, ::sun, ::mushroom, ::crystals,
        ::key, ::lantern, ::candle, ::bannerHeart, ::butterfly, ::feather, ::eye, ::anchor, ::cherries, ::gem,
        ::cauldron, ::crown, ::book, ::chest, ::wingedHeart, ::storm, ::hourglass, ::cat, ::dice, ::horseshoe,
        ::ghost, ::planet, ::flame, ::plane, ::wine, ::sprig, ::web, ::envelope, ::bomb, ::snail, ::lips, ::shell,
    )
}
