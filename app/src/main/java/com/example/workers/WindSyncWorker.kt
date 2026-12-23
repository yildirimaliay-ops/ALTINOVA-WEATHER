package com.example.workers

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.alerts.StormNotificationHelper
import com.example.data.model.AlertLevel
import com.example.data.model.AltinovaStations
import com.example.data.model.WindReading
import com.example.data.preferences.AlertPreferencesRepository
import com.example.data.repository.WindRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodic Android WorkManager worker that continuously polls live authoritative sources
 * (Open-Meteo & Meteoroloji Genel Müdürlüğü) in the background and dispatches high-priority
 * storm notifications whenever wind exceeds the configured threshold (default 15 ktn).
 */
class WindSyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result = coroutineScope {
    val prefsRepo = AlertPreferencesRepository(applicationContext)
    val prefs = prefsRepo.preferencesFlow.first()
    if (!prefs.autoRefreshEnabled || !prefs.notificationsEnabled) {
      return@coroutineScope Result.success()
    }

    val repository = WindRepository()
    val threshold = prefs.stormThresholdKnots.toDouble()

    val openMeteoDeferred = async {
      repository.fetchLiveWindReadings(
        customAriLat = prefs.customAriLat,
        customAriLon = prefs.customAriLon,
      )
    }
    val mgmDeferred = async {
      repository.fetchMgmReading()
    }

    val omResult = openMeteoDeferred.await()
    val mgmResult = mgmDeferred.await()

    val omReadings = omResult.getOrNull().orEmpty()
    val peakOmStorm = omReadings
      .filter { it.alertLevel(threshold, prefs.includeGustsInAlert) == AlertLevel.STORM }
      .maxByOrNull { if (prefs.includeGustsInAlert) maxOf(it.speedKnots, it.gustKnots) else it.speedKnots }

    val mgmReading = mgmResult.getOrNull()
    val mgmStorm = mgmReading != null && mgmReading.isStorm(threshold)

    if (peakOmStorm != null) {
      val key = "om_${peakOmStorm.station.id}_${peakOmStorm.updatedAtIso}_${threshold.toInt()}"
      if (StormNotificationHelper.shouldDispatchAlert(applicationContext, key, isAdvance = false)) {
        val sent = StormNotificationHelper.showStormAlert(
          context = applicationContext,
          reading = peakOmStorm,
          thresholdKnots = threshold,
          playSound = prefs.alarmSoundEnabled,
          soundId = prefs.alarmSoundId,
          isTest = false,
        )
        if (sent) StormNotificationHelper.markAlertDispatched(applicationContext, key, isAdvance = false)
      }
    } else if (mgmStorm && mgmReading != null) {
      val key = "mgm_${mgmReading.merkezId}_${mgmReading.updatedClockTr}_${threshold.toInt()}"
      if (StormNotificationHelper.shouldDispatchAlert(applicationContext, key, isAdvance = false)) {
        val baseStation = AltinovaStations.ALL.first().let { st ->
          if (prefs.customAriLat != null && prefs.customAriLon != null) {
            st.copy(latitude = prefs.customAriLat, longitude = prefs.customAriLon)
          } else {
            st
          }
        }
        val wrapped = WindReading(
          station = baseStation.copy(name = "${mgmReading.stationLabel} (Resmî)"),
          speedKnots = mgmReading.speedKnots ?: 0.0,
          directionDegrees = mgmReading.directionDegrees ?: 0.0,
          gustKnots = mgmReading.speedKnots ?: 0.0,
          temperatureC = mgmReading.temperatureC ?: 0.0,
          humidityPercent = mgmReading.humidityPercent ?: 0,
          pressureHpa = mgmReading.pressureHpa ?: 1013.2,
          weatherCode = 95,
          updatedAtIso = mgmReading.updatedClockTr,
          hourlyForecast = emptyList(),
        )
        val sent = StormNotificationHelper.showStormAlert(
          context = applicationContext,
          reading = wrapped,
          thresholdKnots = threshold,
          playSound = prefs.alarmSoundEnabled,
          soundId = prefs.alarmSoundId,
          isTest = false,
        )
        if (sent) StormNotificationHelper.markAlertDispatched(applicationContext, key, isAdvance = false)
      }
    } else {
      // Early warning alarm at least [advanceAlertHours] (default 1 hour) before high wind hits!
      val upcoming = com.example.data.model.StormForecastUtils.findUpcomingStorm(
        readings = omReadings,
        thresholdKnots = threshold,
        includeGusts = prefs.includeGustsInAlert,
        minLeadHours = prefs.advanceAlertHours.coerceAtLeast(1),
        maxLeadHours = maxOf(prefs.advanceAlertHours + 2, 3),
      )
      if (upcoming != null) {
        val advKey = "adv_${upcoming.station.id}_${upcoming.point.isoTime}_${threshold.toInt()}"
        if (StormNotificationHelper.shouldDispatchAlert(applicationContext, advKey, isAdvance = true)) {
          val sent = StormNotificationHelper.showAdvanceStormAlert(
            context = applicationContext,
            upcoming = upcoming,
            thresholdKnots = threshold,
            playSound = prefs.alarmSoundEnabled,
            soundId = prefs.alarmSoundId,
            isTest = false,
          )
          if (sent) StormNotificationHelper.markAlertDispatched(applicationContext, advKey, isAdvance = true)
        }
      }
    }

    // Evaluate Boya & Raspa upcoming risk in background for Arı Tersanesi
    if (prefs.coatingAlertsEnabled) {
      val primaryReading = omReadings.firstOrNull { it.station.isPrimary } ?: omReadings.firstOrNull()
      if (primaryReading != null) {
        val analysis = com.example.data.model.CoatingEvaluator.analyze(
          reading = primaryReading,
          steelTempOffsetC = prefs.steelTempOffsetC,
          brand = com.example.data.model.CoatingBrand.fromId(prefs.coatingBrandId),
          profile = com.example.data.model.CoatingProfile.fromId(prefs.coatingProfileId),
          method = com.example.data.model.CoatingMethod.fromId(prefs.coatingMethodId),
          classSociety = com.example.data.model.ClassSociety.fromId(prefs.coatingClassId),
        )
        val coatRisk = analysis.upcomingPaintRisk ?: analysis.upcomingBlastRisk
        if (coatRisk != null) {
          val coatKey = "coat_${coatRisk.operation.name}_${coatRisk.isoTime}"
          if (StormNotificationHelper.shouldDispatchCoatingAlert(applicationContext, coatKey)) {
            val sent = StormNotificationHelper.showCoatingRiskAlert(
              context = applicationContext,
              risk = coatRisk,
              playSound = prefs.alarmSoundEnabled,
              soundId = "chime",
            )
            if (sent) StormNotificationHelper.markCoatingAlertDispatched(applicationContext, coatKey)
          }
        }
      }
    }

    if (omResult.isFailure && mgmResult.isFailure) Result.retry() else Result.success()
  }

  companion object {
    private const val UNIQUE_WORK_NAME = "altinova_live_wind_sync_work"

    fun schedule(context: Context) {
      val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
      val request = PeriodicWorkRequestBuilder<WindSyncWorker>(15, TimeUnit.MINUTES)
        .setConstraints(constraints)
        .build()
      WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        UNIQUE_WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        request,
      )
    }

    fun cancel(context: Context) {
      WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
  }
}
