package com.lakeshorestudios.nextwave.data.api

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.lakeshorestudios.nextwave.data.models.FoilDock
import com.lakeshorestudios.nextwave.data.utils.readTextWithTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Foil Mates docks near a boat station, through next-wave-api. The partner key stays on the
 * server, which caches each station for 6 hours, the longest Foil Mates allows.
 */
class FoilDocksApiClient(
    private val fetch: suspend (url: String) -> String = { URL(it).readTextWithTimeout() },
    private val now: () -> Long = System::currentTimeMillis
) {
    private class Entry(val docks: List<FoilDock>, val loadedAt: Long)

    private val entries = ConcurrentHashMap<String, Entry>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    /**
     * Docks within 1 km of the station, closest first. Throws if they can't be loaded.
     */
    suspend fun getNearbyDocks(latitude: Double, longitude: Double): List<FoilDock> = withContext(Dispatchers.IO) {
        val url = String.format(Locale.US, "$FOIL_DOCKS_URL?lat=%.6f&lon=%.6f", latitude, longitude)
        locks.getOrPut(url) { Mutex() }.withLock {
            val cached = entries[url]?.takeIf { now() - it.loadedAt < CACHE_VALIDITY_MS }
            cached?.docks ?: parse(fetch(url)).also { entries[url] = Entry(it, now()) }
        }
    }

    private fun parse(json: String): List<FoilDock> =
        Gson().fromJson(json, FoilDocksResponse::class.java).docks.orEmpty()
            .map { dock ->
                FoilDock(
                    id = dock.id,
                    name = dock.name,
                    distance = dock.distance,
                    startTypes = dock.startTypes.orEmpty(),
                    hasParking = dock.parking ?: false,
                    hasWc = dock.wc ?: false,
                    spotUrl = dock.url?.takeIf { it.startsWith("https://") }
                )
            }
            .filter { it.distance <= FoilDock.NEARBY_RADIUS_METERS }
            .sortedBy { it.distance }

    companion object {
        private const val FOIL_DOCKS_URL = "https://api.nextwaveapp.ch/foil-docks"
        private const val CACHE_VALIDITY_MS = 6 * 60 * 60 * 1000L

        @Volatile
        private var instance: FoilDocksApiClient? = null

        fun getInstance(): FoilDocksApiClient {
            return instance ?: synchronized(this) {
                instance ?: FoilDocksApiClient().also { instance = it }
            }
        }
    }
}

/**
 * Response of next-wave-api GET /foil-docks (unchanged Foil Mates partner format)
 */
data class FoilDocksResponse(
    val docks: List<FoilDockResponse>? = null
)

data class FoilDockResponse(
    val id: String,
    val name: String,
    @SerializedName("distance_m")
    val distance: Double,
    @SerializedName("start_types")
    val startTypes: List<String>? = null,
    val parking: Boolean? = null,
    val wc: Boolean? = null,
    val url: String? = null
)
