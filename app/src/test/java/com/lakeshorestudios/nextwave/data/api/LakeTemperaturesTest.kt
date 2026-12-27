package com.lakeshorestudios.nextwave.data.api

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class LakeTemperaturesTest {

    // Shortened response of https://api.nextwaveapp.ch/lake-temperatures
    private val response = """
        {"lakes":[
          {"name":"Zürichsee","temperature":7.525,"forecast":[{"time":"2026-12-27T13:00:02.880Z","temperature":7.529}]},
          {"name":"Ägerisee","temperature":5.548,"forecast":[]},
          {"name":"Bodensee","temperature":null,"forecast":[]}
        ],"lastUpdated":"2026-12-27T15:20:45.660Z","attribution":"Data: Alplakes, Eawag (CC BY 4.0)"}
    """.trimIndent()

    private var now = 1_000_000L
    private var requests = 0

    private fun client(fetch: suspend () -> String = { response }) =
        LakeTemperaturesApiClient(fetch = { requests++; fetch() }, now = { now })

    @Test
    fun `returns the surface temperature rounded to one decimal`() = runBlocking {
        assertEquals(7.5, client().getWaterTemperature("Zürichsee")!!.temperature, 0.0)
    }

    @Test
    fun `finds the lake that stations json spells Aegerisee`() = runBlocking {
        assertEquals(5.5, client().getWaterTemperature("Aegerisee")!!.temperature, 0.0)
    }

    @Test
    fun `returns null for lakes without a temperature`() = runBlocking {
        val client = client()

        assertNull(client.getWaterTemperature("Bodensee"))
        assertNull(client.getWaterTemperature("Aare"))
    }

    @Test
    fun `loads all lakes with one request`() = runBlocking {
        val client = client()

        client.getWaterTemperature("Zürichsee")
        client.getWaterTemperature("Aegerisee")
        client.getWaterTemperature("Aare")

        assertEquals(1, requests)
    }

    @Test
    fun `parallel callers share one request`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val client = client { gate.await(); response }

        val calls = List(3) { async { client.getWaterTemperature("Zürichsee") } }
        yield()
        gate.complete(Unit)

        assertEquals(listOf(7.5, 7.5, 7.5), calls.awaitAll().map { it?.temperature })
        assertEquals(1, requests)
    }

    @Test
    fun `reloads after an hour`() = runBlocking {
        val client = client()
        client.getWaterTemperature("Zürichsee")

        now += 60 * 60 * 1000L
        client.getWaterTemperature("Zürichsee")

        assertEquals(2, requests)
    }

    @Test
    fun `keeps the last known temperature when the server fails`() = runBlocking {
        var online = true
        val client = client { if (online) response else throw IOException("offline") }
        client.getWaterTemperature("Zürichsee")

        online = false
        now += 60 * 60 * 1000L

        assertEquals(7.5, client.getWaterTemperature("Zürichsee")!!.temperature, 0.0)
    }

    @Test
    fun `returns null when the server fails on the first request`() = runBlocking {
        assertNull(client { throw IOException("offline") }.getWaterTemperature("Zürichsee"))
    }

    @Test
    fun `callers waiting on a failed request do not each ask again`() = runBlocking {
        val client = client { throw IOException("timeout") }
        client.getWaterTemperature("Zürichsee")
        client.getWaterTemperature("Bodensee")
        assertEquals(1, requests)

        now += 30 * 1000L
        client.getWaterTemperature("Zürichsee")
        assertEquals(2, requests)
    }
}
