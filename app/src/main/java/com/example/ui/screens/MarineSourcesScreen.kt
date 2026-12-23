package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.data.model.HourlyWavePoint
import com.example.data.model.WaveRiskUtils
import com.example.data.model.WaveStatus
import com.example.data.model.WindRoseUtils
import com.example.ui.WindUiState
import com.example.ui.components.WindFlowMap
import com.example.ui.components.WindFlowOverlayMode
import com.example.ui.theme.LocalWindColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class MarineSubTab(val label: String, val testTag: String) {
  WAVES("Dalga", "marine_tab_waves"),
  WINDY("Rüzgar Har.", "marine_tab_windy"),
  PASSAGE_WEATHER("PassageW.", "marine_tab_passage"),
}

private enum class WindyLayer(
  val label: String,
  val overlay: String,
  val flowMode: WindFlowOverlayMode,
  val modelParam: String?,
  val modelLabel: String,
) {
  WIND_AND_WAVES("Rüzgar+Dalga", "wind", WindFlowOverlayMode.WIND_AND_WAVES, "ecmwf_ifs025", "ECMWF"),
  WIND_ECMWF("Rüzgar", "wind", WindFlowOverlayMode.WIND, "ecmwf_ifs025", "ECMWF"),
  GUST("Hamle", "gust", WindFlowOverlayMode.GUST, "ecmwf_ifs025", "ECMWF"),
  WAVES("Dalga", "waves", WindFlowOverlayMode.WAVES, "ecmwf_ifs025", "Marine"),
  RAIN("Yağmur", "rain", WindFlowOverlayMode.RAIN, "ecmwf_ifs025", "ECMWF"),
  WIND_GFS("GFS Model", "wind", WindFlowOverlayMode.WIND, "gfs_seamless", "GFS"),
}

private enum class PassageRegion(val label: String, val slug: String, val url: String) {
  EAST_MED("Doğu Akd. / Marmara", "eastmed", WaveRiskUtils.PASSAGE_WEATHER_EASTMED_URL),
  BLACK_SEA("Karadeniz", "blacksea", WaveRiskUtils.PASSAGE_WEATHER_BLACKSEA_URL),
  MED("Tüm Akdeniz", "med", WaveRiskUtils.PASSAGE_WEATHER_MED_URL),
}

private enum class PassageChartType(val label: String, val folder: String) {
  WIND("Rüzgar", "wind"),
  WAVES("Dalga", "waves"),
  PRESS("Basınç", "press"),
}

private val PASSAGE_HOUR_STEPS = listOf(0, 3, 6, 9, 12, 15, 18, 21, 24, 30, 36, 42, 48)

private val passageHttpClient: OkHttpClient by lazy {
  OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(15, TimeUnit.SECONDS)
    .build()
}

@Composable
fun MarineSourcesScreen(
  uiState: WindUiState,
  initialSubTab: MarineSubTab,
  onSubTabChanged: (MarineSubTab) -> Unit,
  onRefreshWave: () -> Unit,
  onRefreshWindGrid: () -> Unit = {},
  onSelectWindFlowModel: (String?) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val windColors = LocalWindColors.current
  var selectedWindyLayer by rememberSaveable { mutableStateOf(WindyLayer.WIND_AND_WAVES) }
  var webReloadKey by remember { mutableIntStateOf(0) }
  var selectedPassageRegion by rememberSaveable { mutableStateOf(PassageRegion.EAST_MED) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    // Compact header + segmented source tabs — pinned strictly ABOVE the map with zIndex(10f)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(0.dp, MaterialTheme.colorScheme.surface),
      tonalElevation = 4.dp,
      shadowElevation = 4.dp,
      modifier = Modifier
        .fillMaxWidth()
        .zIndex(10f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Deniz & Dalga Raporları",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "Arı Tersanesi Önü • Dalga, Windy & PassageWeather",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          val externalUrl = when (initialSubTab) {
            MarineSubTab.WAVES -> WaveRiskUtils.buildWindyWebUrl(uiState.effectiveAriLat, uiState.effectiveAriLon, "waves")
            MarineSubTab.WINDY -> WaveRiskUtils.buildWindyWebUrl(uiState.effectiveAriLat, uiState.effectiveAriLon, selectedWindyLayer.overlay)
            MarineSubTab.PASSAGE_WEATHER -> selectedPassageRegion.url
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = {
                when (initialSubTab) {
                  MarineSubTab.WAVES -> onRefreshWave()
                  MarineSubTab.WINDY -> {
                    onRefreshWindGrid()
                    onRefreshWave()
                  }
                  MarineSubTab.PASSAGE_WEATHER -> webReloadKey++
                }
              },
              modifier = Modifier.testTag("marine_screen_refresh_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Yenile",
                tint = MaterialTheme.colorScheme.onSurface
              )
            }
            IconButton(
              onClick = {
                runCatching {
                  context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)))
                }
              },
              modifier = Modifier.testTag("marine_open_external_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Tarayıcıda aç",
                tint = MaterialTheme.colorScheme.primary
              )
            }
          }
        }

        // Source tab switcher
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          MarineSubTab.entries.forEach { tab ->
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
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1
                )
              }
            }
          }
        }

        // Layer / region sub-pills only when Windy or PassageWeather is active
        when (initialSubTab) {
          MarineSubTab.WINDY -> {
            // Fixed 2x3 non-scrolling grid so Hamle, Dalga, Yağmur, GFS stay permanently visible on screen!
            val rows = WindyLayer.entries.chunked(3)
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              rows.forEach { rowItems ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  rowItems.forEach { layer ->
                    val active = selectedWindyLayer == layer
                    val accent = when (layer) {
                      WindyLayer.RAIN -> MaterialTheme.colorScheme.secondary
                      WindyLayer.GUST -> windColors.caution
                      WindyLayer.WAVES -> MaterialTheme.colorScheme.primary
                      else -> windColors.calm
                    }
                    val activeBg = when (layer) {
                      WindyLayer.RAIN -> MaterialTheme.colorScheme.secondaryContainer
                      WindyLayer.GUST -> windColors.cautionContainer
                      WindyLayer.WAVES -> MaterialTheme.colorScheme.primaryContainer
                      else -> windColors.calmContainer
                    }
                    Surface(
                      onClick = {
                        selectedWindyLayer = layer
                        if (layer.flowMode != WindFlowOverlayMode.WAVES) {
                          onSelectWindFlowModel(layer.modelParam)
                        }
                      },
                      shape = RoundedCornerShape(10.dp),
                      color = if (active) activeBg else MaterialTheme.colorScheme.background,
                      border = BorderStroke(
                        width = if (active) 1.5.dp else 1.dp,
                        color = if (active) accent else windColors.cardBorder
                      ),
                      modifier = Modifier
                        .weight(1f)
                        .testTag("windy_layer_${layer.name.lowercase()}")
                    ) {
                      Box(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                      ) {
                        Text(
                          text = layer.label,
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          MarineSubTab.PASSAGE_WEATHER -> {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(PassageRegion.entries) { region ->
                val active = selectedPassageRegion == region
                Surface(
                  onClick = { selectedPassageRegion = region },
                  shape = RoundedCornerShape(50),
                  color = if (active) windColors.calmContainer else MaterialTheme.colorScheme.background,
                  border = BorderStroke(1.dp, if (active) windColors.calm else windColors.cardBorder),
                  modifier = Modifier.testTag("passage_region_${region.name.lowercase()}")
                ) {
                  Text(
                    text = region.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (active) windColors.calm else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                  )
                }
              }
            }
          }

          MarineSubTab.WAVES -> Unit
        }
      }
    }

    // Active body view
    when (initialSubTab) {
      MarineSubTab.WAVES -> {
        WaveReportContent(
          waveStatus = uiState.marineStatus,
          onOpenWindyWaves = {
            selectedWindyLayer = WindyLayer.WAVES
            onSubTabChanged(MarineSubTab.WINDY)
          },
          onOpenPassageWeather = {
            onSubTabChanged(MarineSubTab.PASSAGE_WEATHER)
          },
          modifier = Modifier.weight(1f)
        )
      }

      MarineSubTab.WINDY -> {
        val externalWindyUrl = remember(uiState.effectiveAriLat, uiState.effectiveAriLon, selectedWindyLayer) {
          WaveRiskUtils.buildWindyWebUrl(
            lat = uiState.effectiveAriLat,
            lon = uiState.effectiveAriLon,
            overlay = selectedWindyLayer.overlay,
          )
        }
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clipToBounds()
            .zIndex(0f)
        ) {
          WindFlowMap(
            gridFrames = uiState.windGridFrames,
            fallbackGridPoints = uiState.windGridPoints,
            stationReadings = uiState.readings,
            marineStatus = uiState.marineStatus,
            ariLat = uiState.effectiveAriLat,
            ariLon = uiState.effectiveAriLon,
            overlayMode = selectedWindyLayer.flowMode,
            modelLabel = selectedWindyLayer.modelLabel,
            onOpenExternalWindy = {
              runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(externalWindyUrl)))
              }
            },
            modifier = Modifier.fillMaxSize()
          )
        }
      }

      MarineSubTab.PASSAGE_WEATHER -> {
        NativePassageWeatherViewer(
          region = selectedPassageRegion,
          reloadKey = webReloadKey,
          onOpenExternal = {
            runCatching {
              context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(selectedPassageRegion.url)))
            }
          },
          onRetry = { webReloadKey++ },
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("passageweather_native_viewer")
        )
      }
    }
  }
}

@Composable
private fun WaveReportContent(
  waveStatus: WaveStatus,
  onOpenWindyWaves: () -> Unit,
  onOpenPassageWeather: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .widthIn(max = 680.dp),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    when (waveStatus) {
      is WaveStatus.Loading -> {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 48.dp),
            contentAlignment = Alignment.Center
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              CircularProgressIndicator(color = windColors.calm)
              Spacer(modifier = Modifier.height(12.dp))
              Text(
                text = "İzmit Körfezi dalga verileri alınıyor…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      is WaveStatus.Unavailable -> {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, windColors.cardBorder)
          ) {
            Column(modifier = Modifier.padding(18.dp)) {
              Text(
                text = "Dalga verisi alınamadı",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = waveStatus.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      is WaveStatus.Success -> {
        val w = waveStatus.reading
        val seaState = WaveRiskUtils.seaStateTurkish(w.waveHeightMeters)
        val accent = windColors.colorFor(w.riskLevel)

        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
          ) {
            Column(modifier = Modifier.padding(18.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(44.dp)
                      .background(accent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Waves,
                      contentDescription = null,
                      tint = accent
                    )
                  }
                  Column {
                    Text(
                      text = "Anlık Belirgin Dalga",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                      text = "${WaveRiskUtils.formatMeters(w.waveHeightMeters)}  (${WaveRiskUtils.formatCm(w.waveHeightMeters)})",
                      style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                      color = accent
                    )
                  }
                }
                Surface(
                  shape = RoundedCornerShape(50),
                  color = windColors.containerFor(w.riskLevel)
                ) {
                  Text(
                    text = seaState.second,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                  )
                }
              }

              Spacer(modifier = Modifier.height(14.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                WaveMetricPill(
                  title = "Yön",
                  value = "${WindRoseUtils.turkishCardinal(w.waveDirectionDegrees)} ${WindRoseUtils.formatDegrees(w.waveDirectionDegrees)}",
                  modifier = Modifier.weight(1f)
                )
                WaveMetricPill(
                  title = "Periyot",
                  value = WaveRiskUtils.formatPeriod(w.wavePeriodSeconds),
                  modifier = Modifier.weight(1f)
                )
                WaveMetricPill(
                  title = "Rüzgar / Ölü",
                  value = "${WaveRiskUtils.formatCm(w.windWaveHeightMeters)}/${WaveRiskUtils.formatCm(w.swellWaveHeightMeters)}",
                  modifier = Modifier.weight(1.2f)
                )
              }

              Spacer(modifier = Modifier.height(8.dp))

              Text(
                text = "En yakın deniz ölçüm hücresi: ${String.format(java.util.Locale.US, "%.3f° K, %.3f° D", w.gridLat, w.gridLon)} • Open-Meteo Marine",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        // Quick jump buttons to Windy Dalga & PassageWeather charts
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Surface(
              onClick = onOpenWindyWaves,
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
              modifier = Modifier.weight(1f)
            ) {
              Text(
                text = "Windy Dalga Haritası",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Surface(
              onClick = onOpenPassageWeather,
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, windColors.cardBorder),
              modifier = Modifier.weight(1f)
            ) {
              Text(
                text = "PassageWeather",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }

        // 24-hour wave height bar chart
        if (w.hourlyWaves.isNotEmpty()) {
          val maxH = maxOf(0.5, w.hourlyWaves.maxOf { it.waveHeightMeters })
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, windColors.cardBorder)
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Text(
                  text = "24 Saatlik Dalga Boyu Grafiği",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  items(w.hourlyWaves, key = { it.isoTime }) { pt ->
                    val ratio = (pt.waveHeightMeters / maxH).toFloat().coerceIn(0.08f, 1f)
                    val barColor = windColors.colorFor(WaveRiskUtils.alertLevelForWave(pt.waveHeightMeters))
                    Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                      Text(
                        text = String.format(java.util.Locale.US, "%.2f", pt.waveHeightMeters),
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor
                      )
                      Spacer(modifier = Modifier.height(4.dp))
                      Box(
                        modifier = Modifier
                          .size(width = 18.dp, height = 76.dp)
                          .clip(RoundedCornerShape(6.dp))
                          .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.BottomCenter
                      ) {
                        Box(
                          modifier = Modifier
                            .fillMaxWidth()
                            .height((76f * ratio).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(barColor)
                        )
                      }
                      Spacer(modifier = Modifier.height(4.dp))
                      Text(
                        text = pt.hourLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  }
                }
              }
            }
          }

          items(w.hourlyWaves, key = { "row_${it.isoTime}" }) { pt ->
            HourlyWaveRow(point = pt)
          }
        }
      }
    }
  }
}

@Composable
private fun WaveMetricPill(
  title: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, windColors.cardBorder)
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun HourlyWaveRow(point: HourlyWavePoint) {
  val windColors = LocalWindColors.current
  val level = WaveRiskUtils.alertLevelForWave(point.waveHeightMeters)
  val color = windColors.colorFor(level)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, windColors.cardBorder)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Column(modifier = Modifier.widthIn(min = 50.dp)) {
        Text(
          text = point.hourLabel,
          style = MaterialTheme.typography.titleSmall,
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
        contentDescription = "Dalga yönü",
        tint = color,
        modifier = Modifier
          .size(18.dp)
          .rotate(WindRoseUtils.flowTowardDegrees(point.waveDirectionDegrees))
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${WindRoseUtils.turkishWindName(point.waveDirectionDegrees)} (${WindRoseUtils.formatDegrees(point.waveDirectionDegrees)})",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = "Periyot ${WaveRiskUtils.formatPeriod(point.wavePeriodSeconds)} • ${WaveRiskUtils.seaStateTurkish(point.waveHeightMeters).second}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Text(
        text = WaveRiskUtils.formatMeters(point.waveHeightMeters),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = color
      )
    }
  }
}

/**
 * 100% Native PassageWeather chart viewer powered directly by official PassageWeather PNG charts
 * via OkHttp + BitmapFactory. Zero WebView / zero Chromium renderer crashes forever!
 */
@Composable
private fun NativePassageWeatherViewer(
  region: PassageRegion,
  reloadKey: Int,
  onOpenExternal: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  var chartType by remember { mutableStateOf(PassageChartType.WIND) }
  var stepIndex by remember { mutableIntStateOf(0) }
  var isPlaying by remember { mutableStateOf(false) }

  var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var isLoading by remember { mutableStateOf(true) }
  var loadError by remember { mutableStateOf<String?>(null) }

  var scale by remember(region, chartType) { mutableFloatStateOf(1f) }
  var offsetX by remember(region, chartType) { mutableFloatStateOf(0f) }
  var offsetY by remember(region, chartType) { mutableFloatStateOf(0f) }

  val hour = PASSAGE_HOUR_STEPS.getOrElse(stepIndex) { 0 }
  val hourToken = String.format(java.util.Locale.US, "%03d", hour)
  val chartUrl = "https://www.passageweather.com/maps/${region.slug}/${chartType.folder}/$hourToken.png"

  val bitmapCache = remember { mutableMapOf<String, Bitmap>() }

  LaunchedEffect(chartUrl, reloadKey) {
    val cached = bitmapCache[chartUrl]
    if (cached != null && reloadKey == 0) {
      loadedBitmap = cached
      isLoading = false
      loadError = null
      return@LaunchedEffect
    }
    isLoading = true
    loadError = null
    val result = withContext(Dispatchers.IO) {
      runCatching {
        val req = Request.Builder()
          .url(chartUrl)
          .header("User-Agent", "Mozilla/5.0 (Android) AltinovaRuzgar/3.0")
          .build()
        passageHttpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            throw IllegalStateException("Sunucu yanıtı: HTTP ${resp.code}")
          }
          val bytes = resp.body?.bytes()
            ?: throw IllegalStateException("Boş grafik verisi döndü.")
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("Grafik çözümlenemedi.")
        }
      }
    }
    result.fold(
      onSuccess = { bmp ->
        bitmapCache[chartUrl] = bmp
        loadedBitmap = bmp
        loadError = null
        isLoading = false
      },
      onFailure = { err ->
        loadError = err.localizedMessage ?: "PassageWeather haritası indirilemedi."
        isLoading = false
      }
    )
  }

  LaunchedEffect(isPlaying) {
    if (!isPlaying) return@LaunchedEffect
    while (true) {
      delay(1300L)
      stepIndex = if (stepIndex >= PASSAGE_HOUR_STEPS.lastIndex) 0 else stepIndex + 1
    }
  }

  Column(
    modifier = modifier
      .background(MaterialTheme.colorScheme.background)
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Chart type switcher (Wind / Waves / Pressure)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      PassageChartType.entries.forEach { type ->
        val active = chartType == type
        Surface(
          onClick = { chartType = type },
          shape = RoundedCornerShape(10.dp),
          color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            if (active) 1.5.dp else 1.dp,
            if (active) MaterialTheme.colorScheme.primary else windColors.cardBorder
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("passage_type_${type.folder}")
        ) {
          Box(
            modifier = Modifier.padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = type.label,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
          }
        }
      }
    }

    // Chart canvas with pinch-to-zoom & pan
    Surface(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, windColors.cardBorder)
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .clipToBounds()
          .pointerInput(region, chartType) {
            detectTransformGestures { _, pan, zoom, _ ->
              val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
              scale = nextScale
              if (nextScale > 1f) {
                offsetX = (offsetX + pan.x).coerceIn(-600f, 600f)
                offsetY = (offsetY + pan.y).coerceIn(-600f, 600f)
              } else {
                offsetX = 0f
                offsetY = 0f
              }
            }
          },
        contentAlignment = Alignment.Center
      ) {
        val bmp = loadedBitmap
        if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "PassageWeather ${region.label} ${chartType.label} haritası",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offsetX,
                translationY = offsetY,
              )
          )
        }

        if (isLoading) {
          LinearProgressIndicator(
            modifier = Modifier
              .fillMaxWidth()
              .align(Alignment.TopCenter),
            color = MaterialTheme.colorScheme.primary
          )
          if (bmp == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              CircularProgressIndicator(color = windColors.calm)
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = "PassageWeather grafiği yükleniyor…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        if (loadError != null && bmp == null) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.Waves,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp)
            )
            Text(
              text = "PassageWeather haritası yüklenemedi",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = loadError ?: "",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onOpenExternal) {
              Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
              Text("  Tarayıcıda Aç")
            }
            OutlinedButton(onClick = onRetry) {
              Text("Tekrar Dene")
            }
          }
        }

        // Subtle zoom hint badge
        if (bmp != null) {
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, windColors.cardBorder),
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(8.dp)
          ) {
            Text(
              text = "${region.label} • +${hour} sa  (Yakınlaştırabilirsiniz)",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
          }
        }
      }
    }

    // Bottom 48-hour PassageWeather timeline scrubber
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, windColors.cardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            onClick = { isPlaying = !isPlaying },
            shape = RoundedCornerShape(50),
            color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(48.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                tint = if (isPlaying) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
              )
            }
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (hour == 0) "ŞİMDİ (+000 sa)" else "+$hour Saat Tahmin (+$hourToken)",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = "Resmî PassageWeather • ${chartType.label}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          OutlinedButton(onClick = onOpenExternal) {
            Text("Web", style = MaterialTheme.typography.labelSmall)
          }
        }
        Slider(
          value = stepIndex.toFloat(),
          onValueChange = {
            isPlaying = false
            stepIndex = it.roundToInt().coerceIn(0, PASSAGE_HOUR_STEPS.lastIndex)
          },
          valueRange = 0f..PASSAGE_HOUR_STEPS.lastIndex.toFloat(),
          steps = PASSAGE_HOUR_STEPS.size - 2,
          colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary
          ),
          modifier = Modifier.height(28.dp)
        )
      }
    }
  }
}
