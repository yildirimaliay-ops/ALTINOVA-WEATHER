package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlertLevel
import com.example.data.model.WindRoseUtils
import com.example.sensors.shortestAngleDelta
import com.example.ui.theme.LocalWindColors
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WindCompassGauge(
  speedKnots: Double,
  gustKnots: Double,
  directionDegrees: Double,
  thresholdKnots: Double,
  alertLevel: AlertLevel,
  deviceAzimuthDegrees: Float? = null,
  isLiveCompassEnabled: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  val accentColor by animateColorAsState(
    targetValue = windColors.colorFor(alertLevel),
    animationSpec = tween(350),
    label = "gauge_accent"
  )

  val isPhoneSynced = isLiveCompassEnabled && deviceAzimuthDegrees != null
  val dialOffsetDeg = if (isPhoneSynced) -(deviceAzimuthDegrees ?: 0f) else 0f

  // Track continuous unwrapped wind angle so crossing 359° <-> 0° never spins backwards
  var continuousWindFromDeg by remember {
    mutableFloatStateOf(WindRoseUtils.normalizeDegrees(directionDegrees).toFloat())
  }
  LaunchedEffect(directionDegrees) {
    val target = WindRoseUtils.normalizeDegrees(directionDegrees).toFloat()
    val currentNormalized = ((continuousWindFromDeg % 360f) + 360f) % 360f
    continuousWindFromDeg += shortestAngleDelta(currentNormalized, target)
  }
  val animatedWindFromDegrees by animateFloatAsState(
    targetValue = continuousWindFromDeg,
    animationSpec = spring(dampingRatio = 0.78f, stiffness = 110f),
    label = "compass_dir"
  )

  // Smoothly return dial to 0° (North-up) when user turns off live sync,
  // and follow phone azimuth directly (already low-pass smoothed in sensor) when synced.
  val fixedDialReset by animateFloatAsState(
    targetValue = 0f,
    animationSpec = spring(dampingRatio = 0.8f, stiffness = 120f),
    label = "dial_reset"
  )
  val activeDialRotation = if (isPhoneSynced) dialOffsetDeg else fixedDialReset

  val infiniteTransition = rememberInfiniteTransition(label = "storm_pulse")
  val pulseProgress by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(
        durationMillis = if (alertLevel == AlertLevel.STORM) 1300 else 2600,
        easing = FastOutSlowInEasing
      ),
      repeatMode = RepeatMode.Restart
    ),
    label = "pulse_ring"
  )

  val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
  val strongLabelColor = MaterialTheme.colorScheme.onSurface
  val northColor = if (isPhoneSynced) windColors.storm else accentColor
  val ringTrackColor = windColors.cardBorder
  val innerSurfaceColor = MaterialTheme.colorScheme.surface
  val phoneMarkerColor = MaterialTheme.colorScheme.primary
  val density = LocalDensity.current

  val windName = WindRoseUtils.turkishWindName(directionDegrees)
  val cardinal = WindRoseUtils.turkishCardinal(directionDegrees)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .widthIn(max = 320.dp)
      .aspectRatio(1f),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val outerRadius = size.minDimension * 0.415f
      val tickOuter = outerRadius * 0.90f
      val innerRadius = outerRadius * 0.65f

      // Subtle atmospheric radial glow behind gauge
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            accentColor.copy(alpha = if (alertLevel == AlertLevel.STORM) 0.24f else 0.14f),
            Color.Transparent
          ),
          center = center,
          radius = outerRadius * 1.18f
        ),
        radius = outerRadius * 1.18f,
        center = center
      )

      // Pulsing alert halo ring
      if (alertLevel == AlertLevel.STORM || alertLevel == AlertLevel.CAUTION) {
        val pulseRadius = innerRadius + (outerRadius * 1.12f - innerRadius) * pulseProgress
        val pulseAlpha = (1f - pulseProgress) * if (alertLevel == AlertLevel.STORM) 0.55f else 0.22f
        drawCircle(
          color = accentColor.copy(alpha = pulseAlpha),
          radius = pulseRadius,
          center = center,
          style = Stroke(width = with(density) { if (alertLevel == AlertLevel.STORM) 3.dp.toPx() else 1.5.dp.toPx() })
        )
      }

      // Outer structural bezel ring
      drawCircle(
        color = ringTrackColor.copy(alpha = 0.85f),
        radius = outerRadius,
        center = center,
        style = Stroke(width = with(density) { 2.dp.toPx() })
      )

      // Speed ratio arc on outer bezel (scale 0..35 ktn)
      val maxScale = maxOf(30.0, thresholdKnots * 1.8)
      val sweep = ((speedKnots / maxScale).coerceIn(0.0, 1.0) * 360.0).toFloat()
      drawArc(
        color = accentColor.copy(alpha = 0.35f),
        startAngle = -90f,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
        size = androidx.compose.ui.geometry.Size(outerRadius * 2f, outerRadius * 2f),
        style = Stroke(width = with(density) { 5.dp.toPx() }, cap = StrokeCap.Round)
      )

      // Rotating compass rose tick marks (moves smoothly with phone heading)
      rotate(degrees = activeDialRotation, pivot = center) {
        for (deg in 0 until 360 step 5) {
          val rad = Math.toRadians((deg - 90).toDouble())
          val isNorth = deg == 0
          val isMajor = deg % 90 == 0
          val isMid = deg % 45 == 0
          val len = when {
            isNorth -> outerRadius * 0.135f
            isMajor -> outerRadius * 0.11f
            isMid -> outerRadius * 0.085f
            deg % 15 == 0 -> outerRadius * 0.06f
            else -> outerRadius * 0.032f
          }
          val start = Offset(
            center.x + (tickOuter - len) * cos(rad).toFloat(),
            center.y + (tickOuter - len) * sin(rad).toFloat()
          )
          val end = Offset(
            center.x + tickOuter * cos(rad).toFloat(),
            center.y + tickOuter * sin(rad).toFloat()
          )
          drawLine(
            color = when {
              isNorth -> northColor
              isMajor -> strongLabelColor.copy(alpha = 0.85f)
              isMid -> labelColor.copy(alpha = 0.7f)
              else -> ringTrackColor.copy(alpha = 0.7f)
            },
            start = start,
            end = end,
            strokeWidth = with(density) {
              when {
                isNorth -> 3.dp.toPx()
                isMajor -> 2.2.dp.toPx()
                isMid -> 1.6.dp.toPx()
                else -> 1.dp.toPx()
              }
            },
            cap = StrokeCap.Round
          )
        }
      }

      // Inner instrument dial circle
      drawCircle(
        color = innerSurfaceColor.copy(alpha = 0.94f),
        radius = innerRadius,
        center = center
      )
      drawCircle(
        color = accentColor.copy(alpha = 0.45f),
        radius = innerRadius,
        center = center,
        style = Stroke(width = with(density) { 1.5.dp.toPx() })
      )

      // Turkish cardinal labels around the compass rim (positions rotate with phone, letters stay upright!)
      val cardinalItems = listOf(
        0f to "K",
        45f to "KD",
        90f to "D",
        135f to "GD",
        180f to "G",
        225f to "GB",
        270f to "B",
        315f to "KB",
      )
      val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }
      val labelRadius = outerRadius * 1.145f
      cardinalItems.forEach { (deg, label) ->
        val isPrimary = deg % 90f == 0f
        textPaint.color = when {
          deg == 0f -> northColor.toArgb()
          isPrimary -> strongLabelColor.toArgb()
          else -> labelColor.toArgb()
        }
        textPaint.textSize = with(density) { if (isPrimary) 12.sp.toPx() else 9.5.sp.toPx() }
        val rad = Math.toRadians((deg + activeDialRotation - 90f).toDouble())
        val tx = center.x + labelRadius * cos(rad).toFloat()
        val ty = center.y + labelRadius * sin(rad).toFloat() - (textPaint.descent() + textPaint.ascent()) / 2f
        drawContext.canvas.nativeCanvas.drawText(label, tx, ty, textPaint)
      }

      // Fixed top lubber line showing the direction the phone is currently facing
      if (isPhoneSynced) {
        val lubberTopY = center.y - outerRadius - with(density) { 6.dp.toPx() }
        val lubberHalfW = with(density) { 5.dp.toPx() }
        val lubberHeight = with(density) { 7.5.dp.toPx() }
        val lubber = Path().apply {
          moveTo(center.x, lubberTopY + lubberHeight)
          lineTo(center.x - lubberHalfW, lubberTopY)
          lineTo(center.x + lubberHalfW, lubberTopY)
          close()
        }
        drawPath(path = lubber, color = phoneMarkerColor)
      }

      // Incoming wind arrow on the outer ring (FROM direction in real world when phone-synced)
      rotate(degrees = animatedWindFromDegrees + activeDialRotation, pivot = center) {
        val tipY = center.y - outerRadius + with(density) { 2.dp.toPx() }
        val arrowSize = with(density) { 13.5.dp.toPx() }
        val triangle = Path().apply {
          // Arrow points inward toward center showing where wind comes FROM
          moveTo(center.x, tipY + arrowSize * 1.3f)
          lineTo(center.x - arrowSize * 0.76f, tipY - arrowSize * 0.2f)
          lineTo(center.x + arrowSize * 0.76f, tipY - arrowSize * 0.2f)
          close()
        }
        drawPath(path = triangle, color = accentColor)

        // Tail indicator on opposite side (where wind blows TO)
        val tailY = center.y + outerRadius - with(density) { 2.dp.toPx() }
        drawCircle(
          color = accentColor.copy(alpha = 0.7f),
          radius = with(density) { 4.dp.toPx() },
          center = Offset(center.x, tailY)
        )
        drawCircle(
          color = innerSurfaceColor,
          radius = with(density) { 2.dp.toPx() },
          center = Offset(center.x, tailY)
        )
      }
    }

    // Center telemetry readout
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(24.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = windColors.containerFor(alertLevel),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(
            imageVector = if (alertLevel == AlertLevel.STORM) Icons.Rounded.WarningAmber else Icons.Rounded.Air,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(13.dp)
          )
          Text(
            text = "$windName • $cardinal",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = accentColor
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = WindRoseUtils.formatKnots(speedKnots),
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onSurface
      )

      Text(
        text = "KNOT  •  ${WindRoseUtils.formatDegrees(directionDegrees)}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      Spacer(modifier = Modifier.height(3.dp))

      Text(
        text = "Hamle ${WindRoseUtils.formatKnots(gustKnots)} ktn",
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
        color = if (gustKnots > thresholdKnots) windColors.storm else MaterialTheme.colorScheme.onSurfaceVariant
      )

      if (isPhoneSynced && deviceAzimuthDegrees != null) {
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = "Bakış ${WindRoseUtils.formatDegrees(deviceAzimuthDegrees.toDouble())} ${WindRoseUtils.turkishCardinal(deviceAzimuthDegrees.toDouble())}",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
          color = phoneMarkerColor
        )
      }
    }
  }
}
