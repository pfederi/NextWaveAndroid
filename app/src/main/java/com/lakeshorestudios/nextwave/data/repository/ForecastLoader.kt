package com.lakeshorestudios.nextwave.data.repository

import com.lakeshorestudios.nextwave.data.models.ForecastResponse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads the 5-day forecast of a station once and shares it between current weather,
 * tomorrow's forecast and every departure, instead of one identical request each.
 */
class ForecastLoader(
    private val fetch: suspend (latitude: Double, longitude: Double) -> ForecastResponse,
    private val now: () -> Long = System::currentTimeMillis
) {
    private class Entry(val forecast: ForecastResponse, val loadedAt: Long)

    private val entries = ConcurrentHashMap<Pair<Double, Double>, Entry>()
    private val locks = ConcurrentHashMap<Pair<Double, Double>, Mutex>()

    suspend fun getForecast(latitude: Double, longitude: Double): ForecastResponse {
        val key = latitude to longitude
        return locks.getOrPut(key) { Mutex() }.withLock {
            val cached = entries[key]?.takeIf { now() - it.loadedAt < CACHE_VALIDITY_MS }
            cached?.forecast ?: fetch(latitude, longitude).also { entries[key] = Entry(it, now()) }
        }
    }

    fun clear() = entries.clear()

    private companion object {
        const val CACHE_VALIDITY_MS = 5 * 60 * 1000L // the server refreshes every 30 minutes
    }
}
