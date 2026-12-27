package com.lakeshorestudios.nextwave.data.models

import java.util.Date

/**
 * Consecutive waves of a station that make a good surf session
 */
data class SurfSession(val waves: List<Departure>) {
    val start: Date get() = waves.first().departureDateTime
    val end: Date get() = waves.last().departureDateTime
    val durationMinutes: Int get() = ((end.time - start.time) / 60_000).toInt()
}

/**
 * Finds the best surf sessions of a day, with the same rules as iOS (WaveAnalyticsViewModel)
 */
object SurfSessions {
    private const val HOUR_MS = 60 * 60 * 1000L
    private const val MAX_GAP_MS = HOUR_MS
    private const val MIN_DURATION_MS = HOUR_MS
    private const val MAX_DURATION_MS = 2 * HOUR_MS
    private const val MIN_WAVES = 3
    private const val MAX_SESSIONS = 5

    /** Share of the score lost by a session entirely in twilight */
    private const val TWILIGHT_PENALTY = 0.8

    /**
     * The up to five best sessions, best first
     */
    fun best(departures: List<Departure>, sunTimes: SunTimes): List<SurfSession> {
        val waves = departures.sortedBy { it.departureDateTime }
        return waves.indices
            .mapNotNull { sessionFrom(waves.drop(it)) }
            .map { it to score(it, sunTimes) }
            .filter { (_, score) -> score > 0 }
            .sortedByDescending { (_, score) -> score }
            .take(MAX_SESSIONS)
            .map { (session, _) -> session }
    }

    /** The session starting with the first wave, or null if it is too short */
    private fun sessionFrom(waves: List<Departure>): SurfSession? {
        val start = waves.first().departureDateTime.time
        var last = start
        val session = waves.takeWhile { wave ->
            val time = wave.departureDateTime.time
            (time - last <= MAX_GAP_MS && time - start <= MAX_DURATION_MS).also { if (it) last = time }
        }
        return SurfSession(session).takeIf { session.size >= MIN_WAVES && last - start >= MIN_DURATION_MS }
    }

    private fun score(session: SurfSession, sunTimes: SunTimes): Double {
        if (session.end <= sunTimes.civilTwilightBegin || session.start >= sunTimes.civilTwilightEnd) return 0.0

        val quality = session.waves.sumOf(::waveQuality)
        val wavesPerHour = session.waves.size * 60.0 / session.durationMinutes
        return quality * (1 + wavesPerHour / 10) * (1 - shareBeforeSunriseOrAfterSunset(session, sunTimes) * TWILIGHT_PENALTY)
    }

    /** The ship matters most; without a known ship a wave counts least */
    private fun waveQuality(wave: Departure): Double = when (wave.shipName?.let(WaveRating::forShip)) {
        WaveRating.TIER1 -> 10.0
        WaveRating.TIER2 -> 5.0
        WaveRating.TIER3 -> 2.0
        null -> 1.0
    }

    private fun shareBeforeSunriseOrAfterSunset(session: SurfSession, sunTimes: SunTimes): Double {
        val start = session.start.time
        val end = session.end.time
        val beforeSunrise = (minOf(end, sunTimes.sunrise.time) - start).coerceAtLeast(0)
        val afterSunset = (end - maxOf(start, sunTimes.sunset.time)).coerceAtLeast(0)
        return (beforeSunrise + afterSunset).toDouble() / (end - start)
    }
}
