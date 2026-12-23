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
data class MgmMerkezDto(
  @Json(name = "merkezId") val merkezId: Int? = null,
  @Json(name = "sondurumIstNo") val sondurumIstNo: Int? = null,
  @Json(name = "il") val il: String? = null,
  @Json(name = "ilce") val ilce: String? = null,
  @Json(name = "enlem") val enlem: Double? = null,
  @Json(name = "boylam") val boylam: Double? = null,
)

@JsonClass(generateAdapter = true)
data class MgmSonDurumDto(
  @Json(name = "istNo") val istNo: Int? = null,
  @Json(name = "sicaklik") val sicaklik: Double? = null,
  @Json(name = "nem") val nem: Double? = null,
  @Json(name = "ruzgarHiz") val ruzgarHiz: Double? = null,
  @Json(name = "ruzgarYon") val ruzgarYon: Double? = null,
  @Json(name = "aktuelBasinc") val aktuelBasinc: Double? = null,
  @Json(name = "denizeIndirgenmisBasinc") val denizeIndirgenmisBasinc: Double? = null,
  @Json(name = "hadiseKodu") val hadiseKodu: String? = null,
  @Json(name = "veriZamani") val veriZamani: String? = null,
)

interface MgmApi {
  @GET("web/merkezler")
  suspend fun getDistrictCenters(
    @Query("il") province: String,
    @Query("ilce") district: String,
  ): List<MgmMerkezDto>

  @GET("web/merkezler")
  suspend fun getProvinceCenters(
    @Query("il") province: String,
  ): List<MgmMerkezDto>

  @GET("web/sondurumlar")
  suspend fun getLatestConditionsByCenter(
    @Query("merkezid") merkezId: Int,
  ): List<MgmSonDurumDto>

  @GET("web/sondurumlar")
  suspend fun getLatestConditionsByStation(
    @Query("istno") istNo: Int,
  ): List<MgmSonDurumDto>

  companion object {
    private const val BASE_URL = "https://servis.mgm.gov.tr/"
    const val OFFICIAL_ALTINOVA_URL =
      "https://www.mgm.gov.tr/tahmin/il-ve-ilceler.aspx?il=Yalova&ilce=Alt%C4%B1nova"

    fun create(): MgmApi {
      val logger = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
      }
      val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .cache(null)
        .addInterceptor { chain ->
          // MGM requires Origin and Referer headers matching www.mgm.gov.tr
          val request = chain.request().newBuilder()
            .header("Origin", "https://www.mgm.gov.tr")
            .header("Referer", "https://www.mgm.gov.tr/")
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache, no-store, must-revalidate")
            .header("Pragma", "no-cache")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android) AltinovaRuzgar/3.0")
            .build()
          chain.proceed(request)
        }
        .addInterceptor(logger)
        .build()

      return Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create())
        .build()
        .create(MgmApi::class.java)
    }
  }
}
