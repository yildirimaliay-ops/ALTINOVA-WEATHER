package com.example.sensors

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.CoatingEvaluator
import kotlin.math.abs

data class DeviceEnvSensorState(
  val hasPressureSensor: Boolean = false,
  val hasTempSensor: Boolean = false,
  val hasHumiditySensor: Boolean = false,
  val pressureHpa: Float? = null,
  val baselinePressureHpa: Float? = null,
  val ambientTempC: Float? = null,
  val humidityPercent: Float? = null,
  val pressureSensorName: String? = null,
  val tempSensorName: String? = null,
  val humiditySensorName: String? = null,
) {
  val hasAnySensor: Boolean
    get() = hasPressureSensor || hasTempSensor || hasHumiditySensor

  val pressureDeltaHpa: Float?
    get() {
      val cur = pressureHpa ?: return null
      val base = baselinePressureHpa ?: return null
      return cur - base
    }

  /** Computes real device dew point only if BOTH real ambient temp & humidity chips exist on this phone */
  val deviceDewPointC: Double?
    get() {
      val t = ambientTempC?.toDouble() ?: return null
      val rh = humidityPercent?.toInt() ?: return null
      return CoatingEvaluator.calculateDewPointC(t, rh)
    }

  val pressureTrendLabel: String?
    get() {
      val delta = pressureDeltaHpa ?: return null
      return when {
        abs(delta) < 0.25f -> "Stabil"
        delta <= -0.8f -> "Hızla düşüyor (fırtına riski)"
        delta < 0f -> "Hafif düşüşte"
        else -> "Yükseliyor (açılıyor)"
      }
    }
}

/**
 * Reads genuine on-device Android environmental hardware sensors via [SensorManager]:
 * - TYPE_PRESSURE (barometer, hPa)
 * - TYPE_AMBIENT_TEMPERATURE (°C)
 * - TYPE_RELATIVE_HUMIDITY (%RH)
 * Never returns simulated values; sensors absent on the phone stay null and marked unavailable.
 */
@Composable
fun rememberDeviceEnvSensors(enabled: Boolean = true): DeviceEnvSensorState {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val sensorManager = remember(context) {
    context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
  }

  val pressureSensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE) }
  val tempSensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE) }
  val humiditySensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_RELATIVE_HUMIDITY) }

  var state by remember(pressureSensor, tempSensor, humiditySensor) {
    mutableStateOf(
      DeviceEnvSensorState(
        hasPressureSensor = pressureSensor != null,
        hasTempSensor = tempSensor != null,
        hasHumiditySensor = humiditySensor != null,
        pressureSensorName = pressureSensor?.name,
        tempSensorName = tempSensor?.name,
        humiditySensorName = humiditySensor?.name,
      )
    )
  }

  DisposableEffect(sensorManager, lifecycleOwner, enabled, pressureSensor, tempSensor, humiditySensor) {
    if (!enabled || sensorManager == null || (pressureSensor == null && tempSensor == null && humiditySensor == null)) {
      return@DisposableEffect onDispose {}
    }

    val listener = object : SensorEventListener {
      override fun onSensorChanged(event: SensorEvent) {
        val value = event.values.firstOrNull() ?: return
        if (!value.isFinite()) return
        when (event.sensor.type) {
          Sensor.TYPE_PRESSURE -> {
            if (value in 300f..1200f) {
              state = state.copy(
                pressureHpa = value,
                baselinePressureHpa = state.baselinePressureHpa ?: value
              )
            }
          }
          Sensor.TYPE_AMBIENT_TEMPERATURE -> {
            if (value in -40f..80f) {
              state = state.copy(ambientTempC = value)
            }
          }
          Sensor.TYPE_RELATIVE_HUMIDITY -> {
            if (value in 0f..100f) {
              state = state.copy(humidityPercent = value)
            }
          }
        }
      }

      override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun register() {
      pressureSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
      tempSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
      humiditySensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    fun unregister() {
      sensorManager.unregisterListener(listener)
    }

    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> register()
        Lifecycle.Event.ON_PAUSE -> unregister()
        else -> Unit
      }
    }

    register()
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      unregister()
    }
  }

  return state
}

object DeviceLocationHelper {
  fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  /**
   * Requests a single fresh foreground GPS/network fix (using built-in LocationManager, zero Play Services SDK needed).
   * Always invokes [onResult] or [onError] on the main thread.
   */
  @SuppressLint("MissingPermission")
  fun fetchCurrentLocation(
    context: Context,
    onResult: (lat: Double, lon: Double, providerLabel: String) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (!hasLocationPermission(context)) {
      onError("Konum izni verilmedi.")
      return
    }
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    if (manager == null) {
      onError("Cihaz konum servisine erişilemedi.")
      return
    }

    val hasGps = runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
    val hasNet = runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
    val bestProvider = when {
      hasGps -> LocationManager.GPS_PROVIDER
      hasNet -> LocationManager.NETWORK_PROVIDER
      else -> null
    }

    if (bestProvider == null) {
      onError("Telefonun Konum (GPS) ayarı kapalı. Lütfen açıp tekrar deneyin.")
      return
    }

    // Immediate fresh-enough last known fix fallback after timeout
    val lastKnown: Location? = listOf(
      LocationManager.GPS_PROVIDER,
      LocationManager.NETWORK_PROVIDER,
      LocationManager.PASSIVE_PROVIDER,
    ).mapNotNull { prov ->
      runCatching { manager.getLastKnownLocation(prov) }.getOrNull()
    }.maxByOrNull { it.time }

    val mainHandler = Handler(Looper.getMainLooper())
    var completed = false

    fun finishSuccess(loc: Location) {
      if (completed) return
      completed = true
      val label = if (loc.provider == LocationManager.GPS_PROVIDER) "GPS" else "Ağ"
      mainHandler.post { onResult(loc.latitude, loc.longitude, label) }
    }

    fun finishError(msg: String) {
      if (completed) return
      completed = true
      mainHandler.post { onError(msg) }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val signal = CancellationSignal()
      val timeoutRunnable = Runnable {
        signal.cancel()
        if (lastKnown != null) {
          finishSuccess(lastKnown)
        } else {
          finishError("Konum sinyali alınamadı. Açık alanda tekrar deneyin.")
        }
      }
      mainHandler.postDelayed(timeoutRunnable, 10_000L)
      try {
        manager.getCurrentLocation(
          bestProvider,
          signal,
          ContextCompat.getMainExecutor(context),
        ) { loc ->
          mainHandler.removeCallbacks(timeoutRunnable)
          if (loc != null) {
            finishSuccess(loc)
          } else if (lastKnown != null) {
            finishSuccess(lastKnown)
          } else {
            finishError("Anlık konum bulunamadı.")
          }
        }
      } catch (e: Exception) {
        mainHandler.removeCallbacks(timeoutRunnable)
        if (lastKnown != null) finishSuccess(lastKnown) else finishError("Konum alınamadı: ${e.localizedMessage ?: "hata"}")
      }
    } else {
      val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
          runCatching { manager.removeUpdates(this) }
          finishSuccess(location)
        }
        override fun onProviderDisabled(provider: String) = Unit
        override fun onProviderEnabled(provider: String) = Unit
      }
      val timeoutRunnable = Runnable {
        runCatching { manager.removeUpdates(listener) }
        if (lastKnown != null) {
          finishSuccess(lastKnown)
        } else {
          finishError("Konum sinyali alınamadı. Açık alanda tekrar deneyin.")
        }
      }
      mainHandler.postDelayed(timeoutRunnable, 10_000L)
      try {
        @Suppress("DEPRECATION")
        manager.requestSingleUpdate(bestProvider, listener, Looper.getMainLooper())
      } catch (_: Exception) {
        mainHandler.removeCallbacks(timeoutRunnable)
        if (lastKnown != null) finishSuccess(lastKnown) else finishError("Konum isteği başlatılamadı.")
      }
    }
  }
}
