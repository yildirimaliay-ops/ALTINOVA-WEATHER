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
data class OpenMeteoResponse(
  @Json(name = "latitude") val latitude: Double,
  @Json(name = "longitude") val longitude: Double,
  @Json(name = "current") val current: CurrentWeatherDto? = null,
  @Json(name = "hourly") val hourly: HourlyWeatherDto? = null,
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
  @Json(name = "time") val time: String = "",
  @Json(name = "temperature_2m") val temperature2m: Double = 0.0,
  @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int = 0,
  @Json(name = "surface_pressure") val surfacePressure: Double = 1013.2,
  @Json(name = "weather_code") val weatherCode: Int = 0,
  @Json(name = "wind_speed_10m") val windSpeed10m: Double = 0.0,
  @Json(name = "wind_direction_10m") val windDirection10m: Double = 0.0,
  @Json(name = "wind_gusts_10m") val windGusts10m: Double = 0.0,
  @Json(name = "precipitation") val precipitation: Double? = null,
  @Json(name = "rain") val rain: Double? = null,
  @Json(name = "dew_point_2m") val dewPoint2m: Double? = null,
)

@JsonClass(generateAdapter = true)
data class HourlyWeatherDto(
  @Json(name = "time") val time: List<String> = emptyList(),
  @Json(name = "wind_speed_10m") val windSpeed10m: List<Double> = emptyList(),
  @Json(name = "wind_direction_10m") val windDirection10m: List<Double> = emptyList(),
  @Json(name = "wind_gusts_10m") val windGusts10m: List<Double> = emptyList(),
  @Json(name = "precipitation") val precipitation: List<Double?> = emptyList(),
  @Json(name = "precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
  @Json(name = "temperature_2m") val temperature2m: List<Double?> = emptyList(),
  @Json(name = "relative_humidity_2m") val relativeHumidity2m: List<Int?> = emptyList(),
  @Json(name = "dew_point_2m") val dewPoint2m: List<Double?> = emptyList(),
)

interface OpenMeteoApi {
  @GET("v1/forecast")
  suspend fun getBatchForecast(
    @Query("latitude", encoded = true) latitudes: String,
    @Query("longitude", encoded = true) longitudes: String,
    @Query("current") current: String = "temperature_2m,relative_humidity_2m,dew_point_2m,surface_pressure,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation,rain",
    @Query("hourly") hourly: String = "wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation,precipitation_probability,temperature_2m,relative_humidity_2m,dew_point_2m",
    @Query("wind_speed_unit") windSpeedUnit: String = "kn",
    @Query("timezone") timezone: String = "Europe/Istanbul",
    @Query("forecast_days") forecastDays: Int = 2,
  ): List<OpenMeteoResponse>

  @GET("v1/forecast")
  suspend fun getWindGrid(
    @Query("latitude", encoded = true) latitudes: String,
    @Query("longitude", encoded = true) longitudes: String,
    @Query("current") current: String = "wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation,rain",
    @Query("hourly") hourly: String = "wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation,precipitation_probability",
    @Query("wind_speed_unit") windSpeedUnit: String = "kn",
    @Query("timezone") timezone: String = "Europe/Istanbul",
    @Query("forecast_days") forecastDays: Int = 2,
    @Query("models") models: String? = null,
  ): List<OpenMeteoResponse>

  companion object {
    private const val BASE_URL = "https://api.open-meteo.com/"

    fun create(): OpenMeteoApi {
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
        .create(OpenMeteoApi::class.java)
    }
  }
}
