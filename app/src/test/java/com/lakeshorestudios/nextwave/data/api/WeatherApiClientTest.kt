package com.lakeshorestudios.nextwave.data.api

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import retrofit2.HttpException

class WeatherApiClientTest {

    // Shortened response of https://api.nextwaveapp.ch/weather
    private val forecast = """
        {"cod":"200","message":0,"cnt":1,"list":[
          {"dt":1798394400,"main":{"temp":5.7,"feels_like":4.14,"temp_min":5.61,"temp_max":5.7,"pressure":1024,"sea_level":1024,"grnd_level":965,"humidity":88,"temp_kf":0.09,"dew_point":3.87},
           "weather":[{"id":500,"main":"Rain","description":"light rain","icon":"10n"}],"clouds":{"all":75},
           "wind":{"speed":2.04,"deg":223,"gust":4.49},"visibility":10000,"pop":0.31,"rain":{"3h":0.14},"sys":{"pod":"n"},"dt_txt":"2026-12-27 18:00:00"}
        ],"city":{"id":2657896,"name":"Zurich","coord":{"lat":47.3667,"lon":8.55},"country":"CH","population":341730,"timezone":3600,"sunrise":1798355554,"sunset":1798386035}}
    """.trimIndent()

    private var requested: HttpUrl? = null

    private fun client(status: Int, body: String): WeatherApiClient {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            requested = chain.request().url
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("test")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        return WeatherApiClient(http)
    }

    @Test
    fun `asks next-wave-api with only the coordinates`() = runBlocking {
        client(200, forecast).getForecast(47.3667, 8.5414)

        assertEquals("https://api.nextwaveapp.ch/weather?lat=47.3667&lon=8.5414", requested.toString())
    }

    @Test
    fun `reads the OpenWeather forecast`() = runBlocking {
        val item = client(200, forecast).getForecast(47.3667, 8.5414).list.single()

        assertEquals(1798394400L, item.dt)
        assertEquals(5.7, item.main.temp, 0.0)
        assertEquals(4.49, item.wind.gust!!, 0.0)
        assertEquals("10n", item.weather.single().icon)
    }

    @Test
    fun `fails when no station is near the coordinates`() {
        assertThrows(HttpException::class.java) {
            runBlocking { client(404, """{"error":"no station"}""").getForecast(46.0, 7.0) }
        }
    }
}
