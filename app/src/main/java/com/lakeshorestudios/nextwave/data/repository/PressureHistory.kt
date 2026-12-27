package com.lakeshorestudios.nextwave.data.repository

import com.lakeshorestudios.nextwave.data.models.PressureTrend

/**
 * Remembers the air pressure per location for 6 hours to derive its trend.
 */
class PressureHistory(private val now: () -> Long = System::currentTimeMillis) {

    private val entries = mutableMapOf<String, MutableList<Pair<Long, Int>>>()

    /**
     * Adds the current pressure and returns the trend since the oldest remembered value.
     */
    @Synchronized
    fun record(locationKey: String, pressure: Int): PressureTrend {
        val history = entries.getOrPut(locationKey) { mutableListOf() }
        history.add(now() to pressure)
        history.removeAll { it.first < now() - MAX_AGE_MS }

        val difference = pressure - history.first().second
        return when {
            difference > THRESHOLD_HPA -> PressureTrend.RISING
            difference < -THRESHOLD_HPA -> PressureTrend.FALLING
            else -> PressureTrend.STABLE
        }
    }

    private companion object {
        const val MAX_AGE_MS = 6 * 60 * 60 * 1000L
        const val THRESHOLD_HPA = 2
    }
}
