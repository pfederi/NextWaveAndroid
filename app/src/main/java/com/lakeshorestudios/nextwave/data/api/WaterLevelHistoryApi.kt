package com.lakeshorestudios.nextwave.data.api

import com.lakeshorestudios.nextwave.data.models.WaterLevelPoint
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Daily water levels per lake, shared with iOS. Mirrors iOS API/WaterLevelHistoryAPI.swift. */
object WaterLevelHistoryApi {

    @Serializable
    private data class LevelRow(
        @SerialName("date") val date: String,
        @SerialName("level_m") val levelMeters: Double
    )

    /** Levels of the last [days] days including today, oldest first; days can be missing. */
    suspend fun history(lakeName: String, days: Long = 40): List<WaterLevelPoint> {
        SupabaseManager.ensureSession()
        return SupabaseManager.client.postgrest["lake_water_levels"]
            .select(Columns.list("date", "level_m")) {
                filter {
                    eq("lake_name", serverLakeName(lakeName))
                    gte("date", LocalDate.now().minusDays(days - 1).toString())
                }
                order("date", Order.ASCENDING)
            }
            .decodeList<LevelRow>()
            .map { WaterLevelPoint(LocalDate.parse(it.date), it.levelMeters) }
    }
}
