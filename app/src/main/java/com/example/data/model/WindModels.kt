package com.example.data.model

import kotlin.math.roundToInt

enum class AlertLevel {
  CALM,
  CAUTION,
  STORM
}

data class ShipyardStation(
  val id: String,
  val name: String,
  val shortLabel: String,
  val subtitle: String,
  val latitude: Double,
  val longitude: Double,
  val isPrimary: Boolean = false,
)

data class HourlyWindPoint(
  val isoTime: String,
  val hourLabel: String,
  val dayLabel: String,
  val speedKnots: Double,
  val directionDegrees: Double,
  val gustKnots: Double,
  val precipitationMm: Double = 0.0,
  val rainProbabilityPercent: Int = 0,
  val temperatureC: Double? = null,
  val humidityPercent: Int? = null,
  val dewPointC: Double? = null,
)

data class WindReading(
  val station: ShipyardStation,
  val speedKnots: Double,
  val directionDegrees: Double,
  val gustKnots: Double,
  val temperatureC: Double,
  val humidityPercent: Int,
  val pressureHpa: Double,
  val weatherCode: Int,
  val updatedAtIso: String,
  val hourlyForecast: List<HourlyWindPoint>,
  val precipitationMm: Double = 0.0,
  val rainProbabilityPercent: Int = 0,
  val dewPointC: Double? = null,
) {
  fun alertLevel(thresholdKnots: Double, includeGusts: Boolean): AlertLevel {
    val effectiveSpeed = if (includeGusts) maxOf(speedKnots, gustKnots) else speedKnots
    return when {
      effectiveSpeed > thresholdKnots -> AlertLevel.STORM
      speedKnots >= (thresholdKnots * 0.65).coerceAtMost(10.0) || effectiveSpeed >= 10.0 -> AlertLevel.CAUTION
      else -> AlertLevel.CALM
    }
  }

  val isSustainedStorm: Boolean
    get() = speedKnots > DEFAULT_STORM_THRESHOLD_KNOTS

  companion object {
    const val DEFAULT_STORM_THRESHOLD_KNOTS = 15.0
  }
}

data class UpcomingStormForecast(
  val station: ShipyardStation,
  val point: HourlyWindPoint,
  val hoursAhead: Int,
  val effectiveSpeedKnots: Double,
)

object StormForecastUtils {
  /**
   * Finds the earliest upcoming hourly forecast entry (at least [minLeadHours] ahead, up to [maxLeadHours])
   * where sustained wind (or gust if [includeGusts] is true) exceeds [thresholdKnots].
   * Prioritizes primary station (Arı Tersanesi) on ties.
   */
  fun findUpcomingStorm(
    readings: List<WindReading>,
    thresholdKnots: Double,
    includeGusts: Boolean,
    minLeadHours: Int = 1,
    maxLeadHours: Int = 6,
  ): UpcomingStormForecast? {
    val safeMin = minLeadHours.coerceAtLeast(1)
    val safeMax = maxLeadHours.coerceAtLeast(safeMin)
    var best: UpcomingStormForecast? = null

    for (reading in readings) {
      val list = reading.hourlyForecast
      if (list.size <= safeMin) continue
      val upper = minOf(safeMax, list.lastIndex)
      for (h in safeMin..upper) {
        val pt = list[h]
        val effective = if (includeGusts) maxOf(pt.speedKnots, pt.gustKnots) else pt.speedKnots
        if (effective > thresholdKnots) {
          val candidate = UpcomingStormForecast(
            station = reading.station,
            point = pt,
            hoursAhead = h,
            effectiveSpeedKnots = effective,
          )
          val currentBest = best
          if (currentBest == null ||
            candidate.hoursAhead < currentBest.hoursAhead ||
            (candidate.hoursAhead == currentBest.hoursAhead && candidate.effectiveSpeedKnots > currentBest.effectiveSpeedKnots) ||
            (candidate.hoursAhead == currentBest.hoursAhead && candidate.effectiveSpeedKnots == currentBest.effectiveSpeedKnots && candidate.station.isPrimary)
          ) {
            best = candidate
          }
          break
        }
      }
    }
    return best
  }
}

object AltinovaStations {
  const val DEFAULT_ARI_LAT = 40.7221
  const val DEFAULT_ARI_LON = 29.4905

  /** Real coordinates along the Yalova Altınova Tersaneler Bölgesi & İzmit Körfezi coastline */
  val ALL: List<ShipyardStation> = listOf(
    ShipyardStation(
      id = "ari",
      name = "Arı Tersanesi",
      shortLabel = "Arı",
      subtitle = "Hersek, Hakkı Kan Cad. No:14, 77700 Altınova",
      latitude = DEFAULT_ARI_LAT,
      longitude = DEFAULT_ARI_LON,
      isPrimary = true,
    ),
    ShipyardStation(
      id = "bati",
      name = "Batı Tersaneler (Beşiktaş)",
      shortLabel = "Batı",
      subtitle = "Beşiktaş Tersanesi Hattı",
      latitude = 40.7115,
      longitude = 29.4707,
    ),
    ShipyardStation(
      id = "dogu",
      name = "Doğu Tersaneler (Sefine)",
      shortLabel = "Doğu",
      subtitle = "Sefine Tersanesi & Kızak Bölgesi",
      latitude = 40.7306,
      longitude = 29.5042,
    ),
    ShipyardStation(
      id = "hersek",
      name = "Hersek Burnu",
      shortLabel = "Hersek",
      subtitle = "Osmangazi Köprüsü Yakası",
      latitude = 40.7318,
      longitude = 29.5320,
    ),
    ShipyardStation(
      id = "korfez",
      name = "İzmit Körfezi Açığı",
      shortLabel = "Körfez",
      subtitle = "Deniz Üstü Gözlem Noktası",
      latitude = 40.7425,
      longitude = 29.4900,
    ),
  )
}

object WindRoseUtils {
  /** Converts meteorological wind direction (degrees FROM which wind blows) to Turkish mariner name */
  fun turkishWindName(degrees: Double): String {
    val norm = normalizeDegrees(degrees)
    return when {
      norm >= 337.5 || norm < 22.5 -> "YILDIZ"
      norm < 67.5 -> "POYRAZ"
      norm < 112.5 -> "GÜNDOĞUSU"
      norm < 157.5 -> "KEŞİŞLEME"
      norm < 202.5 -> "KIBLE"
      norm < 247.5 -> "LODOS"
      norm < 292.5 -> "GÜNBATISI"
      else -> "KARAYEL"
    }
  }

  /** Short Turkish cardinal code */
  fun turkishCardinal(degrees: Double): String {
    val norm = normalizeDegrees(degrees)
    return when {
      norm >= 337.5 || norm < 22.5 -> "K"
      norm < 67.5 -> "KD"
      norm < 112.5 -> "D"
      norm < 157.5 -> "GD"
      norm < 202.5 -> "G"
      norm < 247.5 -> "GB"
      norm < 292.5 -> "B"
      else -> "KB"
    }
  }

  /** Returns Beaufort scale number and Turkish description from knots */
  fun beaufortTurkish(knots: Double): Pair<Int, String> = when {
    knots < 1.0 -> 0 to "Sakin"
    knots < 4.0 -> 1 to "Hafif Esinti"
    knots < 7.0 -> 2 to "Hafif Rüzgar"
    knots < 11.0 -> 3 to "Tatlı Rüzgar"
    knots < 17.0 -> 4 to "Orta Kuvvet"
    knots < 22.0 -> 5 to "Sertçe Rüzgar"
    knots < 28.0 -> 6 to "Kuvvetli Rüzgar"
    knots < 34.0 -> 7 to "Fırtınamsı"
    knots < 41.0 -> 8 to "Fırtına"
    knots < 48.0 -> 9 to "Kuvvetli Fırtına"
    knots < 56.0 -> 10 to "Tam Fırtına"
    knots < 64.0 -> 11 to "Şiddetli Fırtına"
    else -> 12 to "Kasırga"
  }

  fun wmoWeatherTurkish(code: Int): String = when (code) {
    0 -> "Açık"
    1 -> "Az Bulutlu"
    2 -> "Parçalı Bulutlu"
    3 -> "Kapalı"
    45, 48 -> "Sisli"
    51, 53, 55 -> "Çisenti"
    61, 63, 65 -> "Yağmurlu"
    66, 67 -> "Dondurucu Yağmur"
    71, 73, 75, 77 -> "Kar Yağışlı"
    80, 81, 82 -> "Sağanak Yağış"
    85, 86 -> "Kar Sağanağı"
    95 -> "Gök Gürültülü Fırtına"
    96, 99 -> "Dolulu Fırtına"
    else -> "Değişken"
  }

  fun knotsToKmh(knots: Double): Double = knots * 1.852

  fun knotsToMs(knots: Double): Double = knots * 0.514444

  fun normalizeDegrees(deg: Double): Double {
    val m = deg % 360.0
    return if (m < 0) m + 360.0 else m
  }

  /** Meteorological direction is FROM; arrow pointing WITH the wind blows toward (deg + 180) */
  fun flowTowardDegrees(fromDegrees: Double): Float =
    normalizeDegrees(fromDegrees + 180.0).toFloat()

  fun formatKnots(knots: Double): String = String.format(java.util.Locale.US, "%.1f", knots)

  fun formatDegrees(deg: Double): String = String.format(
    java.util.Locale.US,
    "%03d°",
    normalizeDegrees(deg).roundToInt() % 360
  )

  fun formatClockFromIso(iso: String): String {
    val tIdx = iso.indexOf('T')
    return if (tIdx != -1 && iso.length >= tIdx + 6) iso.substring(tIdx + 1, tIdx + 6) else iso
  }

  fun formatDayShortFromIso(iso: String): String {
    val tIdx = iso.indexOf('T')
    if (tIdx < 10) return ""
    val parts = iso.substring(0, 10).split('-')
    return if (parts.size == 3) "${parts[2]}.${parts[1]}" else ""
  }
}
