package com.example.alerts

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RawRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.UpcomingCoatingRisk
import com.example.data.model.UpcomingStormForecast
import com.example.data.model.WindReading
import com.example.data.model.WindRoseUtils

enum class AlarmSoundOption(
  val id: String,
  val label: String,
  val description: String,
  @param:RawRes val rawRes: Int,
) {
  BRIDGE(
    id = "bridge",
    label = "Köprüüstü Alarmı",
    description = "Net iki tonlu gemi uyarı sinyali",
    rawRes = R.raw.storm_siren,
  ),
  CHIME(
    id = "chime",
    label = "Dijital Çan",
    description = "Modern üçlü radar uyarı çanı",
    rawRes = R.raw.alarm_chime,
  ),
  FOGHORN(
    id = "foghorn",
    label = "Gemi Düdüğü",
    description = "Derin çift tonlu vapur/gemi düdüğü",
    rawRes = R.raw.alarm_foghorn,
  );

  companion object {
    fun fromId(id: String?): AlarmSoundOption =
      entries.firstOrNull { it.id == id } ?: BRIDGE
  }
}

object StormNotificationHelper {
  private const val OLD_CHANNEL_ID_1 = "altinova_storm_alerts"
  private const val OLD_CHANNEL_ID_2 = "altinova_storm_alarm_v2"
  private const val OLD_CHANNEL_ID_3 = "altinova_storm_siren_v3"
  const val CHANNEL_ID = "altinova_storm_bridge_v4"
  private const val STORM_NOTIFICATION_ID = 15001
  private const val ADVANCE_NOTIFICATION_ID = 15002
  private const val COATING_NOTIFICATION_ID = 15003
  private const val PREFS_NAME = "storm_alert_dedup_prefs"
  private const val KEY_LAST_ALERT = "last_alert_key"
  private const val KEY_LAST_ADVANCE_ALERT = "last_advance_alert_key"
  private const val KEY_LAST_COATING_ALERT = "last_coating_alert_key"

  private val ALERT_VIBRATION_PATTERN = longArrayOf(0, 320, 140, 320, 180, 650)
  private val ALERT_VIBRATION_AMPLITUDES = intArrayOf(0, 220, 0, 220, 0, 255)

  private val mainHandler = Handler(Looper.getMainLooper())
  private var activePlayer: MediaPlayer? = null

  private fun resolveAlarmSoundUri(context: Context, soundId: String): Uri {
    val opt = AlarmSoundOption.fromId(soundId)
    return Uri.parse("android.resource://${context.packageName}/${opt.rawRes}")
  }

  private fun fallbackAlarmUri(): Uri? {
    return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
      ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
      ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
  }

  fun createChannel(context: Context, soundId: String = "bridge") {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      // Clean up legacy channels so the refined maritime sound replaces the old siren immediately
      runCatching { manager.deleteNotificationChannel(OLD_CHANNEL_ID_1) }
      runCatching { manager.deleteNotificationChannel(OLD_CHANNEL_ID_2) }
      runCatching { manager.deleteNotificationChannel(OLD_CHANNEL_ID_3) }

      val name = context.getString(R.string.notification_channel_name)
      val descriptionText = context.getString(R.string.notification_channel_desc)
      val soundUri = resolveAlarmSoundUri(context, soundId)
      val audioAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

      val channel = NotificationChannel(
        CHANNEL_ID,
        name,
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = descriptionText
        enableVibration(true)
        vibrationPattern = ALERT_VIBRATION_PATTERN
        enableLights(true)
        lightColor = Color.RED
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        setSound(soundUri, audioAttrs)
        setBypassDnd(false)
      }
      manager.createNotificationChannel(channel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun shouldDispatchAlert(context: Context, key: String, isAdvance: Boolean): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val prefKey = if (isAdvance) KEY_LAST_ADVANCE_ALERT else KEY_LAST_ALERT
    return prefs.getString(prefKey, null) != key
  }

  fun markAlertDispatched(context: Context, key: String, isAdvance: Boolean) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val prefKey = if (isAdvance) KEY_LAST_ADVANCE_ALERT else KEY_LAST_ALERT
    prefs.edit().putString(prefKey, key).apply()
  }

  fun shouldDispatchCoatingAlert(context: Context, key: String): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getString(KEY_LAST_COATING_ALERT, null) != key
  }

  fun markCoatingAlertDispatched(context: Context, key: String) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_LAST_COATING_ALERT, key).apply()
  }

  fun previewAlarmSound(context: Context, soundId: String) {
    playAlarmBurst(context, soundId, vibrate = false)
  }

  /** Shows immediate storm alarm notification + selected maritime alarm tone + vibration */
  fun showStormAlert(
    context: Context,
    reading: WindReading,
    thresholdKnots: Double,
    playSound: Boolean = true,
    soundId: String = "bridge",
    isTest: Boolean = false,
  ): Boolean {
    createChannel(context, soundId)
    if (!hasNotificationPermission(context)) {
      if (playSound) playAlarmBurst(context, soundId, vibrate = true)
      return false
    }

    val pendingIntent = buildLaunchPendingIntent(context)
    val windName = WindRoseUtils.turkishWindName(reading.directionDegrees)
    val speedText = WindRoseUtils.formatKnots(reading.speedKnots)
    val gustText = WindRoseUtils.formatKnots(reading.gustKnots)
    val thresholdText = WindRoseUtils.formatKnots(thresholdKnots)

    val title = if (isTest) {
      "TEST — FIRTINA ALARMI (${reading.station.shortLabel})"
    } else {
      "FIRTINA UYARISI! ${reading.station.name}"
    }

    val body = "Rüzgar $speedText ktn (hamle $gustText ktn) • $windName (${WindRoseUtils.formatDegrees(reading.directionDegrees)}). " +
      "Eşik değeri ($thresholdText ktn) aşıldı. Vinç ve açık güverte operasyonlarında tedbir alın."

    val soundUri = if (playSound) resolveAlarmSoundUri(context, soundId) else null

    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_storm_alert_stat)
      .setColor(0xFFFF4D4F.toInt())
      .setContentTitle(title)
      .setContentText("$speedText ktn $windName — Eşik $thresholdText ktn aşıldı")
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setVibrate(ALERT_VIBRATION_PATTERN)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)

    if (soundUri != null) builder.setSound(soundUri)

    return try {
      NotificationManagerCompat.from(context).notify(STORM_NOTIFICATION_ID, builder.build())
      if (playSound) playAlarmBurst(context, soundId, vibrate = true) else triggerVibration(context)
      true
    } catch (_: SecurityException) {
      false
    }
  }

  /** Shows an EARLY warning alarm at least 1 hour before high wind arrives */
  fun showAdvanceStormAlert(
    context: Context,
    upcoming: UpcomingStormForecast,
    thresholdKnots: Double,
    playSound: Boolean = true,
    soundId: String = "bridge",
    isTest: Boolean = false,
  ): Boolean {
    createChannel(context, soundId)
    if (!hasNotificationPermission(context)) {
      if (playSound) playAlarmBurst(context, soundId, vibrate = true)
      return false
    }

    val pendingIntent = buildLaunchPendingIntent(context)
    val pt = upcoming.point
    val windName = WindRoseUtils.turkishWindName(pt.directionDegrees)
    val speedText = WindRoseUtils.formatKnots(pt.speedKnots)
    val gustText = WindRoseUtils.formatKnots(pt.gustKnots)
    val thresholdText = WindRoseUtils.formatKnots(thresholdKnots)

    val title = if (isTest) {
      "TEST — ERKEN FIRTINA ALARMI (${upcoming.hoursAhead} sa öncesi)"
    } else {
      "ERKEN FIRTINA UYARISI • ${upcoming.hoursAhead} saat kaldı!"
    }

    val shortText = "${pt.hourLabel}'da $speedText ktn (hamle $gustText ktn) $windName bekleniyor"
    val body = "Saat ${pt.hourLabel}'da (${upcoming.hoursAhead} saat sonra) ${upcoming.station.name} istasyonunda " +
      "rüzgarın $speedText ktn (hamle $gustText ktn) $windName yönünden eserek $thresholdText ktn eşiğini aşması bekleniyor. " +
      "Vinç, iskele ve açık güverte çalışmalarını önceden güvene alın."

    val soundUri = if (playSound) resolveAlarmSoundUri(context, soundId) else null

    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_storm_alert_stat)
      .setColor(0xFFFFA928.toInt())
      .setContentTitle(title)
      .setContentText(shortText)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setVibrate(ALERT_VIBRATION_PATTERN)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)

    if (soundUri != null) builder.setSound(soundUri)

    return try {
      NotificationManagerCompat.from(context).notify(ADVANCE_NOTIFICATION_ID, builder.build())
      if (playSound) playAlarmBurst(context, soundId, vibrate = true) else triggerVibration(context)
      true
    } catch (_: SecurityException) {
      false
    }
  }

  /** Shows a painting/blasting (Boya & Raspa) risk alert before dew-point, humidity, rain, or wind hits */
  fun showCoatingRiskAlert(
    context: Context,
    risk: UpcomingCoatingRisk,
    playSound: Boolean = true,
    soundId: String = "chime",
  ): Boolean {
    createChannel(context, soundId)
    if (!hasNotificationPermission(context)) return false

    val pendingIntent = buildLaunchPendingIntent(context)
    val title = "BOYA & RASPA RİSKİ • ${risk.hoursAhead} saat sonra"
    val shortText = "${risk.hourLabel}'da ${risk.operation.label} durdurulmalı: ${risk.primaryReason}"
    val body = "${risk.stationName} için saat ${risk.hourLabel}'da (${risk.hoursAhead} saat sonra) " +
      "${risk.operation.label} koşulları uygunsuz hale geliyor (${risk.primaryReason}). " +
      "Açık yüzey raspa/boya işlemlerini bu saatten önce kapatın."

    val soundUri = if (playSound) resolveAlarmSoundUri(context, soundId) else null
    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_storm_alert_stat)
      .setColor(0xFF00B4D8.toInt())
      .setContentTitle(title)
      .setContentText(shortText)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)

    if (soundUri != null) builder.setSound(soundUri)

    return try {
      NotificationManagerCompat.from(context).notify(COATING_NOTIFICATION_ID, builder.build())
      true
    } catch (_: SecurityException) {
      false
    }
  }

  private fun buildLaunchPendingIntent(context: Context): PendingIntent {
    val launchIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
      context,
      0,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }

  fun stopSiren() {
    mainHandler.post {
      runCatching {
        activePlayer?.stop()
        activePlayer?.release()
        activePlayer = null
      }
    }
  }

  private fun playAlarmBurst(context: Context, soundId: String, vibrate: Boolean) {
    if (vibrate) triggerVibration(context)
    mainHandler.post {
      runCatching {
        activePlayer?.stop()
        activePlayer?.release()
        activePlayer = null

        val appCtx = context.applicationContext
        val uri = resolveAlarmSoundUri(appCtx, soundId)
        val player = MediaPlayer().apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ALARM)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          setDataSource(appCtx, uri)
          isLooping = false
          setVolume(1.0f, 1.0f)
          setOnCompletionListener { mp ->
            runCatching { mp.release() }
            if (activePlayer === mp) activePlayer = null
          }
          setOnErrorListener { mp, _, _ ->
            runCatching { mp.release() }
            if (activePlayer === mp) activePlayer = null
            playFallbackAlarm(appCtx)
            true
          }
          prepare()
          start()
        }
        activePlayer = player
        mainHandler.postDelayed({
          runCatching {
            if (activePlayer === player) {
              player.stop()
              player.release()
              activePlayer = null
            }
          }
        }, 4000L)
      }.onFailure {
        playFallbackAlarm(context.applicationContext)
      }
    }
  }

  private fun playFallbackAlarm(context: Context) {
    runCatching {
      val uri = fallbackAlarmUri() ?: return@runCatching
      val ringtone = RingtoneManager.getRingtone(context, uri) ?: return@runCatching
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        ringtone.audioAttributes = AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ALARM)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
      }
      ringtone.play()
      mainHandler.postDelayed({ runCatching { ringtone.stop() } }, 3400L)
    }
  }

  private fun triggerVibration(context: Context) {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        val effect = VibrationEffect.createWaveform(ALERT_VIBRATION_PATTERN, ALERT_VIBRATION_AMPLITUDES, -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          val attrs = VibrationAttributes.Builder()
            .setUsage(VibrationAttributes.USAGE_ALARM)
            .build()
          manager.defaultVibrator.vibrate(effect, attrs)
        } else {
          manager.defaultVibrator.vibrate(effect)
        }
      } else {
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vibrator.vibrate(VibrationEffect.createWaveform(ALERT_VIBRATION_PATTERN, ALERT_VIBRATION_AMPLITUDES, -1))
        } else {
          @Suppress("DEPRECATION")
          vibrator.vibrate(ALERT_VIBRATION_PATTERN, -1)
        }
      }
    } catch (_: Exception) {
      // Ignore if device has no vibrator
    }
  }
}
