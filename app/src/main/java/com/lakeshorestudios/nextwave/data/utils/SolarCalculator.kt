package com.lakeshorestudios.nextwave.data.utils

import com.lakeshorestudios.nextwave.data.models.SunTimes
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Sunrise, sunset and civil twilight computed on the device (sunrise equation,
 * accurate to about a minute), so no web service is needed for sun times.
 * Port of the iOS SolarCalculator.
 */
object SolarCalculator {
    private const val JULIAN_DAY_OF_2000 = 2451545.0       // 2000-01-01 12:00 UTC
    private const val JULIAN_DAY_OF_UNIX_EPOCH = 2440587.5 // 1970-01-01 00:00 UTC
    private const val SECONDS_PER_DAY = 86400.0
    private const val OBLIQUITY = 23.4397                  // Earth's axial tilt, degrees

    /** Sun altitude at sunrise/sunset: refraction plus the sun's radius */
    private const val SUNRISE_ALTITUDE = -0.833

    /** Sun altitude at the start/end of civil twilight */
    private const val CIVIL_TWILIGHT_ALTITUDE = -6.0

    /**
     * Sun times for the calendar day that contains [date] in [zone]
     */
    fun sunTimes(date: Date, latitude: Double, longitude: Double, zone: ZoneId): SunTimes {
        val localNoon = date.toInstant().atZone(zone).toLocalDate().atTime(LocalTime.NOON).atZone(zone)

        // Day number since 2000-01-01, then the mean solar noon at this longitude
        val julianDay = localNoon.toEpochSecond() / SECONDS_PER_DAY + JULIAN_DAY_OF_UNIX_EPOCH
        val dayNumber = (julianDay - JULIAN_DAY_OF_2000 + 0.0008).roundToLong()
        val meanSolarNoon = dayNumber - longitude / 360

        val meanAnomaly = (357.5291 + 0.98560028 * meanSolarNoon).mod(360.0)
        val center = 1.9148 * sinDegrees(meanAnomaly) +
            0.0200 * sinDegrees(2 * meanAnomaly) +
            0.0003 * sinDegrees(3 * meanAnomaly)
        val eclipticLongitude = (meanAnomaly + center + 180 + 102.9372).mod(360.0)
        val solarTransit = JULIAN_DAY_OF_2000 + meanSolarNoon +
            0.0053 * sinDegrees(meanAnomaly) -
            0.0069 * sinDegrees(2 * eclipticLongitude)
        val declination = asin(sinDegrees(eclipticLongitude) * sinDegrees(OBLIQUITY))

        // Part of a day between solar noon and the sun crossing the given altitude
        fun halfArc(altitude: Double): Double {
            val latitudeRadians = Math.toRadians(latitude)
            val cosHourAngle = (sinDegrees(altitude) - sin(latitudeRadians) * sin(declination)) /
                (cos(latitudeRadians) * cos(declination))
            // Clamped for polar day/night, which never happens on Swiss lakes
            return Math.toDegrees(acos(cosHourAngle.coerceIn(-1.0, 1.0))) / 360
        }

        val daylight = halfArc(SUNRISE_ALTITUDE)
        val twilight = halfArc(CIVIL_TWILIGHT_ALTITUDE)
        return SunTimes(
            sunrise = dateOf(solarTransit - daylight),
            sunset = dateOf(solarTransit + daylight),
            civilTwilightBegin = dateOf(solarTransit - twilight),
            civilTwilightEnd = dateOf(solarTransit + twilight)
        )
    }

    private fun dateOf(julianDay: Double) =
        Date(((julianDay - JULIAN_DAY_OF_UNIX_EPOCH) * SECONDS_PER_DAY * 1000).roundToLong())

    private fun sinDegrees(degrees: Double) = sin(Math.toRadians(degrees))
}
