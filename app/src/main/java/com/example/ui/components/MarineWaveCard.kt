package com.example.ui.components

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
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertLevel
import com.example.data.model.WaveRiskUtils
import com.example.data.model.WaveStatus
import com.example.data.model.WindRoseUtils
import com.example.ui.theme.LocalWindColors

@Composable
fun MarineWaveCard(
  waveStatus: WaveStatus,
  onRetryWave: () -> Unit,
  onOpenWaveTab: () -> Unit,
  onOpenWindy: () -> Unit,
  onOpenPassageWeather: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  val accentColor = when (waveStatus) {
    is WaveStatus.Success -> windColors.colorFor(waveStatus.reading.riskLevel)
    else -> MaterialTheme.colorScheme.primary
  }
  val isHighWave = (waveStatus as? WaveStatus.Success)?.reading?.riskLevel == AlertLevel.STORM

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("marine_wave_card"),
    shape = RoundedCornerShape(20.dp),
    color = if (isHighWave) windColors.stormContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      width = if (isHighWave) 1.5.dp else 1.dp,
      color = if (isHighWave) windColors.storm.copy(alpha = 0.65f) else windColors.cardBorder
    )
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(36.dp)
              .background(accentColor.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Waves,
              contentDescription = "Tersane önü dalga boyu",
              tint = accentColor,
              modifier = Modifier.size(20.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Tersane Önü Dalga Boyu",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "İzmit Körfezi • Canlı Deniz Raporu",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        IconButton(
          onClick = onRetryWave,
          modifier = Modifier.testTag("marine_wave_refresh_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Dalga verisini yenile",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      when (waveStatus) {
        is WaveStatus.Loading -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.primary
            )
            Text(
              text = "İzmit Körfezi dalga yüksekliği alınıyor…",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        is WaveStatus.Unavailable -> {
          Text(
            text = waveStatus.reason,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        is WaveStatus.Success -> {
          val w = waveStatus.reading
          val seaState = WaveRiskUtils.seaStateTurkish(w.waveHeightMeters)
          val peak = w.peakWave24h

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column {
              Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Text(
                  text = WaveRiskUtils.formatMeters(w.waveHeightMeters),
                  style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                  color = accentColor
                )
                Text(
                  text = "(${WaveRiskUtils.formatCm(w.waveHeightMeters)})",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(bottom = 3.dp)
                )
              }
              Text(
                text = "Douglas ${seaState.first} • ${seaState.second}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
            }

            Column(horizontalAlignment = Alignment.End) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.Navigation,
                  contentDescription = "Dalga yönü",
                  tint = accentColor,
                  modifier = Modifier
                    .size(14.dp)
                    .rotate(WindRoseUtils.flowTowardDegrees(w.waveDirectionDegrees))
                )
                Text(
                  text = "${WindRoseUtils.turkishWindName(w.waveDirectionDegrees)} (${WindRoseUtils.formatDegrees(w.waveDirectionDegrees)})",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
              Text(
                text = "Periyot ${WaveRiskUtils.formatPeriod(w.wavePeriodSeconds)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Text(
                text = "Rüzgar ${WaveRiskUtils.formatCm(w.windWaveHeightMeters)} • Ölü ${WaveRiskUtils.formatCm(w.swellWaveHeightMeters)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          if (peak != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              onClick = onOpenWaveTab,
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(
                  text = "24s Zirve: ${WaveRiskUtils.formatMeters(peak.waveHeightMeters)} (${peak.hourLabel})",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = windColors.colorFor(WaveRiskUtils.alertLevelForWave(peak.waveHeightMeters))
                )
                Text(
                  text = "Dalga Grafiği ›",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Quick source buttons for live Windy & PassageWeather reports
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        SourceQuickChip(
          label = "Windy Canlı",
          onClick = onOpenWindy,
          modifier = Modifier
            .weight(1f)
            .testTag("dashboard_open_windy_button")
        )
        SourceQuickChip(
          label = "PassageWeather",
          onClick = onOpenPassageWeather,
          modifier = Modifier
            .weight(1f)
            .testTag("dashboard_open_passageweather_button")
        )
      }
    }
  }
}

@Composable
private fun SourceQuickChip(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    modifier = modifier
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.OpenInNew,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(14.dp)
      )
      Spacer(modifier = Modifier.size(5.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
