package app.mapsandcats.nav

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Drives a real OSRM route (Kuala Lumpur, 3.2 km, 10 steps) the way a car would and checks the guidance. */
class GuidanceTest {
    private val route: Route = Route.parse(
        JSONObject(javaClass.getResource("/osrm-kl.json")!!.readText()).getJSONArray("routes").getJSONObject(0))

    /** A point `m` metres along the route line. */
    private fun pointAt(m: Double): DoubleArray {
        var left = m
        for (i in 0 until route.line.size - 1) {
            val a = route.line[i]; val b = route.line[i + 1]
            val seg = Geo.dist(a[1], a[0], b[1], b[0])
            if (left <= seg || i == route.line.size - 2) { val t = if (seg > 0) (left / seg).coerceIn(0.0, 1.0) else 0.0; return doubleArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t) }
            left -= seg
        }
        return route.line.last()
    }

    @Test fun drivingTheWholeRouteVisitsEveryStepOnceAndArrives() {
        val g = Guidance(route)
        var d = 0.0; var t = 1_000_000L; var lastIdx = 0; var arrived = false
        val said = ArrayList<String>()
        while (d <= g.routeLen + 20 && !arrived) {
            val p = pointAt(d)
            val u = g.onFix(Fix(p[1], p[0], 8.0, 14.0, t))
            assertFalse("never off route while on the line (at ${d.toInt()} m)", u.offRoute)
            assertTrue("snapped at ${d.toInt()} m", u.snapped)
            assertTrue("step index never goes back", u.stepIdx >= lastIdx)
            lastIdx = u.stepIdx; said += u.say; arrived = u.arrived
            d += 14.0; t += 1000
        }
        assertTrue("arrives", arrived)
        assertEquals("reaches the last step", route.steps.size - 2, lastIdx)
        assertTrue("says something for each manoeuvre: $said", said.size >= route.steps.size - 1)
        assertEquals("no line is spoken twice in a row", said.size, said.zipWithNext().count { it.first != it.second } + 1)
        assertTrue("first heads-up names the first turn", said.first().contains("slight left") || said.first().contains("Bear left"))
        assertEquals("You have arrived.", said.last())
    }

    @Test fun etaAndRestShrinkAsYouDrive() {
        val g = Guidance(route)
        val a = pointAt(100.0); val b = pointAt(1500.0)
        val u1 = g.onFix(Fix(a[1], a[0], 8.0, 14.0, 1000))
        val u2 = g.onFix(Fix(b[1], b[0], 8.0, 14.0, 60000))
        assertTrue(u2.restM < u1.restM - 1000)
        assertTrue(u2.etaSecs < u1.etaSecs)
        assertEquals(g.routeLen - 100.0, u1.restM, 15.0)
    }

    @Test fun leavingTheRouteTriggersAReroute() {
        val g = Guidance(route)
        val p = pointAt(400.0)
        g.onFix(Fix(p[1], p[0], 8.0, 14.0, 1000))
        val away = Fix(p[1] + 0.0025, p[0], 8.0, 14.0, 2000)   // about 280 m north of the road
        assertFalse(g.onFix(away).offRoute)
        assertFalse(g.onFix(away.copy(timeMs = 3000)).offRoute)
        assertTrue("third bad fix reroutes", g.onFix(away.copy(timeMs = 4000)).offRoute)
    }

    @Test fun aSingleBadFixIsIgnored() {
        val g = Guidance(route)
        val p = pointAt(400.0); val q = pointAt(420.0)
        g.onFix(Fix(p[1], p[0], 8.0, 14.0, 1000))
        assertFalse(g.onFix(Fix(p[1] + 0.0025, p[0], 8.0, 14.0, 2000)).offRoute)
        assertFalse(g.onFix(Fix(q[1], q[0], 8.0, 14.0, 3000)).offRoute)
    }

    @Test fun phrasesMatchTheWebApp() {
        assertEquals("300 m", Phrases.distance(304.0)); assertEquals("1.2 km", Phrases.distance(1180.0)); assertEquals("14 km", Phrases.distance(14000.0))
        assertEquals("In 200 metres, Turn left onto Jalan Ampang".lowercase(), "In ${Phrases.spoken(200.0)}, Turn left onto Jalan Ampang".lowercase())
        assertEquals("Turn left onto Jalan Ampang", Phrases.instruction(Step("turn", "left", 0, "Jalan Ampang", 0.0, 0.0, 0.0)))
        assertEquals("Bear left onto X", Phrases.instruction(Step("turn", "slight left", 0, "X", 0.0, 0.0, 0.0)))
        assertEquals("Take the roundabout, exit 2 onto X", Phrases.instruction(Step("roundabout", "right", 2, "X", 0.0, 0.0, 0.0)))
    }
}
