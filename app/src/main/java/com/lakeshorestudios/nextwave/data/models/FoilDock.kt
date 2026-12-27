package com.lakeshorestudios.nextwave.data.models

import java.util.Locale

/**
 * A pumpfoil dock (spot) from the Foil Mates partner API near a boat station
 */
data class FoilDock(
    val id: String,
    val name: String,
    /** Meters from the station */
    val distance: Double,
    /** "drop", "running", "static", "frog"; may be empty */
    val startTypes: List<String> = emptyList(),
    val hasParking: Boolean = false,
    val hasWc: Boolean = false,
    /** Opens the spot in the Foil Mates app, or its web page without the app */
    val spotUrl: String? = null
) {
    val formattedDistance: String get() = formatDistance(distance)

    /** Chips shown under the dock name: start types first, then infrastructure */
    val featureLabels: List<String>
        get() = startTypes.mapNotNull(::startTypeLabel) +
            listOfNotNull("Parking".takeIf { hasParking }, "WC".takeIf { hasWc })

    companion object {
        /** next-wave-api asks Foil Mates for this same radius; a larger one needs a server change */
        const val NEARBY_RADIUS_METERS = 1_000.0

        private fun startTypeLabel(code: String): String? = when (code) {
            "frog" -> "Frog start"
            "static" -> "Static start"
            "running" -> "Running start"
            "drop" -> "Drop start"
            else -> null
        }

        /** "280 m" below one kilometer (rounded to 10 m), "1.9 km" above */
        fun formatDistance(meters: Double): String =
            if (meters < 995) "${Math.round(meters / 10) * 10} m"
            else String.format(Locale.US, "%.1f km", meters / 1000)
    }
}
