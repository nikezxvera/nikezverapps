package app.mapsandcats.nav

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** OSRM routing, the same public server and options as the web app (a custom server can be pushed from its settings). */
object Osrm {
    private const val PUBLIC = "https://router.project-osrm.org/route/v1/driving"

    class Failure(val code: String, val status: Int) : Exception("$code $status")

    /** Blocking: call from a background thread. Returns the best route, or throws. */
    fun route(server: String, fromLat: Double, fromLon: Double, toLat: Double, toLon: Double, avoidHighways: Boolean): Route {
        val base = if (server.isBlank()) PUBLIC else server.trim().trimEnd('/') + "/route/v1/driving"
        if (avoidHighways) {
            try { return fetch(base, fromLat, fromLon, toLat, toLon, "motorway") } catch (e: Failure) {
                if (e.code != "InvalidValue" && e.status != 400) throw e    // this server cannot exclude: fall through to the normal route
            }
        }
        return fetch(base, fromLat, fromLon, toLat, toLon, null)
    }

    private fun fetch(base: String, fromLat: Double, fromLon: Double, toLat: Double, toLon: Double, exclude: String?): Route {
        val url = "$base/$fromLon,$fromLat;$toLon,$toLat?overview=full&geometries=geojson&steps=true&alternatives=false" +
            (if (exclude != null) "&exclude=$exclude" else "")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "MapsAndCats-Android")
        val status = c.responseCode
        val body = (if (status >= 400) c.errorStream else c.inputStream)?.bufferedReader()?.use { it.readText() } ?: ""
        val j = try { JSONObject(body) } catch (e: Exception) { null }
        if (status >= 400 || j?.optString("code") != "Ok") throw Failure(j?.optString("code") ?: "", status)
        return Route.parse(j.getJSONArray("routes").getJSONObject(0))
    }
}
