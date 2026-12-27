package com.lakeshorestudios.nextwave.data.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date

/** Rules of iOS WaveAnalyticsViewModel */
class SurfSessionsTest {

    private val zone = ZoneId.of("Europe/Zurich")

    private fun at(time: String): Date =
        Date.from(LocalDate.of(2026, 7, 1).atTime(LocalTime.parse(time)).atZone(zone).toInstant())

    private fun wave(time: String, ship: String? = null) =
        Departure(time, 0, "1", "Horgen", DepartureStatus.PLANNED, shipName = ship, departureDateTime = at(time))

    private fun waves(vararg times: String) = times.map { wave(it) }

    private val longDay = SunTimes(
        sunrise = at("05:30"), sunset = at("21:30"), civilTwilightBegin = at("05:00"), civilTwilightEnd = at("22:00")
    )

    private fun best(waves: List<Departure>, sun: SunTimes = longDay) = SurfSessions.best(waves, sun)

    private fun List<SurfSession>.times() = map { it.waves.first().time to it.waves.last().time }

    @Test
    fun `finds a session of three waves within one to two hours`() {
        val session = best(waves("10:00", "10:30", "11:00")).single()

        assertEquals(at("10:00"), session.start)
        assertEquals(at("11:00"), session.end)
        assertEquals(3, session.waves.size)
        assertEquals(60, session.durationMinutes)
    }

    @Test
    fun `needs three waves and at least one hour`() {
        assertTrue(best(emptyList()).isEmpty())
        assertTrue(best(waves("10:00", "11:00")).isEmpty())
        assertTrue(best(waves("10:00", "10:20", "10:40")).isEmpty())
    }

    @Test
    fun `ends after a gap of more than one hour`() {
        assertTrue(best(waves("10:00", "10:30", "11:31")).isEmpty())
    }

    @Test
    fun `lasts at most two hours`() {
        val first = best(waves("10:00", "10:40", "11:20", "12:00", "12:01")).first { it.start == at("10:00") }

        assertEquals(at("12:00"), first.end)
    }

    @Test
    fun `prefers ships with bigger waves over more waves`() {
        val small = listOf("08:00", "08:20", "08:40", "09:00").map { wave(it, "MS Bachtel") }
        val big = listOf("14:00", "14:30", "15:00").map { wave(it, "MS Panta Rhei") }

        assertEquals("14:00" to "15:00", best(small + big).times().first())
    }

    @Test
    fun `prefers daylight over twilight`() {
        val evening = longDay.copy(sunset = at("19:00"), civilTwilightEnd = at("21:00"))

        val sessions = best(waves("19:30", "20:00", "20:30", "12:00", "12:30", "13:00"), evening).times()

        assertEquals(listOf("12:00" to "13:00", "19:30" to "20:30"), sessions)
    }

    @Test
    fun `leaves out sessions in the dark`() {
        val winter = longDay.copy(sunset = at("16:40"), civilTwilightEnd = at("17:10"))

        assertTrue(best(waves("17:10", "17:40", "18:10"), winter).isEmpty())
    }

    @Test
    fun `lists at most five sessions`() {
        val everyTenMinutes = (0 until 60).map { wave("%02d:%02d".format(8 + it / 6, it % 6 * 10)) }

        assertEquals(5, best(everyTenMinutes).size)
    }
}
