package com.lakeshorestudios.nextwave.data.api

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class WaterLevelsTest {

    // Shortened response of https://api.nextwaveapp.ch/water-temperature
    private val response = """
        {"lakes":[
          {"name":"Zürichsee","temperature":null,"waterLevel":"405.87 m.ü.M."},
          {"name":"Ägerisee","temperature":null,"waterLevel":"723.79 m.ü.M."}
        ],"lastUpdated":"2026-12-27T15:00:00.000Z"}
    """.trimIndent()

    @Test
    fun `reads the water level of a lake`() = runBlocking {
        val client = VesselDataApiClient(fetch = { response })

        assertEquals("405.87 m.ü.M.", client.getWaterLevel("Zürichsee")!!.level)
    }

    @Test
    fun `finds the lake that stations json spells Aegerisee`() = runBlocking {
        val client = VesselDataApiClient(fetch = { response })

        assertEquals("723.79 m.ü.M.", client.getWaterLevel("Aegerisee")!!.level)
    }

    @Test
    fun `asks again after an empty response`() = runBlocking {
        var body = """{"lakes":[]}"""
        val client = VesselDataApiClient(fetch = { body })
        client.getWaterLevel("Zürichsee")

        body = response

        assertEquals("405.87 m.ü.M.", client.getWaterLevel("Zürichsee")!!.level)
    }
}
