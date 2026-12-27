package com.lakeshorestudios.nextwave.data.utils

import com.lakeshorestudios.nextwave.data.models.SunTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlin.math.abs

/** Same reference days as iOS (Next WaveTests/SolarCalculatorTests.swift) */
class SolarCalculatorTest {

    private val zurich = ZoneId.of("Europe/Zurich")

    // Same fixed point the app uses (roughly the middle of Lake Lucerne)
    private val latitude = 47.0136
    private val longitude = 8.4324

    // The formula is accurate to about a minute
    private val toleranceSeconds = 120

    private fun sunTimes(day: String, hour: Int = 9, minute: Int = 0): SunTimes {
        val date = Date.from(LocalDate.parse(day).atTime(hour, minute).atZone(zurich).toInstant())
        return SolarCalculator.sunTimes(date, latitude, longitude, zurich)
    }

    private fun assertClose(label: String, expected: String, actual: Date) {
        val difference = abs(actual.time - Instant.parse(expected).toEpochMilli()) / 1000
        assertTrue("$label: off by $difference s", difference < toleranceSeconds)
    }

    // Reference values from api.sunrise-sunset.org for the same coordinates
    private fun assertMatches(day: String, twilightBegin: String, sunrise: String, sunset: String, twilightEnd: String) {
        val times = sunTimes(day)

        assertClose("civil twilight begin", twilightBegin, times.civilTwilightBegin)
        assertClose("sunrise", sunrise, times.sunrise)
        assertClose("sunset", sunset, times.sunset)
        assertClose("civil twilight end", twilightEnd, times.civilTwilightEnd)
    }

    @Test
    fun `matches the spring equinox`() = assertMatches(
        "2026-03-20", "2026-03-20T04:58:40Z", "2026-03-20T05:28:57Z", "2026-03-20T17:38:30Z", "2026-03-20T18:08:47Z"
    )

    @Test
    fun `matches the summer solstice`() = assertMatches(
        "2026-06-21", "2026-06-21T02:51:15Z", "2026-06-21T03:31:04Z", "2026-06-21T19:25:06Z", "2026-06-21T20:04:56Z"
    )

    @Test
    fun `matches the day daylight saving time ends`() = assertMatches(
        "2026-10-25", "2026-10-25T05:27:31Z", "2026-10-25T05:58:42Z", "2026-10-25T16:21:58Z", "2026-10-25T16:53:09Z"
    )

    @Test
    fun `matches a winter day`() = assertMatches(
        "2026-12-27", "2026-12-27T06:36:01Z", "2026-12-27T07:11:20Z", "2026-12-27T15:43:15Z", "2026-12-27T16:18:34Z"
    )

    @Test
    fun `matches the day daylight saving time starts`() = assertMatches(
        "2027-03-28", "2027-03-28T04:42:58Z", "2027-03-28T05:13:29Z", "2027-03-28T17:49:18Z", "2027-03-28T18:19:50Z"
    )

    @Test
    fun `gives the same times at any hour of the local day`() {
        val early = sunTimes("2026-12-27", hour = 0)
        val late = sunTimes("2026-12-27", hour = 23, minute = 59)

        assertEquals(early, late)
        assertClose("sunrise", "2026-12-27T07:11:20Z", late.sunrise)
    }

    @Test
    fun `events are in chronological order`() {
        val times = sunTimes("2026-08-01")

        assertTrue(times.civilTwilightBegin < times.sunrise)
        assertTrue(times.sunrise < times.sunset)
        assertTrue(times.sunset < times.civilTwilightEnd)
    }
}
