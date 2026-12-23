package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alerts.StormNotificationHelper
import com.example.data.model.AlertLevel
import com.example.data.model.AltinovaStations
import com.example.data.model.ClassSociety
import com.example.data.model.CoatingAnalysis
import com.example.data.model.CoatingBrand
import com.example.data.model.CoatingEvaluator
import com.example.data.model.CoatingMethod
import com.example.data.model.CoatingProfile
import com.example.data.model.HourlyWindGridFrame
import com.example.data.model.MgmStatus
import com.example.data.model.StormForecastUtils
import com.example.data.model.UpcomingStormForecast
import com.example.data.model.WaveStatus
import com.example.data.model.WindGridPoint
import com.example.data.model.WindReading
import com.example.data.preferences.AlertPreferences
import com.example.data.preferences.AlertPreferencesRepository
import com.example.data.repository.WindRepository
import com.example.workers.WindSyncWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class WindUiState(
  val readings: List<WindReading> = emptyList(),
  val selectedStationId: String = AltinovaStations.ALL.first().id,
  val mgmStatus: MgmStatus = MgmStatus.Loading,
  val marineStatus: WaveStatus = WaveStatus.Loading,
  val windGridPoints: List<WindGridPoint> = emptyList(),
  val windGridFrames: List<HourlyWindGridFrame> = emptyList(),
  val windFlowModel: String? = "ecmwf_ifs025",
  val isLoading: Boolean = true,
  val isRefreshing: Boolean = false,
  val errorMessage: String? = null,
  val lastSyncClock: String? = null,
  val lastRefreshModeLabel: String = "Otomatik",
  val secondsUntilNextRefresh: Int? = null,
  val preferences: AlertPreferences = AlertPreferences(),
  val feedbackMessage: String? = null,
) {
  val selectedReading: WindReading?
    get() = readings.firstOrNull { it.station.id == selectedStationId } ?: readings.firstOrNull()

  val stormReadings: List<WindReading>
    get() = readings.filter {
      it.alertLevel(
        thresholdKnots = preferences.stormThresholdKnots.toDouble(),
        includeGusts = preferences.includeGustsInAlert
      ) == AlertLevel.STORM
    }.sortedByDescending {
      if (preferences.includeGustsInAlert) maxOf(it.speedKnots, it.gustKnots) else it.speedKnots
    }

  val peakStormReading: WindReading?
    get() = stormReadings.firstOrNull()

  val hasActiveStorm: Boolean
    get() {
      val mgmStorm = (mgmStatus as? MgmStatus.Success)
        ?.reading
        ?.isStorm(preferences.stormThresholdKnots.toDouble()) == true
      return stormReadings.isNotEmpty() || mgmStorm
    }

  val upcomingStorm: UpcomingStormForecast?
    get() = StormForecastUtils.findUpcomingStorm(
      readings = readings,
      thresholdKnots = preferences.stormThresholdKnots.toDouble(),
      includeGusts = preferences.includeGustsInAlert,
      minLeadHours = preferences.advanceAlertHours.coerceAtLeast(1),
      maxLeadHours = maxOf(preferences.advanceAlertHours + 2, 3),
    )

  val effectiveAriLat: Double
    get() = preferences.customAriLat ?: AltinovaStations.DEFAULT_ARI_LAT

  val effectiveAriLon: Double
    get() = preferences.customAriLon ?: AltinovaStations.DEFAULT_ARI_LON

  val hasCustomAriLocation: Boolean
    get() = preferences.customAriLat != null && preferences.customAriLon != null

  val selectedCoatingAnalysis: CoatingAnalysis?
    get() = selectedReading?.let { reading ->
      CoatingEvaluator.analyze(
        reading = reading,
        steelTempOffsetC = preferences.steelTempOffsetC,
        brand = CoatingBrand.fromId(preferences.coatingBrandId),
        profile = CoatingProfile.fromId(preferences.coatingProfileId),
        method = CoatingMethod.fromId(preferences.coatingMethodId),
        classSociety = ClassSociety.fromId(preferences.coatingClassId),
      )
    }
}

class WindViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = WindRepository()
  private val preferencesRepo = AlertPreferencesRepository(application.applicationContext)

  private val _uiState = MutableStateFlow(WindUiState())
  val uiState: StateFlow<WindUiState> = _uiState.asStateFlow()

  private var autoRefreshJob: Job? = null
  private var lastNotifiedKey: String? = null
  private var lastSyncEpochMs: Long = 0L

  init {
    StormNotificationHelper.createChannel(application.applicationContext)
    observePreferences()
    refreshNow(initialLoad = true, isManual = false)
  }

  private fun observePreferences() {
    viewModelScope.launch {
      preferencesRepo.preferencesFlow.collect { prefs ->
        val prev = _uiState.value.preferences
        val scheduleChanged = autoRefreshJob == null ||
          prev.autoRefreshMinutes != prefs.autoRefreshMinutes ||
          prev.autoRefreshEnabled != prefs.autoRefreshEnabled
        val coordsChanged = prev.customAriLat != prefs.customAriLat ||
          prev.customAriLon != prefs.customAriLon

        _uiState.update { it.copy(preferences = prefs) }

        if (scheduleChanged) {
          syncAutoRefreshState(prefs)
        }
        if (coordsChanged) {
          refreshNow(initialLoad = false, isManual = false)
        }
        evaluateStormNotification()
      }
    }
  }

  private fun syncAutoRefreshState(prefs: AlertPreferences) {
    autoRefreshJob?.cancel()
    if (!prefs.autoRefreshEnabled) {
      WindSyncWorker.cancel(getApplication())
      _uiState.update { it.copy(secondsUntilNextRefresh = null) }
      return
    }

    // Background 15-minute WorkManager monitoring for continuous live alerts even when closed
    WindSyncWorker.schedule(getApplication())

    // Foreground second-by-second countdown timer while the app is open
    autoRefreshJob = viewModelScope.launch {
      val intervalSeconds = prefs.autoRefreshMinutes.coerceIn(1, 30) * 60
      while (isActive) {
        for (remaining in intervalSeconds downTo 1) {
          _uiState.update { it.copy(secondsUntilNextRefresh = remaining) }
          delay(1000L)
        }
        refreshNow(initialLoad = false, isManual = false)
      }
    }
  }

  fun onAppResumed() {
    val prefs = _uiState.value.preferences
    if (!prefs.autoRefreshEnabled) return
    val ageMs = System.currentTimeMillis() - lastSyncEpochMs
    if (lastSyncEpochMs > 0L && ageMs >= 60_000L) {
      refreshNow(initialLoad = false, isManual = false)
    }
  }

  fun refreshNow(initialLoad: Boolean = false, isManual: Boolean = true) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoading = initialLoad && it.readings.isEmpty(),
          isRefreshing = !initialLoad || it.readings.isNotEmpty(),
          errorMessage = null,
          lastRefreshModeLabel = if (isManual) "Elle" else "Otomatik",
        )
      }
      val prefs = _uiState.value.preferences
      val result = repository.fetchLiveWindReadings(
        customAriLat = prefs.customAriLat,
        customAriLon = prefs.customAriLon,
      )
      result.fold(
        onSuccess = { readings ->
          lastSyncEpochMs = System.currentTimeMillis()
          val clock = java.text.SimpleDateFormat("HH:mm", java.util.Locale("tr", "TR"))
            .format(java.util.Date())
          _uiState.update {
            it.copy(
              readings = readings,
              isLoading = false,
              isRefreshing = false,
              errorMessage = null,
              lastSyncClock = clock,
              feedbackMessage = if (isManual && !initialLoad) {
                "Canlı veriler güncellendi (Open-Meteo, MGM & Dalga • $clock)."
              } else {
                it.feedbackMessage
              }
            )
          }
          val latestPrefs = _uiState.value.preferences
          if (latestPrefs.autoRefreshEnabled) {
            syncAutoRefreshState(latestPrefs)
          }
          evaluateStormNotification()
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isLoading = false,
              isRefreshing = false,
              errorMessage = error.localizedMessage ?: "Bağlantı hatası oluştu.",
              feedbackMessage = if (isManual && !initialLoad) {
                "Güncelleme başarısız: internet bağlantınızı kontrol edin."
              } else {
                it.feedbackMessage
              }
            )
          }
        }
      )
    }

    // Always pull live official MGM, Marine wave & wind field grid feeds in parallel
    refreshMgmOnly()
    refreshMarineOnly()
    refreshWindGridOnly(_uiState.value.windFlowModel)
  }

  fun selectWindFlowModel(modelParam: String?) {
    _uiState.update { it.copy(windFlowModel = modelParam) }
    refreshWindGridOnly(modelParam)
  }

  fun refreshWindGridOnly(modelParam: String? = _uiState.value.windFlowModel) {
    viewModelScope.launch {
      val state = _uiState.value
      val timelineResult = repository.fetchWindFieldTimeline(
        centerLat = state.effectiveAriLat,
        centerLon = state.effectiveAriLon,
        modelParam = modelParam,
        hoursCount = 25,
      )
      timelineResult.onSuccess { frames ->
        _uiState.update {
          it.copy(
            windGridFrames = frames,
            windGridPoints = frames.firstOrNull()?.points.orEmpty(),
          )
        }
      }
    }
  }

  fun refreshMarineOnly() {
    viewModelScope.launch {
      val state = _uiState.value
      _uiState.update {
        if (it.marineStatus is WaveStatus.Success) it else it.copy(marineStatus = WaveStatus.Loading)
      }
      val waveResult = repository.fetchMarineWaveReading(
        latitude = state.effectiveAriLat,
        longitude = state.effectiveAriLon,
      )
      waveResult.fold(
        onSuccess = { reading ->
          _uiState.update { it.copy(marineStatus = WaveStatus.Success(reading)) }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              marineStatus = WaveStatus.Unavailable(
                err.localizedMessage ?: "Dalga boyu verisi şu an alınamadı."
              )
            )
          }
        }
      )
    }
  }

  fun refreshMgmOnly() {
    viewModelScope.launch {
      _uiState.update {
        if (it.mgmStatus is MgmStatus.Success) it else it.copy(mgmStatus = MgmStatus.Loading)
      }
      val mgmResult = repository.fetchMgmReading()
      mgmResult.fold(
        onSuccess = { reading ->
          _uiState.update { it.copy(mgmStatus = MgmStatus.Success(reading)) }
          evaluateStormNotification()
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              mgmStatus = MgmStatus.Unavailable(
                err.localizedMessage ?: "MGM servisine şu an doğrudan erişilemedi."
              )
            )
          }
        }
      )
    }
  }

  private fun evaluateStormNotification() {
    val state = _uiState.value
    if (!state.preferences.notificationsEnabled) return
    val threshold = state.preferences.stormThresholdKnots.toDouble()
    val playSound = state.preferences.alarmSoundEnabled
    val soundId = state.preferences.alarmSoundId
    val ctx = getApplication<Application>()

    // Evaluate Boya & Raspa upcoming risk independently (quiet chime if enabled)
    if (state.preferences.coatingAlertsEnabled) {
      val coatRisk = state.selectedCoatingAnalysis?.let { it.upcomingPaintRisk ?: it.upcomingBlastRisk }
      if (coatRisk != null) {
        val coatKey = "coat_${coatRisk.operation.name}_${coatRisk.isoTime}"
        if (StormNotificationHelper.shouldDispatchCoatingAlert(ctx, coatKey)) {
          val sent = StormNotificationHelper.showCoatingRiskAlert(
            context = ctx,
            risk = coatRisk,
            playSound = playSound,
            soundId = "chime",
          )
          if (sent) StormNotificationHelper.markCoatingAlertDispatched(ctx, coatKey)
        }
      }
    }

    val peakOm = state.peakStormReading
    if (peakOm != null) {
      val notifyKey = "om_${peakOm.station.id}_${peakOm.updatedAtIso}_${threshold.toInt()}"
      if (notifyKey != lastNotifiedKey &&
        StormNotificationHelper.shouldDispatchAlert(ctx, notifyKey, isAdvance = false)
      ) {
        val sent = StormNotificationHelper.showStormAlert(
          context = ctx,
          reading = peakOm,
          thresholdKnots = threshold,
          playSound = playSound,
          soundId = soundId,
          isTest = false,
        )
        if (sent) {
          lastNotifiedKey = notifyKey
          StormNotificationHelper.markAlertDispatched(ctx, notifyKey, isAdvance = false)
        }
      }
      return
    }

    val mgm = (state.mgmStatus as? MgmStatus.Success)?.reading
    if (mgm != null && mgm.isStorm(threshold)) {
      val notifyKey = "mgm_${mgm.merkezId}_${mgm.updatedClockTr}_${threshold.toInt()}"
      if (notifyKey != lastNotifiedKey &&
        StormNotificationHelper.shouldDispatchAlert(ctx, notifyKey, isAdvance = false)
      ) {
        val baseStation = AltinovaStations.ALL.first().copy(
          name = "${mgm.stationLabel} (Resmî)",
          latitude = state.effectiveAriLat,
          longitude = state.effectiveAriLon,
        )
        val wrapped = WindReading(
          station = baseStation,
          speedKnots = mgm.speedKnots ?: 0.0,
          directionDegrees = mgm.directionDegrees ?: 0.0,
          gustKnots = mgm.speedKnots ?: 0.0,
          temperatureC = mgm.temperatureC ?: 0.0,
          humidityPercent = mgm.humidityPercent ?: 0,
          pressureHpa = mgm.pressureHpa ?: 1013.2,
          weatherCode = 95,
          updatedAtIso = mgm.updatedClockTr,
          hourlyForecast = emptyList(),
        )
        val sent = StormNotificationHelper.showStormAlert(
          context = ctx,
          reading = wrapped,
          thresholdKnots = threshold,
          playSound = playSound,
          soundId = soundId,
          isTest = false,
        )
        if (sent) {
          lastNotifiedKey = notifyKey
          StormNotificationHelper.markAlertDispatched(ctx, notifyKey, isAdvance = false)
        }
      }
      return
    }

    // Early warning alarm: rings at least [advanceAlertHours] (default 1 hour) before storm hits!
    val upcoming = state.upcomingStorm
    if (upcoming != null) {
      val advKey = "adv_${upcoming.station.id}_${upcoming.point.isoTime}_${threshold.toInt()}"
      if (advKey != lastNotifiedKey &&
        StormNotificationHelper.shouldDispatchAlert(ctx, advKey, isAdvance = true)
      ) {
        val sent = StormNotificationHelper.showAdvanceStormAlert(
          context = ctx,
          upcoming = upcoming,
          thresholdKnots = threshold,
          playSound = playSound,
          soundId = soundId,
          isTest = false,
        )
        if (sent) {
          lastNotifiedKey = advKey
          StormNotificationHelper.markAlertDispatched(ctx, advKey, isAdvance = true)
        }
      }
    }
  }

  fun selectStation(stationId: String) {
    _uiState.update { it.copy(selectedStationId = stationId) }
  }

  fun updateStormThreshold(knots: Float) {
    viewModelScope.launch {
      preferencesRepo.setStormThreshold(knots)
    }
  }

  fun updateNotificationsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepo.setNotificationsEnabled(enabled)
    }
  }

  fun updateIncludeGusts(include: Boolean) {
    viewModelScope.launch {
      preferencesRepo.setIncludeGustsInAlert(include)
    }
  }

  fun updateDarkTheme(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepo.setDarkThemeEnabled(enabled)
    }
  }

  fun updateAutoRefreshEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepo.setAutoRefreshEnabled(enabled)
      _uiState.update {
        it.copy(
          feedbackMessage = if (enabled) {
            "Otomatik canlı güncelleme açıldı (arka plan 15 dk + uygulama içi sayaç)."
          } else {
            "Elle güncelleme moduna geçildi. Yenile butonunu kullanabilirsiniz."
          }
        )
      }
    }
  }

  fun updateAutoRefreshMinutes(minutes: Int) {
    viewModelScope.launch {
      preferencesRepo.setAutoRefreshMinutes(minutes)
    }
  }

  fun updateAriLocation(lat: Double, lon: Double) {
    viewModelScope.launch {
      preferencesRepo.setCustomAriLocation(lat, lon)
      _uiState.update {
        it.copy(
          selectedStationId = "ari",
          feedbackMessage = "Arı Tersanesi konumu kaydedildi (${String.format(java.util.Locale.US, "%.5f", lat)}, ${String.format(java.util.Locale.US, "%.5f", lon)})."
        )
      }
    }
  }

  fun resetAriLocation() {
    viewModelScope.launch {
      preferencesRepo.clearCustomAriLocation()
      _uiState.update {
        it.copy(
          selectedStationId = "ari",
          feedbackMessage = "Arı Tersanesi varsayılan adrese sıfırlandı (Hakkı Kan Cad. No:14)."
        )
      }
    }
  }

  fun updateAlarmSoundEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepo.setAlarmSoundEnabled(enabled)
    }
  }

  fun updateAdvanceAlertHours(hours: Int) {
    viewModelScope.launch {
      preferencesRepo.setAdvanceAlertHours(hours)
    }
  }

  fun updateAlarmSoundId(soundId: String) {
    viewModelScope.launch {
      preferencesRepo.setAlarmSoundId(soundId)
      StormNotificationHelper.createChannel(getApplication(), soundId)
    }
  }

  fun previewAlarmSound(soundId: String) {
    StormNotificationHelper.previewAlarmSound(getApplication(), soundId)
  }

  fun updateCoatingAlertsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepo.setCoatingAlertsEnabled(enabled)
    }
  }

  fun updateSteelTempOffsetC(offsetC: Double) {
    viewModelScope.launch {
      preferencesRepo.setSteelTempOffsetC(offsetC)
    }
  }

  fun updateCoatingBrandId(brandId: String) {
    viewModelScope.launch {
      preferencesRepo.setCoatingBrandId(brandId)
    }
  }

  fun updateCoatingProfileId(profileId: String) {
    viewModelScope.launch {
      preferencesRepo.setCoatingProfileId(profileId)
    }
  }

  fun updateCoatingMethodId(methodId: String) {
    viewModelScope.launch {
      preferencesRepo.setCoatingMethodId(methodId)
    }
  }

  fun updateCoatingClassId(classId: String) {
    viewModelScope.launch {
      preferencesRepo.setCoatingClassId(classId)
    }
  }

  fun sendTestStormAlert(): Boolean {
    val state = _uiState.value
    val sample = state.selectedReading ?: return false
    val leadHours = state.preferences.advanceAlertHours.coerceAtLeast(1)
    val soundId = state.preferences.alarmSoundId
    val targetPoint = sample.hourlyForecast.getOrNull(leadHours)?.copy(
      speedKnots = maxOf(sample.speedKnots, state.preferences.stormThresholdKnots.toDouble() + 3.4),
      gustKnots = maxOf(sample.gustKnots, state.preferences.stormThresholdKnots.toDouble() + 7.2),
    ) ?: com.example.data.model.HourlyWindPoint(
      isoTime = sample.updatedAtIso,
      hourLabel = "Test",
      dayLabel = "Bugün",
      speedKnots = maxOf(sample.speedKnots, state.preferences.stormThresholdKnots.toDouble() + 3.4),
      directionDegrees = sample.directionDegrees,
      gustKnots = maxOf(sample.gustKnots, state.preferences.stormThresholdKnots.toDouble() + 7.2),
    )
    val sent = StormNotificationHelper.showAdvanceStormAlert(
      context = getApplication(),
      upcoming = UpcomingStormForecast(
        station = sample.station,
        point = targetPoint,
        hoursAhead = leadHours,
        effectiveSpeedKnots = targetPoint.gustKnots,
      ),
      thresholdKnots = state.preferences.stormThresholdKnots.toDouble(),
      playSound = state.preferences.alarmSoundEnabled,
      soundId = soundId,
      isTest = true,
    )
    val label = com.example.alerts.AlarmSoundOption.fromId(soundId).label
    _uiState.update {
      it.copy(
        feedbackMessage = if (sent) {
          "Alarm testi ($label • $leadHours sa öncesi) gönderildi."
        } else {
          "Bildirim izni kapalı; test sesi çalındı. Lütfen bildirim izni verin."
        }
      )
    }
    return sent
  }

  fun clearFeedback() {
    _uiState.update { it.copy(feedbackMessage = null) }
  }

  override fun onCleared() {
    autoRefreshJob?.cancel()
    super.onCleared()
  }
}
