package com.example.data.model

import kotlin.math.roundToInt

data class HourlyWavePoint(
  val isoTime: String,
  val hourLabel: String,
  val dayLabel: String,
  val waveHeightMeters: Double,
  val waveDirectionDegrees: Double,
  val wavePeriodSeconds: Double,
)

data class MarineWaveReading(
  val waveHeightMeters: Double,
  val waveDirectionDegrees: Double,
  val wavePeriodSeconds: Double,
  val windWaveHeightMeters: Double,
  val swellWaveHeightMeters: Double,
  val gridLat: Double,
  val gridLon: Double,
  val updatedAtIso: String,
  val hourlyWaves: List<HourlyWavePoint>,
) {
  val peakWave24h: HourlyWavePoint?
    get() = hourlyWaves.maxByOrNull { it.waveHeightMeters }

  val riskLevel: AlertLevel
    get() = WaveRiskUtils.alertLevelForWave(waveHeightMeters)
}

sealed interface WaveStatus {
  data object Loading : WaveStatus
  data class Success(val reading: MarineWaveReading) : WaveStatus
  data class Unavailable(val reason: String) : WaveStatus
}

data class WindGridPoint(
  val latitude: Double,
  val longitude: Double,
  val speedKnots: Double,
  val directionDegrees: Double,
  val gustKnots: Double,
  val precipitationMm: Double = 0.0,
  val rainProbabilityPercent: Int = 0,
)

data class HourlyWindGridFrame(
  val isoTime: String,
  val hourLabel: String,
  val dayLabel: String,
  val points: List<WindGridPoint>,
)

object WaveRiskUtils {
  /** Douglas sea state scale mapped to Turkish mariner terminology */
  fun seaStateTurkish(meters: Double): Pair<Int, String> = when {
    meters < 0.10 -> 0 to "Ayna / Sakin"
    meters < 0.50 -> 2 to "Hafif Çırpıntı"
    meters < 1.25 -> 3 to "Dalgalı"
    meters < 2.50 -> 4 to "Kabarık"
    meters < 4.00 -> 5 to "Çok Dalgalı"
    else -> 6 to "Yüksek Dalga"
  }

  fun alertLevelForWave(meters: Double): AlertLevel = when {
    meters >= 1.25 -> AlertLevel.STORM
    meters >= 0.50 -> AlertLevel.CAUTION
    else -> AlertLevel.CALM
  }

  fun formatMeters(meters: Double): String =
    String.format(java.util.Locale.US, "%.2f m", meters)

  fun formatCm(meters: Double): String =
    "${(meters * 100.0).roundToInt()} cm"

  fun formatPeriod(seconds: Double): String =
    String.format(java.util.Locale.US, "%.1f sn", seconds)

  /** Official live Windy embed URL centered directly on the given coordinates */
  fun buildWindyEmbedUrl(
    lat: Double,
    lon: Double,
    overlay: String = "wind",
    product: String = "ecmwf",
    zoom: Int = 10,
  ): String =
    "https://embed.windy.com/embed2.html" +
      "?lat=$lat&lon=$lon&detailLat=$lat&detailLon=$lon" +
      "&zoom=$zoom&level=surface&overlay=$overlay&product=$product" +
      "&menu=&message=true&marker=true&calendar=now&pressure=" +
      "&type=map&location=coordinates&metricWind=kt&metricTemp=%C2%B0C"

  /** Official Windy web page URL for direct mobile view or external browser */
  fun buildWindyWebUrl(lat: Double, lon: Double, overlay: String = "wind"): String =
    "https://www.windy.com/$lat/$lon?$overlay,$lat,$lon,10"

  /** Official PassageWeather marine wind & wave chart pages (?nf skips desktop frameset redirect) */
  const val PASSAGE_WEATHER_EASTMED_URL = "https://www.passageweather.com/maps/eastmed/mappage.htm?nf"
  const val PASSAGE_WEATHER_BLACKSEA_URL = "https://www.passageweather.com/maps/blacksea/mappage.htm?nf"
  const val PASSAGE_WEATHER_MED_URL = "https://www.passageweather.com/maps/med/mappage.htm?nf"
}
