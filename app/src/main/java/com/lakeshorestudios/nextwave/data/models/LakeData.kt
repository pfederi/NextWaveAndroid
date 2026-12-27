package com.lakeshorestudios.nextwave.data.models

/**
 * Data class representing water temperature for a lake
 */
data class WaterTemperature(
    val lakeName: String,
    val temperature: Double,
    val lastUpdated: Long = System.currentTimeMillis()
)

/**
 * Data class representing water level for a lake
 */
data class WaterLevel(
    val lakeName: String,
    val level: String,
    val temperature: Double? = null,
    val lastUpdated: Long = System.currentTimeMillis()
)

/**
 * Combined lake environmental data for UI display
 */
data class LakeEnvironmentData(
    val waterTemperature: Double? = null,
    val waterLevel: String? = null,
    val waterLevelDifference: String? = null,
    val sunTimes: SunTimes? = null
)

/**
 * Wetsuit thickness recommendation based on water temperature.
 * Based on Quiksilver wetsuit thickness guide.
 * Rule: if air + water < 30°C, go one size thicker.
 * Returns e.g. "3/2" or null if too warm for a wetsuit.
 */
fun getWetsuitThickness(waterTemp: Double, airTemp: Double? = null): String? {
    var adjusted = waterTemp

    // If air + water < 30°C, simulate lower water temp for thicker suit
    if (airTemp != null && (airTemp + waterTemp) < 30) {
        adjusted = waterTemp - 3
    }

    return when {
        adjusted >= 23 -> null      // Too warm
        adjusted >= 18 -> "0.5-2"
        adjusted >= 15 -> "3/2"
        adjusted >= 12 -> "4/3"
        adjusted >= 10 -> "5/4"
        else -> "6/5"
    }
}

/**
 * Average water levels for Swiss lakes (in meters above sea level), same values as iOS
 * (Lake.referenceLevels). Keys are the lake names in stations.json.
 */
object AverageWaterLevels {
    private val levels = mapOf(
        "Zürichsee" to 405.94,
        "Vierwaldstättersee" to 433.57,
        "Bodensee" to 395.60,
        "Lac Léman" to 372.05,
        "Thunersee" to 557.66,
        "Brienzersee" to 563.77,
        "Lago Maggiore" to 193.49,
        "Lago di Lugano" to 270.47,
        "Bielersee" to 429.25,
        "Neuenburgersee" to 429.29,
        "Murtensee" to 429.30,
        "Zugersee" to 413.57,
        "Walensee" to 419.03,
        "Hallwilersee" to 448.66,
        "Aegerisee" to 723.76,
        "Greifensee" to 435.10
    )

    /**
     * Difference between a level like "405.87 m.ü.M." and the lake's average, e.g. "-7 cm".
     * Null if the level or the average is unknown.
     */
    fun difference(lakeName: String, level: String?): String? {
        val average = levels[lakeName] ?: return null
        val current = level?.substringBefore(' ')?.toDoubleOrNull() ?: return null
        return formatDifference(current - average)
    }

    fun average(lakeName: String): Double? = levels[lakeName]

    /** Whole centimeters with a sign: "+7 cm", "-7 cm" or "±0 cm" */
    fun formatDifference(meters: Double): String {
        val centimeters = Math.round(meters * 100)
        return when {
            centimeters > 0 -> "+$centimeters cm"
            centimeters < 0 -> "$centimeters cm"
            else -> "±0 cm"
        }
    }
}
