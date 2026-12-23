package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class MgmReading(
  val stationLabel: String,
  val merkezId: Int,
  val speedKnots: Double?,
  val speedKmh: Double?,
  val directionDegrees: Double?,
  val temperatureC: Double?,
  val humidityPercent: Int?,
  val pressureHpa: Double?,
  val conditionCode: String,
  val conditionText: String,
  val updatedClockTr: String,
  val isFallbackProvinceCenter: Boolean = false,
) {
  fun isStorm(thresholdKnots: Double): Boolean =
    speedKnots != null && speedKnots > thresholdKnots
}

sealed interface MgmStatus {
  data object Loading : MgmStatus
  data class Success(val reading: MgmReading) : MgmStatus
  data class Unavailable(val reason: String) : MgmStatus
}

object MgmComparisonUtils {
  /** Shortest angular difference between two compass bearings (0..180°) */
  fun angularDiffDegrees(a: Double, b: Double): Double {
    val d = abs(WindRoseUtils.normalizeDegrees(a) - WindRoseUtils.normalizeDegrees(b))
    return if (d > 180.0) 360.0 - d else d
  }

  fun mgmConditionTurkish(code: String?): String = when (code?.uppercase(Locale.US)?.trim()) {
    "A" -> "Açık"
    "AB" -> "Az Bulutlu"
    "PB" -> "Parçalı Bulutlu"
    "CB" -> "Çok Bulutlu"
    "HY" -> "Hafif Yağmurlu"
    "Y" -> "Yağmurlu"
    "KY" -> "Kuvvetli Yağmurlu"
    "KKY" -> "Karla Karışık Yağmur"
    "HKY" -> "Hafif Kar Yağışlı"
    "K" -> "Kar Yağışlı"
    "YKY" -> "Yoğun Kar Yağışlı"
    "HSY" -> "Hafif Sağanak"
    "SY" -> "Sağanak Yağışlı"
    "KSY" -> "Kuvvetli Sağanak"
    "MSY" -> "Mevzi Sağanak"
    "GSY" -> "Gök Gürültülü Sağanak"
    "KGY" -> "Kuvvetli Gök Gürültülü"
    "SIS" -> "Sisli"
    "PUS" -> "Puslu"
    "DMN" -> "Dumanlı"
    "KF" -> "Toz / Kum Fırtınası"
    "R" -> "Rüzgarlı"
    "GKR" -> "Güneyden Kuvvetli Rüzgar"
    "KKR" -> "Kuzeyden Kuvvetli Rüzgar"
    "F" -> "Fırtına"
    "KF2" -> "Kuvvetli Fırtına"
    "SGK" -> "Soğuk"
    "SCK" -> "Sıcak"
    "DY" -> "Dolu"
    else -> "—"
  }

  fun sanitizeMgmNumber(value: Double?): Double? {
    if (value == null || value.isNaN() || value <= -900.0) return null
    return value
  }

  fun formatMgmClockTr(isoUtc: String?): String {
    if (isoUtc.isNullOrBlank()) return "—"
    return try {
      val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
      val date = parser.parse(isoUtc) ?: return WindRoseUtils.formatClockFromIso(isoUtc)
      val out = SimpleDateFormat("HH:mm", Locale("tr", "TR")).apply {
        timeZone = TimeZone.getTimeZone("Europe/Istanbul")
      }
      out.format(date)
    } catch (_: Exception) {
      WindRoseUtils.formatClockFromIso(isoUtc)
    }
  }
}
