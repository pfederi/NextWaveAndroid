package com.lakeshorestudios.nextwave.data.models

import java.util.Date

/**
 * Data class representing sunrise/sunset and twilight times
 */
data class SunTimes(
    val sunrise: Date,
    val sunset: Date,
    val civilTwilightBegin: Date,
    val civilTwilightEnd: Date
) {
    /**
     * Determine the daylight phase for a given time
     */
    fun getDaylightPhase(time: Date): DaylightPhase {
        return when {
            time.before(civilTwilightBegin) -> DaylightPhase.NIGHT
            time.before(sunrise) -> DaylightPhase.TWILIGHT
            time.before(sunset) -> DaylightPhase.DAY
            time.before(civilTwilightEnd) -> DaylightPhase.TWILIGHT
            else -> DaylightPhase.NIGHT
        }
    }
}

/**
 * Daylight phase enum
 */
enum class DaylightPhase {
    DAY,
    TWILIGHT,
    NIGHT
}
