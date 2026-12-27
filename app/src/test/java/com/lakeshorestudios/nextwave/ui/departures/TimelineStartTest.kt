package com.lakeshorestudios.nextwave.ui.departures

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Date

/** The timeline opens at the current time, like iOS WaveTimelineChart */
class TimelineStartTest {
    private fun at(day: Int, hour: Int, minute: Int = 0): Date =
        Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, day, hour, minute) }.time

    private fun offset(firstWave: Date, now: Date) =
        timelineScrollOffset(firstWave, now, hourWidth = 100f, viewportWidth = 200f)

    @Test
    fun `current time is centred today`() =
        assertEquals(250, offset(firstWave = at(27, 9, 20), now = at(27, 12, 30)))

    @Test
    fun `timeline starts at the beginning when the current time is near it`() =
        assertEquals(0, offset(firstWave = at(27, 9, 20), now = at(27, 9, 30)))

    @Test
    fun `timeline starts at the beginning before the first wave`() =
        assertEquals(0, offset(firstWave = at(27, 9, 20), now = at(27, 6)))

    @Test
    fun `other days start at the beginning`() =
        assertEquals(0, offset(firstWave = at(28, 9, 20), now = at(27, 12, 30)))
}
