package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sensors.DeviceEnvSensorState
import com.example.sensors.DeviceLocationHelper
import com.example.ui.theme.LocalWindColors
import java.util.Locale

@Composable
fun DeviceSensorsCard(
  sensorState: DeviceEnvSensorState,
  apiPressureHpa: Double,
  hasCustomLocation: Boolean,
  onUsePhoneLocation: (Double, Double) -> Unit,
  onResetToAri: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val windColors = LocalWindColors.current
  var isLocating by remember { mutableStateOf(false) }
  var locationMessage by remember { mutableStateOf<String?>(null) }
  var isError by remember { mutableStateOf(false) }

  fun startFetchLocation() {
    isLocating = true
    locationMessage = "Telefon GPS konumu alınıyor…"
    isError = false
    DeviceLocationHelper.fetchCurrentLocation(
      context = context,
      onResult = { lat, lon, providerLabel ->
        isLocating = false
        isError = false
        locationMessage = "Canlı konum alındı ($providerLabel): ${String.format(Locale.US, "%.4f, %.4f", lat, lon)}"
        onUsePhoneLocation(lat, lon)
      },
      onError = { err ->
        isLocating = false
        isError = true
        locationMessage = err
      }
    )
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { result ->
    val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (granted) {
      startFetchLocation()
    } else {
      isError = true
      locationMessage = "Konum izni reddedildi. İsterseniz Harita sekmesinden elle nokta seçebilirsiniz."
    }
  }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("device_sensors_card"),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, windColors.cardBorder)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Sensors,
            contentDescription = "Telefon donanım sensörleri",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Telefon Sensörleri & Konumum",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Gerçek donanım çipleri • Simülasyon yok",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val baroValue = sensorState.pressureHpa?.let {
          String.format(Locale.US, "%.1f", it)
        } ?: "Yok"
        val baroSub = when {
          !sensorState.hasPressureSensor -> "Çip yok"
          sensorState.pressureHpa == null -> "Okunuyor…"
          else -> {
            val diff = sensorState.pressureHpa - apiPressureHpa.toFloat()
            val trend = sensorState.pressureTrendLabel ?: "Canlı"
            "$trend (Δ${String.format(Locale.US, "%+.1f", diff)})"
          }
        }
        SensorChipTile(
          icon = Icons.Rounded.Compress,
          label = "Barometre",
          value = if (sensorState.pressureHpa != null) "$baroValue hPa" else baroValue,
          sub = baroSub,
          active = sensorState.hasPressureSensor,
          accent = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.weight(1f)
        )

        val tempVal = sensorState.ambientTempC?.let {
          "${String.format(Locale.US, "%.1f", it)}°C"
        } ?: "Yok"
        SensorChipTile(
          icon = Icons.Rounded.Thermostat,
          label = "Ortam Isı",
          value = tempVal,
          sub = if (sensorState.hasTempSensor) "Donanım" else "Çip yok",
          active = sensorState.hasTempSensor,
          accent = windColors.caution,
          modifier = Modifier.weight(1f)
        )

        val rhVal = sensorState.humidityPercent?.let {
          "%${it.toInt()}"
        } ?: "Yok"
        SensorChipTile(
          icon = Icons.Rounded.WaterDrop,
          label = "Ortam Nem",
          value = rhVal,
          sub = if (sensorState.hasHumiditySensor) "Donanım" else "Çip yok",
          active = sensorState.hasHumiditySensor,
          accent = windColors.calm,
          modifier = Modifier.weight(1f)
        )
      }

      val deviceDew = sensorState.deviceDewPointC
      if (deviceDew != null) {
        Text(
          text = "Cihaz sensörlerinden hesaplanan canlı çiğ noktası: ${String.format(Locale.US, "%.1f", deviceDew)}°C",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = windColors.calm
        )
      } else if (!sensorState.hasAnySensor) {
        Text(
          text = "Bu telefonda basınç/sıcaklık/nem çipi bulunmuyor; veriler Open-Meteo & MGM canlı servislerinden alınıyor.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      } else {
        Text(
          text = "Basınç/ısı/nem sensörleri için izin gerekmez; yalnızca aşağıdaki GPS butonu konum izni ister.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Button(
          onClick = {
            if (DeviceLocationHelper.hasLocationPermission(context)) {
              startFetchLocation()
            } else {
              locationPermissionLauncher.launch(
                arrayOf(
                  Manifest.permission.ACCESS_FINE_LOCATION,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                )
              )
            }
          },
          enabled = !isLocating,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("use_phone_location_button")
        ) {
          if (isLocating) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.MyLocation,
              contentDescription = "Bulunduğum konumdan veri al",
              modifier = Modifier.size(18.dp)
            )
          }
          Text(
            text = if (isLocating) "  Konum Alınıyor…" else "  Konumumdan Veri Al",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        if (hasCustomLocation) {
          OutlinedButton(
            onClick = {
              locationMessage = "Arı Tersanesi varsayılan konumuna dönüldü."
              isError = false
              onResetToAri()
            },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("reset_to_ari_location_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Restore,
              contentDescription = "Arı Tersanesi'ne dön",
              modifier = Modifier.size(18.dp)
            )
            Text(" Arı", style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      locationMessage?.let { msg ->
        Text(
          text = msg,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
          color = if (isError) windColors.storm else windColors.calm
        )
      }
    }
  }
}

@Composable
private fun SensorChipTile(
  icon: ImageVector,
  label: String,
  value: String,
  sub: String,
  active: Boolean,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, if (active) accent.copy(alpha = 0.45f) else windColors.cardBorder)
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.size(16.dp)
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
      )
      Text(
        text = sub,
        style = MaterialTheme.typography.labelSmall,
        color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
