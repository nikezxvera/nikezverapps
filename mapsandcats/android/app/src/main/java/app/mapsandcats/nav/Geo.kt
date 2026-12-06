package app.mapsandcats.nav

import kotlin.math.*

/** Plain geometry helpers (a port of the web app's dist, bearingDeg and distToSeg). Pure Kotlin so it can be unit-tested on a laptop. */
object Geo {
    const val R = 6371000.0
    private fun rad(d: Double) = d * PI / 180

    fun dist(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = rad(lat2 - lat1); val dLon = rad(lon2 - lon1)
        val h = sin(dLat / 2).pow(2) + cos(rad(lat1)) * cos(rad(lat2)) * sin(dLon / 2).pow(2)
        return 2 * R * asin(sqrt(h))
    }

    fun bearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val y = sin(rad(lon2 - lon1)) * cos(rad(lat2))
        val x = cos(rad(lat1)) * sin(rad(lat2)) - sin(rad(lat1)) * cos(rad(lat2)) * cos(rad(lon2 - lon1))
        return (atan2(y, x) * 180 / PI + 360) % 360
    }

    /** Metres from point p to the segment a-b (flat-earth, fine at street scale). */
    fun distToSeg(pLat: Double, pLon: Double, aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
        val k = cos(rad(pLat)) * 111320; val m = 110540.0
        val px = (pLon - aLon) * k; val py = (pLat - aLat) * m
        val bx = (bLon - aLon) * k; val by = (bLat - aLat) * m
        val l = bx * bx + by * by
        val t = if (l > 0) ((px * bx + py * by) / l).coerceIn(0.0, 1.0) else 0.0
        return hypot(px - t * bx, py - t * by)
    }

    fun angDiff(a: Double, b: Double): Double = ((b - a + 540) % 360) - 180
}
