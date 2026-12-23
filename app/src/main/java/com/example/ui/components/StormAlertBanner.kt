package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.UpcomingStormForecast
import com.example.data.model.WindReading
import com.example.data.model.WindRoseUtils
import com.example.ui.theme.LocalWindColors

@Composable
fun StormAlertBanner(
  peakStormReading: WindReading?,
  stormStationCount: Int,
  thresholdKnots: Double,
  onOpenMap: () -> Unit,
  upcomingStorm: UpcomingStormForecast? = null,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  val pulse = rememberInfiniteTransition(label = "banner_pulse")
  val iconAlpha by pulse.animateFloat(
    initialValue = 1f,
    targetValue = 0.45f,
    animationSpec = infiniteRepeatable(
      animation = tween(700),
      repeatMode = RepeatMode.Reverse
    ),
    label = "alert_icon_alpha"
  )

  val showActive = peakStormReading != null
  val showUpcoming = !showActive && upcomingStorm != null

  AnimatedVisibility(
    visible = showActive || showUpcoming,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
    modifier = modifier
  ) {
    if (showActive && peakStormReading != null) {
      val reading = peakStormReading
      val windName = WindRoseUtils.turkishWindName(reading.directionDegrees)
      val speedStr = WindRoseUtils.formatKnots(reading.speedKnots)
      val gustStr = WindRoseUtils.formatKnots(reading.gustKnots)
      val thresholdStr = WindRoseUtils.formatKnots(thresholdKnots)

      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("storm_alert_banner"),
        shape = RoundedCornerShape(18.dp),
        color = windColors.stormContainer,
        border = BorderStroke(1.5.dp, windColors.storm.copy(alpha = 0.85f))
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .background(windColors.storm.copy(alpha = 0.22f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Fırtına ihbarı",
                tint = windColors.storm,
                modifier = Modifier
                  .size(22.dp)
                  .alpha(iconAlpha)
              )
            }

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "FIRTINA İHBARI  •  >$thresholdStr KTN",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = windColors.storm
              )
              Text(
                text = if (stormStationCount > 1) {
                  "$stormStationCount istasyonda eşik aşıldı (${reading.station.shortLabel} zirve)"
                } else {
                  "${reading.station.name} istasyonunda eşik aşıldı"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = "Rüzgar $speedStr ktn (hamle $gustStr ktn) • $windName (${WindRoseUtils.formatDegrees(reading.directionDegrees)}). " +
              "Yüksek vinç, iskele ve açık güverte çalışmalarında fırtına tedbirlerini uygulayın.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
          )

          Spacer(modifier = Modifier.height(4.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
          ) {
            TextButton(
              onClick = onOpenMap,
              colors = ButtonDefaults.textButtonColors(contentColor = windColors.storm),
              modifier = Modifier.testTag("storm_banner_map_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Map,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Text(
                text = "  Haritada İncele",
                style = MaterialTheme.typography.labelLarge
              )
            }
          }
        }
      }
    } else if (upcomingStorm != null) {
      val pt = upcomingStorm.point
      val windName = WindRoseUtils.turkishWindName(pt.directionDegrees)
      val speedStr = WindRoseUtils.formatKnots(pt.speedKnots)
      val gustStr = WindRoseUtils.formatKnots(pt.gustKnots)
      val thresholdStr = WindRoseUtils.formatKnots(thresholdKnots)

      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("early_storm_alert_banner"),
        shape = RoundedCornerShape(18.dp),
        color = windColors.cautionContainer,
        border = BorderStroke(1.5.dp, windColors.caution.copy(alpha = 0.85f))
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .background(windColors.caution.copy(alpha = 0.22f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.Alarm,
                contentDescription = "Erken rüzgar alarmı",
                tint = windColors.caution,
                modifier = Modifier
                  .size(22.dp)
                  .alpha(iconAlpha)
              )
            }

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "ERKEN RÜZGAR ALARMI  •  ${upcomingStorm.hoursAhead} SAAT KALDI",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = windColors.caution
              )
              Text(
                text = "Saat ${pt.hourLabel}'da ${upcomingStorm.station.shortLabel} bölgesinde >$thresholdStr ktn bekleniyor",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = "Tahmin: $speedStr ktn (hamle $gustStr ktn) • $windName (${WindRoseUtils.formatDegrees(pt.directionDegrees)}). " +
              "Sesli ve titreşimli erken uyarı devrede; önceden hazırlık yapın.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
          )

          Spacer(modifier = Modifier.height(4.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
          ) {
            TextButton(
              onClick = onOpenMap,
              colors = ButtonDefaults.textButtonColors(contentColor = windColors.caution),
              modifier = Modifier.testTag("early_storm_banner_map_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Map,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Text(
                text = "  Haritada İncele",
                style = MaterialTheme.typography.labelLarge
              )
            }
          }
        }
      }
    }
  }
}
