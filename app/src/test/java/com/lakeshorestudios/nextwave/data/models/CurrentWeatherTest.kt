package com.lakeshorestudios.nextwave.data.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrentWeatherTest {

    private fun item(dt: Long, temp: Double, icon: String) = ForecastItem(
        dt = dt,
        main = Main(temp, temp - 2, temp - 1, temp + 1, pressure = 1020, humidity = 80),
        weather = listOf(Weather(500, "Rain", "light rain", icon)),
        clouds = Clouds(75),
        wind = Wind(speed = 3.0, deg = 223, gust = 5.0),
        dtTxt = ""
    )

    private fun forecast(vararg items: ForecastItem) =
        ForecastResponse(items.toList(), City(1, "Test", WeatherCoordinates(8.5, 47.4), "CH", 3600, 0, 0))

    @Test
    fun `current weather is the first forecast step`() {
        val current = WeatherInfo.currentFrom(forecast(item(100, 5.0, "10n"), item(200, 9.0, "01d")))!!

        assertEquals(5.0, current.temperature, 0.0)
        assertEquals(4.0, current.tempMin, 0.0)
        assertEquals(6.0, current.tempMax, 0.0)
        assertEquals(3.0, current.windSpeed, 0.0)
        assertEquals(5.0, current.windGust!!, 0.0)
        assertEquals("SW", current.windDirectionText)
        assertEquals(1020, current.pressure)
        assertEquals(80, current.humidity)
        assertEquals("light rain", current.description)
        assertEquals("https://openweathermap.org/img/wn/10n@2x.png", current.iconUrl)
        assertNull("no date: shown as current weather, not as a forecast", current.forecastDate)
    }

    @Test
    fun `no current weather without forecast steps`() {
        assertNull(WeatherInfo.currentFrom(forecast()))
    }
}
