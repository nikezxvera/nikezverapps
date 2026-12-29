import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.nikopick.zamoled.gen.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Draws every Doodle Wall illustration on one sheet. Run with -Dpreview.flash=1. */
@RunWith(RobolectricTestRunner::class)
class FlashSheet {
    @Test
    fun sheet() {
        if (System.getProperty("preview.flash") != "1") return
        val icons = FlashArt.icons
        val cols = 7
        val cell = 180
        val rows = (icons.size + cols - 1) / cols
        val bmp = Bitmap.createBitmap(cols * cell, rows * cell, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        val s = Scene(c, cols * cell.toFloat(), rows * cell.toFloat(), kotlin.random.Random(1), Palettes.byId("hue"), 1f, Noise(1L))
        icons.forEachIndexed { i, icon ->
            val x = (i % cols) * cell + cell / 2f
            val y = (i / cols) * cell + cell / 2f
            val size = cell * 0.42f
            s.unit(x, y, size, 0f) { icon(Pen(s, Color.WHITE, 2.5f / size, null)) }
        }
        File(System.getProperty("preview.out")!!).apply { mkdirs() }.resolve("flash_sheet.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
