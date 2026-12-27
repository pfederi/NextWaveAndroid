package com.lakeshorestudios.nextwave.data.api

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ShipNamesTest {

    private var today = date("2026-12-27")
    private var requests = 0

    // Shortened response of https://api.nextwaveapp.ch/ships
    private val response = """
        {"dailyDeployments":[
          {"date":"2026-12-27","routes":[{"shipName":"MS Zimmerberg","courseNumber":"2511"}]},
          {"date":"2026-12-28","routes":[{"shipName":"MS Limmat","courseNumber":"2511"}]}
        ]}
    """.trimIndent()

    private val client = ShipApiClient(fetch = { requests++; delay(20); response }, today = { today })

    private fun date(day: String): Date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(day)!!

    @Test
    fun `finds the ship of a course on its day`() = runBlocking {
        assertEquals("MS Zimmerberg", client.findShipName("002511", date("2026-12-27")))
        assertEquals("MS Limmat", client.findShipName("2511", date("2026-12-28")))
    }

    @Test
    fun `loads once a day even for unknown courses on future days`() = runBlocking {
        repeat(5) { assertNull(client.findShipName("9999", date("2026-12-28"))) }

        assertEquals(1, requests)
    }

    @Test
    fun `parallel lookups share one request`() = runBlocking {
        List(5) { async { client.findShipName("2511", date("2026-12-28")) } }.awaitAll()

        assertEquals(1, requests)
    }

    @Test
    fun `loads again on the next day`() = runBlocking {
        client.findShipName("9999", date("2026-12-28"))

        today = date("2026-12-28")
        client.findShipName("9999", date("2026-12-28"))

        assertEquals(2, requests)
    }
}
