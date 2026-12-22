package app.mapsandcats

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import kotlin.concurrent.thread

/** The car map's style file, kept on the phone so the map opens with its roads even before the network answers. */
internal object CarStyle {
    const val URL = "https://tiles.openfreemap.org/styles/dark"
    private fun file(c: Context) = File(c.filesDir, "car-style.json")

    fun kept(c: Context): String? = try { file(c).takeIf { it.length() > 1000 }?.readText()?.takeIf { it.trimStart().startsWith("{") } } catch (e: Exception) { null }

    fun refresh(c: Context) {
        if (System.currentTimeMillis() - file(c).lastModified() < 7 * 86_400_000L) return
        thread(name = "car-style") {
            try {
                val con = java.net.URL(URL).openConnection() as HttpURLConnection
                con.connectTimeout = 10_000; con.readTimeout = 15_000
                val body = con.inputStream.use { it.readBytes() }
                if (con.responseCode == 200 && body.size > 1000) { val t = File(c.filesDir, "car-style.tmp"); t.writeBytes(body); t.renameTo(file(c)) }
            } catch (e: Exception) { Diag.log(c, "car-style", e.toString()) }
        }
    }
}
