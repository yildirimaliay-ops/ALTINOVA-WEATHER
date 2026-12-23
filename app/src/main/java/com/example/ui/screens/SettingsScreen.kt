package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.alerts.AlarmSoundOption
import com.example.alerts.StormNotificationHelper
import com.example.ui.WindUiState
import com.example.ui.theme.LocalWindColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  uiState: WindUiState,
  onThresholdChanged: (Float) -> Unit,
  onNotificationsToggled: (Boolean) -> Unit,
  onIncludeGustsToggled: (Boolean) -> Unit,
  onDarkThemeToggled: (Boolean) -> Unit,
  onAutoRefreshToggled: (Boolean) -> Unit = {},
  onRefreshIntervalChanged: (Int) -> Unit,
  onAlarmSoundToggled: (Boolean) -> Unit = {},
  onAlarmSoundIdChanged: (String) -> Unit = {},
  onPreviewAlarmSound: (String) -> Unit = {},
  onCoatingAlertsToggled: (Boolean) -> Unit = {},
  onAdvanceHoursChanged: (Int) -> Unit = {},
  onSendTestAlert: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val windColors = LocalWindColors.current
  val prefs = uiState.preferences

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      onNotificationsToggled(true)
    } else {
      onNotificationsToggled(false)
    }
  }

  val testPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      onSendTestAlert()
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .align(Alignment.TopCenter),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      item {
        Text(
          text = "İhbar ve Görünüm Ayarları",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground
        )
        Text(
          text = "Yalova Altınova Tersaneler Bölgesi fırtına eşik ayarları",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      // Storm threshold card (default 15 ktn!)
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, windColors.cardBorder)
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.WarningAmber,
                  contentDescription = null,
                  tint = windColors.storm
                )
                Text(
                  text = "Fırtına İhbar Eşiği",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = windColors.stormContainer
              ) {
                Text(
                  text = "> ${prefs.stormThresholdKnots.roundToInt()} ktn",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = windColors.storm,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
              text = "Rüzgar bu knot değerini aştığında ekranda Fırtına İhbarı ve Android bildirimi verilir.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Slider(
              value = prefs.stormThresholdKnots,
              onValueChange = { onThresholdChanged(it.roundToInt().toFloat()) },
              valueRange = 5f..35f,
              steps = 29,
              colors = SliderDefaults.colors(
                thumbColor = windColors.storm,
                activeTrackColor = windColors.storm
              ),
              modifier = Modifier.testTag("threshold_slider")
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              listOf(12, 15, 20, 25).forEach { preset ->
                val isSelected = prefs.stormThresholdKnots.roundToInt() == preset
                Surface(
                  onClick = { onThresholdChanged(preset.toFloat()) },
                  shape = RoundedCornerShape(10.dp),
                  color = if (isSelected) windColors.stormContainer else MaterialTheme.colorScheme.surfaceVariant,
                  border = BorderStroke(
                    1.dp,
                    if (isSelected) windColors.storm else windColors.cardBorder
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("preset_${preset}_button")
                ) {
                  Box(
                    modifier = Modifier.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = "$preset ktn",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = if (isSelected) windColors.storm else MaterialTheme.colorScheme.onSurface
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Notifications & Gust Alert switches
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, windColors.cardBorder)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingToggleRow(
              icon = Icons.Rounded.NotificationsActive,
              title = "Fırtına Bildirimleri",
              description = "Eşik aşıldığında sesli ve titreşimli Android bildirimi gönder.",
              checked = prefs.notificationsEnabled,
              testTag = "notifications_switch",
              onCheckedChange = { enable ->
                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                  !StormNotificationHelper.hasNotificationPermission(context)
                ) {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  onNotificationsToggled(enable)
                }
              }
            )

            SettingToggleRow(
              icon = Icons.Rounded.Air,
              title = "Hamle (Gust) Uyarısı Dahil",
              description = "Ani rüzgar hamleleri eşiği geçtiğinde de fırtına ihbarı üret.",
              checked = prefs.includeGustsInAlert,
              testTag = "gust_alert_switch",
              onCheckedChange = onIncludeGustsToggled
            )

            SettingToggleRow(
              icon = Icons.Rounded.FormatPaint,
              title = "Boya & Raspa Risk Bildirimi",
              description = "Önümüzdeki saatlerde çiğlenme, yüksek nem, yağmur veya sert rüzgar riski olduğunda haber ver.",
              checked = prefs.coatingAlertsEnabled,
              testTag = "coating_alerts_switch",
              onCheckedChange = onCoatingAlertsToggled
            )

            SettingToggleRow(
              icon = Icons.Rounded.VolumeUp,
              title = "Sesli ve Titreşimli Alarm",
              description = "Erken uyarı ve fırtına ihbarlarında seçili denizci alarm tonunu ve titreşimi çal.",
              checked = prefs.alarmSoundEnabled,
              testTag = "alarm_sound_switch",
              onCheckedChange = onAlarmSoundToggled
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Alarm Sesi Seçimi (Dinleyip Seçin)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
              )
              AlarmSoundOption.entries.forEach { opt ->
                val selected = prefs.alarmSoundId == opt.id
                Surface(
                  onClick = { onAlarmSoundIdChanged(opt.id) },
                  shape = RoundedCornerShape(12.dp),
                  color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                  border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else windColors.cardBorder
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alarm_sound_${opt.id}")
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = opt.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                      )
                      Text(
                        text = opt.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                    OutlinedButton(
                      onClick = { onPreviewAlarmSound(opt.id) },
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                      modifier = Modifier.testTag("preview_sound_${opt.id}")
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "${opt.label} dinle",
                        modifier = Modifier.size(16.dp)
                      )
                      Text(" Dinle", style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Erken Alarm Süresi (En az 1 saat öncesi)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Rüzgar eşiği aşmadan kaç saat önce sesli ve titreşimli uyarı verilsin?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                listOf(1, 2, 3).forEach { hr ->
                  val isSelected = prefs.advanceAlertHours == hr
                  Surface(
                    onClick = { onAdvanceHoursChanged(hr) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) windColors.cautionContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                      1.dp,
                      if (isSelected) windColors.caution else windColors.cardBorder
                    ),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("advance_alert_${hr}h_button")
                  ) {
                    Box(
                      modifier = Modifier.padding(vertical = 12.dp),
                      contentAlignment = Alignment.Center
                    ) {
                      Text(
                        text = if (hr == 1) "En az 1 sa" else "$hr saat",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) windColors.caution else MaterialTheme.colorScheme.onSurface
                      )
                    }
                  }
                }
              }
            }

            SettingToggleRow(
              icon = Icons.Rounded.DarkMode,
              title = "Koyu Denizci Teması",
              description = "Gece nöbeti ve tersane köprüüstü için yüksek kontrastlı görünüm.",
              checked = prefs.darkThemeEnabled,
              testTag = "dark_theme_switch",
              onCheckedChange = onDarkThemeToggled
            )
          }
        }
      }

      // Auto-refresh ON/OFF & interval selector
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, windColors.cardBorder)
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SettingToggleRow(
              icon = Icons.Rounded.Refresh,
              title = "Otomatik Canlı Güncelleme",
              description = "Açıkken uygulama açıkken seçili aralıkta, arka planda ise 15 dk'da bir Open-Meteo & MGM'den güncellenir.",
              checked = prefs.autoRefreshEnabled,
              testTag = "auto_refresh_switch",
              onCheckedChange = onAutoRefreshToggled
            )
            if (prefs.autoRefreshEnabled) {
              Spacer(modifier = Modifier.height(12.dp))
              Text(
                text = "Uygulama İçi Yenileme Aralığı",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Spacer(modifier = Modifier.height(8.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                listOf(1, 5, 10, 15).forEach { min ->
                  val isSelected = prefs.autoRefreshMinutes == min
                  Surface(
                    onClick = { onRefreshIntervalChanged(min) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                      1.dp,
                      if (isSelected) windColors.calm else windColors.cardBorder
                    ),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("refresh_${min}m_button")
                  ) {
                    Box(
                      modifier = Modifier.padding(vertical = 12.dp),
                      contentAlignment = Alignment.Center
                    ) {
                      Text(
                        text = "$min dk",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) windColors.calm else MaterialTheme.colorScheme.onSurface
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Test Storm Alert Button
      item {
        Button(
          onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              !StormNotificationHelper.hasNotificationPermission(context)
            ) {
              testPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              onSendTestAlert()
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = windColors.storm),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("test_storm_alert_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
          )
          Text(
            text = "  Seçili Alarmı & Bildirimi Test Et",
            style = MaterialTheme.typography.labelLarge
          )
        }
      }

      item {
        Text(
          text = "Veri kaynakları: Open-Meteo (Rüzgar & Marine Dalga), Meteoroloji Genel Müdürlüğü (MGM), Windy & PassageWeather\nHarita: Esri World Imagery (Uydu) • OpenStreetMap • Arı Tersanesi (Altınova/Yalova)",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 4.dp)
        )
      }
    }
  }
}

@Composable
private fun SettingToggleRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  description: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(22.dp)
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag)
    )
  }
}
