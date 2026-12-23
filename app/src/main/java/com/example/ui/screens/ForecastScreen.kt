package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertLevel
import com.example.data.model.HourlyWindPoint
import com.example.data.model.WindRoseUtils
import com.example.ui.WindUiState
import com.example.ui.components.WindTrendChart
import com.example.ui.theme.LocalWindColors

enum class ForecastSubTab(val label: String, val testTag: String) {
  WIND("Rüzgar & Hamle", "forecast_tab_wind"),
  COATING("Boya & Raspa", "forecast_tab_coating"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForecastScreen(
  uiState: WindUiState,
  initialSubTab: ForecastSubTab = ForecastSubTab.WIND,
  onSubTabChanged: (ForecastSubTab) -> Unit = {},
  onSelectStation: (String) -> Unit,
  onSteelOffsetChanged: (Double) -> Unit = {},
  onBrandChanged: (String) -> Unit = {},
  onProfileChanged: (String) -> Unit = {},
  onMethodChanged: (String) -> Unit = {},
  onClassChanged: (String) -> Unit = {},
  onRefresh: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  val threshold = uiState.preferences.stormThresholdKnots.toDouble()
  val includeGusts = uiState.preferences.includeGustsInAlert
  val selected = uiState.selectedReading

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    if (selected == null) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = "Tahmin verisi henüz yüklenmedi.",
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      return@Column
    }

    // Pinned header with sub-tab switcher (Rüzgar & Hamle / Boya & Raspa)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 2.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 680.dp)
          .align(Alignment.CenterHorizontally)
          .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (initialSubTab == ForecastSubTab.COATING) "Boya & Raspa Planı" else "24 Saatlik Rüzgar & Hamle",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = if (initialSubTab == ForecastSubTab.COATING) {
                "${selected.station.name} • ISO 8502-4 Uygunluk"
              } else {
                "${selected.station.name} • Eşik: >${threshold.toInt()} ktn"
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("forecast_refresh_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Tahmini yenile",
              tint = MaterialTheme.colorScheme.onSurface
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          ForecastSubTab.entries.forEach { tab ->
            val active = initialSubTab == tab
            Surface(
              onClick = { onSubTabChanged(tab) },
              shape = RoundedCornerShape(12.dp),
              color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(
                1.dp,
                if (active) MaterialTheme.colorScheme.primary else windColors.cardBorder
              ),
              modifier = Modifier
                .weight(1f)
                .testTag(tab.testTag)
            ) {
              Box(
                modifier = Modifier.padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = tab.label,
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1
                )
              }
            }
          }
        }

        // Station selector pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(uiState.readings, key = { it.station.id }) { reading ->
            val isSel = reading.station.id == selected.station.id
            val lvl = reading.alertLevel(threshold, includeGusts)
            Surface(
              onClick = { onSelectStation(reading.station.id) },
              shape = RoundedCornerShape(12.dp),
              color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
              border = BorderStroke(
                width = if (isSel) 1.5.dp else 1.dp,
                color = if (isSel) windColors.colorFor(lvl) else windColors.cardBorder
              ),
              modifier = Modifier.testTag("forecast_station_${reading.station.id}")
            ) {
              Text(
                text = reading.station.shortLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
              )
            }
          }
        }
      }
    }

    if (initialSubTab == ForecastSubTab.COATING) {
      val analysis = uiState.selectedCoatingAnalysis
      if (analysis != null) {
        PullToRefreshBox(
          isRefreshing = uiState.isRefreshing,
          onRefresh = onRefresh,
          modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
          CoatingContent(
            analysis = analysis,
            steelTempOffsetC = uiState.preferences.steelTempOffsetC,
            onSteelOffsetChanged = onSteelOffsetChanged,
            onBrandChanged = onBrandChanged,
            onProfileChanged = onProfileChanged,
            onMethodChanged = onMethodChanged,
            onClassChanged = onClassChanged,
            modifier = Modifier.align(Alignment.TopCenter)
          )
        }
      }
      return@Column
    }

    val stormHours = selected.hourlyForecast.filter {
      val eff = if (includeGusts) maxOf(it.speedKnots, it.gustKnots) else it.speedKnots
      eff > threshold
    }

    PullToRefreshBox(
      isRefreshing = uiState.isRefreshing,
      onRefresh = onRefresh,
      modifier = Modifier.weight(1f).fillMaxWidth()
    ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .align(Alignment.TopCenter),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {


      // Interactive Trend Chart Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, windColors.cardBorder)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              ChartLegendBadge(color = windColors.calm, label = "Rüzgar (ktn)")
              ChartLegendBadge(color = windColors.caution, label = "Hamle (ktn)")
              ChartLegendBadge(color = windColors.storm, label = "${threshold.toInt()} ktn Eşik")
            }
            Spacer(modifier = Modifier.height(10.dp))
            WindTrendChart(
              points = selected.hourlyForecast,
              thresholdKnots = threshold
            )
          }
        }
      }

      // Storm hours summary banner
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = if (stormHours.isNotEmpty()) windColors.stormContainer else windColors.calmContainer,
          border = BorderStroke(
            1.dp,
            (if (stormHours.isNotEmpty()) windColors.storm else windColors.calm).copy(alpha = 0.55f)
          )
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = if (stormHours.isNotEmpty()) Icons.Rounded.WarningAmber else Icons.Rounded.Navigation,
              contentDescription = null,
              tint = if (stormHours.isNotEmpty()) windColors.storm else windColors.calm
            )
            Text(
              text = if (stormHours.isNotEmpty()) {
                "Önümüzdeki 24 saatte ${stormHours.size} saat boyunca fırtına eşiği (>${threshold.toInt()} ktn) aşılıyor."
              } else {
                "Önümüzdeki 24 saatte ${threshold.toInt()} ktn üstü fırtına beklenmiyor."
              },
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }
      }

      // Hourly Forecast Table Rows
      items(selected.hourlyForecast, key = { it.isoTime }) { pt ->
        HourlyRowCard(
          point = pt,
          thresholdKnots = threshold,
          includeGusts = includeGusts
        )
      }
    }
    }
  }
}

@Composable
private fun ChartLegendBadge(color: androidx.compose.ui.graphics.Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    Box(
      modifier = Modifier
        .size(9.dp)
        .background(color, CircleShape)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

@Composable
private fun HourlyRowCard(
  point: HourlyWindPoint,
  thresholdKnots: Double,
  includeGusts: Boolean,
) {
  val windColors = LocalWindColors.current
  val effective = if (includeGusts) maxOf(point.speedKnots, point.gustKnots) else point.speedKnots
  val level = when {
    effective > thresholdKnots -> AlertLevel.STORM
    effective >= 10.0 -> AlertLevel.CAUTION
    else -> AlertLevel.CALM
  }
  val statusColor = windColors.colorFor(level)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = if (level == AlertLevel.STORM) windColors.stormContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      1.dp,
      if (level == AlertLevel.STORM) windColors.storm.copy(alpha = 0.5f) else windColors.cardBorder
    )
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Column(modifier = Modifier.widthIn(min = 52.dp)) {
        Text(
          text = point.hourLabel,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = point.dayLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Icon(
        imageVector = Icons.Rounded.Navigation,
        contentDescription = "Rüzgar yönü",
        tint = statusColor,
        modifier = Modifier
          .size(20.dp)
          .rotate(WindRoseUtils.flowTowardDegrees(point.directionDegrees))
      )

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${WindRoseUtils.turkishWindName(point.directionDegrees)} (${WindRoseUtils.formatDegrees(point.directionDegrees)})",
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = "Hamle ${WindRoseUtils.formatKnots(point.gustKnots)} ktn",
          style = MaterialTheme.typography.labelSmall,
          color = if (point.gustKnots > thresholdKnots) windColors.storm else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = "${WindRoseUtils.formatKnots(point.speedKnots)} ktn",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = statusColor
        )
        if (level == AlertLevel.STORM) {
          Text(
            text = "FIRTINA",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = windColors.storm
          )
        }
      }
    }
  }
}
