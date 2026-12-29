import android.graphics.Bitmap
import com.nikopick.zamoled.gen.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.security.MessageDigest

/** Checks that every tool the Customize sheet offers for a style really changes the picture. Run with -Dpreview.audit=1. */
@RunWith(RobolectricTestRunner::class)
class ToolsAudit {
    private fun hash(spec: WallpaperSpec): String {
        val bmp = Renderer.render(spec, 180, 390)
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        val md = MessageDigest.getInstance("MD5")
        val buf = java.nio.ByteBuffer.allocate(px.size * 4)
        buf.asIntBuffer().put(px)
        return md.digest(buf.array()).joinToString("") { "%02x".format(it) }
    }

    @Test
    fun audit() {
        if (System.getProperty("preview.audit") != "1") return
        CodeSource.init(File("../../app/src/main/java/com/nikopick/zamoled/gen"))
        val only = System.getProperty("preview.only").orEmpty().split(",").filter { it.isNotBlank() }
        val styles = if (only.isNotEmpty()) only.map { Styles.byId(it) } else (Styles.all + ChristmasStyles.all).distinctBy { it.id }
        val seeds = listOf(11L, 222L, 3333L, 44444L)
        val problems = ArrayList<String>()
        for (style in styles) {
            for (seed in seeds) {
                val base = WallpaperSpec(style.id, seed * -7046029254386353131L + 12345L)
                try {
                    style.arrangements?.filter { it != DoodleLayout.AUTO }?.let { ls ->
                        val hs = ls.associate { it.id to hash(base.copy(layoutId = it.id)) }
                        val groups = hs.entries.groupBy({ it.value }, { it.key }).values.filter { it.size > 1 }
                        groups.forEach { problems.add("${style.id} seed=$seed ARRANGEMENT same picture for ${it.joinToString("/")}") }
                    }
                    if (style.usesPalette) {
                        val ps = Palettes.choicesFor(style).take(4).map { it.id }
                        val hs = ps.map { hash(base.copy(paletteId = it)) }
                        if (hs.distinct().size < hs.size) problems.add("${style.id} seed=$seed COLOR some palettes give the same picture")
                    }
                    if (style.usesDetail) {
                        if (hash(base.copy(density = 0.6f)) == hash(base.copy(density = 1.8f))) problems.add("${style.id} seed=$seed DETAIL no change")
                    }
                    if (!style.widgetSafe && hash(base) == hash(base.copy(safe = true))) problems.add("${style.id} seed=$seed SAFE no change")
                    if (hash(base) == hash(base.copy(black = 0.85f))) problems.add("${style.id} seed=$seed BLACK no change")
                    val words = if (style.usesText) base.copy(text = "Stay curious") else base.copy(text = "Stay curious", over = true)
                    if (hash(base) == hash(words)) problems.add("${style.id} seed=$seed WORDS no change")
                } catch (e: Throwable) {
                    problems.add("${style.id} seed=$seed FAIL ${e::class.simpleName}: ${e.message}")
                }
            }
            println("done ${style.id}")
        }
        println("==== PROBLEMS (${problems.size}) ====")
        problems.forEach { println(it) }
        File(System.getProperty("preview.out")!!).apply { mkdirs() }.resolve("audit.txt").writeText(problems.joinToString("\n"))
    }
}
