package com.example.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MgmComparisonUtils
import com.example.data.model.MgmStatus
import com.example.data.model.WindReading
import com.example.data.model.WindRoseUtils
import com.example.data.remote.MgmApi
import com.example.ui.theme.LocalWindColors
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun MgmComparisonCard(
  openMeteoReading: WindReading,
  mgmStatus: MgmStatus,
  thresholdKnots: Double,
  onRetryMgm: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val windColors = LocalWindColors.current

  fun openOfficialMgmPage() {
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(MgmApi.OFFICIAL_ALTINOVA_URL))
      context.startActivity(intent)
    }
  }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("mgm_comparison_card"),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, windColors.cardBorder)
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      // Header row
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
              .size(34.dp)
              .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.CompareArrows,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(19.dp)
            )
          }
          Column {
            Text(
              text = "Open-Meteo vs. MGM",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = when (mgmStatus) {
                is MgmStatus.Success -> "${mgmStatus.reading.stationLabel} • Ölçüm ${mgmStatus.reading.updatedClockTr}"
                is MgmStatus.Loading -> "Meteoroloji Genel Müdürlüğü sorgulanıyor…"
                is MgmStatus.Unavailable -> "Meteoroloji Genel Müdürlüğü (MGM)"
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        IconButton(
          onClick = onRetryMgm,
          modifier = Modifier.testTag("mgm_refresh_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "MGM verisini yenile",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      when (mgmStatus) {
        is MgmStatus.Loading -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
              color = windColors.calm
            )
            Spacer(modifier = Modifier.size(10.dp))
            Text(
              text = "Resmî MGM istasyon verisi bekleniyor…",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        is MgmStatus.Unavailable -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = windColors.cautionContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, windColors.caution.copy(alpha = 0.45f))
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(
                text = "MGM anlık servisine bu ağdan doğrudan ulaşılamadı.",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "Resmî Altınova tahmin ve MeteoUyarı sayfasını doğrudan açarak karşılaştırabilirsiniz.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        is MgmStatus.Success -> {
          val mgm = mgmStatus.reading
          val omStorm = openMeteoReading.speedKnots > thresholdKnots
          val mgmStorm = mgm.isStorm(thresholdKnots)

          // Consensus badge
          val (badgeColor, badgeBg, badgeIcon, badgeText) = when {
            omStorm && mgmStorm -> Quadruple(
              windColors.storm,
              windColors.stormContainer,
              Icons.Rounded.WarningAmber,
              "İKİ KAYNAK DA FIRTINA (>${thresholdKnots.toInt()} ktn)"
            )
            omStorm || mgmStorm -> Quadruple(
              windColors.caution,
              windColors.cautionContainer,
              Icons.Rounded.WarningAmber,
              if (omStorm) "FARK: Open-Meteo >${thresholdKnots.toInt()} ktn (Tedbir)" else "FARK: MGM >${thresholdKnots.toInt()} ktn (Tedbir)"
            )
            else -> Quadruple(
              windColors.calm,
              windColors.calmContainer,
              Icons.Rounded.CheckCircle,
              "İKİ KAYNAK UYUMLU (NORMAL)"
            )
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = badgeBg,
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = badgeColor
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Table header
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "ÖLÇÜM",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1.05f)
            )
            Text(
              text = "OPEN-METEO",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.weight(1f)
            )
            Text(
              text = "MGM RESMÎ",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = windColors.calm,
              modifier = Modifier.weight(1f)
            )
            Text(
              text = "FARK",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(0.75f)
            )
          }

          Spacer(modifier = Modifier.height(6.dp))
          HorizontalDivider(color = windColors.cardBorder.copy(alpha = 0.7f))

          // Wind speed row
          val speedDiff = mgm.speedKnots?.let { abs(it - openMeteoReading.speedKnots) }
          ComparisonRow(
            label = "Rüzgar Hızı",
            omValue = "${WindRoseUtils.formatKnots(openMeteoReading.speedKnots)} ktn",
            mgmValue = mgm.speedKnots?.let { "${WindRoseUtils.formatKnots(it)} ktn" } ?: "—",
            diffValue = speedDiff?.let { "±${WindRoseUtils.formatKnots(it)}" } ?: "—",
            highlightDiff = (speedDiff ?: 0.0) >= 4.0
          )

          HorizontalDivider(color = windColors.cardBorder.copy(alpha = 0.4f))

          // Wind direction row with arrows
          val dirDiff = mgm.directionDegrees?.let {
            MgmComparisonUtils.angularDiffDegrees(it, openMeteoReading.directionDegrees)
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Rüzgar Yönü",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1.05f)
            )
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Navigation,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                  .size(13.dp)
                  .rotate(WindRoseUtils.flowTowardDegrees(openMeteoReading.directionDegrees))
              )
              Text(
                text = WindRoseUtils.turkishCardinal(openMeteoReading.directionDegrees) +
                  " ${openMeteoReading.directionDegrees.roundToInt()}°",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              if (mgm.directionDegrees != null) {
                Icon(
                  imageVector = Icons.Rounded.Navigation,
                  contentDescription = null,
                  tint = windColors.calm,
                  modifier = Modifier
                    .size(13.dp)
                    .rotate(WindRoseUtils.flowTowardDegrees(mgm.directionDegrees))
                )
                Text(
                  text = WindRoseUtils.turkishCardinal(mgm.directionDegrees) +
                    " ${mgm.directionDegrees.roundToInt()}°",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurface
                )
              } else {
                Text(
                  text = "—",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            Text(
              text = dirDiff?.let { "${it.roundToInt()}°" } ?: "—",
              style = MaterialTheme.typography.labelMedium,
              color = if ((dirDiff ?: 0.0) >= 45.0) windColors.caution else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(0.75f)
            )
          }

          HorizontalDivider(color = windColors.cardBorder.copy(alpha = 0.4f))

          // Temperature row
          val tempDiff = mgm.temperatureC?.let { abs(it - openMeteoReading.temperatureC) }
          ComparisonRow(
            label = "Sıcaklık",
            omValue = "${WindRoseUtils.formatKnots(openMeteoReading.temperatureC)}°C",
            mgmValue = mgm.temperatureC?.let { "${WindRoseUtils.formatKnots(it)}°C" } ?: "—",
            diffValue = tempDiff?.let { "±${WindRoseUtils.formatKnots(it)}°" } ?: "—",
            highlightDiff = false
          )

          HorizontalDivider(color = windColors.cardBorder.copy(alpha = 0.4f))

          // Pressure row
          val presDiff = mgm.pressureHpa?.let { abs(it - openMeteoReading.pressureHpa) }
          ComparisonRow(
            label = "Basınç",
            omValue = "${openMeteoReading.pressureHpa.roundToInt()} hPa",
            mgmValue = mgm.pressureHpa?.let { "${it.roundToInt()} hPa" } ?: "—",
            diffValue = presDiff?.let { "±${it.roundToInt()}" } ?: "—",
            highlightDiff = false
          )

          if (mgm.isFallbackProvinceCenter) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "* Altınova ilçesi için en yakın aktif Yalova merkez MGM istasyonu gösteriliyor.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
      ) {
        TextButton(
          onClick = { openOfficialMgmPage() },
          modifier = Modifier.testTag("open_mgm_web_button")
        ) {
          Text(
            text = "mgm.gov.tr Resmî Sayfa",
            style = MaterialTheme.typography.labelLarge
          )
          Spacer(modifier = Modifier.size(4.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "MGM web sitesini aç",
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun ComparisonRow(
  label: String,
  omValue: String,
  mgmValue: String,
  diffValue: String,
  highlightDiff: Boolean,
) {
  val windColors = LocalWindColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1.05f)
    )
    Text(
      text = omValue,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f)
    )
    Text(
      text = mgmValue,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = windColors.calm,
      modifier = Modifier.weight(1f)
    )
    Text(
      text = diffValue,
      style = MaterialTheme.typography.labelMedium,
      color = if (highlightDiff) windColors.caution else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.75f)
    )
  }
}

private data class Quadruple<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)
