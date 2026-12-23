package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertLevel
import com.example.data.model.WindReading
import com.example.data.model.WindRoseUtils
import com.example.sensors.rememberDeviceCompass
import com.example.sensors.rememberDeviceEnvSensors
import com.example.ui.WindUiState
import com.example.ui.components.CoatingSummaryCard
import com.example.ui.components.DeviceSensorsCard
import com.example.ui.components.MarineWaveCard
import com.example.ui.components.MgmComparisonCard
import com.example.ui.components.StormAlertBanner
import com.example.ui.components.WindCompassGauge
import com.example.ui.theme.LocalWindColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
  uiState: WindUiState,
  onSelectStation: (String) -> Unit,
  onRefresh: () -> Unit,
  onRetryMgm: () -> Unit,
  onRetryWave: () -> Unit = {},
  onToggleAutoRefresh: (Boolean) -> Unit,
  onOpenMap: () -> Unit,
  onOpenForecast: () -> Unit,
  onOpenMarineWaves: () -> Unit = {},
  onOpenWindy: () -> Unit = {},
  onOpenPassageWeather: () -> Unit = {},
  onOpenCoating: () -> Unit = {},
  onUpdateAriLocation: (Double, Double) -> Unit = { _, _ -> },
  onResetAriLocation: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  val threshold = uiState.preferences.stormThresholdKnots.toDouble()
  val includeGusts = uiState.preferences.includeGustsInAlert
  var isCompassSyncEnabled by rememberSaveable { mutableStateOf(true) }
  val deviceCompass = rememberDeviceCompass(enabled = isCompassSyncEnabled)
  val deviceEnvSensors = rememberDeviceEnvSensors(enabled = true)

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background,
          )
        )
      )
  ) {
    when {
      uiState.isLoading && uiState.readings.isEmpty() -> {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          CircularProgressIndicator(color = windColors.calm)
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = "Yalova Tersaneler Bölgesi",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Canlı rüzgar verisi alınıyor…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      uiState.readings.isEmpty() && uiState.errorMessage != null -> {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.CloudOff,
            contentDescription = null,
            tint = windColors.caution,
            modifier = Modifier.size(56.dp)
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = "Canlı veri alınamadı",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = uiState.errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(modifier = Modifier.height(20.dp))
          Button(
            onClick = onRefresh,
            modifier = Modifier.testTag("retry_button")
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("  Tekrar Dene")
          }
        }
      }

      else -> {
        val selected = uiState.selectedReading ?: return@Box
        val level = selected.alertLevel(threshold, includeGusts)
        val beaufort = WindRoseUtils.beaufortTurkish(selected.speedKnots)
        val peak24h = selected.hourlyForecast.maxByOrNull { it.speedKnots }

        PullToRefreshBox(
          isRefreshing = uiState.isRefreshing,
          onRefresh = onRefresh,
          modifier = Modifier.fillMaxSize()
        ) {
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = 680.dp)
              .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
          // Header
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Altınova Rüzgar",
                  style = MaterialTheme.typography.headlineMedium,
                  color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                  text = "Yalova Tersaneler • ${uiState.lastSyncClock?.let { "${uiState.lastRefreshModeLabel} $it" } ?: "Canlı"}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadgeChip(
                  hasStorm = uiState.hasActiveStorm,
                  level = level,
                  thresholdKnots = threshold
                )
                IconButton(
                  onClick = onRefresh,
                  modifier = Modifier.testTag("dashboard_refresh_button")
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Yenile",
                    tint = MaterialTheme.colorScheme.onBackground
                  )
                }
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              val autoOn = uiState.preferences.autoRefreshEnabled
              val countdownText = uiState.secondsUntilNextRefresh?.let { sec ->
                val m = sec / 60
                val s = sec % 60
                String.format(java.util.Locale.US, "%02d:%02d", m, s)
              }
              Surface(
                onClick = { onToggleAutoRefresh(!autoOn) },
                shape = RoundedCornerShape(50),
                color = if (autoOn) windColors.calmContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                  1.dp,
                  if (autoOn) windColors.calm.copy(alpha = 0.5f) else windColors.cardBorder
                ),
                modifier = Modifier.testTag("toggle_auto_sync_chip")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(7.dp)
                      .background(if (autoOn) windColors.calm else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                  )
                  Text(
                    text = if (autoOn) {
                      "Otomatik Güncelleme${countdownText?.let { " • $it" } ?: ""}"
                    } else {
                      "Elle Mod (Otomatiği Aç)"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (autoOn) windColors.calm else MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              Text(
                text = "Open-Meteo + MGM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            if (uiState.isRefreshing) {
              Spacer(modifier = Modifier.height(6.dp))
              LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                color = windColors.calm
              )
            }
          }

          // Storm Alert Banner (active storm OR early 1+ hour advance alarm)
          item {
            StormAlertBanner(
              peakStormReading = uiState.peakStormReading,
              stormStationCount = uiState.stormReadings.size,
              thresholdKnots = threshold,
              upcomingStorm = uiState.upcomingStorm,
              onOpenMap = onOpenMap
            )
          }

          // Station selector strip
          item {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              items(uiState.readings, key = { it.station.id }) { reading ->
                StationChipItem(
                  reading = reading,
                  isSelected = reading.station.id == selected.station.id,
                  thresholdKnots = threshold,
                  includeGusts = includeGusts,
                  onClick = { onSelectStation(reading.station.id) }
                )
              }
            }
          }

          // Hero Compass Card
          item {
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_compass_card"),
              shape = RoundedCornerShape(24.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(
                width = if (level == AlertLevel.STORM) 1.5.dp else 1.dp,
                color = if (level == AlertLevel.STORM) windColors.storm.copy(alpha = 0.7f) else windColors.cardBorder
              )
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = selected.station.name,
                      style = MaterialTheme.typography.titleLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = "${selected.station.subtitle} • ${WindRoseUtils.wmoWeatherTurkish(selected.weatherCode)}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  Surface(
                    onClick = onOpenMap,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("hero_open_map_button")
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = "Haritada gör",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                      )
                      Text(
                        text = "Harita",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                      )
                    }
                  }
                }

                Spacer(modifier = Modifier.height(10.dp))

                WindCompassGauge(
                  speedKnots = selected.speedKnots,
                  gustKnots = selected.gustKnots,
                  directionDegrees = selected.directionDegrees,
                  thresholdKnots = threshold,
                  alertLevel = level,
                  deviceAzimuthDegrees = deviceCompass.azimuthDegrees,
                  isLiveCompassEnabled = isCompassSyncEnabled,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                  text = "${WindRoseUtils.formatKnots(WindRoseUtils.knotsToKmh(selected.speedKnots))} km/s  •  " +
                    "${WindRoseUtils.formatKnots(WindRoseUtils.knotsToMs(selected.speedKnots))} m/s",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                val syncActive = isCompassSyncEnabled && deviceCompass.isAvailable
                val chipColor = when {
                  !deviceCompass.isAvailable -> MaterialTheme.colorScheme.onSurfaceVariant
                  syncActive -> MaterialTheme.colorScheme.primary
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val chipBg = when {
                  !deviceCompass.isAvailable -> MaterialTheme.colorScheme.surfaceVariant
                  syncActive -> MaterialTheme.colorScheme.primaryContainer
                  else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val az = deviceCompass.azimuthDegrees
                val chipLabel = when {
                  !deviceCompass.isAvailable -> "Pusula Sensörü Yok • Sabit Kuzey"
                  isCompassSyncEnabled && az != null -> {
                    "Telefonla Senkron • ${WindRoseUtils.formatDegrees(az.toDouble())} ${WindRoseUtils.turkishCardinal(az.toDouble())}"
                  }
                  isCompassSyncEnabled -> "Telefon Pusulasına Bağlanıyor…"
                  else -> "Sabit Kuzey (Telefonla Eşle)"
                }

                Surface(
                  onClick = {
                    if (deviceCompass.isAvailable) {
                      isCompassSyncEnabled = !isCompassSyncEnabled
                    }
                  },
                  enabled = deviceCompass.isAvailable,
                  shape = RoundedCornerShape(50),
                  color = chipBg,
                  border = BorderStroke(
                    1.dp,
                    if (syncActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else windColors.cardBorder
                  ),
                  modifier = Modifier.testTag("compass_sync_toggle_chip")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Explore,
                      contentDescription = "Canlı pusula yönü",
                      tint = chipColor,
                      modifier = Modifier
                        .size(16.dp)
                        .rotate(if (syncActive) -(deviceCompass.azimuthDegrees ?: 0f) else 0f)
                    )
                    Text(
                      text = chipLabel,
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = chipColor,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }

                if (syncActive && deviceCompass.needsCalibration) {
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = "Pusula hassasiyeti düşük • Kalibrasyon için telefonu 8 çizin",
                    style = MaterialTheme.typography.labelSmall,
                    color = windColors.caution
                  )
                } else if (syncActive && deviceCompass.sourceLabel.isNotEmpty()) {
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = "Sensör: ${deviceCompass.sourceLabel} • Gerçek Kuzey",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          }

          // MGM official live comparison card
          item {
            MgmComparisonCard(
              openMeteoReading = selected,
              mgmStatus = uiState.mgmStatus,
              thresholdKnots = threshold,
              onRetryMgm = onRetryMgm
            )
          }

          // Live shipyard front wave height + Windy & PassageWeather launchers
          item {
            MarineWaveCard(
              waveStatus = uiState.marineStatus,
              onRetryWave = onRetryWave,
              onOpenWaveTab = onOpenMarineWaves,
              onOpenWindy = onOpenWindy,
              onOpenPassageWeather = onOpenPassageWeather,
            )
          }

          // Live Ship Painting & Abrasive Blasting (Boya & Raspa) suitability card
          uiState.selectedCoatingAnalysis?.let { coating ->
            item {
              CoatingSummaryCard(
                analysis = coating,
                onOpenCoating = onOpenCoating
              )
            }
          }

          // Real Android hardware sensors (barometer, ambient temp, humidity) & GPS location
          item {
            DeviceSensorsCard(
              sensorState = deviceEnvSensors,
              apiPressureHpa = selected.pressureHpa,
              hasCustomLocation = uiState.hasCustomAriLocation,
              onUsePhoneLocation = onUpdateAriLocation,
              onResetToAri = onResetAriLocation,
            )
          }

          // 2x2 Telemetry grid
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              TelemetryTile(
                title = "HAMLE (GUST)",
                value = "${WindRoseUtils.formatKnots(selected.gustKnots)} ktn",
                subtitle = if (selected.gustKnots > threshold) "Eşik üstü risk!" else "Eşik altı",
                icon = Icons.Rounded.Air,
                accentColor = if (selected.gustKnots > threshold) windColors.storm else windColors.calm,
                modifier = Modifier.weight(1f)
              )
              TelemetryTile(
                title = "BOFOR ÖLÇEĞİ",
                value = "Bofor ${beaufort.first}",
                subtitle = beaufort.second,
                icon = Icons.Rounded.Speed,
                accentColor = windColors.colorFor(level),
                modifier = Modifier.weight(1f)
              )
            }
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              TelemetryTile(
                title = "BASINÇ",
                value = "${selected.pressureHpa.toInt()} hPa",
                subtitle = if (selected.pressureHpa < 1008) "Düşük basınç (riskli)" else "Normal deniz seviyesi",
                icon = Icons.Rounded.Compress,
                accentColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
              )
              TelemetryTile(
                title = "SICAKLIK / NEM",
                value = "${WindRoseUtils.formatKnots(selected.temperatureC)}°C",
                subtitle = "Bağıl Nem %${selected.humidityPercent}",
                icon = Icons.Rounded.Thermostat,
                accentColor = windColors.caution,
                modifier = Modifier.weight(1f)
              )
            }
          }

          // 24h peak risk summary card
          if (peak24h != null) {
            item {
              val peakStorm = peak24h.speedKnots > threshold || (includeGusts && peak24h.gustKnots > threshold)
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .clickable(onClick = onOpenForecast)
                  .testTag("peak_24h_card"),
                shape = RoundedCornerShape(18.dp),
                color = if (peakStorm) windColors.stormContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                  1.dp,
                  if (peakStorm) windColors.storm.copy(alpha = 0.6f) else windColors.cardBorder
                )
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(44.dp)
                      .background(
                        (if (peakStorm) windColors.storm else windColors.calm).copy(alpha = 0.16f),
                        CircleShape
                      ),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = if (peakStorm) Icons.Rounded.WarningAmber else Icons.Rounded.TrendingUp,
                      contentDescription = null,
                      tint = if (peakStorm) windColors.storm else windColors.calm
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "24 Saatlik Zirve Tahmini",
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                      text = "${peak24h.hourLabel} • ${WindRoseUtils.formatKnots(peak24h.speedKnots)} ktn " +
                        "(hamle ${WindRoseUtils.formatKnots(peak24h.gustKnots)} ktn) ${WindRoseUtils.turkishWindName(peak24h.directionDegrees)}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Text(
                    text = "Tahmin ›",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (peakStorm) windColors.storm else MaterialTheme.colorScheme.primary
                  )
                }
              }
            }
          }
          }
        }
      }
    }
  }
}

@Composable
private fun StatusBadgeChip(
  hasStorm: Boolean,
  level: AlertLevel,
  thresholdKnots: Double,
) {
  val windColors = LocalWindColors.current
  val effectiveLevel = if (hasStorm) AlertLevel.STORM else level
  val color = windColors.colorFor(effectiveLevel)
  val bg = windColors.containerFor(effectiveLevel)
  val label = when {
    hasStorm -> "FIRTINA >${thresholdKnots.toInt()}"
    level == AlertLevel.CAUTION -> "DİKKAT"
    else -> "NORMAL"
  }

  Surface(
    shape = RoundedCornerShape(50),
    color = bg,
    border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .background(color, CircleShape)
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = color
      )
    }
  }
}

@Composable
private fun StationChipItem(
  reading: WindReading,
  isSelected: Boolean,
  thresholdKnots: Double,
  includeGusts: Boolean,
  onClick: () -> Unit,
) {
  val windColors = LocalWindColors.current
  val level = reading.alertLevel(thresholdKnots, includeGusts)
  val statusColor = windColors.colorFor(level)

  Surface(
    modifier = Modifier
      .testTag("station_chip_${reading.station.id}"),
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color = if (isSelected) statusColor else windColors.cardBorder
    )
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .background(statusColor, CircleShape)
      )
      Text(
        text = reading.station.shortLabel,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
      )
      Text(
        text = "${WindRoseUtils.formatKnots(reading.speedKnots)} kt",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = statusColor
      )
      Icon(
        imageVector = Icons.Rounded.Navigation,
        contentDescription = "Rüzgar yönü",
        tint = statusColor,
        modifier = Modifier
          .size(14.dp)
          .rotate(WindRoseUtils.flowTowardDegrees(reading.directionDegrees))
      )
    }
  }
}

@Composable
private fun TelemetryTile(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, windColors.cardBorder)
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = title,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
