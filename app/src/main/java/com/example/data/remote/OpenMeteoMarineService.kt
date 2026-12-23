package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OpenMeteoMarineResponse(
  @Json(name = "latitude") val latitude: Double = 0.0,
  @Json(name = "longitude") val longitude: Double = 0.0,
  @Json(name = "current") val current: CurrentMarineDto? = null,
  @Json(name = "hourly") val hourly: HourlyMarineDto? = null,
)

@JsonClass(generateAdapter = true)
data class CurrentMarineDto(
  @Json(name = "time") val time: String = "",
  @Json(name = "wave_height") val waveHeight: Double? = null,
  @Json(name = "wave_direction") val waveDirection: Double? = null,
  @Json(name = "wave_period") val wavePeriod: Double? = null,
  @Json(name = "wind_wave_height") val windWaveHeight: Double? = null,
  @Json(name = "swell_wave_height") val swellWaveHeight: Double? = null,
)

@JsonClass(generateAdapter = true)
data class HourlyMarineDto(
  @Json(name = "time") val time: List<String> = emptyList(),
  @Json(name = "wave_height") val waveHeight: List<Double?> = emptyList(),
  @Json(name = "wave_direction") val waveDirection: List<Double?> = emptyList(),
  @Json(name = "wave_period") val wavePeriod: List<Double?> = emptyList(),
)

interface OpenMeteoMarineApi {
  @GET("v1/marine")
  suspend fun getMarineForecast(
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("current") current: String = "wave_height,wave_direction,wave_period,wind_wave_height,swell_wave_height",
    @Query("hourly") hourly: String = "wave_height,wave_direction,wave_period",
    @Query("timezone") timezone: String = "Europe/Istanbul",
    @Query("forecast_days") forecastDays: Int = 2,
  ): OpenMeteoMarineResponse

  companion object {
    private const val BASE_URL = "https://marine-api.open-meteo.com/"

    fun create(): OpenMeteoMarineApi {
      val logger = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
      }
      val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .cache(null)
        .addInterceptor { chain ->
          val req = chain.request().newBuilder()
            .header("Cache-Control", "no-cache, no-store, must-revalidate")
            .header("Pragma", "no-cache")
            .build()
          chain.proceed(req)
        }
        .addInterceptor(logger)
        .build()

      return Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create())
        .build()
        .create(OpenMeteoMarineApi::class.java)
    }
  }
}
