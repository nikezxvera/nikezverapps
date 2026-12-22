package app.mapsandcats.nav

import kotlin.math.max
import kotlin.math.min

/** A GPS fix. speed is in metres per second (0 when unknown). */
data class Fix(val lat: Double, val lon: Double, val acc: Double, val speed: Double, val timeMs: Long)

/** Where the driver is on the route and what to tell them. Produced once per fix. */
class Update(
    val snapped: Boolean, val lat: Double, val lon: Double, val heading: Double,
    val stepIdx: Int, val next: Step, val after: Step?,
    val toNext: Double, val restM: Double, val etaSecs: Double,
    val line: List<DoubleArray>,          // the route still ahead, [lon, lat] pairs
    val say: List<String>,                // spoken this fix, in order
    val offRoute: Boolean,                // reroute now
    val arrived: Boolean,
)

/**
 * Turn-by-turn for one route: snap the GPS fix to the road line, step through the manoeuvres, decide when to
 * speak, spot when the driver has left the route. A port of the web app's snapToRoute and navTick, with the same
 * thresholds, so the car behaves as the phone page does.
 */
class Guidance(val route: Route, private val foot: Boolean = false) {
    private val line = route.line
    private val steps = route.steps
    private val cum = DoubleArray(line.size)
    private val stepAt = DoubleArray(steps.size)
    val routeLen: Double
    private var snapIdx = -1
    private var snapAlong = 0.0
    private var idx = 0
    private var off = 0
    private val said = HashSet<String>()
    private var t0 = 0L
    private var a0 = 0.0
    private var lastHeading = 0.0

    init {
        for (i in 1 until line.size) cum[i] = cum[i - 1] + Geo.dist(line[i - 1][1], line[i - 1][0], line[i][1], line[i][0])
        routeLen = if (line.isNotEmpty() && cum.last() > 0) cum.last() else max(1.0, route.distance)
        val sum = steps.sumOf { it.distance }.let { if (it > 0) it else routeLen }
        val k = routeLen / sum
        var a = 0.0
        for (i in steps.indices) { stepAt[i] = a * k; a += steps[i].distance }   // metres along the route where each step begins
    }

    private class Snap(val idx: Int, val d: Double, val lat: Double, val lon: Double, val along: Double)

    private fun snap(f: Fix): Snap? {
        val n = line.size; if (n < 2) return null
        val from = if (snapIdx >= 0) max(0, snapIdx - 3) else 0
        val to = if (snapIdx >= 0) min(n - 2, snapIdx + 60) else n - 2
        val k = Math.cos(Math.toRadians(f.lat)) * 111320; val m = 110540.0
        var best: Snap? = null
        for (i in from..to) {
            val a = line[i]; val b = line[i + 1]
            val px = (f.lon - a[0]) * k; val py = (f.lat - a[1]) * m
            val bx = (b[0] - a[0]) * k; val by = (b[1] - a[1]) * m
            val l = bx * bx + by * by
            val t = if (l > 0) ((px * bx + py * by) / l).coerceIn(0.0, 1.0) else 0.0
            val d = Math.hypot(px - t * bx, py - t * by)
            if (best == null || d < best.d) best = Snap(i, d, a[1] + (b[1] - a[1]) * t, a[0] + (b[0] - a[0]) * t, cum[i] + (cum[i + 1] - cum[i]) * t)
        }
        val b = best ?: return null
        if (b.d > max(30.0, f.acc * 1.3)) { snapIdx = -1; return null }   // off the road: raw position, rerouting takes over
        val along = if (snapIdx >= 0 && b.along < snapAlong) snapAlong else b.along   // never slide backwards
        snapIdx = b.idx; snapAlong = along
        return Snap(b.idx, b.d, b.lat, b.lon, along)
    }

    private var lastSeg = 0
    private fun nearest(f: Fix, from: Int, to: Int): Double {
        var best = Double.MAX_VALUE
        for (i in from..to) {
            val d = Geo.distToSeg(f.lat, f.lon, line[i][1], line[i][0], line[i + 1][1], line[i + 1][0])
            if (d < best) { best = d; lastSeg = i }
            if (best < 15) break
        }
        return best
    }

    private fun headingAt(s: Snap): Double {
        var j = s.idx + 1
        while (j < line.size - 1 && cum[j] < s.along + 14) j++
        return Geo.bearing(s.lat, s.lon, line[j][1], line[j][0])
    }

    fun onFix(f: Fix): Update {
        val sn = snap(f)
        val last = steps.size - 1
        val dNext: Double; val rest: Double
        if (sn != null) {
            while (idx + 1 < steps.size && sn.along >= stepAt[idx + 1] - 12) idx++
            dNext = max(0.0, stepAt[min(idx + 1, last)] - sn.along); rest = max(0.0, routeLen - sn.along)
        } else {
            while (idx + 1 < steps.size && Geo.dist(f.lat, f.lon, steps[idx + 1].lat, steps[idx + 1].lon) < 25) idx++
            val nx = steps[min(idx + 1, last)]
            dNext = Geo.dist(f.lat, f.lon, nx.lat, nx.lon)
            rest = steps.drop(idx + 2).sumOf { it.distance } + dNext
        }
        val next = steps[min(idx + 1, last)]
        val after = steps.getOrNull(idx + 2)
        val say = ArrayList<String>()
        val arrived = next.type == "arrive" && dNext < 25

        // arrival time from the route, nudged by how fast the driver has really been going
        val routeAvg = (route.distance.takeIf { it > 0 } ?: routeLen) / max(1.0, route.duration)
        var secs = rest / routeAvg
        if (sn != null) {
            if (t0 == 0L) { t0 = f.timeMs; a0 = sn.along }
            val el = (f.timeMs - t0) / 1000.0; val done = sn.along - a0
            if (el > 90 && done > 300) { val ratio = ((done / el) / routeAvg).coerceIn(0.6, 1.4); secs /= (0.6 * ratio + 0.4) }
        }

        if (arrived) say.add("You have arrived.")
        else {
            // voice: one heads-up, one "now"
            val v = f.speed
            val far = if (foot) 80.0 else max(200.0, min(1000.0, v * 20))
            val near = if (foot) 25.0 else max(50.0, min(140.0, v * 5))
            val early = if (!foot && v > 20) 2000.0 else 0.0
            val kf = "${idx}f"; val kn = "${idx}n"; val ke = "${idx}e"
            val ins = Phrases.instruction(next)
            if (early > 0 && dNext < early && dNext > far + 300 && said.add(ke)) say.add("In ${Phrases.spoken(dNext)}, $ins")
            if (dNext < near && !said.contains(kn)) { said.add(kn); said.add(kf); say.add(ins) }
            else if (dNext < far && said.add(kf)) say.add("In ${Phrases.spoken(dNext)}, $ins")
        }

        // off-route: farther than max(60 m, 1.5x GPS accuracy) from the line for 3 good fixes in a row
        // The 40 pieces of road around the last place are looked at first; the whole line only when none of them is close.
        var minD = nearest(f, max(0, lastSeg - 40), min(line.size - 2, lastSeg + 40))
        if (minD > 60) minD = nearest(f, 0, line.size - 2)
        val lim = max(60.0, f.acc * 1.5)
        off = if (minD > lim && f.acc <= 100) off + 1 else 0
        val offRoute = off >= 3 && !arrived
        if (offRoute) off = 0

        val lat = sn?.lat ?: f.lat; val lon = sn?.lon ?: f.lon
        if (sn != null) lastHeading = headingAt(sn)
        val ahead: List<DoubleArray> =
            if (sn != null) listOf(doubleArrayOf(sn.lon, sn.lat)) + line.subList(sn.idx + 1, line.size) else line
        return Update(sn != null, lat, lon, lastHeading, idx, next, after, dNext, rest, secs, ahead, say, offRoute, arrived)
    }
}
