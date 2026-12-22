package com.nikopick.zamoled.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The shared repository's release list. It holds several apps, so a release is found by its tag, looking at a second page when
 * the first is full of the others. The old address is only tried when the new one fails.
 */
object Releases {
    val OWNERS = listOf("nikezxvera", "VK-VfX")
    private const val PER_PAGE = 50
    private const val PAGES = 2

    /** The newest published release whose tag starts with [tagPrefix], or null when there is none. Throws when neither address answers. */
    fun newest(tagPrefix: String, load: (String) -> String = ::get): JSONObject? {
        var failed: Exception? = null
        for (owner in OWNERS) {
            try {
                for (page in 1..PAGES) {
                    val all = JSONArray(load("https://api.github.com/repos/$owner/nikezverapps/releases?per_page=$PER_PAGE&page=$page"))
                    for (i in 0 until all.length()) {
                        val r = all.getJSONObject(i)
                        if (r.optString("tag_name").startsWith(tagPrefix) && !r.optBoolean("draft") && !r.optBoolean("prerelease")) return r
                    }
                    if (all.length() < PER_PAGE) break
                }
                return null
            } catch (e: Exception) {
                failed = e
            }
        }
        throw failed ?: IOException("No address answered")
    }

    fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
