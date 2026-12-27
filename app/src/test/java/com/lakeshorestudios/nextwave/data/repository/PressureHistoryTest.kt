package com.lakeshorestudios.nextwave.data.repository

import com.lakeshorestudios.nextwave.data.models.PressureTrend
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class PressureHistoryTest {

    private var now = 1_000_000L
    private val history = PressureHistory(now = { now })

    @Test
    fun `is stable with a single value`() {
        assertEquals(PressureTrend.STABLE, history.record("a", 1020))
    }

    @Test
    fun `follows changes of more than 2 hPa`() {
        history.record("a", 1020)

        assertEquals(PressureTrend.STABLE, history.record("a", 1022))
        assertEquals(PressureTrend.RISING, history.record("a", 1023))
        assertEquals(PressureTrend.FALLING, history.record("a", 1017))
    }

    @Test
    fun `keeps stations apart`() {
        history.record("a", 1000)

        assertEquals(PressureTrend.STABLE, history.record("b", 1020))
    }

    @Test
    fun `forgets values older than 6 hours`() {
        history.record("a", 1000)
        now += 6 * 60 * 60 * 1000L + 1

        assertEquals(PressureTrend.STABLE, history.record("a", 1020))
    }

    @Test
    fun `can be used from several threads`() {
        val pool = Executors.newFixedThreadPool(8)
        try {
            val calls = List(5_000) { pool.submit(Callable { history.record("a", 1020) }) }
            calls.forEach { assertEquals(PressureTrend.STABLE, it.get()) }
        } finally {
            pool.shutdownNow()
        }
    }
}
