package app.mapsandcats

import android.content.Context
import org.json.JSONObject

/**
 * What the phone page tells the native side: saved places, recents and a few settings. Written whenever the page
 * saves; read by the car screen. (Goes away when the phone UI is native too.)
 */
object Env {
    private const val FILE = "mac_env"
    fun set(c: Context, json: String) { c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("json", json).apply() }
    private fun obj(c: Context): JSONObject = try { JSONObject(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("json", "{}")!!) } catch (e: Exception) { JSONObject() }
    fun placesJson(c: Context): String = obj(c).optJSONArray("places")?.toString() ?: "[]"
    fun osrm(c: Context): String = obj(c).optString("osrm", "")
    fun avoidHighways(c: Context): Boolean = obj(c).optBoolean("avoidHw", false)
    fun voiceOn(c: Context): Boolean = obj(c).optBoolean("voice", true)
}
