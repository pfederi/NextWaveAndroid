package com.lakeshorestudios.nextwave.data.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Same cases as iOS (Next WaveTests/WaterLevelStatsTests.swift) */
class WaterLevelStatsTest {

    private val today = LocalDate.of(2026, 12, 27)
    private fun point(daysAgo: Long, level: Double) = WaterLevelPoint(today.minusDays(daysAgo), level)

    @Test
    fun `is empty without history`() {
        val stats = WaterLevelStats.of(emptyList(), reference = 405.94)

        assertNull(stats.current)
        assertNull(stats.sinceYesterday)
        assertNull(stats.toReference)
    }

    @Test
    fun `has no change since yesterday with a single day`() {
        val stats = WaterLevelStats.of(listOf(point(0, 405.5)), reference = null)

        assertEquals(405.5, stats.current!!, 0.0)
        assertNull(stats.sinceYesterday)
        assertNull(stats.toReference)
    }

    @Test
    fun `compares the latest level with yesterday and the reference`() {
        val stats = WaterLevelStats.of(listOf(point(0, 405.2), point(2, 405.0), point(1, 405.5)), reference = 405.0)

        assertEquals(405.2, stats.current!!, 0.0)
        assertEquals(-0.3, stats.sinceYesterday!!, 0.0001)
        assertEquals(0.2, stats.toReference!!, 0.0001)
    }

    @Test
    fun `has no change since yesterday after a gap`() {
        assertNull(WaterLevelStats.of(listOf(point(5, 405.0), point(0, 405.4)), reference = null).sinceYesterday)
    }

    @Test
    fun `chart range shows levels and reference with some padding`() {
        val range = WaterLevelStats.of(listOf(point(1, 405.80), point(0, 405.90)), reference = 406.00).chartRange

        assertTrue(range.start < 405.80 && range.start > 405.70)
        assertTrue(range.endInclusive > 406.00 && range.endInclusive < 406.10)
    }

    @Test
    fun `chart range is not empty for a constant level`() {
        val range = WaterLevelStats.of(listOf(point(0, 405.80)), reference = null).chartRange

        assertEquals(0.04, range.endInclusive - range.start, 0.0001)
    }
}
