package com.nikopick.zamoled.data

import java.time.LocalDate

/**
 * Purrcast's weather cats (reaction set) as shown on the Cat Club card. Purrcast says which state the weather is in. The 2026 festive
 * looks (season, Doomsday Week, Christmas Week) are retired: on 2 Jan 2027 the owner said Doom Claus should not return, and the cats
 * will follow festivals and weather from the shared festivals calendar instead.
 */
object WeatherCat {
    val TEXT = mapOf(
        "perfect" to "Purr-fect weather", "sunpatch" to "A sunny spot to lie in", "cozy" to "Cosy rain, stay in", "night" to "A quiet night",
        "fair" to "Fair weather", "partly" to "Sun and cloud", "sunny" to "Bright, shades on", "sunset" to "Golden hour",
        "rainbow" to "A rainbow after rain", "overcast" to "Grey and cloudy", "foggy" to "Foggy out", "breezy" to "A breezy day",
        "chilly" to "Chilly, wrap up", "angry" to "Weather alert", "sad" to "Drizzle", "rainy" to "Rain, no walkies",
        "storm" to "Stormy", "hot" to "Hot, drink water", "haze" to "Hazy air, mask up", "snowy" to "Snowing",
        "windy" to "Very windy", "disaster" to "Severe weather", "sleepy" to "Sleepy skies",
    )

    /** n normal. The s, d and x art stays in the app for now but is no longer picked. */
    @Suppress("UNUSED_PARAMETER")
    fun look(day: LocalDate): String = "n"

    fun file(state: String, day: LocalDate = LocalDate.now()) = "reactions/rx_${state}_${look(day)}.png"
}
