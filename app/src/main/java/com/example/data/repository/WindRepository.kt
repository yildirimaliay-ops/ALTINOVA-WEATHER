package com.example.data.repository

import com.example.data.model.AltinovaStations
import com.example.data.model.HourlyWavePoint
import com.example.data.model.HourlyWindGridFrame
import com.example.data.model.HourlyWindPoint
import com.example.data.model.MarineWaveReading
import com.example.data.model.MgmComparisonUtils
import com.example.data.model.MgmReading
import com.example.data.model.ShipyardStation
import com.example.data.model.WindGridPoint
import com.example.data.model.WindReading
import com.example.data.model.WindRoseUtils
import com.example.data.remote.MgmApi
import com.example.data.remote.OpenMeteoApi
import com.example.data.remote.OpenMeteoMarineApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WindRepository(
  private val api: OpenMeteoApi = OpenMeteoApi.create(),
  private val mgmApi: MgmApi = MgmApi.create(),
  private val marineApi: OpenMeteoMarineApi = OpenMeteoMarineApi.create(),
  private val stations: List<ShipyardStation> = AltinovaStations.ALL,
) {
  suspend fun fetchLiveWindReadings(
    customAriLat: Double? = null,
    customAriLon: Double? = null,
  ): Result<List<WindReading>> = withContext(Dispatchers.IO) {
    runCatching {
      val effectiveStations = stations.map { st ->
        if (st.isPrimary && customAriLat != null && customAriLon != null) {
          st.copy(
            latitude = customAriLat,
            longitude = customAriLon,
            subtitle = "Özel Konum (Haritadan Seçildi)"
          )
        } else {
          st
        }
      }
      val latQuery = effectiveStations.joinToString(",") { it.latitude.toString() }
      val lonQuery = effectiveStations.joinToString(",") { it.longitude.toString() }
      val responses = api.getBatchForecast(latitudes = latQuery, longitudes = lonQuery)

      effectiveStations.mapIndexed { index, station ->
        val dto = responses.getOrNull(index)
          ?: throw IllegalStateException("Eksik istasyon verisi: ${station.name}")
        val current = dto.current
          ?: throw IllegalStateException("Anlık veri bulunamadı: ${station.name}")

        val hourly = dto.hourly?.let { h ->
          val currentHourPrefix = if (current.time.length >= 13) current.time.substring(0, 13) else ""
          val startIndex = h.time.indexOfFirst { it.startsWith(currentHourPrefix) }.coerceAtLeast(0)
          val count = minOf(h.time.size, h.windSpeed10m.size, h.windDirection10m.size, h.windGusts10m.size)
          (startIndex until minOf(startIndex + 25, count)).map { i ->
            val t = h.time[i]
            HourlyWindPoint(
              isoTime = t,
              hourLabel = WindRoseUtils.formatClockFromIso(t),
              dayLabel = WindRoseUtils.formatDayShortFromIso(t),
              speedKnots = h.windSpeed10m[i],
              directionDegrees = h.windDirection10m[i],
              gustKnots = h.windGusts10m[i],
              precipitationMm = h.precipitation.getOrNull(i) ?: 0.0,
              rainProbabilityPercent = h.precipitationProbability.getOrNull(i) ?: 0,
              temperatureC = h.temperature2m.getOrNull(i),
              humidityPercent = h.relativeHumidity2m.getOrNull(i),
              dewPointC = h.dewPoint2m.getOrNull(i),
            )
          }
        } ?: emptyList()

        WindReading(
          station = station,
          speedKnots = current.windSpeed10m,
          directionDegrees = current.windDirection10m,
          gustKnots = current.windGusts10m,
          temperatureC = current.temperature2m,
          humidityPercent = current.relativeHumidity2m,
          pressureHpa = current.surfacePressure,
          weatherCode = current.weatherCode,
          updatedAtIso = current.time,
          hourlyForecast = hourly,
          precipitationMm = current.precipitation ?: current.rain ?: hourly.firstOrNull()?.precipitationMm ?: 0.0,
          rainProbabilityPercent = hourly.firstOrNull()?.rainProbabilityPercent ?: 0,
          dewPointC = current.dewPoint2m ?: hourly.firstOrNull()?.dewPointC,
        )
      }
    }
  }

  /** Fetches live official measurement from Meteoroloji Genel Müdürlüğü (MGM) for Altınova/Yalova */
  suspend fun fetchMgmReading(): Result<MgmReading> = withContext(Dispatchers.IO) {
    runCatching {
      val altinovaCenters = runCatching {
        mgmApi.getDistrictCenters(province = "Yalova", district = "Altınova")
      }.getOrDefault(emptyList())

      val isFallbackProvince = altinovaCenters.isEmpty()
      val selectedCenter = altinovaCenters.firstOrNull()
        ?: mgmApi.getProvinceCenters(province = "Yalova").firstOrNull()
        ?: throw IllegalStateException("MGM Yalova/Altınova istasyon kaydı bulunamadı.")

      val merkezId = selectedCenter.merkezId
        ?: throw IllegalStateException("MGM merkez ID alınamadı.")

      var latestList = runCatching {
        mgmApi.getLatestConditionsByCenter(merkezId)
      }.getOrDefault(emptyList())

      if (latestList.isEmpty() && selectedCenter.sondurumIstNo != null) {
        latestList = runCatching {
          mgmApi.getLatestConditionsByStation(selectedCenter.sondurumIstNo)
        }.getOrDefault(emptyList())
      }

      val latest = latestList.firstOrNull()
        ?: throw IllegalStateException("MGM anlık ölçüm verisi boş döndü.")

      val kmh = MgmComparisonUtils.sanitizeMgmNumber(latest.ruzgarHiz)
      val knots = kmh?.let { it / 1.852 }
      val dirDeg = MgmComparisonUtils.sanitizeMgmNumber(latest.ruzgarYon)
      val temp = MgmComparisonUtils.sanitizeMgmNumber(latest.sicaklik)
      val hum = MgmComparisonUtils.sanitizeMgmNumber(latest.nem)?.toInt()
      val pressure = MgmComparisonUtils.sanitizeMgmNumber(latest.denizeIndirgenmisBasinc)
        ?: MgmComparisonUtils.sanitizeMgmNumber(latest.aktuelBasinc)

      val stationName = buildString {
        append("MGM ")
        append(selectedCenter.ilce?.takeIf { it.isNotBlank() } ?: selectedCenter.il ?: "Yalova")
      }

      MgmReading(
        stationLabel = stationName,
        merkezId = merkezId,
        speedKnots = knots,
        speedKmh = kmh,
        directionDegrees = dirDeg,
        temperatureC = temp,
        humidityPercent = hum,
        pressureHpa = pressure,
        conditionCode = latest.hadiseKodu.orEmpty(),
        conditionText = MgmComparisonUtils.mgmConditionTurkish(latest.hadiseKodu),
        updatedClockTr = MgmComparisonUtils.formatMgmClockTr(latest.veriZamani),
        isFallbackProvinceCenter = isFallbackProvince,
      )
    }
  }

  /** Fetches live wave height, period, direction & swell offshore of Arı Tersanesi (İzmit Gulf) */
  suspend fun fetchMarineWaveReading(
    latitude: Double = AltinovaStations.DEFAULT_ARI_LAT,
    longitude: Double = AltinovaStations.DEFAULT_ARI_LON,
  ): Result<MarineWaveReading> = withContext(Dispatchers.IO) {
    runCatching {
      val response = marineApi.getMarineForecast(
        latitude = latitude,
        longitude = longitude,
      )
      val current = response.current
        ?: throw IllegalStateException("Anlık dalga verisi alınamadı.")
      val waveH = current.waveHeight
        ?: throw IllegalStateException("Bu nokta için dalga boyu verisi mevcut değil.")

      val hourlyWaves = response.hourly?.let { h ->
        val currentHourPrefix = if (current.time.length >= 13) current.time.substring(0, 13) else ""
        val startIndex = h.time.indexOfFirst { it.startsWith(currentHourPrefix) }.coerceAtLeast(0)
        val count = minOf(h.time.size, h.waveHeight.size)
        (startIndex until minOf(startIndex + 25, count)).mapNotNull { i ->
          val wh = h.waveHeight[i] ?: return@mapNotNull null
          val t = h.time[i]
          HourlyWavePoint(
            isoTime = t,
            hourLabel = WindRoseUtils.formatClockFromIso(t),
            dayLabel = WindRoseUtils.formatDayShortFromIso(t),
            waveHeightMeters = wh,
            waveDirectionDegrees = h.waveDirection.getOrNull(i) ?: (current.waveDirection ?: 0.0),
            wavePeriodSeconds = h.wavePeriod.getOrNull(i) ?: (current.wavePeriod ?: 0.0),
          )
        }
      } ?: emptyList()

      MarineWaveReading(
        waveHeightMeters = waveH,
        waveDirectionDegrees = current.waveDirection ?: 0.0,
        wavePeriodSeconds = current.wavePeriod ?: 0.0,
        windWaveHeightMeters = current.windWaveHeight ?: waveH,
        swellWaveHeightMeters = current.swellWaveHeight ?: 0.0,
        gridLat = response.latitude,
        gridLon = response.longitude,
        updatedAtIso = current.time,
        hourlyWaves = hourlyWaves,
      )
    }
  }

  /** Fetches a 25-hour (0..+24h) timeline of 4x4 real-time wind grids across Yalova / Altınova / İzmit Gulf */
  suspend fun fetchWindFieldTimeline(
    centerLat: Double = AltinovaStations.DEFAULT_ARI_LAT,
    centerLon: Double = AltinovaStations.DEFAULT_ARI_LON,
    modelParam: String? = null,
    hoursCount: Int = 25,
  ): Result<List<HourlyWindGridFrame>> = withContext(Dispatchers.IO) {
    runCatching {
      val latOffsets = listOf(-0.10, -0.03, 0.04, 0.11)
      val lonOffsets = listOf(-0.18, -0.06, 0.06, 0.18)
      val coords = mutableListOf<Pair<Double, Double>>()
      for (dLat in latOffsets) {
        for (dLon in lonOffsets) {
          coords.add((centerLat + dLat) to (centerLon + dLon))
        }
      }
      val latQuery = coords.joinToString(",") { String.format(java.util.Locale.US, "%.4f", it.first) }
      val lonQuery = coords.joinToString(",") { String.format(java.util.Locale.US, "%.4f", it.second) }
      val responses = api.getWindGrid(
        latitudes = latQuery,
        longitudes = lonQuery,
        models = modelParam,
      )
      val firstResp = responses.firstOrNull()
        ?: throw IllegalStateException("Rüzgar alanı verisi boş döndü.")
      val refHourly = firstResp.hourly
      val refCurrentTime = firstResp.current?.time.orEmpty()
      val currentHourPrefix = if (refCurrentTime.length >= 13) refCurrentTime.substring(0, 13) else ""

      if (refHourly == null || refHourly.time.isEmpty()) {
        val currentPoints = coords.mapIndexedNotNull { idx, (lat, lon) ->
          val cur = responses.getOrNull(idx)?.current ?: return@mapIndexedNotNull null
          WindGridPoint(
            latitude = lat,
            longitude = lon,
            speedKnots = cur.windSpeed10m,
            directionDegrees = cur.windDirection10m,
            gustKnots = cur.windGusts10m,
            precipitationMm = cur.precipitation ?: cur.rain ?: 0.0,
            rainProbabilityPercent = 0,
          )
        }
        return@runCatching listOf(
          HourlyWindGridFrame(
            isoTime = refCurrentTime,
            hourLabel = WindRoseUtils.formatClockFromIso(refCurrentTime),
            dayLabel = WindRoseUtils.formatDayShortFromIso(refCurrentTime),
            points = currentPoints,
          )
        )
      }

      val startIdx = refHourly.time.indexOfFirst { it.startsWith(currentHourPrefix) }.coerceAtLeast(0)
      val endIdx = minOf(startIdx + hoursCount, refHourly.time.size)

      (startIdx until endIdx).map { hIdx ->
        val iso = refHourly.time[hIdx]
        val points = coords.mapIndexedNotNull { idx, (lat, lon) ->
          val resp = responses.getOrNull(idx) ?: return@mapIndexedNotNull null
          val hr = resp.hourly
          if (hIdx == startIdx && resp.current != null) {
            val cur = resp.current
            WindGridPoint(
              latitude = lat,
              longitude = lon,
              speedKnots = cur.windSpeed10m,
              directionDegrees = cur.windDirection10m,
              gustKnots = cur.windGusts10m,
              precipitationMm = cur.precipitation ?: cur.rain ?: hr?.precipitation?.getOrNull(hIdx) ?: 0.0,
              rainProbabilityPercent = hr?.precipitationProbability?.getOrNull(hIdx) ?: 0,
            )
          } else if (hr != null &&
            hIdx < hr.windSpeed10m.size &&
            hIdx < hr.windDirection10m.size &&
            hIdx < hr.windGusts10m.size
          ) {
            WindGridPoint(
              latitude = lat,
              longitude = lon,
              speedKnots = hr.windSpeed10m[hIdx],
              directionDegrees = hr.windDirection10m[hIdx],
              gustKnots = hr.windGusts10m[hIdx],
              precipitationMm = hr.precipitation.getOrNull(hIdx) ?: 0.0,
              rainProbabilityPercent = hr.precipitationProbability.getOrNull(hIdx) ?: 0,
            )
          } else {
            val cur = resp.current ?: return@mapIndexedNotNull null
            WindGridPoint(
              latitude = lat,
              longitude = lon,
              speedKnots = cur.windSpeed10m,
              directionDegrees = cur.windDirection10m,
              gustKnots = cur.windGusts10m,
              precipitationMm = cur.precipitation ?: cur.rain ?: 0.0,
              rainProbabilityPercent = 0,
            )
          }
        }
        HourlyWindGridFrame(
          isoTime = iso,
          hourLabel = WindRoseUtils.formatClockFromIso(iso),
          dayLabel = WindRoseUtils.formatDayShortFromIso(iso),
          points = points,
        )
      }
    }
  }

  /** Fetches the current 4x4 real-time wind grid across Yalova / Altınova / İzmit Gulf */
  suspend fun fetchWindFieldGrid(
    centerLat: Double = AltinovaStations.DEFAULT_ARI_LAT,
    centerLon: Double = AltinovaStations.DEFAULT_ARI_LON,
    modelParam: String? = null,
  ): Result<List<WindGridPoint>> =
    fetchWindFieldTimeline(centerLat, centerLon, modelParam, hoursCount = 1)
      .map { it.firstOrNull()?.points.orEmpty() }
}
