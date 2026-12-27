package com.lakeshorestudios.nextwave.data.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WaterLevelDifferenceTest {

    private fun difference(lake: String, level: String?) = AverageWaterLevels.difference(lake, level)

    @Test
    fun `rounds to whole centimeters`() {
        // 405.87 - 405.94 is -6.99… cm in floating point
        assertEquals("-7 cm", difference("Zürichsee", "405.87 m.ü.M."))
        assertEquals("+7 cm", difference("Zürichsee", "406.01 m.ü.M."))
    }

    @Test
    fun `shows no sign when the level is average`() {
        assertEquals("±0 cm", difference("Zürichsee", "405.94 m.ü.M."))
    }

    @Test
    fun `uses the same reference levels as iOS`() {
        assertEquals("-45 cm", difference("Hallwilersee", "448.21 m.ü.M."))
        assertEquals("-5 cm", difference("Vierwaldstättersee", "433.52 m.ü.M."))
        assertEquals("-13 cm", difference("Thunersee", "557.53 m.ü.M."))
    }

    @Test
    fun `knows the lake names of stations json`() {
        assertEquals("+3 cm", difference("Aegerisee", "723.79 m.ü.M."))
        assertEquals("+11 cm", difference("Lac Léman", "372.16 m.ü.M."))
        assertEquals("+7 cm", difference("Lago di Lugano", "270.54 m.ü.M."))
    }

    @Test
    fun `is null without a level or reference`() {
        assertNull(difference("Zürichsee", null))
        assertNull(difference("Zürichsee", ""))
        assertNull(difference("Lac de Joux", "1004.00 m.ü.M."))
    }
}
