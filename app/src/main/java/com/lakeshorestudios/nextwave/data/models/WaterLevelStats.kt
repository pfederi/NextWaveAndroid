package com.lakeshorestudios.nextwave.data.models

import java.time.LocalDate

/** Water level of a lake on one day */
data class WaterLevelPoint(val date: LocalDate, val levelMeters: Double)

/**
 * Key figures of a lake's water level history, in meters
 */
data class WaterLevelStats(
    val current: Double?,
    /** Long-term average, the same one the "-7 cm" labels compare with */
    val reference: Double?,
    /** Null unless the two latest levels are one day apart: not every lake has a level every day */
    val sinceYesterday: Double?,
    /**
     * Levels vary by centimeters around 400 m, so the chart shows only the range of the data
     * and the reference
     */
    val chartRange: ClosedFloatingPointRange<Double>
) {
    val toReference: Double? get() = if (current != null && reference != null) current - reference else null

    companion object {
        fun of(history: List<WaterLevelPoint>, reference: Double?): WaterLevelStats {
            val sorted = history.sortedBy { it.date }
            val last = sorted.lastOrNull()
            val previous = sorted.getOrNull(sorted.size - 2)
            val shown = sorted.map { it.levelMeters } + listOfNotNull(reference)
            val low = shown.minOrNull() ?: 0.0
            val high = shown.maxOrNull() ?: 0.0
            val padding = maxOf((high - low) * 0.15, 0.02)
            return WaterLevelStats(
                current = last?.levelMeters,
                reference = reference,
                sinceYesterday = if (last != null && previous?.date == last.date.minusDays(1)) {
                    previous?.let { last.levelMeters - it.levelMeters }
                } else null,
                chartRange = (low - padding)..(high + padding)
            )
        }
    }
}
