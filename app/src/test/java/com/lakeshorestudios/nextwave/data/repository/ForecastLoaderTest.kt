package com.lakeshorestudios.nextwave.data.repository

import com.lakeshorestudios.nextwave.data.models.City
import com.lakeshorestudios.nextwave.data.models.ForecastResponse
import com.lakeshorestudios.nextwave.data.models.WeatherCoordinates
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class ForecastLoaderTest {

    private val requests = mutableListOf<Pair<Double, Double>>()
    private var now = 1_000_000L

    private fun response(lat: Double, lon: Double) = ForecastResponse(
        list = emptyList(),
        city = City(1, "Test", WeatherCoordinates(lon, lat), "CH", 3600, 0, 0)
    )

    private fun loader(before: suspend () -> Unit = {}) = ForecastLoader(
        fetch = { lat, lon -> requests += lat to lon; before(); response(lat, lon) },
        now = { now }
    )

    @Test
    fun `all departures of a station share one request`() = runBlocking {
        val loader = loader()

        repeat(20) { loader.getForecast(47.36, 8.54) }

        assertEquals(1, requests.size)
    }

    @Test
    fun `parallel callers share one request`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val loader = loader { gate.await() }

        val calls = List(3) { async { loader.getForecast(47.36, 8.54) } }
        yield()
        gate.complete(Unit)
        calls.awaitAll()

        assertEquals(1, requests.size)
    }

    @Test
    fun `each station gets its own forecast`() = runBlocking {
        val loader = loader()

        assertEquals(47.36, loader.getForecast(47.36, 8.54).city.coord.lat, 0.0)
        assertEquals(47.05, loader.getForecast(47.05, 8.31).city.coord.lat, 0.0)
    }

    @Test
    fun `asks again after five minutes`() = runBlocking {
        val loader = loader()
        loader.getForecast(47.36, 8.54)

        now += 5 * 60 * 1000L
        loader.getForecast(47.36, 8.54)

        assertEquals(2, requests.size)
    }

    @Test
    fun `asks again after clearing`() = runBlocking {
        val loader = loader()
        loader.getForecast(47.36, 8.54)

        loader.clear()
        loader.getForecast(47.36, 8.54)

        assertEquals(2, requests.size)
    }

    @Test
    fun `does not remember a failure`() = runBlocking {
        var online = false
        val loader = loader { if (!online) throw IOException("offline") }
        runCatching { loader.getForecast(47.36, 8.54) }

        online = true

        assertEquals(47.36, loader.getForecast(47.36, 8.54).city.coord.lat, 0.0)
    }
}
