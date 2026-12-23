package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.HourlyWindGridFrame
import com.example.data.model.WaveRiskUtils
import com.example.data.model.WaveStatus
import com.example.data.model.WindGridPoint
import com.example.data.model.WindReading
import com.example.data.model.WindRoseUtils
import com.example.ui.theme.LocalWindColors
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class WindFlowOverlayMode {
  WIND_AND_WAVES,
  WIND,
  GUST,
  WAVES,
  RAIN,
}

private data class FlowParticle(
  var lon: Double,
  var lat: Double,
  var life: Float,
  val maxLife: Float,
)

private data class StationDisplaySnapshot(
  val id: String,
  val isPrimary: Boolean,
  val lat: Double,
  val lon: Double,
  val speedKnots: Double,
  val gustKnots: Double,
  val directionDegrees: Double,
  val precipitationMm: Double = 0.0,
  val rainProbabilityPercent: Int = 0,
)

private data class WaveDisplaySnapshot(
  val heightMeters: Double,
  val directionDegrees: Double,
  val periodSeconds: Double,
)

private val WINDY_ESRI_SATELLITE = object : OnlineTileSourceBase(
  "EsriWorldImageryWindy",
  0,
  18,
  256,
  ".jpg",
  arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
) {
  override fun getTileURLString(pMapTileIndex: Long): String {
    return baseUrl +
      MapTileIndex.getZoom(pMapTileIndex) + "/" +
      MapTileIndex.getY(pMapTileIndex) + "/" +
      MapTileIndex.getX(pMapTileIndex)
  }
}

private fun windSpeedColorInt(knots: Double): Int = when {
  knots < 4.0 -> Color.rgb(32, 138, 224)
  knots < 8.0 -> Color.rgb(20, 201, 184)
  knots < 12.0 -> Color.rgb(88, 214, 108)
  knots < 15.0 -> Color.rgb(245, 197, 51)
  knots < 22.0 -> Color.rgb(255, 112, 52)
  else -> Color.rgb(230, 57, 70)
}

private fun waveHeightColorInt(meters: Double): Int = when {
  meters < 0.25 -> Color.rgb(28, 125, 220)
  meters < 0.50 -> Color.rgb(20, 201, 184)
  meters < 1.00 -> Color.rgb(82, 208, 112)
  meters < 1.50 -> Color.rgb(245, 185, 50)
  else -> Color.rgb(235, 64, 72)
}

private fun rainIntensityColorInt(mm: Double, probPct: Int): Int = when {
  mm >= 5.0 -> Color.rgb(186, 62, 245)   // heavy violet downpour
  mm >= 2.0 -> Color.rgb(104, 88, 248)   // strong indigo rain
  mm >= 0.5 -> Color.rgb(34, 138, 245)   // moderate blue rain
  mm >= 0.05 -> Color.rgb(56, 198, 232)  // light drizzle cyan
  probPct >= 60 -> Color.rgb(56, 180, 235)
  probPct >= 30 -> Color.rgb(92, 165, 220)
  else -> Color.rgb(120, 148, 175)
}

/**
 * Pure-Canvas crash-proof osmdroid Overlay drawing a live Windy-style wind/gust heatmap,
 * İzmit Gulf wave height contours & crests (supports simultaneous WIND + WAVES mode!),
 * interpolated drifting streamline particles, and compact station badges.
 * Zero WebGL required — works smoothly on 100% of Android devices and emulators.
 */
private class WindFieldOverlay(
  private val particles: List<FlowParticle>,
  private val logoBitmap: Bitmap?,
) : Overlay() {

  private var gridPoints: List<WindGridPoint> = emptyList()
  private var stationSnapshots: List<StationDisplaySnapshot> = emptyList()
  private var waveSnapshot: WaveDisplaySnapshot? = null
  private var mode: WindFlowOverlayMode = WindFlowOverlayMode.WIND_AND_WAVES
  private var ariPoint: GeoPoint = GeoPoint(40.7221, 29.4905)
  private var tickPhase: Float = 0f

  private val ptA = Point()
  private val ptB = Point()
  private val heatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    color = Color.argb(225, 255, 255, 255)
  }
  private val waveCrestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    color = Color.argb(235, 120, 238, 255)
  }
  private val waveArrowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = Color.argb(240, 145, 245, 255)
  }
  private val waveArrowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeCap = Paint.Cap.ROUND
    color = Color.argb(230, 8, 32, 54)
  }
  private val wavePath = Path()
  private val arrowPath = Path()
  private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val logoRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    color = Color.parseColor("#FFC857")
  }
  private val textOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeCap = Paint.Cap.ROUND
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    color = Color.argb(235, 4, 14, 28)
  }
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
  }

  private fun drawOutlinedText(
    canvas: Canvas,
    text: String,
    x: Float,
    y: Float,
    textSize: Float,
    fillColor: Int,
    outlineWidth: Float,
    align: Paint.Align = Paint.Align.CENTER,
  ) {
    textOutlinePaint.textSize = textSize
    textOutlinePaint.strokeWidth = outlineWidth
    textOutlinePaint.textAlign = align
    textPaint.textSize = textSize
    textPaint.color = fillColor
    textPaint.textAlign = align
    canvas.drawText(text, x, y, textOutlinePaint)
    canvas.drawText(text, x, y, textPaint)
  }

  private fun brightenForMapText(color: Int): Int {
    val r = (Color.red(color) * 0.35f + 255f * 0.65f).roundToInt().coerceIn(0, 255)
    val g = (Color.green(color) * 0.35f + 255f * 0.65f).roundToInt().coerceIn(0, 255)
    val b = (Color.blue(color) * 0.35f + 255f * 0.65f).roundToInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
  }

  private val gulfWaveAnchors = listOf(
    GeoPoint(40.742, 29.34),
    GeoPoint(40.748, 29.43),
    GeoPoint(40.738, 29.50),
    GeoPoint(40.742, 29.57),
    GeoPoint(40.752, 29.66),
  )

  fun updateData(
    newGrid: List<WindGridPoint>,
    newStations: List<StationDisplaySnapshot>,
    newWave: WaveDisplaySnapshot?,
    newMode: WindFlowOverlayMode,
    newAri: GeoPoint,
    newTick: Float,
  ) {
    gridPoints = newGrid
    stationSnapshots = newStations
    waveSnapshot = newWave
    mode = newMode
    ariPoint = newAri
    tickPhase = newTick
  }

  /** Inverse-distance weighted interpolation of wind speed & direction from the active hour's 4x4 grid */
  private fun sampleWindAt(lat: Double, lon: Double): Pair<Double, Double> {
    if (gridPoints.isEmpty()) return 8.0 to 45.0
    var sumW = 0.0
    var sumU = 0.0
    var sumV = 0.0
    for (p in gridPoints) {
      val d2 = (lat - p.latitude) * (lat - p.latitude) + (lon - p.longitude) * (lon - p.longitude)
      val w = 1.0 / (d2 + 0.00018)
      val spd = if (mode == WindFlowOverlayMode.GUST) p.gustKnots else p.speedKnots
      // Flow TOWARD direction = fromDeg + 180°
      val flowRad = Math.toRadians((p.directionDegrees + 180.0) % 360.0)
      sumU += w * spd * sin(flowRad)
      sumV += w * spd * cos(flowRad)
      sumW += w
    }
    val u = sumU / sumW
    val v = sumV / sumW
    val speed = hypot(u, v)
    val flowDeg = (Math.toDegrees(kotlin.math.atan2(u, v)) + 360.0) % 360.0
    return speed to flowDeg
  }

  override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
    if (shadow) return
    val proj = mapView.projection ?: return
    val density = mapView.resources.displayMetrics.density
    val clipSave = canvas.save()
    canvas.clipRect(0f, 0f, mapView.width.toFloat(), mapView.height.toFloat())
    try {

    val showWindLayer = mode != WindFlowOverlayMode.WAVES && mode != WindFlowOverlayMode.RAIN
    val showWaveLayer = mode == WindFlowOverlayMode.WAVES || mode == WindFlowOverlayMode.WIND_AND_WAVES
    val showRainLayer = mode == WindFlowOverlayMode.RAIN
    val wave = waveSnapshot

    // 1R. Rain Radar Heatmap (live precipitation mm & probability % from 16-point grid)
    if (showRainLayer && gridPoints.isNotEmpty()) {
      val radiusPx = 112f * density
      gridPoints.forEach { p ->
        val hasSignal = p.precipitationMm >= 0.02 || p.rainProbabilityPercent >= 15
        if (!hasSignal) return@forEach
        proj.toPixels(GeoPoint(p.latitude, p.longitude), ptA)
        val c = rainIntensityColorInt(p.precipitationMm, p.rainProbabilityPercent)
        val strength = when {
          p.precipitationMm >= 2.0 -> 175
          p.precipitationMm >= 0.3 -> 145
          p.precipitationMm >= 0.03 -> 115
          else -> (p.rainProbabilityPercent * 1.1f).roundToInt().coerceIn(40, 95)
        }
        heatPaint.shader = RadialGradient(
          ptA.x.toFloat(),
          ptA.y.toFloat(),
          radiusPx,
          intArrayOf(
            Color.argb(strength, Color.red(c), Color.green(c), Color.blue(c)),
            Color.argb((strength * 0.45f).roundToInt(), Color.red(c), Color.green(c), Color.blue(c)),
            Color.TRANSPARENT
          ),
          floatArrayOf(0f, 0.55f, 1f),
          Shader.TileMode.CLAMP
        )
        canvas.drawCircle(ptA.x.toFloat(), ptA.y.toFloat(), radiusPx, heatPaint)
      }
      heatPaint.shader = null
    }

    // 1A. Wind / Gust soft radial heatmap
    if (showWindLayer && gridPoints.isNotEmpty()) {
      val radiusPx = 98f * density
      gridPoints.forEach { p ->
        proj.toPixels(GeoPoint(p.latitude, p.longitude), ptA)
        val valKnots = if (mode == WindFlowOverlayMode.GUST) p.gustKnots else p.speedKnots
        val c = windSpeedColorInt(valKnots)
        heatPaint.shader = RadialGradient(
          ptA.x.toFloat(),
          ptA.y.toFloat(),
          radiusPx,
          intArrayOf(
            Color.argb(if (mode == WindFlowOverlayMode.WIND_AND_WAVES) 95 else 115, Color.red(c), Color.green(c), Color.blue(c)),
            Color.argb(if (mode == WindFlowOverlayMode.WIND_AND_WAVES) 36 else 48, Color.red(c), Color.green(c), Color.blue(c)),
            Color.TRANSPARENT
          ),
          floatArrayOf(0f, 0.55f, 1f),
          Shader.TileMode.CLAMP
        )
        canvas.drawCircle(ptA.x.toFloat(), ptA.y.toFloat(), radiusPx, heatPaint)
      }
      heatPaint.shader = null
    }

    // 1B. İzmit Gulf wave height halos & crisp undulating wave crests (shown in WAVES and WIND_AND_WAVES)
    if (showWaveLayer && wave != null) {
      val wc = waveHeightColorInt(wave.heightMeters)
      val radiusPx = (if (mode == WindFlowOverlayMode.WAVES) 118f else 72f) * density
      gulfWaveAnchors.forEachIndexed { idx, gp ->
        proj.toPixels(gp, ptA)
        if (mode == WindFlowOverlayMode.WAVES) {
          heatPaint.shader = RadialGradient(
            ptA.x.toFloat(),
            ptA.y.toFloat(),
            radiusPx,
            intArrayOf(
              Color.argb(145, Color.red(wc), Color.green(wc), Color.blue(wc)),
              Color.argb(65, Color.red(wc), Color.green(wc), Color.blue(wc)),
              Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
          )
          canvas.drawCircle(ptA.x.toFloat(), ptA.y.toFloat(), radiusPx, heatPaint)
          heatPaint.shader = null
        } else {
          // Draw crisp glowing wave crest rings + undulating sine waves in combined mode
          heatPaint.shader = RadialGradient(
            ptA.x.toFloat(),
            ptA.y.toFloat(),
            radiusPx,
            intArrayOf(
              Color.argb(110, Color.red(wc), Color.green(wc), Color.blue(wc)),
              Color.TRANSPARENT
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
          )
          canvas.drawCircle(ptA.x.toFloat(), ptA.y.toFloat(), radiusPx, heatPaint)
          heatPaint.shader = null
        }

        // Rotate wave front perpendicular to actual wave travel direction (flowToward = from + 180°)
        val flowTowardDeg = (wave.directionDegrees + 180.0) % 360.0
        val phaseShift = (tickPhase * 2f * PI.toFloat()) + idx * 0.9f
        val forwardDrift = ((tickPhase + idx * 0.25f) % 1f - 0.5f) * 14f * density
        val halfSpan = 21f * density
        val amp = (2.2f + (wave.heightMeters.toFloat() * 4.2f).coerceAtMost(7.5f)) * density

        canvas.save()
        canvas.translate(ptA.x.toFloat(), ptA.y.toFloat())
        // Canvas 0° points UP (North); clockwise rotation aligns local -Y axis with flowTowardDeg
        canvas.rotate(flowTowardDeg.toFloat())

        // Animated undulating wave crest perpendicular to travel direction
        wavePath.reset()
        val startX = -halfSpan
        val cy = -forwardDrift * 0.35f
        wavePath.moveTo(startX, cy)
        val steps = 16
        for (s in 1..steps) {
          val t = s.toFloat() / steps
          val x = startX + t * (halfSpan * 2f)
          val y = cy + sin((t * 3f * PI).toFloat() + phaseShift) * amp
          wavePath.lineTo(x, y)
        }
        waveCrestPaint.color = Color.argb(
          if (mode == WindFlowOverlayMode.WIND_AND_WAVES) 235 else 220,
          Color.red(wc).coerceAtLeast(130),
          Color.green(wc).coerceAtLeast(225),
          255
        )
        waveCrestPaint.strokeWidth = (if (mode == WindFlowOverlayMode.WIND_AND_WAVES) 2.4f else 2.2f) * density
        canvas.drawPath(wavePath, waveCrestPaint)

        // Bold directional arrow pointing toward wave travel direction (-Y in rotated canvas)
        val tipY = -17f * density - forwardDrift * 0.55f
        val baseY = -3f * density - forwardDrift * 0.55f
        val wingX = 7.5f * density
        val stemW = 2.6f * density
        arrowPath.reset()
        arrowPath.moveTo(0f, tipY)
        arrowPath.lineTo(wingX, baseY)
        arrowPath.lineTo(stemW, baseY)
        arrowPath.lineTo(stemW, baseY + 8f * density)
        arrowPath.lineTo(-stemW, baseY + 8f * density)
        arrowPath.lineTo(-stemW, baseY)
        arrowPath.lineTo(-wingX, baseY)
        arrowPath.close()

        waveArrowFill.color = Color.argb(
          245,
          Color.red(wc).coerceAtLeast(155),
          Color.green(wc).coerceAtLeast(238),
          255
        )
        waveArrowStroke.strokeWidth = 1.4f * density
        canvas.drawPath(arrowPath, waveArrowFill)
        canvas.drawPath(arrowPath, waveArrowStroke)

        canvas.restore()
      }
    }

    // 2. Animated drifting wind streamlines, wave drift lines, OR falling rain streaks
    val box = mapView.boundingBox
    val minLat = box.latSouth
    val maxLat = box.latNorth
    val minLon = box.lonWest
    val maxLon = box.lonEast
    val latSpan = (maxLat - minLat).coerceAtLeast(0.01)
    val lonSpan = (maxLon - minLon).coerceAtLeast(0.01)

    if (showRainLayer) {
      val avgRain = gridPoints.map { it.precipitationMm }.average().takeIf { !it.isNaN() } ?: 0.0
      val maxProb = gridPoints.maxOfOrNull { it.rainProbabilityPercent } ?: 0
      val showDropCount = when {
        avgRain >= 1.5 -> particles.size
        avgRain >= 0.2 -> 68
        avgRain >= 0.02 || maxProb >= 40 -> 42
        maxProb >= 20 -> 18
        else -> 0
      }
      val slantX = 6f * density
      val streakLenY = (14f + (avgRain.toFloat() * 6f).coerceAtMost(12f)) * density
      particlePaint.strokeWidth = (if (avgRain >= 1.0) 2.3f else 1.8f) * density
      val widthF = mapView.width.toFloat().coerceAtLeast(1f)
      val heightF = mapView.height.toFloat().coerceAtLeast(1f)
      for (i in 0 until showDropCount) {
        val seedX = ((i * 73.1f) % 100f) / 100f
        val seedY = ((i * 37.7f) % 100f) / 100f
        val fall = ((tickPhase * (1.2f + (i % 5) * 0.14f) + seedY) % 1f)
        val x = seedX * widthF + ((tickPhase * 0.25f) % 1f) * slantX
        val y = fall * heightF
        particlePaint.color = Color.argb(175, 165, 232, 255)
        canvas.drawLine(x, y, x - slantX, y + streakLenY, particlePaint)
      }
    } else {
      particles.forEach { p ->
        if (p.lat < minLat || p.lat > maxLat || p.lon < minLon || p.lon > maxLon || p.life >= p.maxLife) {
          p.lat = minLat + Random.nextDouble() * latSpan
          p.lon = minLon + Random.nextDouble() * lonSpan
          p.life = 0f
        }
        val (speed, flowDeg) = if (!showWindLayer && wave != null) {
          (wave.heightMeters * 10.0 + 3.0) to ((wave.directionDegrees + 180.0) % 360.0)
        } else {
          sampleWindAt(p.lat, p.lon)
        }

        val rad = Math.toRadians(flowDeg)
        val tailFactor = (speed.coerceIn(2.0, 30.0) / 14.0).toFloat()
        val dLatTail = cos(rad) * latSpan * 0.045 * tailFactor
        val dLonTail = sin(rad) * lonSpan * 0.045 * tailFactor

        proj.toPixels(GeoPoint(p.lat, p.lon), ptA)
        proj.toPixels(GeoPoint(p.lat + dLatTail, p.lon + dLonTail), ptB)

        val lifeRatio = (p.life / p.maxLife).coerceIn(0f, 1f)
        val alpha = (sin(lifeRatio * PI).toFloat() * 215f).roundToInt().coerceIn(0, 230)
        particlePaint.color = if (!showWindLayer) {
          Color.argb(alpha, 155, 240, 255)
        } else {
          Color.argb(alpha, 255, 255, 255)
        }
        particlePaint.strokeWidth = (if (!showWindLayer) 2.8f else 2.2f) * density
        canvas.drawLine(ptA.x.toFloat(), ptA.y.toFloat(), ptB.x.toFloat(), ptB.y.toFloat(), particlePaint)

        val step = (speed.coerceIn(2.0, 32.0) / 2800.0)
        p.lat += cos(rad) * latSpan * step * 2.2
        p.lon += sin(rad) * lonSpan * step * 2.2
        p.life += 0.025f
      }
    }

    // 3. Station labels rendered transparently over the map with crisp dark halo outline (no solid background box)
    stationSnapshots.forEach { st ->
      val gp = GeoPoint(st.lat, st.lon)
      proj.toPixels(gp, ptA)
      val isPrimary = st.isPrimary
      val label = when {
        mode == WindFlowOverlayMode.RAIN -> {
          val mmStr = String.format(java.util.Locale.US, "%.1f", st.precipitationMm)
          val prefix = if (isPrimary) "ARI " else ""
          if (st.precipitationMm >= 0.05) {
            "$prefix$mmStr mm • %${st.rainProbabilityPercent}"
          } else {
            "${prefix}Kuru • %${st.rainProbabilityPercent}"
          }
        }
        mode == WindFlowOverlayMode.WAVES && wave != null && isPrimary ->
          "ARI • ${WaveRiskUtils.formatMeters(wave.heightMeters)}"
        mode == WindFlowOverlayMode.WIND_AND_WAVES && wave != null && isPrimary ->
          "ARI ${st.speedKnots.roundToInt()} kt • ${WaveRiskUtils.formatMeters(wave.heightMeters)}"
        else -> {
          val v = if (mode == WindFlowOverlayMode.GUST) st.gustKnots else st.speedKnots
          "${if (isPrimary) "ARI " else ""}${v.roundToInt()} kt"
        }
      }
      val fillColor = when {
        mode == WindFlowOverlayMode.RAIN -> rainIntensityColorInt(st.precipitationMm, st.rainProbabilityPercent)
        mode == WindFlowOverlayMode.WAVES && wave != null -> waveHeightColorInt(wave.heightMeters)
        else -> windSpeedColorInt(if (mode == WindFlowOverlayMode.GUST) st.gustKnots else st.speedKnots)
      }

      val labelSize = (if (isPrimary) 11.6f else 10.4f) * density
      textPaint.textSize = labelSize
      val textW = textPaint.measureText(label)
      val showLogo = isPrimary && logoBitmap != null && !logoBitmap.isRecycled
      val logoSize = if (showLogo) 20f * density else 0f
      val logoGap = if (showLogo) 5f * density else 0f
      val totalW = logoSize + logoGap + textW
      val labelFillColor = if (isPrimary) Color.parseColor("#FFE8A3") else brightenForMapText(fillColor)
      val outlineW = (if (isPrimary) 3.8f else 3.4f) * density
      val textBaselineY = ptA.y + labelSize * 0.35f

      if (showLogo && logoBitmap != null) {
        val logoLeft = ptA.x - totalW / 2f
        val logoTop = ptA.y - logoSize / 2f
        canvas.drawBitmap(
          logoBitmap,
          null,
          RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize),
          logoPaint
        )
        logoRingPaint.strokeWidth = 1.4f * density
        canvas.drawCircle(
          logoLeft + logoSize / 2f,
          logoTop + logoSize / 2f,
          logoSize / 2f,
          logoRingPaint
        )
        drawOutlinedText(
          canvas = canvas,
          text = label,
          x = logoLeft + logoSize + logoGap,
          y = textBaselineY,
          textSize = labelSize,
          fillColor = labelFillColor,
          outlineWidth = outlineW,
          align = Paint.Align.LEFT
        )
      } else {
        drawOutlinedText(
          canvas = canvas,
          text = label,
          x = ptA.x.toFloat(),
          y = textBaselineY,
          textSize = labelSize,
          fillColor = labelFillColor,
          outlineWidth = outlineW,
          align = Paint.Align.CENTER
        )
      }
    }

    // 4. Dedicated wave height + direction label in İzmit Gulf (transparent background with crisp dark halo outline)
    if (showWaveLayer && wave != null) {
      val gulfBadgePos = GeoPoint(40.752, 29.455)
      proj.toPixels(gulfBadgePos, ptA)
      val fromCard = WindRoseUtils.turkishCardinal(wave.directionDegrees)
      val toCard = WindRoseUtils.turkishCardinal((wave.directionDegrees + 180.0) % 360.0)
      val waveLabel = "DALGA ${WaveRiskUtils.formatMeters(wave.heightMeters)} • ${fromCard}→${toCard} (${WindRoseUtils.formatDegrees(wave.directionDegrees)})"
      val waveLabelSize = 10.6f * density
      drawOutlinedText(
        canvas = canvas,
        text = waveLabel,
        x = ptA.x.toFloat(),
        y = ptA.y + waveLabelSize * 0.35f,
        textSize = waveLabelSize,
        fillColor = Color.argb(255, 195, 248, 255),
        outlineWidth = 3.6f * density,
        align = Paint.Align.CENTER
      )
    }

    if (tickPhase < -1f) {
      proj.toPixels(ariPoint, ptA)
    }
    } finally {
      canvas.restoreToCount(clipSave)
    }
  }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun WindFlowMap(
  gridFrames: List<HourlyWindGridFrame>,
  fallbackGridPoints: List<WindGridPoint>,
  stationReadings: List<WindReading>,
  marineStatus: WaveStatus,
  ariLat: Double,
  ariLon: Double,
  overlayMode: WindFlowOverlayMode,
  modelLabel: String,
  onOpenExternalWindy: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val windColors = LocalWindColors.current

  val ariCenter = remember(ariLat, ariLon) { GeoPoint(ariLat, ariLon) }

  // Determine how many hourly forecast steps are available (target: 0..24 => 25 hours = 1 full day)
  val maxHourIndex = remember(gridFrames, stationReadings, marineStatus) {
    val gridMax = (gridFrames.size - 1).coerceAtLeast(0)
    val stationMax = ((stationReadings.firstOrNull()?.hourlyForecast?.size ?: 0) - 1).coerceAtLeast(0)
    val waveMax = (((marineStatus as? WaveStatus.Success)?.reading?.hourlyWaves?.size ?: 0) - 1).coerceAtLeast(0)
    maxOf(gridMax, stationMax, waveMax).coerceAtLeast(0)
  }

  var selectedHourIndex by remember { mutableIntStateOf(0) }
  var isPlaying by remember { mutableStateOf(false) }

  // Keep selected index valid if data refreshes
  LaunchedEffect(maxHourIndex) {
    if (selectedHourIndex > maxHourIndex) {
      selectedHourIndex = 0
    }
  }

  // Auto-play timeline animation across the 24h forecast
  LaunchedEffect(isPlaying, maxHourIndex) {
    if (!isPlaying || maxHourIndex <= 0) return@LaunchedEffect
    while (true) {
      delay(1100L)
      selectedHourIndex = if (selectedHourIndex >= maxHourIndex) 0 else selectedHourIndex + 1
    }
  }

  // Active grid points for the selected hour
  val activeGridPoints = remember(gridFrames, fallbackGridPoints, selectedHourIndex) {
    gridFrames.getOrNull(selectedHourIndex)?.points?.takeIf { it.isNotEmpty() }
      ?: fallbackGridPoints
  }

  // Active station readings for the selected hour
  val activeStationSnapshots = remember(stationReadings, selectedHourIndex) {
    stationReadings.map { r ->
      val hr = if (selectedHourIndex > 0) r.hourlyForecast.getOrNull(selectedHourIndex) else null
      StationDisplaySnapshot(
        id = r.station.id,
        isPrimary = r.station.isPrimary,
        lat = r.station.latitude,
        lon = r.station.longitude,
        speedKnots = hr?.speedKnots ?: r.speedKnots,
        gustKnots = hr?.gustKnots ?: r.gustKnots,
        directionDegrees = hr?.directionDegrees ?: r.directionDegrees,
        precipitationMm = hr?.precipitationMm ?: r.precipitationMm,
        rainProbabilityPercent = hr?.rainProbabilityPercent ?: r.rainProbabilityPercent,
      )
    }
  }

  // Active marine wave reading for the selected hour
  val activeWaveSnapshot = remember(marineStatus, selectedHourIndex) {
    val reading = (marineStatus as? WaveStatus.Success)?.reading ?: return@remember null
    val hr = if (selectedHourIndex > 0) reading.hourlyWaves.getOrNull(selectedHourIndex) else null
    if (hr != null) {
      WaveDisplaySnapshot(
        heightMeters = hr.waveHeightMeters,
        directionDegrees = hr.waveDirectionDegrees,
        periodSeconds = hr.wavePeriodSeconds,
      )
    } else {
      WaveDisplaySnapshot(
        heightMeters = reading.waveHeightMeters,
        directionDegrees = reading.waveDirectionDegrees,
        periodSeconds = reading.wavePeriodSeconds,
      )
    }
  }

  // Active time label
  val activeTimeInfo = remember(selectedHourIndex, gridFrames, stationReadings, marineStatus) {
    val frame = gridFrames.getOrNull(selectedHourIndex)
    val stationHr = stationReadings.firstOrNull()?.hourlyForecast?.getOrNull(selectedHourIndex)
    val waveHr = (marineStatus as? WaveStatus.Success)?.reading?.hourlyWaves?.getOrNull(selectedHourIndex)
    val clock = frame?.hourLabel ?: stationHr?.hourLabel ?: waveHr?.hourLabel ?: ""
    val day = frame?.dayLabel ?: stationHr?.dayLabel ?: waveHr?.dayLabel ?: ""
    when {
      selectedHourIndex == 0 && clock.isNotEmpty() -> "ŞİMDİ • $clock"
      selectedHourIndex == 0 -> "ŞİMDİ (Canlı)"
      clock.isNotEmpty() && day.isNotEmpty() -> "+${selectedHourIndex} sa • $clock ($day)"
      clock.isNotEmpty() -> "+${selectedHourIndex} sa • $clock"
      else -> "+${selectedHourIndex} saat"
    }
  }

  val primarySnapshot = activeStationSnapshots.firstOrNull { it.isPrimary } ?: activeStationSnapshots.firstOrNull()

  // Safe osmdroid cache setup
  remember(context) {
    runCatching {
      val config = Configuration.getInstance()
      config.load(context, context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
      val osmBase = File(context.cacheDir, "osmdroid")
      val osmTiles = File(osmBase, "tiles")
      if (!osmTiles.exists()) osmTiles.mkdirs()
      config.userAgentValue = "${context.packageName}/3.0"
      config.osmdroidBasePath = osmBase
      config.osmdroidTileCache = osmTiles
    }
    true
  }

  // Persistent particle pool for smooth animated wind flow streamlines
  val particles = remember {
    List(90) {
      FlowParticle(
        lon = 29.30 + Random.nextDouble() * 0.36,
        lat = 40.64 + Random.nextDouble() * 0.20,
        life = Random.nextFloat() * 1.4f,
        maxLife = 1.0f + Random.nextFloat() * 0.9f,
      )
    }
  }
  val logoBitmap = remember(context) {
    runCatching {
      BitmapFactory.decodeResource(context.resources, R.drawable.ic_ari_company_logo)
    }.getOrNull()
  }
  val flowOverlay = remember(logoBitmap) { WindFieldOverlay(particles, logoBitmap) }

  val infinite = rememberInfiniteTransition(label = "wind_flow_anim")
  val animTick by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "flow_tick"
  )

  val mapHolder = remember(context) {
    var detached = false
    // Hard-clipped MapView subclass so osmdroid zoom/pan matrices can NEVER draw outside its rectangle!
    val view = object : MapView(context) {
      override fun dispatchDraw(canvas: Canvas) {
        val saved = canvas.save()
        canvas.clipRect(0, 0, width, height)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(saved)
      }
    }.apply {
      clipChildren = true
      clipToPadding = true
      clipToOutline = true
      setTileSource(WINDY_ESRI_SATELLITE)
      setMultiTouchControls(true)
      isTilesScaledToDpi = true
      isHorizontalMapRepetitionEnabled = false
      isVerticalMapRepetitionEnabled = false
      zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
      minZoomLevel = 8.0
      maxZoomLevel = 16.0
      controller.setZoom(11.3)
      controller.setCenter(ariCenter)
      setOnTouchListener { v, event ->
        val keepLocked = event.actionMasked != MotionEvent.ACTION_UP &&
          event.actionMasked != MotionEvent.ACTION_CANCEL
        v.parent?.requestDisallowInterceptTouchEvent(keepLocked)
        false
      }
      overlays.add(flowOverlay)
    }
    val container = FrameLayout(context).apply {
      clipChildren = true
      clipToPadding = true
      clipToOutline = true
      addView(
        view,
        FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT
        )
      )
    }
    object {
      val host = container
      val mapView = view
      fun isDetached() = detached
      fun cleanup() {
        if (!detached) {
          detached = true
          runCatching { view.onDetach() }
        }
      }
    }
  }

  DisposableEffect(lifecycleOwner, mapHolder) {
    val observer = LifecycleEventObserver { _, event ->
      if (mapHolder.isDetached()) return@LifecycleEventObserver
      when (event) {
        Lifecycle.Event.ON_RESUME -> runCatching { mapHolder.mapView.onResume() }
        Lifecycle.Event.ON_PAUSE -> runCatching { mapHolder.mapView.onPause() }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      mapHolder.cleanup()
    }
  }

  Box(modifier = modifier.fillMaxSize().clipToBounds()) {
    AndroidView(
      factory = { mapHolder.host },
      update = {
        if (mapHolder.isDetached()) return@AndroidView
        flowOverlay.updateData(
          newGrid = activeGridPoints,
          newStations = activeStationSnapshots,
          newWave = activeWaveSnapshot,
          newMode = overlayMode,
          newAri = ariCenter,
          newTick = animTick,
        )
        mapHolder.mapView.invalidate()
      },
      modifier = Modifier
        .fillMaxSize()
        .clipToBounds()
        .zIndex(0f)
        .testTag("native_wind_flow_map")
    )

    // Transparent live mode label top-left (dark shadow keeps text sharp without blocking the map)
    val modeName = when (overlayMode) {
      WindFlowOverlayMode.WIND_AND_WAVES -> "Rüzgar + Dalga • $modelLabel"
      WindFlowOverlayMode.WIND -> "Rüzgar Akışı • $modelLabel"
      WindFlowOverlayMode.GUST -> "Hamle (Gust) • $modelLabel"
      WindFlowOverlayMode.WAVES -> "Dalga Boyu • İzmit Körfezi"
      WindFlowOverlayMode.RAIN -> "Yağmur Radarı • $modelLabel"
    }
    Text(
      text = if (activeGridPoints.isEmpty() && overlayMode != WindFlowOverlayMode.WAVES) {
        "Canlı veri yükleniyor…"
      } else {
        modeName
      },
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        shadow = Shadow(
          color = ComposeColor(0xEB040E1C),
          offset = Offset(0f, 1.5f),
          blurRadius = 6f,
        ),
      ),
      color = ComposeColor.White,
      modifier = Modifier
        .align(Alignment.TopStart)
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .zIndex(3f)
    )

    // Floating compact zoom controls on right (shifted slightly above bottom panel)
    Column(
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .padding(end = 10.dp, bottom = 52.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      FlowMapIconButton(
        icon = Icons.Rounded.MyLocation,
        contentDescription = "Arı Tersanesine odakla",
        onClick = {
          runCatching { mapHolder.mapView.controller.animateTo(ariCenter, 11.8, 300L) }
        }
      )
      FlowMapIconButton(
        icon = Icons.Rounded.Add,
        contentDescription = "Yakınlaştır",
        onClick = {
          runCatching { mapHolder.mapView.controller.zoomIn() }
        }
      )
      FlowMapIconButton(
        icon = Icons.Rounded.Remove,
        contentDescription = "Uzaklaştır",
        onClick = {
          runCatching { mapHolder.mapView.controller.zoomOut() }
        }
      )
    }

    // Bottom 24-hour interactive timeline scrubber + color scale + external Windy.com button
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
      border = BorderStroke(1.dp, windColors.cardBorder),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        // Row 1: Play/Pause + Time readout + Active Wind & Wave snapshot
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            onClick = { if (maxHourIndex > 0) isPlaying = !isPlaying },
            shape = RoundedCornerShape(50),
            color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
              .size(48.dp)
              .testTag("wind_timeline_play_button")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Duraklat" else "24 saatlik akışı oynat",
                tint = if (isPlaying) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
              )
            }
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = activeTimeInfo,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("wind_timeline_label")
            )
            val summaryText = buildString {
              if (overlayMode == WindFlowOverlayMode.RAIN && primarySnapshot != null) {
                val mmStr = String.format(java.util.Locale.US, "%.2f", primarySnapshot.precipitationMm)
                append("Yağış $mmStr mm/sa  •  İhtimal %${primarySnapshot.rainProbabilityPercent}")
              } else {
                if (primarySnapshot != null) {
                  val spd = if (overlayMode == WindFlowOverlayMode.GUST) primarySnapshot.gustKnots else primarySnapshot.speedKnots
                  append("Rüzgar ${String.format(java.util.Locale.US, "%.1f", spd)} kt")
                }
                if (activeWaveSnapshot != null && (overlayMode == WindFlowOverlayMode.WIND_AND_WAVES || overlayMode == WindFlowOverlayMode.WAVES)) {
                  if (isNotEmpty()) append("  •  ")
                  val fromC = WindRoseUtils.turkishCardinal(activeWaveSnapshot.directionDegrees)
                  val toC = WindRoseUtils.turkishCardinal((activeWaveSnapshot.directionDegrees + 180.0) % 360.0)
                  append("Dalga ${WaveRiskUtils.formatMeters(activeWaveSnapshot.heightMeters)} ($fromC→$toC)")
                }
                if (primarySnapshot != null && (primarySnapshot.precipitationMm >= 0.1 || primarySnapshot.rainProbabilityPercent >= 40)) {
                  append("  •  Yağış %${primarySnapshot.rainProbabilityPercent}")
                }
              }
            }
            if (summaryText.isNotEmpty()) {
              Text(
                text = summaryText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          Surface(
            onClick = onOpenExternalWindy,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            modifier = Modifier.testTag("open_official_windy_button")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Resmî Windy.com'u tarayıcıda aç",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
              )
              Text(
                text = "Windy",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
              )
            }
          }
        }

        // Row 2: 24-hour Slider
        if (maxHourIndex > 0) {
          Slider(
            value = selectedHourIndex.toFloat(),
            onValueChange = {
              isPlaying = false
              selectedHourIndex = it.roundToInt().coerceIn(0, maxHourIndex)
            },
            valueRange = 0f..maxHourIndex.toFloat(),
            steps = (maxHourIndex - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(28.dp)
              .testTag("wind_timeline_slider")
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            val marks = listOf(0, 6, 12, 18, maxHourIndex).distinct()
            marks.forEach { m ->
              val lbl = if (m == 0) "Şimdi" else "+${m}s"
              Text(
                text = lbl,
                style = MaterialTheme.typography.labelSmall,
                color = if (m == selectedHourIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        // Row 3: Compact color legend
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val colors = when (overlayMode) {
            WindFlowOverlayMode.RAIN -> listOf(
              androidx.compose.ui.graphics.Color(0xFF7894AF),
              androidx.compose.ui.graphics.Color(0xFF38C6E8),
              androidx.compose.ui.graphics.Color(0xFF228AF5),
              androidx.compose.ui.graphics.Color(0xFF6858F8),
              androidx.compose.ui.graphics.Color(0xFFBA3EF5),
            )
            WindFlowOverlayMode.WAVES -> listOf(
              androidx.compose.ui.graphics.Color(0xFF1C7DDC),
              androidx.compose.ui.graphics.Color(0xFF14C9B8),
              androidx.compose.ui.graphics.Color(0xFF52D070),
              androidx.compose.ui.graphics.Color(0xFFF5B932),
              androidx.compose.ui.graphics.Color(0xFFEB4048),
            )
            else -> listOf(
              androidx.compose.ui.graphics.Color(0xFF208AE0),
              androidx.compose.ui.graphics.Color(0xFF14C9B8),
              androidx.compose.ui.graphics.Color(0xFF58D66C),
              androidx.compose.ui.graphics.Color(0xFFF5C533),
              androidx.compose.ui.graphics.Color(0xFFFF7034),
              androidx.compose.ui.graphics.Color(0xFFE63946),
            )
          }
          Box(
            modifier = Modifier
              .weight(1f)
              .height(6.dp)
              .background(Brush.horizontalGradient(colors), RoundedCornerShape(3.dp))
          )
          Text(
            text = when (overlayMode) {
              WindFlowOverlayMode.RAIN -> "0 → 5+ mm/sa"
              WindFlowOverlayMode.WAVES -> "0 → 2+ m  •  Mavi ok: gidiş"
              WindFlowOverlayMode.WIND_AND_WAVES -> "0 → 25+ kt  •  Beyaz: rüzgar / Mavi ok: dalga"
              else -> "0 → 25+ ktn"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}

@Composable
private fun FlowMapIconButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
) {
  val windColors = LocalWindColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(50),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
    border = BorderStroke(1.dp, windColors.cardBorder),
    modifier = Modifier.size(48.dp)
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}
