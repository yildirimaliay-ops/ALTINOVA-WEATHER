package com.example.sensors

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

@Immutable
data class DeviceCompassState(
  val azimuthDegrees: Float? = null,
  val isAvailable: Boolean = true,
  val accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
  val isUprightMode: Boolean = false,
  val sourceLabel: String = "",
) {
  val needsCalibration: Boolean
    get() = isAvailable &&
      azimuthDegrees != null &&
      (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
        accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW)
}

/**
 * Shortest angular delta from [from] to [to] in range [-180, 180].
 * Prevents 359° -> 1° wrap-around spinning when rotating the compass dial.
 */
fun shortestAngleDelta(from: Float, to: Float): Float {
  var delta = (to - from) % 360f
  if (delta > 180f) delta -= 360f
  if (delta < -180f) delta += 360f
  return delta
}

fun normalizeAzimuth(deg: Float): Float {
  val mod = deg % 360f
  return if (mod < 0f) mod + 360f else mod
}

@Composable
fun rememberDeviceCompass(enabled: Boolean): DeviceCompassState {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val sensorManager = remember(context) {
    context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
  }

  val rotationVectorSensor = remember(sensorManager) {
    sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
  }
  val geomagneticRotationSensor = remember(sensorManager) {
    sensorManager?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
  }
  val accelerometerSensor = remember(sensorManager) {
    sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  }
  val magnetometerSensor = remember(sensorManager) {
    sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
  }

  val hasCompassHardware = remember(
    rotationVectorSensor,
    geomagneticRotationSensor,
    accelerometerSensor,
    magnetometerSensor
  ) {
    rotationVectorSensor != null ||
      geomagneticRotationSensor != null ||
      (accelerometerSensor != null && magnetometerSensor != null)
  }

  // Convert magnetic North -> true geographic North at Altınova/Yalova (~+6° E declination)
  val magneticDeclinationDeg = remember {
    runCatching {
      GeomagneticField(40.7221f, 29.4905f, 5f, System.currentTimeMillis()).declination
    }.getOrDefault(0f)
  }

  var state by remember(hasCompassHardware) {
    mutableStateOf(
      DeviceCompassState(
        azimuthDegrees = null,
        isAvailable = hasCompassHardware,
        accuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
        sourceLabel = "",
      )
    )
  }

  DisposableEffect(enabled, lifecycleOwner, sensorManager, hasCompassHardware, context) {
    if (!enabled || sensorManager == null || !hasCompassHardware) {
      return@DisposableEffect onDispose { }
    }

    val mainHandler = Handler(Looper.getMainLooper())
    val rotationMatrix = FloatArray(9)
    val displayMatrix = FloatArray(9)
    val uprightMatrix = FloatArray(9)
    val orientation = FloatArray(3)
    val accelValues = FloatArray(3)
    val magValues = FloatArray(3)
    var hasAccel = false
    var hasMag = false
    var smoothedAzimuth: Float? = null
    var lastAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH
    var uprightMode = false
    var isRegistered = false
    var fallbackRegistered = false
    var rotationVectorEmitted = false
    var geoRotationEmitted = false
    var lastEmitElapsedMs = 0L

    fun getDisplayRotation(): Int {
      return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          context.display?.rotation ?: Surface.ROTATION_0
        } else {
          @Suppress("DEPRECATION")
          val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
          @Suppress("DEPRECATION")
          wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
      }.getOrDefault(Surface.ROTATION_0)
    }

    fun emitAzimuthFromMatrix(rawMatrix: FloatArray, sourceName: String) {
      val nowMs = SystemClock.elapsedRealtime()
      val dtMs = if (lastEmitElapsedMs == 0L) 32L else (nowMs - lastEmitElapsedMs).coerceIn(1L, 500L)
      if (lastEmitElapsedMs != 0L && dtMs < 16L && smoothedAzimuth != null) return

      // Remap for current display orientation
      val (xAxis, yAxis) = when (getDisplayRotation()) {
        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
      }
      if (!SensorManager.remapCoordinateSystem(rawMatrix, xAxis, yAxis, displayMatrix)) return

      // Hysteresis between flat handheld and upright pointing toward the horizon
      val zWorldZ = abs(displayMatrix[8])
      if (!uprightMode && zWorldZ < 0.30f) {
        uprightMode = true
      } else if (uprightMode && zWorldZ > 0.45f) {
        uprightMode = false
      }

      val targetMatrix = if (uprightMode &&
        SensorManager.remapCoordinateSystem(
          displayMatrix,
          SensorManager.AXIS_X,
          SensorManager.AXIS_MINUS_Z,
          uprightMatrix
        )
      ) {
        uprightMatrix
      } else {
        displayMatrix
      }

      SensorManager.getOrientation(targetMatrix, orientation)
      val magneticAzimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
      val trueAzimuth = normalizeAzimuth(magneticAzimuth + magneticDeclinationDeg)

      // Time-based exponential low-pass smoothing (snappy at both 5Hz and 60Hz)
      val alpha = (dtMs / 110f).coerceIn(0.18f, 0.78f)
      val prev = smoothedAzimuth
      val next = if (prev == null) {
        trueAzimuth
      } else {
        val delta = shortestAngleDelta(prev, trueAzimuth)
        if (abs(delta) < 0.15f) prev else normalizeAzimuth(prev + delta * alpha)
      }

      val shouldEmit = prev == null ||
        abs(shortestAngleDelta(prev, next)) >= 0.2f ||
        state.sourceLabel != sourceName

      smoothedAzimuth = next
      lastEmitElapsedMs = nowMs

      if (shouldEmit) {
        mainHandler.post {
          state = DeviceCompassState(
            azimuthDegrees = next,
            isAvailable = true,
            accuracy = lastAccuracy,
            isUprightMode = uprightMode,
            sourceLabel = sourceName,
          )
        }
      }
    }

    val listener = object : SensorEventListener {
      override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
          Sensor.TYPE_ROTATION_VECTOR -> {
            val values = if (event.values.size > 4) event.values.copyOf(4) else event.values
            runCatching {
              SensorManager.getRotationMatrixFromVector(rotationMatrix, values)
              rotationVectorEmitted = true
              emitAzimuthFromMatrix(rotationMatrix, "Jiroskop + Manyetik")
            }
          }

          Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
            if (rotationVectorEmitted) return
            val values = if (event.values.size > 4) event.values.copyOf(4) else event.values
            runCatching {
              SensorManager.getRotationMatrixFromVector(rotationMatrix, values)
              geoRotationEmitted = true
              emitAzimuthFromMatrix(rotationMatrix, "Jeomanyetik")
            }
          }

          Sensor.TYPE_ACCELEROMETER -> {
            if (rotationVectorEmitted || geoRotationEmitted) return
            if (!hasAccel) {
              System.arraycopy(event.values, 0, accelValues, 0, 3)
              hasAccel = true
            } else {
              val alpha = 0.28f
              accelValues[0] += (event.values[0] - accelValues[0]) * alpha
              accelValues[1] += (event.values[1] - accelValues[1]) * alpha
              accelValues[2] += (event.values[2] - accelValues[2]) * alpha
            }
            if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, accelValues, magValues)) {
              emitAzimuthFromMatrix(rotationMatrix, "İvme + Manyetik")
            }
          }

          Sensor.TYPE_MAGNETIC_FIELD -> {
            if (rotationVectorEmitted || geoRotationEmitted) return
            if (!hasMag) {
              System.arraycopy(event.values, 0, magValues, 0, 3)
              hasMag = true
            } else {
              val alpha = 0.28f
              magValues[0] += (event.values[0] - magValues[0]) * alpha
              magValues[1] += (event.values[1] - magValues[1]) * alpha
              magValues[2] += (event.values[2] - magValues[2]) * alpha
            }
            if (hasAccel && SensorManager.getRotationMatrix(rotationMatrix, null, accelValues, magValues)) {
              emitAzimuthFromMatrix(rotationMatrix, "İvme + Manyetik")
            }
          }
        }
      }

      override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD ||
          sensor.type == Sensor.TYPE_ROTATION_VECTOR ||
          sensor.type == Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR
        ) {
          lastAccuracy = accuracy
          mainHandler.post {
            state = state.copy(accuracy = accuracy)
          }
        }
      }
    }

    fun registerFallbackSensors() {
      if (fallbackRegistered || !isRegistered) return
      fallbackRegistered = true
      geomagneticRotationSensor?.let {
        sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME, mainHandler)
      }
      if (accelerometerSensor != null && magnetometerSensor != null) {
        sensorManager.registerListener(listener, accelerometerSensor, SensorManager.SENSOR_DELAY_GAME, mainHandler)
        sensorManager.registerListener(listener, magnetometerSensor, SensorManager.SENSOR_DELAY_GAME, mainHandler)
      }
    }

    val watchdogRunnable = Runnable {
      if (!rotationVectorEmitted) {
        registerFallbackSensors()
      }
    }

    fun registerSensors() {
      if (isRegistered) return
      isRegistered = true
      rotationVectorEmitted = false
      geoRotationEmitted = false
      fallbackRegistered = false

      var anyPrimaryRegistered = false
      if (rotationVectorSensor != null) {
        anyPrimaryRegistered = sensorManager.registerListener(
          listener,
          rotationVectorSensor,
          SensorManager.SENSOR_DELAY_GAME,
          mainHandler
        )
      }

      if (anyPrimaryRegistered) {
        // Watchdog: if TYPE_ROTATION_VECTOR doesn't emit within 800ms on this phone,
        // automatically activate geomagnetic and raw accel+mag sensors.
        mainHandler.postDelayed(watchdogRunnable, 800L)
      } else {
        registerFallbackSensors()
      }
    }

    fun unregisterSensors() {
      mainHandler.removeCallbacks(watchdogRunnable)
      if (!isRegistered) return
      sensorManager.unregisterListener(listener)
      isRegistered = false
      fallbackRegistered = false
    }

    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      registerSensors()
    }

    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> registerSensors()
        Lifecycle.Event.ON_PAUSE -> unregisterSensors()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

    onDispose {
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      unregisterSensors()
    }
  }

  return state
}
