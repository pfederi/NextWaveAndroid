package com.lakeshorestudios.nextwave.data.api

import android.util.Log
import com.google.gson.Gson
import com.lakeshorestudios.nextwave.data.models.WaterTemperature
import com.lakeshorestudios.nextwave.data.utils.readTextWithTimeout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.URL

/**
 * Simulated surface water temperatures from Alplakes (Eawag), through next-wave-api.
 * Alplakes limits requests per client, so only the server asks Alplakes (every 3 hours)
 * and the app loads all lakes with a single request.
 */
class LakeTemperaturesApiClient(
    private val fetch: suspend () -> String = { URL(LAKE_TEMPERATURES_URL).readTextWithTimeout() },
    private val now: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()
    private var temperatures: Map<String, WaterTemperature> = emptyMap()
    private var nextFetchAt = 0L

    /**
     * Current surface temperature of a lake, or null if Alplakes does not cover it or
     * nothing could be loaded yet. Keeps the last known values when the server fails.
     */
    suspend fun getWaterTemperature(lakeName: String): WaterTemperature? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (now() >= nextFetchAt) refresh()
            temperatures[serverLakeName(lakeName)]
        }
    }

    private suspend fun refresh() {
        try {
            temperatures = parse(fetch())
            nextFetchAt = now() + CACHE_VALIDITY_MS
            Log.d(TAG, "Loaded temperatures for ${temperatures.size} lakes")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            nextFetchAt = now() + RETRY_DELAY_MS
            Log.e(TAG, "Error fetching lake temperatures: ${e.message}")
        }
    }

    private fun parse(json: String): Map<String, WaterTemperature> {
        val lakes = Gson().fromJson(json, LakeTemperaturesResponse::class.java).lakes.orEmpty()
        return lakes.mapNotNull { lake ->
            lake.temperature?.let { temperature ->
                lake.name to WaterTemperature(
                    lakeName = lake.name,
                    temperature = Math.round(temperature * 10.0) / 10.0,
                    lastUpdated = now()
                )
            }
        }.toMap()
    }

    companion object {
        private const val TAG = "LakeTemperatures"
        private const val LAKE_TEMPERATURES_URL = "https://api.nextwaveapp.ch/lake-temperatures"
        private const val CACHE_VALIDITY_MS = 60 * 60 * 1000L // 1 hour
        private const val RETRY_DELAY_MS = 30 * 1000L

        @Volatile
        private var instance: LakeTemperaturesApiClient? = null

        fun getInstance(): LakeTemperaturesApiClient {
            return instance ?: synchronized(this) {
                instance ?: LakeTemperaturesApiClient().also { instance = it }
            }
        }
    }
}

/**
 * Response of next-wave-api GET /lake-temperatures
 */
data class LakeTemperaturesResponse(
    val lakes: List<LakeTemperature>? = null
)

data class LakeTemperature(
    val name: String,
    val temperature: Double? = null
)
