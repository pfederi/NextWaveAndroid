package com.lakeshorestudios.nextwave.data.api

import com.lakeshorestudios.nextwave.data.models.FoilDock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Same cases as iOS (Next WaveTests/FoilDockTests.swift) plus caching */
class FoilDocksTest {

    // Sample answer from Foil Mates for Thalwil (See)
    private val thalwil = """
        {"docks":[{"id":"131","name":"Thalwil - Farb","lat":47.293337,"lon":8.571237,
          "distance_m":447,"start_types":["running","static","frog"],
          "parking":true,"wc":true,"url":"https://foilmates.com/spot/HLuigoEn"}]}
    """.trimIndent()

    private val urls = mutableListOf<String>()
    private var now = 1_000_000L

    private fun client(fetch: suspend () -> String) =
        FoilDocksApiClient(fetch = { url -> urls += url; fetch() }, now = { now })

    private fun docks(json: String): List<FoilDock> =
        runBlocking { client { json }.getNearbyDocks(47.296677, 8.568049) }

    @Test
    fun `reads the partner response`() {
        val dock = docks(thalwil).single()

        assertEquals("131", dock.id)
        assertEquals("Thalwil - Farb", dock.name)
        assertEquals("450 m", dock.formattedDistance)
        assertEquals(listOf("Running start", "Static start", "Frog start", "Parking", "WC"), dock.featureLabels)
        assertEquals("https://foilmates.com/spot/HLuigoEn", dock.spotUrl)
    }

    @Test
    fun `tolerates missing optional fields and a numeric id`() {
        val dock = docks("""{"docks":[{"id":7,"name":"Bare","distance_m":900}]}""").single()

        assertEquals("7", dock.id)
        assertTrue(dock.featureLabels.isEmpty())
        assertNull(dock.spotUrl)
    }

    @Test
    fun `ignores links that are not https`() {
        assertNull(docks("""{"docks":[{"id":"1","name":"X","distance_m":0,"url":"javascript:alert(1)"}]}""").single().spotUrl)
    }

    @Test
    fun `skips unknown start types`() {
        val json = """{"docks":[{"id":"1","name":"X","distance_m":0,"start_types":["static","unknown","drop"]}]}"""

        assertEquals(listOf("Static start", "Drop start"), docks(json).single().featureLabels)
    }

    @Test
    fun `lists docks within one kilometer, closest first`() {
        val json = """{"docks":[{"id":"far","name":"F","distance_m":1001},{"id":"b","name":"B","distance_m":1000},{"id":"a","name":"A","distance_m":20}]}"""

        assertEquals(listOf("a", "b"), docks(json).map { it.id })
    }

    @Test
    fun `formats distances`() {
        assertEquals("0 m", FoilDock.formatDistance(0.0))
        assertEquals("280 m", FoilDock.formatDistance(276.0))
        assertEquals("990 m", FoilDock.formatDistance(994.0))
        assertEquals("1.0 km", FoilDock.formatDistance(996.0))
        assertEquals("1.9 km", FoilDock.formatDistance(1_940.0))
    }

    @Test
    fun `asks next-wave-api with only the station coordinates`() {
        docks(thalwil)

        assertEquals(listOf("https://api.nextwaveapp.ch/foil-docks?lat=47.296677&lon=8.568049"), urls)
    }

    @Test
    fun `asks once per station within 6 hours`() = runBlocking {
        val client = client { thalwil }
        client.getNearbyDocks(47.296677, 8.568049)
        client.getNearbyDocks(47.296677, 8.568049)
        assertEquals(1, urls.size)

        client.getNearbyDocks(47.365662, 8.541005)
        assertEquals(2, urls.size)

        now += 6 * 60 * 60 * 1000L
        client.getNearbyDocks(47.296677, 8.568049)
        assertEquals(3, urls.size)
    }

    @Test
    fun `parallel callers share one request`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val client = client { gate.await(); thalwil }

        val calls = List(3) { async { client.getNearbyDocks(47.296677, 8.568049) } }
        yield()
        gate.complete(Unit)
        calls.awaitAll()

        assertEquals(1, urls.size)
    }

    @Test
    fun `reports a failure and asks again next time`() {
        var online = false
        val client = client { if (online) thalwil else throw IOException("offline") }
        assertThrows(IOException::class.java) { runBlocking { client.getNearbyDocks(47.296677, 8.568049) } }

        online = true

        assertEquals(1, runBlocking { client.getNearbyDocks(47.296677, 8.568049) }.size)
    }
}
