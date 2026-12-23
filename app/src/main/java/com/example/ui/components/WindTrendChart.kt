package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HourlyWindPoint
import com.example.ui.theme.LocalWindColors

@Composable
fun WindTrendChart(
  points: List<HourlyWindPoint>,
  thresholdKnots: Double,
  modifier: Modifier = Modifier,
) {
  if (points.isEmpty()) return

  val windColors = LocalWindColors.current
  val gridColor = windColors.cardBorder.copy(alpha = 0.55f)
  val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
  val density = LocalDensity.current

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(220.dp)
  ) {
    val leftPad = with(density) { 34.dp.toPx() }
    val rightPad = with(density) { 12.dp.toPx() }
    val topPad = with(density) { 18.dp.toPx() }
    val bottomPad = with(density) { 28.dp.toPx() }

    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
    val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

    val maxData = points.maxOfOrNull { maxOf(it.speedKnots, it.gustKnots) } ?: 20.0
    val maxVal = maxOf(thresholdKnots * 1.45, maxData * 1.15, 20.0)

    fun xFor(i: Int): Float =
      if (points.size <= 1) leftPad else leftPad + plotW * (i.toFloat() / (points.size - 1))

    fun yFor(knots: Double): Float =
      topPad + plotH * (1f - (knots / maxVal).coerceIn(0.0, 1.0).toFloat())

    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = axisTextColor.toArgb()
      textSize = with(density) { 10.sp.toPx() }
      typeface = Typeface.MONOSPACE
    }

    // Horizontal grid lines
    val step = if (maxVal <= 28) 5 else 10
    var v = 0
    while (v <= maxVal.toInt()) {
      val y = yFor(v.toDouble())
      drawLine(
        color = gridColor,
        start = Offset(leftPad, y),
        end = Offset(size.width - rightPad, y),
        strokeWidth = with(density) { 1.dp.toPx() }
      )
      labelPaint.textAlign = Paint.Align.RIGHT
      drawContext.canvas.nativeCanvas.drawText(
        "$v",
        leftPad - with(density) { 6.dp.toPx() },
        y + with(density) { 3.5.dp.toPx() },
        labelPaint
      )
      v += step
    }

    // Storm danger zone shading above threshold
    val threshY = yFor(thresholdKnots)
    drawRect(
      color = windColors.storm.copy(alpha = 0.09f),
      topLeft = Offset(leftPad, topPad),
      size = androidx.compose.ui.geometry.Size(plotW, (threshY - topPad).coerceAtLeast(0f))
    )

    // Dashed storm threshold line (15 ktn default)
    drawLine(
      color = windColors.storm,
      start = Offset(leftPad, threshY),
      end = Offset(size.width - rightPad, threshY),
      strokeWidth = with(density) { 1.6.dp.toPx() },
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
    )

    val threshPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = windColors.storm.toArgb()
      textSize = with(density) { 9.5.sp.toPx() }
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      textAlign = Paint.Align.RIGHT
    }
    drawContext.canvas.nativeCanvas.drawText(
      "EŞİK ${thresholdKnots.toInt()} KTN",
      size.width - rightPad - 4f,
      (threshY - with(density) { 4.dp.toPx() }).coerceAtLeast(topPad + 10f),
      threshPaint
    )

    // Gust dashed line
    val gustPath = Path()
    points.forEachIndexed { idx, pt ->
      val x = xFor(idx)
      val y = yFor(pt.gustKnots)
      if (idx == 0) gustPath.moveTo(x, y) else gustPath.lineTo(x, y)
    }
    drawPath(
      path = gustPath,
      color = windColors.caution.copy(alpha = 0.85f),
      style = Stroke(
        width = with(density) { 1.8.dp.toPx() },
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
      )
    )

    // Wind speed filled area + main curve
    val speedPath = Path()
    val areaPath = Path()
    points.forEachIndexed { idx, pt ->
      val x = xFor(idx)
      val y = yFor(pt.speedKnots)
      if (idx == 0) {
        speedPath.moveTo(x, y)
        areaPath.moveTo(x, topPad + plotH)
        areaPath.lineTo(x, y)
      } else {
        speedPath.lineTo(x, y)
        areaPath.lineTo(x, y)
      }
    }
    areaPath.lineTo(xFor(points.lastIndex), topPad + plotH)
    areaPath.close()

    drawPath(
      path = areaPath,
      brush = Brush.verticalGradient(
        colors = listOf(windColors.calm.copy(alpha = 0.34f), Color.Transparent),
        startY = topPad,
        endY = topPad + plotH
      )
    )
    drawPath(
      path = speedPath,
      color = windColors.calm,
      style = Stroke(
        width = with(density) { 2.6.dp.toPx() },
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
      )
    )

    // Highlight points above storm threshold
    points.forEachIndexed { idx, pt ->
      val x = xFor(idx)
      val y = yFor(pt.speedKnots)
      if (pt.speedKnots > thresholdKnots) {
        drawCircle(
          color = windColors.storm,
          radius = with(density) { 4.dp.toPx() },
          center = Offset(x, y)
        )
      } else if (idx == 0) {
        drawCircle(
          color = windColors.calm,
          radius = with(density) { 4.dp.toPx() },
          center = Offset(x, y)
        )
      }
    }

    // X-axis hour labels every 4 hours
    labelPaint.textAlign = Paint.Align.CENTER
    val xStep = if (points.size > 16) 4 else 2
    for (i in points.indices step xStep) {
      drawContext.canvas.nativeCanvas.drawText(
        points[i].hourLabel,
        xFor(i),
        size.height - with(density) { 8.dp.toPx() },
        labelPaint
      )
    }
  }
}
