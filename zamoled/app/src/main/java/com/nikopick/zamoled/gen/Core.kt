package com.nikopick.zamoled.gen

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

const val TAU = (PI * 2).toFloat()

fun withAlpha(color: Int, alpha: Int): Int = ColorUtils.setAlphaComponent(color, alpha.coerceIn(0, 255))

private fun c(hex: Long): Int = hex.toInt()

class Palette(val id: String, val name: String, val colors: IntArray)

object Palettes {
    val all: List<Palette> = listOf(
        Palette("mono", "Mono", intArrayOf(c(0xFFF4F1EC), c(0xFFC8C5BF), c(0xFF8B8883))),
        Palette("cyan", "Neon Cyan", intArrayOf(c(0xFF2FF3FF), c(0xFF7DFBFF), c(0xFF3D7BFF))),
        Palette("sunset", "Sunset", intArrayOf(c(0xFFFF7A59), c(0xFFFFB36B), c(0xFFFF5C8A))),
        Palette("aurora", "Aurora", intArrayOf(c(0xFF3DF5A7), c(0xFF2EE6D1), c(0xFF8A6CFF))),
        Palette("sakura", "Sakura", intArrayOf(c(0xFFFF8FB8), c(0xFFFFC9DD), c(0xFFD6A1F0))),
        Palette("lava", "Lava", intArrayOf(c(0xFFFF4A1C), c(0xFFFF2D55), c(0xFFFFB627))),
        Palette("ocean", "Ocean", intArrayOf(c(0xFF2DB8FF), c(0xFF6CF2D6), c(0xFF6B7BFF))),
        Palette("acid", "Acid", intArrayOf(c(0xFFD2FF3D), c(0xFF8CFF4D), c(0xFFF6FF9A))),
        Palette("violet", "Violet", intArrayOf(c(0xFFB99BFF), c(0xFF8A66FF), c(0xFFF08CFF))),
        Palette("gold", "Gold", intArrayOf(c(0xFFFFD35C), c(0xFFFFB627), c(0xFFFFE8C2))),
        Palette("candy", "Candy", intArrayOf(c(0xFFFF8A8A), c(0xFFFFCF8A), c(0xFF86E3B0), c(0xFFD39BE8), c(0xFFA6E1EC))),
        Palette("graffiti", "Graffiti", intArrayOf(c(0xFFFF6B8B), c(0xFFFFAE5C), c(0xFF42F0C8), c(0xFF5C97FF), c(0xFFBB7DFF))),
        Palette("hue", "Hue Shift", intArrayOf(c(0xFF1FF0B0), c(0xFF3B86FF), c(0xFF9366FF), c(0xFFFF4D8D))),
        Palette("fire", "Fire", intArrayOf(c(0xFFEF4423), c(0xFFFF9419), c(0xFFFFD96A), c(0xFFFFF4CF))),
        Palette("storm", "Storm", intArrayOf(c(0xFFC6D8FF), c(0xFF7C96FF), c(0xFF8A6BFF), c(0xFFEFF3FF))),
        Palette("cyber", "Cyberpunk", intArrayOf(c(0xFF22EEFF), c(0xFFFF3FDC), c(0xFFFFBE1A), c(0xFF8A5CFF))),
    )

    /**
     * Festive palettes, offered in the Palette row only for Christmas styles (see [choicesFor]). They are kept out of [all] on
     * purpose: Auto picks by index into [all], so adding there would change what every saved wallpaper looks like.
     * Gold already exists in [all] and the Christmas styles use it as is.
     */
    val festive: List<Palette> = listOf(
        Palette("ice", "Ice", intArrayOf(c(0xFFF4F4F6), c(0xFF3DF5D0), c(0xFF9EDBFF), c(0xFFFFD34D))),
        Palette("holly", "Holly", intArrayOf(c(0xFF4ADE80), c(0xFFFF6B6B), c(0xFFF4F4F6))),
        Palette("teal", "Teal", intArrayOf(c(0xFF3DF5D0), c(0xFF9BFFE8), c(0xFFF4FCFF))),
        Palette("xmas", "Red + green", intArrayOf(c(0xFFFF6B6B), c(0xFF4ADE80), c(0xFFFFD34D), c(0xFFF4F4F6))),
    )

    /** Material You colours from the system theme; set by the app theme at startup. */
    @Volatile
    var you: Palette = Palette("you", "Material You", intArrayOf(c(0xFFA8C7FA), c(0xFFFFB0CB), c(0xFFC2E7FF)))

    val choices: List<Palette> get() = listOf(you) + all

    /** The palettes the Detail screen offers for [style]: Christmas styles also get the festive ones, first. */
    fun choicesFor(style: Style): List<Palette> =
        if (style.category == Category.CHRISTMAS) listOf(you) + festive + all else choices

    fun byId(id: String): Palette = all.firstOrNull { it.id == id } ?: festive.firstOrNull { it.id == id } ?: all[0]

    fun resolve(id: String, seed: Long, style: Style? = null): Palette = when (id) {
        "auto" -> {
            val r = Random(seed xor 0x5DEECE66DL)
            val preferred = style?.autoPalettes
            if (preferred.isNullOrEmpty()) all[r.nextInt(all.size)]
            else preferred[r.nextInt(preferred.size)].let { if (it == "you") you else byId(it) }
        }
        "you" -> you
        else -> byId(id)
    }
}

enum class Category(val label: String) {
    /** Festive 2026. Shown in the picker only until [ChristmasWindow.LAST_DAY]; its styles keep opening from favourites and links. */
    CHRISTMAS("Christmas"),
    DOODLE("Doodle"),
    LAB("Lab"),
    ART("Art"),
    WORDS("Words"),
    MATERIAL("For Pixel"),
    MINIMAL("Minimal"),
    NATURE("Nature"),
    AUDIO("Audio"),
    CITY("City"),
    GLITCH("Glitch"),
    PIXEL("Pixel Bits"),
    LIGHT("Light"),
    GOTHIC("Gothic"),
    SPACE("Space"),
    /** Retired in 10.0.0 with its photographs; kept so a saved filter still parses. Has no styles, so it is never shown. */
    PHOTO("Night Photos"),
}

data class WallpaperSpec(
    val styleId: String,
    val seed: Long,
    val paletteId: String = "auto",
    val density: Float = 1f,
    val layoutId: String = "auto",
    /** Black level, 0..1: how hard dim glow and haze are crushed to pure #000000 after drawing. */
    val black: Float = 0f,
    /** The words to set, for styles that draw text. Empty means the style picks its own. */
    val text: String = "",
    /** Widget-safe: the picture is laid out below the launcher clock and weather widgets. */
    val safe: Boolean = false,
    /** Words styles: highlight the key word in white instead of red. */
    val white: Boolean = false,
    /** Words styles: 0 left, 1 centre, 2 right. */
    val align: Int = 1,
    /** Words styles: 0 top, 1 middle, 2 bottom. */
    val vpos: Int = 1,
    /** Purrcast quiet zones: 0 off, 1 clock on top, 2 clock plus two cards (see [Zones]). */
    val zone: Int = 0,
    /**
     * The typed words are set over the finished picture, for styles that do not draw words themselves. A letter of its own in
     * the key, so a favourite saved with left-over words before this existed still looks as it did.
     */
    val over: Boolean = false,
) {
    val key: String get() {
        val opts = (if (safe) "s" else "") + (if (white) "w" else "") +
            (if (align == 0) "l" else if (align == 2) "r" else "") + (if (vpos == 0) "t" else if (vpos == 2) "b" else "") +
            (if (zone > 0) "p$zone" else "") + (if (over) "o" else "")
        return "$styleId|$seed|$paletteId|$density|$layoutId|$black|${text.replace('|', ' ').replace('\n', ' ')}|$opts"
    }
    val style: Style get() = Styles.byId(styleId)
    val palette: Palette get() = Palettes.resolve(paletteId, seed, style)
    val layout: DoodleLayout get() = style.resolveLayout(layoutId, seed)

    companion object {
        fun fromKey(key: String): WallpaperSpec? {
            // Four fields is the oldest format, five added arrangements, seven added black level and text,
            // eight added the option letters (s = widget-safe, w = white highlight).
            val p = key.split('|', limit = 8)
            if (!Styles.known(p[0])) return null
            if (p.size != 4 && p.size != 5 && p.size != 7 && p.size != 8) return null
            val seed = p[1].toLongOrNull() ?: return null
            val density = p[3].toFloatOrNull() ?: return null
            // Favourites saved before arrangements existed used the jittered grid.
            val layout = if (p.size >= 5) p[4] else DoodleLayout.GRID.id
            val black = if (p.size >= 7) p[5].toFloatOrNull() ?: return null else 0f
            val opts = if (p.size == 8) p[7] else ""
            return WallpaperSpec(p[0], seed, p[2], density, layout, black, if (p.size >= 7) p[6] else "", 's' in opts, 'w' in opts,
                if ('l' in opts) 0 else if ('r' in opts) 2 else 1, if ('t' in opts) 0 else if ('b' in opts) 2 else 1,
                opts.indexOf('p').let { i -> if (i >= 0 && i + 1 < opts.length) (opts[i + 1] - '0').coerceIn(0, Zones.COUNT - 1) else 0 },
                'o' in opts)
        }
    }
}

/** Words set over a finished picture: bold, condensed, white, wrapped to the screen and kept clear of its edges. */
object WordsOver {
    fun draw(canvas: Canvas, spec: WallpaperSpec, w: Int, h: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = -0xb0b0a
            typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
            textSize = w * 0.113f
            textAlign = when (spec.align) { 0 -> Paint.Align.LEFT; 2 -> Paint.Align.RIGHT; else -> Paint.Align.CENTER }
        }
        val edge = w * 0.06f
        val lines = wrap(spec.text.trim(), w - 2 * edge) { paint.measureText(it) }
        // One very long word is made smaller rather than cut off.
        val widest = lines.maxOf { paint.measureText(it) }
        if (widest > w - 2 * edge) paint.textSize *= (w - 2 * edge) / widest
        val step = paint.textSize * 1.05f
        val tall = step * lines.size
        val top = when (spec.vpos) { 0 -> h * 0.28f; 2 -> h * 0.86f - tall; else -> h * 0.42f - tall / 2 }
        val x = when (spec.align) { 0 -> edge; 2 -> w - edge; else -> w / 2f }
        lines.forEachIndexed { i, line -> canvas.drawText(line, x, top + step * i + paint.textSize * 0.82f, paint) }
    }

    fun wrap(text: String, width: Float, measure: (String) -> Float): List<String> {
        val out = ArrayList<String>()
        for (word in text.split(' ').filter { it.isNotEmpty() }) {
            val longer = if (out.isEmpty()) word else out.last() + " " + word
            if (out.isNotEmpty() && measure(longer) <= width) out[out.size - 1] = longer else out.add(word)
        }
        return out
    }
}

/**
 * Purrcast quiet zones: soft dark patches where Purrcast's widgets sit on the home screen, so the art never
 * fights the clock and weather text. Rectangles are fractions of the screen (left, top, right, bottom).
 */
object Zones {
    val NAMES = listOf("Off", "Clock on top", "Clock + 2 cards")
    val COUNT = NAMES.size
    private val RECTS = listOf(
        emptyList(),
        listOf(floatArrayOf(0.04f, 0.06f, 0.96f, 0.32f)),
        listOf(
            floatArrayOf(0.04f, 0.07f, 0.96f, 0.31f),
            floatArrayOf(0.21f, 0.37f, 0.41f, 0.50f),
            floatArrayOf(0.61f, 0.32f, 0.95f, 0.54f),
        ),
    )

    fun dim(canvas: Canvas, zone: Int, w: Int, h: Int) {
        val rects = RECTS.getOrNull(zone) ?: return
        val blur = w * 0.035f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 0, 0, 0)
            maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        val r = w * 0.06f
        for (q in rects) canvas.drawRoundRect(q[0] * w, q[1] * h, q[2] * w, q[3] * h, r, r, paint)
    }
}

/** Seeded 2D Perlin noise, output roughly in [-1, 1]. */
class Noise(seed: Long) {
    private val perm = IntArray(512)

    init {
        val p = (0 until 256).toMutableList()
        p.shuffle(Random(seed))
        for (i in 0 until 512) perm[i] = p[i and 255]
    }

    private fun fade(t: Float) = t * t * t * (t * (t * 6f - 15f) + 10f)
    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun grad(h: Int, x: Float, y: Float): Float = when (h and 7) {
        0 -> x + y
        1 -> -x + y
        2 -> x - y
        3 -> -x - y
        4 -> x
        5 -> -x
        6 -> y
        else -> -y
    }

    fun at(x: Float, y: Float): Float {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val xf = x - xi
        val yf = y - yi
        val X = xi and 255
        val Y = yi and 255
        val u = fade(xf)
        val v = fade(yf)
        val aa = perm[perm[X] + Y]
        val ab = perm[perm[X] + Y + 1]
        val ba = perm[perm[X + 1] + Y]
        val bb = perm[perm[X + 1] + Y + 1]
        return lerp(
            lerp(grad(aa, xf, yf), grad(ba, xf - 1f, yf), u),
            lerp(grad(ab, xf, yf - 1f), grad(bb, xf - 1f, yf - 1f), u),
            v,
        )
    }

    fun fbm(x: Float, y: Float, octaves: Int = 4): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        repeat(octaves) {
            sum += at(x * freq, y * freq) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2f
        }
        return sum / norm
    }
}

/**
 * Drawing context handed to every style. Coordinates are virtual: the canvas is always
 * 1000 units wide, so the same seed renders the same picture at thumbnail size and at 4K.
 */
class Scene(
    val canvas: Canvas,
    val w: Float,
    val h: Float,
    val rnd: Random,
    val palette: Palette,
    val density: Float,
    val noise: Noise,
    /** Arrangement for styles that lay doodles out across the page. */
    val layout: DoodleLayout = DoodleLayout.SCATTER,
    /** True when [layout] was picked in the Arrangement row, false when Auto chose it from the seed. */
    val layoutPicked: Boolean = false,
    /** Custom words for styles that draw text; empty when the style should choose. */
    val text: String = "",
    /** Words styles: the highlighted word is white (the rest dimmed) instead of red. */
    val whiteWords: Boolean = false,
    /** Words styles: horizontal alignment (0 left, 1 centre, 2 right) and vertical position (0 top, 1 middle, 2 bottom). */
    val wordsAlign: Int = 1,
    val wordsVert: Int = 1,
) {

    val cx: Float get() = w / 2f
    val cy: Float get() = h / 2f

    /** How many of something to draw. Detail grows it a little faster than linearly, so the top of the slider is noticeably richer. */
    fun count(base: Int): Int = max(1, (base * Math.pow(density.toDouble(), 1.15).toFloat()).roundToInt())
    fun f(): Float = rnd.nextFloat()
    fun f(a: Float, b: Float): Float = a + rnd.nextFloat() * (b - a)
    /** A whole number in [a, bExclusive); when a scene is squeezed so the range is empty, the lower end. */
    fun i(a: Int, bExclusive: Int): Int = if (bExclusive <= a) a else rnd.nextInt(a, bExclusive)
    fun chance(p: Float): Boolean = rnd.nextFloat() < p

    /** Roughly gaussian in [-1, 1]. */
    fun gauss(): Float = (rnd.nextFloat() + rnd.nextFloat() + rnd.nextFloat() - 1.5f) / 1.5f

    fun color(index: Int): Int {
        val n = palette.colors.size
        return palette.colors[((index % n) + n) % n]
    }

    fun anyColor(): Int = palette.colors[rnd.nextInt(palette.colors.size)]

    /** Smooth blend across the whole palette, t in [0, 1]. */
    fun grad(t: Float): Int {
        val cols = palette.colors
        if (cols.size == 1) return cols[0]
        val x = t.coerceIn(0f, 1f) * (cols.size - 1)
        val k = min(x.toInt(), cols.size - 2)
        return ColorUtils.blendARGB(cols[k], cols[k + 1], x - k)
    }

    fun stroke(color: Int, width: Float, alpha: Int = 255, glow: Float = 0f): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.alpha = alpha.coerceIn(0, 255)
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (glow > 0f) maskFilter = BlurMaskFilter(glow, BlurMaskFilter.Blur.NORMAL)
        }

    fun fill(color: Int, alpha: Int = 255, glow: Float = 0f): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.alpha = alpha.coerceIn(0, 255)
            style = Paint.Style.FILL
            if (glow > 0f) maskFilter = BlurMaskFilter(glow, BlurMaskFilter.Blur.NORMAL)
        }

    fun glowPath(path: Path, color: Int, width: Float, glow: Float = width * 4f, alpha: Int = 255) {
        canvas.drawPath(path, stroke(color, width * 2.2f, (alpha * 0.6f).toInt(), glow))
        canvas.drawPath(path, stroke(color, width, alpha))
    }

    fun glowDot(x: Float, y: Float, r: Float, color: Int, glow: Float = r * 3f, alpha: Int = 255) {
        canvas.drawCircle(x, y, r * 2.2f, fill(color, (alpha * 0.5f).toInt(), glow))
        canvas.drawCircle(x, y, r, fill(color, alpha))
    }

    fun dot(x: Float, y: Float, r: Float, color: Int, alpha: Int = 255) {
        canvas.drawCircle(x, y, r, fill(color, alpha))
    }

    fun faintStars(n: Int, maxY: Float = h, alphaMax: Int = 150) {
        repeat(count(n)) {
            val r = 0.4f + f() * f() * 1.4f
            dot(f(0f, w), f(0f, maxY), r, Color.WHITE, i(25, alphaMax))
        }
    }
}

abstract class Style(val id: String, val name: String, val category: Category) {
    /** Palettes "Auto" picks from for this style; null means any palette. */
    open val autoPalettes: List<String>? = null

    /** False for styles the Detail slider does nothing to. */
    open val usesDetail: Boolean get() = true

    /** True for styles that set the user's own words. */
    open val usesText: Boolean get() = false

    /** False for styles whose colours are fixed, so the Palette row does nothing to them. */
    open val usesPalette: Boolean get() = true

    /** True for styles already composed around the launcher widgets, so Widget-safe has nothing to add. */
    open val widgetSafe: Boolean get() = false

    /** The least Black level this style is always drawn with (0 to 1): photographs need their faint noise cleared to true black. */
    open val minBlack: Float get() = if (category == Category.DOODLE || category == Category.LAB) 0.12f else 0f
    /**
     * How much soft glow the finishing pass adds around this style's brightest parts, 0 (none) to 1 (full).
     * Flat illustration and pixel art keep their crisp edges; lines, light, sky, city and code glow.
     */
    open val bloom: Float get() = when (category) {
        Category.DOODLE, Category.LAB, Category.PIXEL, Category.PHOTO -> 0f
        Category.WORDS -> 0f
        Category.LIGHT -> 0.6f
        Category.GOTHIC -> 0.7f
        Category.MATERIAL -> 0.5f
        else -> 0.9f
    }

    /**
     * The arrangements the Arrangement row offers for this style, or null when the style has none. Doodle and Lab take every one;
     * Christmas styles take Scatter, Drift (the diagonal one) and Frame (the edges).
     */
    open val arrangements: List<DoodleLayout>? get() = when (category) {
        Category.DOODLE, Category.LAB -> DoodleLayout.choices
        Category.CHRISTMAS -> DoodleLayout.CHRISTMAS
        else -> null
    }

    /** The chip label for [layout] in this style's Arrangement row. */
    open fun arrangementLabel(layout: DoodleLayout): String =
        if (category == Category.CHRISTMAS && layout == DoodleLayout.DIAGONAL) "Drift" else layout.label

    /**
     * The arrangement [Scene.layout] gets. Auto (and a layout this style does not offer, e.g. carried over from a Doodle wallpaper
     * when the design is switched) is picked from the seed among the arrangements the style does offer.
     */
    open fun resolveLayout(layoutId: String, seed: Long): DoodleLayout {
        val offered = arrangements?.filter { it != DoodleLayout.AUTO } ?: return DoodleLayout.resolve(layoutId, seed)
        val l = DoodleLayout.byId(layoutId)
        if (l in offered) return l
        // Doodle and Lab pages look best tossed evenly over the screen, so Auto picks Scatter half the time.
        if ((category == Category.DOODLE || category == Category.LAB) && DoodleLayout.SCATTER in offered &&
            ((seed xor 0x51ED27L) ushr 7) and 1L == 0L) return DoodleLayout.SCATTER
        return offered[(seed xor 0x9E3779B9L).toULong().mod(offered.size.toUInt()).toInt()]
    }

    abstract fun draw(s: Scene)
}

object Renderer {
    const val VIRTUAL_WIDTH = 1000f

    /** Resolution of the glow layer, in columns. */
    private const val GLOW_COLUMNS = 120

    /** Share of the screen height kept clear for the launcher clock and weather widgets. */
    const val SAFE_TOP = 0.2f

    /**
     * Draws [spec] into a bitmap. The picture is laid out on a canvas [virtualWidth] units wide, 1000 for a phone;
     * a wide desktop screen asks for more, so scenes get room to spread instead of being squeezed flat.
     */
    fun render(spec: WallpaperSpec, widthPx: Int, heightPx: Int, virtualWidth: Float = VIRTUAL_WIDTH, finish: Boolean = true): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.BLACK)
        val scale = widthPx / virtualWidth
        // Widget-safe: the picture is composed on the lower part of the screen and fades in under the widgets.
        val shift = spec.safe && !spec.style.widgetSafe
        val top = if (shift) (heightPx * SAFE_TOP).toInt() else 0
        val artPx = heightPx - top
        val layer = if (shift) canvas.saveLayer(0f, top.toFloat(), widthPx.toFloat(), heightPx.toFloat(), null) else -1
        canvas.save()
        canvas.translate(0f, top.toFloat())
        canvas.scale(scale, scale)
        val scene = Scene(
            canvas = canvas,
            w = virtualWidth,
            h = artPx / scale,
            rnd = Random(spec.seed),
            palette = spec.palette,
            density = spec.density,
            noise = Noise(spec.seed),
            layout = spec.layout,
            layoutPicked = spec.style.arrangements?.any { it != DoodleLayout.AUTO && it.id == spec.layoutId } == true,
            text = spec.text,
            whiteWords = spec.white,
            wordsAlign = spec.align,
            wordsVert = spec.vpos,
        )
        spec.style.draw(scene)
        canvas.restore()
        if (shift) {
            val feather = artPx * 0.12f
            val fade = Paint().apply {
                shader = LinearGradient(0f, top.toFloat(), 0f, top + feather, 0x00000000, -0x1000000, Shader.TileMode.CLAMP)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
            canvas.drawRect(0f, top.toFloat(), widthPx.toFloat(), top + feather, fade)
            canvas.restoreToCount(layer)
        }
        if (finish) bloom(bmp, spec.style.bloom)
        if (spec.zone > 0) Zones.dim(canvas, spec.zone, widthPx, heightPx)
        val black = maxOf(spec.black, spec.style.minBlack)
        if (black > 0.01f) crush(bmp, black)
        if (spec.over && !spec.style.usesText && spec.text.isNotBlank()) WordsOver.draw(canvas, spec, widthPx, heightPx)
        return bmp
    }

    /**
     * The finishing glow: a soft halo around the brightest parts of the picture, so lines, lights and windows look lit
     * rather than flat. Only light is added, and only close to something bright: the far tail of the glow is cut off, so
     * the rest of the screen stays pure black. The glow is sized relative to the picture, so a thumbnail and a 4K
     * save look the same.
     */
    fun bloom(bmp: Bitmap, strength: Float) {
        if (strength <= 0.01f) return
        val w = bmp.width
        val h = bmp.height
        // a fixed 120 columns whatever the size, so the glow is the same share of the picture in a thumbnail and in a 4K save
        val sw = GLOW_COLUMNS
        val sh = (h * GLOW_COLUMNS / w).coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(bmp, sw, sh, true)
        val px = IntArray(sw * sh)
        small.getPixels(px, 0, sw, 0, 0, sw, sh)
        small.recycle()
        val n = sw * sh
        val r = FloatArray(n)
        val g = FloatArray(n)
        val b = FloatArray(n)
        var any = false
        for (i in 0 until n) {
            val p = px[i]
            val pr = p shr 16 and 0xFF
            val pg = p shr 8 and 0xFF
            val pb = p and 0xFF
            val m = maxOf(pr, pg, pb)
            if (m <= 60) continue
            val t = ((m - 60f) / 195f).coerceIn(0f, 1f)
            val k = t * t * (3f - 2f * t)
            r[i] = pr * k
            g[i] = pg * k
            b[i] = pb * k
            any = true
        }
        if (!any) return
        repeat(3) {
            boxBlur(r, sw, sh, 2)
            boxBlur(g, sw, sh, 2)
            boxBlur(b, sw, sh, 2)
        }
        val glow = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        val out = IntArray(n)
        for (i in 0 until n) {
            // cut the faint tail so the glow ends instead of lifting the whole screen off black
            val gr = (r[i] * 1.5f - 8f).coerceIn(0f, 255f).toInt()
            val gg = (g[i] * 1.5f - 8f).coerceIn(0f, 255f).toInt()
            val gb = (b[i] * 1.5f - 8f).coerceIn(0f, 255f).toInt()
            out[i] = -0x1000000 or (gr shl 16) or (gg shl 8) or gb
        }
        glow.setPixels(out, 0, sw, 0, 0, sw, sh)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            alpha = (strength.coerceIn(0f, 1f) * 0.42f * 255f).toInt()
        }
        Canvas(bmp).drawBitmap(glow, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), paint)
        glow.recycle()
    }

    /** One horizontal and one vertical box blur pass, edges clamped. */
    private fun boxBlur(a: FloatArray, w: Int, h: Int, rad: Int) {
        val tmp = FloatArray(maxOf(w, h))
        val span = (rad * 2 + 1).toFloat()
        for (y in 0 until h) {
            val o = y * w
            var sum = 0f
            for (k in -rad..rad) sum += a[o + k.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[x] = sum / span
                sum += a[o + (x + rad + 1).coerceIn(0, w - 1)] - a[o + (x - rad).coerceIn(0, w - 1)]
            }
            for (x in 0 until w) a[o + x] = tmp[x]
        }
        for (x in 0 until w) {
            var sum = 0f
            for (k in -rad..rad) sum += a[k.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                tmp[y] = sum / span
                sum += a[(y + rad + 1).coerceIn(0, h - 1) * w + x] - a[(y - rad).coerceIn(0, h - 1) * w + x]
            }
            for (y in 0 until h) a[y * w + x] = tmp[y]
        }
    }

    /**
     * Pushes dim pixels to pure black. Anything darker than the threshold switches off completely and the
     * band above it fades in along a smooth curve, so glows end softly. The band is dithered with a 4x4
     * ordered pattern, which stops long gradients from breaking into visible steps, and colour is kept
     * exactly (all three channels scale together), so a dimmed pink stays pink.
     */
    fun crush(bmp: Bitmap, level: Float) {
        // Squared, so the first half of the slider only trims faint haze and the top end is ruthless.
        val l = level.coerceIn(0f, 1f)
        val t = (l * l * 72f).coerceAtLeast(1f)
        val knee = t * 1.6f + 10f
        val w = bmp.width
        val row = IntArray(w)
        val bayer = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
        for (y in 0 until bmp.height) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            var changed = false
            for (x in 0 until w) {
                val p = row[x]
                val r = p shr 16 and 0xFF
                val g = p shr 8 and 0xFF
                val b = p and 0xFF
                val m = if (r > g) (if (r > b) r else b) else (if (g > b) g else b)
                if (m == 0 || m >= knee) continue
                changed = true
                // A fraction of a level either way, by position, decides which side of the edge a pixel falls on.
                val md = m + (bayer[(y and 3) * 4 + (x and 3)] - 7.5f) * 0.18f
                if (md <= t) {
                    row[x] = -0x1000000
                } else {
                    val f = ((md - t) / (knee - t)).coerceIn(0f, 1f)
                    val k = f * f * (3f - 2f * f)
                    row[x] = -0x1000000 or ((r * k).toInt() shl 16) or ((g * k).toInt() shl 8) or (b * k).toInt()
                }
            }
            if (changed) bmp.setPixels(row, 0, w, 0, y, w, 1)
        }
    }

    /** Share of pixels that are true black (every channel <= 3) — what an OLED panel switches off. */
    fun blackRatio(bmp: Bitmap): Float {
        val w = bmp.width
        val h = bmp.height
        val row = IntArray(w)
        var black = 0L
        for (y in 0 until h) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            for (p in row) {
                if ((p shr 16 and 0xFF) <= 3 && (p shr 8 and 0xFF) <= 3 && (p and 0xFF) <= 3) black++
            }
        }
        return black.toFloat() / (w.toLong() * h)
    }
}

object Styles {
    /** Styles shown in the app, grouped by world. */
    private val base: List<Style> = listOf(
        ChatPattern, StickerBomb, Kawaii, LineDoodle, NeonDoodle, Gouache, Chalk, SpaceDoodles, Gatti,
        LoneTree, KoiPond, MoonFisher, LineConstellation, OneLine, Contours, Orbits, Glance,
        Rooftops, Skyline, NightHighway,
        DataRain,
        PixelCastle, PixelQuest, PixelSunset, PixelGalaxy, PixelLighthouse,
        LanternFestival, Candles, Jellyfish, Fireflies,
    ) + NatureWorld.styles + GlitchWorld.styles + LabWorld.styles + WordsWorld.styles + SpaceWorld.styles + ArtWorld.styles

    /** Every style shown in the app: the regular ones, plus the Christmas ones while [ChristmasWindow] is open. */
    val all: List<Style> get() {
        val shown = shownCore
        if (!ChristmasWindow.visibleNow()) return shown
        val m = memo
        if (m != null && m.from === shown) return m.list
        return (shown + ChristmasStyles.all).also { memo = Memo(shown, it) }
    }

    private class Memo(val from: List<Style>, val list: List<Style>)
    @Volatile private var memo: Memo? = null

    /** Every regular style shown in the app; the hero cat only when its pictures are bundled. */
    private val shownCore: List<Style> get() = if (HeroPack.available) baseWithHero else base
    private val baseWithHero: List<Style> by lazy { base + HeroClub }

    /** Retired styles: hidden from browsing but still able to open saved favourites. */
    private val retired: List<Style> = listOf(
        Halo, Horizon, Silk, SuperCatStyle,
        Topographic, Mountains,
        SpectrumBars, CircularSpectrum, Oscilloscope,
        GlitchBlocks, PixelDrip, PixelHearts, Bokeh, LightTrails, NeonRain,
        GothMoonQueen, GothRavenLady, GothWanderer, Vinyl, Boombox, StudioMic,
        DoodleScatter, DoodlePattern, DoodleSpotlight, DoodleStickers,
        Aurora, MoonlitForest, MountainLake, NightBloom, GlitchBust, ErrorWindows,
        PixelSpace, PixelCity, PixelLandscape,
        // the whole "For Pixel" category was removed from browsing; saved favourites still open
        M3Bloom, M3Cookies, M3Waves, M3Pills, M3Arches, M3Blobs, M3Ribbons, M3Components, M3Aura, M3Overlap,
    )

    /** Retired ids that now open as their replacement. */
    private val aliases = mapOf("neon_dystopia" to "wet_street")

    /**
     * Sub-categories. Styles that share a label are browsed together; a style that is not
     * listed here is its own sub-category, under its own name. Used by the chips that
     * appear under a category so the feed can be narrowed without endless scrolling.
     */
    private val subcategories: Map<String, String> = mapOf(
        // Doodle
        "sticker_bomb" to "Sticker", "doodle_kawaii" to "Sticker", "doodle_lines" to "Lines", "doodle_chat" to "Lines", "doodle_neon" to "Lines",
        "gouache" to "Painted", "chalk" to "Chalk",
        // Art
        "art_mandala" to "Ornament", "art_rose_window" to "Ornament", "art_ridges" to "Lines", "art_waves" to "Lines", "art_bauhaus" to "Poster",
        // Minimal
        "lone_tree" to "Ink", "koi_pond" to "Ink", "moon_fisher" to "Ink",
        "line_constellation" to "Lines", "one_line" to "Lines", "contours" to "Lines", "orbits" to "Lines",
        "glance" to "Always-on",
        // Nature
        "aurora_night" to "Sky", "starry_pines" to "Sky", "moon_path" to "Water", "moonlit_peaks" to "Land",
        "fire_camp" to "Fire", "fire_embers" to "Fire", "fire_inferno" to "Fire", "fire_volcano" to "Fire", "fire_flame" to "Fire",
        "storm_strike" to "Lightning", "storm_cell" to "Lightning", 
        // Pixel Bits
        "pixel_castle" to "Games", "pixel_quest" to "Games", "pixel_sunset" to "Scenes", "pixel_planet" to "Games",
        "pixel_lighthouse" to "Scenes",
        // Glitch
        "data_rain" to "Signal", "wet_street" to "Cyberpunk", "source_code" to "Code", "code_diff" to "Code", "code_panic" to "Code", "code_hex" to "Code", "code_fall" to "Code",
        "code_poster" to "Code", "code_corrupt" to "Code", "code_build" to "Code",
        // For Pixel
        "m3_bloom" to "Shapes", "m3_cookies" to "Shapes", "m3_blobs" to "Shapes",
        "m3_waves" to "Flow", "m3_ribbons" to "Flow",
        "m3_pills" to "Pattern", "m3_arches" to "Pattern",
        "m3_components" to "Interface", "m3_aura" to "Glow", "m3_overlap" to "Glow",
        "gatti" to "Cats",
        // Christmas
        "christmas-snowfall" to "Snow", "christmas-snowfall-rich" to "Snow",
        "christmas-crystals" to "Crystals", "christmas-crystals-rich" to "Crystals", "christmas-frosted-crystal" to "Crystals",
        "space_doodles" to "Space",
    )

    /** True for any style the app can still draw, including retired ones. */
    fun known(id: String): Boolean = (aliases[id] ?: id).let { k -> shownCore.any { it.id == k } || retired.any { it.id == k } || ChristmasStyles.all.any { it.id == k } }

    /** Christmas styles resolve at any date, so saved favourites and shared links keep opening after the window closes. */
    fun byId(id: String): Style {
        val key = aliases[id] ?: id
        return shownCore.firstOrNull { it.id == key } ?: retired.firstOrNull { it.id == key } ?: ChristmasStyles.all.firstOrNull { it.id == key } ?: HeroClub.takeIf { key == it.id && HeroPack.ready } ?: shownCore[0]
    }
    fun of(category: Category): List<Style> = all.filter { it.category == category }

    /** The designs the Detail screen's Design row lists: like [of], but a Christmas style still sees its siblings after the window closes. */
    fun designsOf(category: Category): List<Style> = if (category == Category.CHRISTMAS) ChristmasStyles.all else of(category)

    /** The sub-category a style is browsed under. */
    fun subcategoryOf(style: Style): String = subcategories[style.id] ?: style.name

    /** The sub-categories within a category, in the order their styles are registered. */
    fun subcategories(category: Category): List<String> = of(category).map(::subcategoryOf).distinct()

    /** Styles in a category, narrowed to one sub-category when [subcategory] is given. */
    fun of(category: Category, subcategory: String?): List<Style> =
        of(category).filter { subcategory == null || subcategoryOf(it) == subcategory }

    /** Categories that currently have at least one style to show. */
    val categories: List<Category> get() = Category.entries.filter { c -> all.any { it.category == c } }
}
