package app.mapsandcats.nav

import org.json.JSONObject

/** One manoeuvre on the route (OSRM "step"). lat/lon is where the manoeuvre happens. */
data class Step(
    val type: String, val modifier: String, val exit: Int, val name: String,
    val distance: Double, val lat: Double, val lon: Double,
)

/** A route: its line as [lon, lat] pairs, and the steps along it. */
class Route(val line: List<DoubleArray>, val steps: List<Step>, val distance: Double, val duration: Double) {
    companion object {
        /** Parses one entry of OSRM's "routes" array (geometries=geojson, steps=true). */
        fun parse(r: JSONObject): Route {
            val coords = r.getJSONObject("geometry").getJSONArray("coordinates")
            val line = List(coords.length()) { i -> coords.getJSONArray(i).let { doubleArrayOf(it.getDouble(0), it.getDouble(1)) } }
            val steps = ArrayList<Step>()
            val legs = r.getJSONArray("legs")
            for (l in 0 until legs.length()) {
                val st = legs.getJSONObject(l).getJSONArray("steps")
                for (i in 0 until st.length()) {
                    val s = st.getJSONObject(i); val m = s.getJSONObject("maneuver"); val loc = m.getJSONArray("location")
                    steps.add(Step(m.optString("type"), m.optString("modifier"), m.optInt("exit", 0), s.optString("name"),
                        s.optDouble("distance", 0.0), loc.getDouble(1), loc.getDouble(0)))
                }
            }
            return Route(line, steps, r.optDouble("distance"), r.optDouble("duration"))
        }
    }
}
