package com.lakeshorestudios.nextwave.data.api

import com.lakeshorestudios.nextwave.BuildConfig
import com.lakeshorestudios.nextwave.data.models.ForecastResponse
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * Weather endpoint of next-wave-api. The server holds the OpenWeather key and caches the
 * forecast per station; the response is the unchanged OpenWeather 5-day/3-hour forecast.
 */
interface WeatherApiService {
    @GET("weather")
    suspend fun getForecast(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double
    ): ForecastResponse
}

/**
 * Client for the OpenWeather forecast through next-wave-api
 */
class WeatherApiClient(httpClient: OkHttpClient = defaultHttpClient()) {

    private val apiService = Retrofit.Builder()
        .baseUrl("https://api.nextwaveapp.ch/")
        .client(httpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(WeatherApiService::class.java)

    /**
     * Get the weather forecast for a boat station. The server only answers for coordinates
     * within 2 km of a station it knows.
     */
    suspend fun getForecast(latitude: Double, longitude: Double): ForecastResponse {
        return apiService.getForecast(latitude, longitude)
    }

    companion object {
        @Volatile
        private var instance: WeatherApiClient? = null

        fun getInstance(): WeatherApiClient {
            return instance ?: synchronized(this) {
                instance ?: WeatherApiClient().also { instance = it }
            }
        }

        private fun defaultHttpClient(): OkHttpClient {
            val loggingInterceptor = HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG)
                    HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            }
            return OkHttpClient.Builder()
                .addInterceptor(loggingInterceptor)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        }
    }
}
