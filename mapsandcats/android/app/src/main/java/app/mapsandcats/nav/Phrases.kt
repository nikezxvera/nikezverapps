package app.mapsandcats.nav

import kotlin.math.roundToInt

/** What the driver reads and hears (ports of the web app's instr and fmtDist). */
object Phrases {
    fun instruction(s: Step): String {
        val road = if (s.name.isNotEmpty()) " onto ${s.name}" else ""
        return when (s.type) {
            "depart" -> "Head out" + if (s.name.isNotEmpty()) " on ${s.name}" else ""
            "arrive" -> "Arrive at your destination"
            "roundabout", "rotary" -> "Take the roundabout" + (if (s.exit > 0) ", exit ${s.exit}" else "") + road
            else -> when {
                s.modifier == "straight" || s.modifier.isEmpty() -> "Continue" + if (s.name.isNotEmpty()) " on ${s.name}" else " straight"
                s.modifier == "uturn" -> "Make a U-turn$road"
                s.modifier.startsWith("slight") -> "Bear ${s.modifier.removePrefix("slight ")}$road"
                else -> "Turn ${s.modifier}$road"
            }
        }
    }

    /** "300 m", "1.2 km", "14 km" */
    fun distance(m: Double): String {
        if (m < 1000) { val r = (m / 10).roundToInt() * 10; return "${if (r == 0) m.roundToInt() else r} m" }
        return if (m < 10000) "%.1f km".format(java.util.Locale.US, m / 1000) else "${(m / 1000).roundToInt()} km"
    }

    /** The same, written out for the voice. */
    fun spoken(m: Double): String = distance(m).replace(" m", " metres").replace(" km", " kilometres")
}
