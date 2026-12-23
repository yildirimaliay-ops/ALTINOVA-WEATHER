package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.AlertLevel
import com.example.data.model.MgmStatus
import com.example.data.model.WaveRiskUtils
import com.example.data.model.WaveStatus
import com.example.data.model.WindReading
import com.example.data.model.WindRoseUtils
import com.example.sensors.rememberDeviceCompass
import com.example.ui.WindUiState
import com.example.ui.theme.LocalWindColors
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.ScaleBarOverlay
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt

private val ARI_SHIPYARD_DEFAULT = GeoPoint(40.7221, 29.4905)
private val ALTINOVA_REGION_CENTER = GeoPoint(40.7235, 29.4920)

private const val ZOOM_ARI_CLOSE = 16.5
private const val ZOOM_REGION = 13.8
private const val ZOOM_GULF = 11.2
private const val MIN_ZOOM = 6.0
private const val MAX_ZOOM = 19.0

private enum class MapLayerMode(val label: String, val testTag: String) {
  SATELLITE("Uydu", "map_layer_satellite"),
  DARK("Koyu", "map_layer_dark"),
  STANDARD("Harita", "map_layer_standard"),
}

/** Free high-resolution Esri World Imagery satellite tiles (uses z/y/x URL order) */
private val ESRI_SATELLITE_TILE_SOURCE = object : OnlineTileSourceBase(
  "EsriWorldImagery",
  0,
  19,
  256,
  ".jpg",
  arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
) {
  override fun getTileURLString(pMapTileIndex: Long): String {
    return baseUrl +
      MapTileIndex.getZoom(pMapTileIndex) + "/" +
      MapTileIndex.getY(pMapTileIndex) + "/" +
      MapTileIndex.getX(pMapTileIndex)
  }
}

private data class RenderedWindMarker(
  val stationId: String,
  val geoPoint: GeoPoint,
  val bitmap: Bitmap,
  val anchorYFraction: Float,
  val isPrimary: Boolean,
  val alertLevel: AlertLevel,
)

/**
 * Crash-proof custom osmdroid Overlay drawing the 160m Arı Tersanesi dock zone ring and
 * all directional wind markers directly on Canvas — completely avoiding osmdroid's
 * InfoWindow/Polygon MapViewRepository NPE bugs.
 */
private class WindStationsOverlay(
  private val onStationTapped: (String, GeoPoint) -> Unit,
  private val onMapLongPressed: (GeoPoint) -> Unit,
  private val onMapTappedForMove: (GeoPoint) -> Boolean,
) : Overlay() {

  private var markers: List<RenderedWindMarker> = emptyList()
  private var ariPoint: GeoPoint = ARI_SHIPYARD_DEFAULT
  private var ariZoneColor: Int = android.graphics.Color.parseColor("#14C9B8")
  private val screenPoint = Point()
  private val edgePoint = Point()
  private val circleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val circleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = 3.5f
  }
  private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

  fun updateData(
    newMarkers: List<RenderedWindMarker>,
    newAriPoint: GeoPoint,
    newAriColor: Int,
  ) {
    markers = newMarkers
    ariPoint = newAriPoint
    ariZoneColor = newAriColor
  }

  override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
    if (shadow) return
    val projection = mapView.projection ?: return

    // 1. Draw 160m dock perimeter ring around Arı Tersanesi
    projection.toPixels(ariPoint, screenPoint)
    val eastOffset = ariPoint.destinationPoint(160.0, 90.0)
    projection.toPixels(eastOffset, edgePoint)
    val radiusPx = hypot(
      (edgePoint.x - screenPoint.x).toDouble(),
      (edgePoint.y - screenPoint.y).toDouble()
    ).toFloat().coerceAtLeast(18f)

    circleFillPaint.color = android.graphics.Color.argb(
      42,
      android.graphics.Color.red(ariZoneColor),
      android.graphics.Color.green(ariZoneColor),
      android.graphics.Color.blue(ariZoneColor),
    )
    circleStrokePaint.color = ariZoneColor
    canvas.drawCircle(screenPoint.x.toFloat(), screenPoint.y.toFloat(), radiusPx, circleFillPaint)
    canvas.drawCircle(screenPoint.x.toFloat(), screenPoint.y.toFloat(), radiusPx, circleStrokePaint)

    // 2. Draw all station wind markers (primary & selected on top)
    markers.forEach { marker ->
      if (marker.bitmap.isRecycled) return@forEach
      projection.toPixels(marker.geoPoint, screenPoint)
      val left = screenPoint.x - marker.bitmap.width / 2f
      val top = screenPoint.y - marker.bitmap.height * marker.anchorYFraction
      canvas.drawBitmap(marker.bitmap, left, top, bitmapPaint)
    }
  }

  override fun onSingleTapConfirmed(e: MotionEvent, mapView: MapView): Boolean {
    val projection = mapView.projection ?: return false
    val tapGeo = projection.fromPixels(e.x.toInt(), e.y.toInt()) as? GeoPoint
    if (tapGeo != null && onMapTappedForMove(tapGeo)) {
      return true
    }
    val tapX = e.x
    val tapY = e.y
    // Hit-test topmost markers first
    for (marker in markers.asReversed()) {
      projection.toPixels(marker.geoPoint, screenPoint)
      val halfW = marker.bitmap.width * 0.55f
      val top = screenPoint.y - marker.bitmap.height * marker.anchorYFraction
      val bottom = top + marker.bitmap.height
      if (tapX in (screenPoint.x - halfW)..(screenPoint.x + halfW) &&
        tapY in top..bottom
      ) {
        onStationTapped(marker.stationId, marker.geoPoint)
        runCatching { mapView.controller.animateTo(marker.geoPoint) }
        return true
      }
    }
    return false
  }

  override fun onLongPress(e: MotionEvent, mapView: MapView): Boolean {
    val projection = mapView.projection ?: return false
    val geo = projection.fromPixels(e.x.toInt(), e.y.toInt()) as? GeoPoint ?: return false
    onMapLongPressed(geo)
    return true
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("ClickableViewAccessibility")
@Composable
fun MapScreen(
  uiState: WindUiState,
  onSelectStation: (String) -> Unit,
  onRefresh: () -> Unit,
  onInspectGauge: () -> Unit,
  onUpdateAriLocation: (Double, Double) -> Unit = { _, _ -> },
  onResetAriLocation: () -> Unit = {},
  onOpenWindy: () -> Unit = {},
  onOpenPassageWeather: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val windColors = LocalWindColors.current
  val threshold = uiState.preferences.stormThresholdKnots.toDouble()
  val includeGusts = uiState.preferences.includeGustsInAlert

  val ariCenter = remember(uiState.effectiveAriLat, uiState.effectiveAriLon) {
    GeoPoint(uiState.effectiveAriLat, uiState.effectiveAriLon)
  }
  val companyLogoBitmap = remember(context) {
    runCatching {
      BitmapFactory.decodeResource(context.resources, R.drawable.ic_ari_company_logo)
    }.getOrNull()
  }

  var mapLayer by remember { mutableStateOf(MapLayerMode.SATELLITE) }
  var currentZoom by remember { mutableDoubleStateOf(ZOOM_ARI_CLOSE) }
  var isMovingAriPin by remember { mutableStateOf(false) }
  var showLayersSheet by remember { mutableStateOf(false) }
  var showStationSheet by remember { mutableStateOf(false) }
  var isMapHeadingSynced by remember { mutableStateOf(false) }
  val deviceCompass = rememberDeviceCompass(enabled = isMapHeadingSynced)

  val latestOnSelect by rememberUpdatedState(onSelectStation)
  val latestOnUpdateAri by rememberUpdatedState(onUpdateAriLocation)
  val latestIsMovingPin by rememberUpdatedState(isMovingAriPin)

  // Configure osmdroid prefs FIRST, then pin cache strictly inside app cacheDir
  remember(context) {
    runCatching {
      val config = Configuration.getInstance()
      config.load(context, context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
      val osmBase = File(context.cacheDir, "osmdroid")
      val osmTiles = File(osmBase, "tiles")
      if (!osmTiles.exists()) osmTiles.mkdirs()
      config.userAgentValue = "${context.packageName}/3.0"
      config.osmdroidBasePath = osmBase
      config.osmdroidTileCache = osmTiles
    }
    true
  }

  // Create MapView + overlays once and own lifecycle safely
  val stationsOverlay = remember {
    WindStationsOverlay(
      onStationTapped = { stationId, _ ->
        latestOnSelect(stationId)
        showStationSheet = true
      },
      onMapLongPressed = { geo ->
        latestOnUpdateAri(geo.latitude, geo.longitude)
        isMovingAriPin = false
      },
      onMapTappedForMove = { geo ->
        if (latestIsMovingPin) {
          latestOnUpdateAri(geo.latitude, geo.longitude)
          isMovingAriPin = false
          true
        } else {
          false
        }
      }
    )
  }

  val mapHolder = remember(context) {
    var detached = false
    val view = MapView(context).apply {
      setTileSource(ESRI_SATELLITE_TILE_SOURCE)
      setMultiTouchControls(true)
      isTilesScaledToDpi = true
      isHorizontalMapRepetitionEnabled = false
      isVerticalMapRepetitionEnabled = false
      zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
      minZoomLevel = MIN_ZOOM
      maxZoomLevel = MAX_ZOOM
      controller.setZoom(ZOOM_ARI_CLOSE)
      controller.setCenter(ariCenter)

      // Keep Compose parents from swallowing pinch-zoom or drag gestures
      setOnTouchListener { v, _ ->
        v.parent?.requestDisallowInterceptTouchEvent(true)
        false
      }

      addMapListener(object : MapListener {
        override fun onScroll(event: ScrollEvent?): Boolean = false
        override fun onZoom(event: ZoomEvent?): Boolean {
          val z = event?.zoomLevel ?: return false
          post {
            if (!detached) currentZoom = z
          }
          return false
        }
      })

      overlays.add(stationsOverlay)

      runCatching {
        val scaleBar = ScaleBarOverlay(this).apply {
          setCentred(false)
          setScaleBarOffset(
            (16 * resources.displayMetrics.density).roundToInt(),
            (78 * resources.displayMetrics.density).roundToInt()
          )
        }
        overlays.add(scaleBar)
      }
    }
    object {
      val mapView = view
      fun isDetached() = detached
      fun markDetachedAndCleanup() {
        if (!detached) {
          detached = true
          runCatching { view.onDetach() }
        }
      }
    }
  }

  DisposableEffect(lifecycleOwner, mapHolder) {
    val observer = LifecycleEventObserver { _, event ->
      if (mapHolder.isDetached()) return@LifecycleEventObserver
      when (event) {
        Lifecycle.Event.ON_RESUME -> runCatching { mapHolder.mapView.onResume() }
        Lifecycle.Event.ON_PAUSE -> runCatching { mapHolder.mapView.onPause() }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      mapHolder.markDetachedAndCleanup()
    }
  }

  fun zoomTo(targetZoom: Double, center: GeoPoint? = null) {
    if (mapHolder.isDetached()) return
    val map = mapHolder.mapView
    val clamped = targetZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
    runCatching {
      if (center != null) {
        map.controller.animateTo(center, clamped, 350L)
      } else {
        map.controller.setZoom(clamped)
        map.invalidate()
      }
    }
    currentZoom = clamped
  }

  LaunchedEffect(isMapHeadingSynced, deviceCompass.azimuthDegrees) {
    if (mapHolder.isDetached()) return@LaunchedEffect
    val targetOrientation = if (isMapHeadingSynced) {
      -(deviceCompass.azimuthDegrees ?: 0f)
    } else {
      0f
    }
    runCatching {
      mapHolder.mapView.mapOrientation = targetOrientation
      mapHolder.mapView.invalidate()
    }
  }

  val selectedReading = uiState.selectedReading

  // Update layer & overlay data cleanly without clearing MapView overlays or interrupting gestures
  val overlayKey = remember(uiState.readings, selectedReading?.station?.id, threshold, includeGusts, mapLayer) {
    buildString {
      append(mapLayer.name)
      append('|')
      append(selectedReading?.station?.id)
      append('|')
      append(threshold)
      append('|')
      append(includeGusts)
      uiState.readings.forEach { r ->
        append('|')
        append(r.station.id)
        append(':')
        append(r.speedKnots)
        append(':')
        append(r.directionDegrees)
      }
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    // 100% unobstructed full-screen map showing wind directions and speeds
    AndroidView(
      modifier = Modifier
        .fillMaxSize()
        .testTag("altinova_wind_map"),
      factory = { mapHolder.mapView },
      update = { mapView ->
        if (mapHolder.isDetached() || mapView.tag == overlayKey) return@AndroidView
        mapView.tag = overlayKey

        val desiredSource = when (mapLayer) {
          MapLayerMode.SATELLITE -> ESRI_SATELLITE_TILE_SOURCE
          MapLayerMode.DARK, MapLayerMode.STANDARD -> TileSourceFactory.MAPNIK
        }
        runCatching {
          if (mapView.tileProvider.tileSource.name() != desiredSource.name()) {
            mapView.setTileSource(desiredSource)
          }
          mapView.overlayManager.tilesOverlay.setColorFilter(
            if (mapLayer == MapLayerMode.DARK) nauticalDarkColorFilter() else null
          )
        }

        val ariStation = uiState.readings.firstOrNull { it.station.isPrimary }
        val ariAlertLevel = ariStation?.alertLevel(threshold, includeGusts) ?: AlertLevel.CALM
        val ariColor = statusColorInt(ariAlertLevel)

        val sortedReadings = uiState.readings.sortedBy { r ->
          when {
            r.station.id == selectedReading?.station?.id -> 2
            r.station.isPrimary -> 1
            else -> 0
          }
        }

        val renderedMarkers = sortedReadings.map { reading ->
          val level = reading.alertLevel(threshold, includeGusts)
          val isSelected = reading.station.id == selectedReading?.station?.id
          RenderedWindMarker(
            stationId = reading.station.id,
            geoPoint = GeoPoint(reading.station.latitude, reading.station.longitude),
            bitmap = createWindMarkerBitmap(
              context = mapView.context,
              speedKnots = reading.speedKnots,
              directionDegrees = reading.directionDegrees,
              shortLabel = if (reading.station.isPrimary) "ARI" else reading.station.shortLabel,
              alertLevel = level,
              isSelected = isSelected,
              isPrimary = reading.station.isPrimary,
              logoBitmap = if (reading.station.isPrimary) companyLogoBitmap else null,
            ),
            anchorYFraction = 0.40f,
            isPrimary = reading.station.isPrimary,
            alertLevel = level,
          )
        }

        stationsOverlay.updateData(
          newMarkers = renderedMarkers,
          newAriPoint = ariCenter,
          newAriColor = ariColor,
        )
        mapView.invalidate()
      }
    )

    // Minimal top floating bar: compact station/wind chip on left + Katmanlar & Yenile on right
    Row(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      if (selectedReading != null) {
        val level = selectedReading.alertLevel(threshold, includeGusts)
        val statusColor = windColors.colorFor(level)
        Surface(
          onClick = { showStationSheet = true },
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
          border = BorderStroke(
            width = if (uiState.hasActiveStorm || level == AlertLevel.STORM) 1.5.dp else 1.dp,
            color = if (uiState.hasActiveStorm || level == AlertLevel.STORM) windColors.storm else windColors.cardBorder
          ),
          tonalElevation = 6.dp,
          modifier = Modifier
            .weight(1f, fill = false)
            .padding(end = 8.dp)
            .testTag("map_station_summary_chip")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (selectedReading.station.isPrimary) {
              Image(
                painter = painterResource(id = R.drawable.ic_ari_company_logo),
                contentDescription = "Arı Tersanesi logosu",
                modifier = Modifier.size(26.dp)
              )
            }
            Icon(
              imageVector = Icons.Rounded.Navigation,
              contentDescription = "Rüzgar yönü",
              tint = statusColor,
              modifier = Modifier
                .size(16.dp)
                .rotate(WindRoseUtils.flowTowardDegrees(selectedReading.directionDegrees))
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
              Text(
                text = if (selectedReading.station.isPrimary) "Arı Tersanesi" else selectedReading.station.shortLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = if (uiState.hasActiveStorm) {
                  "${WindRoseUtils.formatKnots(selectedReading.speedKnots)} ktn • FIRTINA!"
                } else {
                  "${WindRoseUtils.formatKnots(selectedReading.speedKnots)} ktn • ${WindRoseUtils.turkishCardinal(selectedReading.directionDegrees)} (${WindRoseUtils.formatDegrees(selectedReading.directionDegrees)})"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (uiState.hasActiveStorm) windColors.storm else statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      } else {
        Spacer(modifier = Modifier.size(1.dp))
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Surface(
          onClick = { showLayersSheet = true },
          shape = RoundedCornerShape(50),
          color = if (showLayersSheet) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
          } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
          },
          border = BorderStroke(
            1.dp,
            if (showLayersSheet) MaterialTheme.colorScheme.primary else windColors.cardBorder
          ),
          tonalElevation = 6.dp,
          modifier = Modifier.testTag("map_layers_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.Layers,
              contentDescription = "Harita katmanları ve seçenekler",
              tint = if (showLayersSheet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "Katmanlar",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = if (showLayersSheet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
          }
        }

        MapControlButton(
          icon = Icons.Rounded.Refresh,
          contentDescription = "Yenile",
          onClick = onRefresh,
          testTag = "map_refresh_button"
        )
      }
    }

    // Slim banner ONLY while user is repositioning Arı Tersanesi pin
    if (isMovingAriPin) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = windColors.cautionContainer.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, windColors.caution.copy(alpha = 0.7f)),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 16.dp)
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
          ) {
            Icon(
              imageVector = Icons.Rounded.EditLocationAlt,
              contentDescription = null,
              tint = windColors.caution,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "Uydu üzerinde Arı Tersanesi'ne dokunun",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = windColors.caution
            )
          }
          IconButton(
            onClick = { isMovingAriPin = false },
            modifier = Modifier.testTag("map_cancel_move_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "İptal",
              tint = windColors.caution
            )
          }
        }
      }
    }

    // Compact floating right-side controls (all 48dp touch targets)
    Column(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(end = 12.dp, bottom = if (isMovingAriPin) 84.dp else 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      if (deviceCompass.isAvailable) {
        Surface(
          onClick = { isMapHeadingSynced = !isMapHeadingSynced },
          shape = CircleShape,
          color = if (isMapHeadingSynced) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
          } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
          },
          border = BorderStroke(
            width = if (isMapHeadingSynced) 1.5.dp else 1.dp,
            color = if (isMapHeadingSynced) MaterialTheme.colorScheme.primary else windColors.cardBorder
          ),
          tonalElevation = 4.dp,
          modifier = Modifier
            .size(48.dp)
            .testTag("map_compass_rotate_button")
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Explore,
              contentDescription = if (isMapHeadingSynced) "Harita pusula senkronunu kapat" else "Haritayı telefona göre döndür",
              tint = if (isMapHeadingSynced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier
                .size(22.dp)
                .rotate(if (isMapHeadingSynced) -(deviceCompass.azimuthDegrees ?: 0f) else 0f)
            )
          }
        }
      }
      MapControlButton(
        icon = Icons.Rounded.MyLocation,
        contentDescription = "Arı Tersanesine odakla",
        onClick = {
          onSelectStation("ari")
          zoomTo(ZOOM_ARI_CLOSE, ariCenter)
        },
        testTag = "map_center_button"
      )
      MapControlButton(
        icon = Icons.Rounded.Add,
        contentDescription = "Yakınlaştır",
        onClick = { zoomTo(mapHolder.mapView.zoomLevelDouble + 1.0) },
        testTag = "map_zoom_in_button"
      )
      MapControlButton(
        icon = Icons.Rounded.Remove,
        contentDescription = "Uzaklaştır",
        onClick = { zoomTo(mapHolder.mapView.zoomLevelDouble - 1.0) },
        testTag = "map_zoom_out_button"
      )
    }

    // Collapsible Katmanlar & Görünüm Bottom Sheet (closed by default!)
    if (showLayersSheet) {
      ModalBottomSheet(
        onDismissRequest = { showLayersSheet = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Text(
            text = "Harita Katmanları ve Görünüm",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
          )

          // Map type switcher
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Altlık Harita",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              MapLayerMode.entries.forEach { mode ->
                val active = mapLayer == mode
                Surface(
                  onClick = { mapLayer = mode },
                  shape = RoundedCornerShape(12.dp),
                  color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                  border = BorderStroke(
                    1.dp,
                    if (active) MaterialTheme.colorScheme.primary else windColors.cardBorder
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag(mode.testTag)
                ) {
                  Box(
                    modifier = Modifier.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = mode.label,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                  }
                }
              }
            }
          }

          // Camera zoom presets
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Hızlı Görünüm (Z${String.format(java.util.Locale.US, "%.1f", currentZoom)})",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              QuickZoomChip(
                label = "Arı Yakın",
                isActive = currentZoom >= 15.2,
                onClick = {
                  onSelectStation("ari")
                  zoomTo(ZOOM_ARI_CLOSE, ariCenter)
                  showLayersSheet = false
                },
                modifier = Modifier.weight(1f),
                testTag = "zoom_preset_ari"
              )
              QuickZoomChip(
                label = "Tersaneler",
                isActive = currentZoom in 12.6..15.19,
                onClick = {
                  zoomTo(ZOOM_REGION, ALTINOVA_REGION_CENTER)
                  showLayersSheet = false
                },
                modifier = Modifier.weight(1f),
                testTag = "zoom_preset_region"
              )
              QuickZoomChip(
                label = "Körfez",
                isActive = currentZoom < 12.6,
                onClick = {
                  zoomTo(ZOOM_GULF, ALTINOVA_REGION_CENTER)
                  showLayersSheet = false
                },
                modifier = Modifier.weight(1f),
                testTag = "zoom_preset_gulf"
              )
            }
          }

          HorizontalDivider(color = windColors.cardBorder)

          // Live phone compass rotation toggle
          if (deviceCompass.isAvailable) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Haritayı Telefonla Döndür",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface
                )
                val az = deviceCompass.azimuthDegrees
                Text(
                  text = if (isMapHeadingSynced && az != null) {
                    "Aktif • ${WindRoseUtils.formatDegrees(az.toDouble())} ${WindRoseUtils.turkishCardinal(az.toDouble())}"
                  } else {
                    "Kuzey her zaman yukarıda sabit"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Switch(
                checked = isMapHeadingSynced,
                onCheckedChange = { isMapHeadingSynced = it },
                modifier = Modifier.testTag("map_compass_rotate_switch")
              )
            }
          }

          // Arı Tersanesi pin adjustment controls
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = {
                isMovingAriPin = true
                showLayersSheet = false
              },
              modifier = Modifier
                .weight(1f)
                .testTag("map_move_ari_button")
            ) {
              Icon(Icons.Rounded.EditLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Text("  Arı Konumunu Taşı")
            }
            if (uiState.hasCustomAriLocation) {
              OutlinedButton(
                onClick = {
                  isMovingAriPin = false
                  onResetAriLocation()
                  zoomTo(ZOOM_ARI_CLOSE, ARI_SHIPYARD_DEFAULT)
                  showLayersSheet = false
                },
                modifier = Modifier.testTag("map_reset_ari_button")
              ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Sıfırla")
              }
            }
          }

          // Marine source shortcuts inside Katmanlar
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = {
                showLayersSheet = false
                onOpenWindy()
              },
              modifier = Modifier
                .weight(1f)
                .testTag("map_layers_open_windy")
            ) {
              Icon(Icons.Rounded.Waves, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("  Windy")
            }
            OutlinedButton(
              onClick = {
                showLayersSheet = false
                onOpenPassageWeather()
              },
              modifier = Modifier
                .weight(1f)
                .testTag("map_layers_open_passage")
            ) {
              Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("  PassageW.")
            }
          }

          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }

    // Collapsible Station Weather Report Bottom Sheet (ONLY opens when tapped!)
    if (showStationSheet && selectedReading != null) {
      ModalBottomSheet(
        onDismissRequest = { showStationSheet = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
      ) {
        SelectedStationReportContent(
          reading = selectedReading,
          mgmStatus = uiState.mgmStatus,
          marineStatus = uiState.marineStatus,
          thresholdKnots = threshold,
          includeGusts = includeGusts,
          onInspectGauge = {
            showStationSheet = false
            onInspectGauge()
          },
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
        )
      }
    }
  }
}

@Composable
private fun SelectedStationReportContent(
  reading: WindReading,
  mgmStatus: MgmStatus,
  marineStatus: WaveStatus,
  thresholdKnots: Double,
  includeGusts: Boolean,
  onInspectGauge: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  val level = reading.alertLevel(thresholdKnots, includeGusts)
  val statusColor = windColors.colorFor(level)
  val beaufort = WindRoseUtils.beaufortTurkish(reading.speedKnots)

  Column(
    modifier = modifier.testTag("map_selected_station_card")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .background(windColors.containerFor(level), CircleShape),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.Navigation,
          contentDescription = "Rüzgar yönü oku",
          tint = statusColor,
          modifier = Modifier
            .size(25.dp)
            .rotate(WindRoseUtils.flowTowardDegrees(reading.directionDegrees))
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = reading.station.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
          )
          if (level == AlertLevel.STORM) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = "Fırtına uyarısı",
              tint = windColors.storm,
              modifier = Modifier.size(16.dp)
            )
          }
        }
        Text(
          text = "${WindRoseUtils.formatKnots(reading.speedKnots)} ktn " +
            "(${WindRoseUtils.formatKnots(WindRoseUtils.knotsToKmh(reading.speedKnots))} km/s) • " +
            "Hamle ${WindRoseUtils.formatKnots(reading.gustKnots)} ktn",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = statusColor
        )
        Text(
          text = "${WindRoseUtils.turkishWindName(reading.directionDegrees)} (${WindRoseUtils.formatDegrees(reading.directionDegrees)}) • " +
            "Bofor ${beaufort.first} (${beaufort.second}) • ${WindRoseUtils.wmoWeatherTurkish(reading.weatherCode)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      MiniWeatherPill(
        icon = Icons.Rounded.Thermostat,
        text = "${WindRoseUtils.formatKnots(reading.temperatureC)}°C",
        modifier = Modifier.weight(1f)
      )
      MiniWeatherPill(
        icon = Icons.Rounded.WaterDrop,
        text = "%${reading.humidityPercent}",
        modifier = Modifier.weight(1f)
      )
      MiniWeatherPill(
        icon = Icons.Rounded.Compress,
        text = "${reading.pressureHpa.toInt()} hPa",
        modifier = Modifier.weight(1.2f)
      )
    }

    val waveSuccess = marineStatus as? WaveStatus.Success
    if (waveSuccess != null) {
      val w = waveSuccess.reading
      val waveColor = windColors.colorFor(w.riskLevel)
      Spacer(modifier = Modifier.height(8.dp))
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = windColors.containerFor(w.riskLevel).copy(alpha = 0.72f),
        border = BorderStroke(1.dp, waveColor.copy(alpha = 0.5f))
      ) {
        Text(
          text = "Dalga: ${WaveRiskUtils.formatMeters(w.waveHeightMeters)} (${WaveRiskUtils.formatCm(w.waveHeightMeters)}) • " +
            "${WaveRiskUtils.formatPeriod(w.wavePeriodSeconds)} • ${WaveRiskUtils.seaStateTurkish(w.waveHeightMeters).second}",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = waveColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
      }
    }

    val mgmSuccess = mgmStatus as? MgmStatus.Success
    if (mgmSuccess != null) {
      val mgm = mgmSuccess.reading
      val mgmWindText = mgm.speedKnots?.let { "${WindRoseUtils.formatKnots(it)} ktn" } ?: "—"
      val mgmDirText = mgm.directionDegrees?.let { WindRoseUtils.turkishWindName(it) } ?: "—"
      val mgmStorm = mgm.isStorm(thresholdKnots)
      Spacer(modifier = Modifier.height(8.dp))
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (mgmStorm) windColors.stormContainer else windColors.calmContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, (if (mgmStorm) windColors.storm else windColors.calm).copy(alpha = 0.5f))
      ) {
        Text(
          text = "${mgm.stationLabel}: $mgmWindText • $mgmDirText • ${mgm.temperatureC?.let { "${WindRoseUtils.formatKnots(it)}°C" } ?: "—"} (${mgm.updatedClockTr})",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = if (mgmStorm) windColors.storm else windColors.calm,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    val context = LocalContext.current
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "Konum: ${String.format(java.util.Locale.US, "%.5f° K, %.5f° D", reading.station.latitude, reading.station.longitude)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )
      Surface(
        onClick = {
          runCatching {
            val label = Uri.encode("${reading.station.name}, Altınova/Yalova")
            val uri = Uri.parse("geo:${reading.station.latitude},${reading.station.longitude}?q=${reading.station.latitude},${reading.station.longitude}($label)")
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
          }
        },
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, windColors.cardBorder),
        modifier = Modifier.testTag("open_external_map_button")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.OpenInNew,
            contentDescription = "Harita uygulamasında aç",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp)
          )
          Text(
            text = "Doğrula",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Button(
      onClick = onInspectGauge,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("map_open_gauge_button"),
      colors = ButtonDefaults.buttonColors(
        containerColor = if (level == AlertLevel.STORM) windColors.storm else MaterialTheme.colorScheme.primary
      )
    ) {
      Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
      Text("  Canlı Pusula ve Detayı Aç", style = MaterialTheme.typography.labelLarge)
    }
  }
}

@Composable
private fun QuickZoomChip(
  label: String,
  isActive: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String,
) {
  val windColors = LocalWindColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = if (isActive) windColors.calmContainer else MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, if (isActive) windColors.calm else windColors.cardBorder),
    modifier = modifier.testTag(testTag)
  ) {
    Box(
      modifier = Modifier.padding(vertical = 12.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = if (isActive) windColors.calm else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun MiniWeatherPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, windColors.cardBorder)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(14.dp)
      )
      Spacer(modifier = Modifier.size(4.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun MapControlButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  testTag: String,
) {
  val windColors = LocalWindColors.current
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
    border = BorderStroke(1.dp, windColors.cardBorder),
    tonalElevation = 4.dp,
    modifier = Modifier
      .size(48.dp)
      .testTag(testTag)
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp)
      )
    }
  }
}

private fun statusColorInt(level: AlertLevel): Int = when (level) {
  AlertLevel.CALM -> android.graphics.Color.parseColor("#14C9B8")
  AlertLevel.CAUTION -> android.graphics.Color.parseColor("#F5A623")
  AlertLevel.STORM -> android.graphics.Color.parseColor("#FF4D4F")
}

private fun nauticalDarkColorFilter(): ColorMatrixColorFilter {
  val invert = ColorMatrix(
    floatArrayOf(
      -0.88f, 0f, 0f, 0f, 232f,
      0f, -0.84f, 0f, 0f, 236f,
      0f, 0f, -0.72f, 0f, 245f,
      0f, 0f, 0f, 1f, 0f
    )
  )
  return ColorMatrixColorFilter(invert)
}

private fun createWindMarkerBitmap(
  context: Context,
  speedKnots: Double,
  directionDegrees: Double,
  shortLabel: String,
  alertLevel: AlertLevel,
  isSelected: Boolean,
  isPrimary: Boolean,
  logoBitmap: Bitmap? = null,
): Bitmap {
  val density = context.resources.displayMetrics.density
  val widthPx = (if (isPrimary) 96f else 74f) * density
  val discPx = (if (isSelected || isPrimary) 72f else 62f) * density
  val heightPx = discPx + (if (isPrimary && logoBitmap != null) 28f else 22f) * density
  val bitmap = Bitmap.createBitmap(
    widthPx.roundToInt().coerceAtLeast(1),
    heightPx.roundToInt().coerceAtLeast(1),
    Bitmap.Config.ARGB_8888
  )
  val canvas = Canvas(bitmap)

  val cx = widthPx / 2f
  val cy = discPx / 2f
  val radius = discPx * (if (isSelected || isPrimary) 0.38f else 0.36f)

  val statusColor = statusColorInt(alertLevel)
  val goldColor = android.graphics.Color.parseColor("#FFC857")
  val bgFill = android.graphics.Color.parseColor("#081422")

  if (alertLevel == AlertLevel.STORM || isSelected || isPrimary) {
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = if (alertLevel == AlertLevel.STORM) statusColor else if (isPrimary) goldColor else statusColor
      alpha = if (alertLevel == AlertLevel.STORM) 105 else 85
    }
    canvas.drawCircle(cx, cy, radius * 1.28f, haloPaint)
  }

  val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = bgFill
    style = Paint.Style.FILL
  }
  canvas.drawCircle(cx, cy, radius, fillPaint)

  val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = statusColor
    style = Paint.Style.STROKE
    strokeWidth = (if (isSelected || isPrimary) 3.6f else 2.6f) * density
  }
  canvas.drawCircle(cx, cy, radius, strokePaint)

  if (isPrimary) {
    val outerGold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = goldColor
      style = Paint.Style.STROKE
      strokeWidth = 1.6f * density
    }
    canvas.drawCircle(cx, cy, radius + 3.2f * density, outerGold)
  }

  val flowAngle = WindRoseUtils.flowTowardDegrees(directionDegrees)
  canvas.save()
  canvas.rotate(flowAngle, cx, cy)
  val arrowTipY = cy - radius - 10f * density
  val arrowBaseY = cy - radius + 1.5f * density
  val arrowHalfW = 6.2f * density
  val arrowPath = Path().apply {
    moveTo(cx, arrowTipY)
    lineTo(cx - arrowHalfW, arrowBaseY)
    lineTo(cx + arrowHalfW, arrowBaseY)
    close()
  }
  val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = if (alertLevel == AlertLevel.STORM) statusColor else if (isPrimary) goldColor else statusColor
    style = Paint.Style.FILL
  }
  canvas.drawPath(arrowPath, arrowPaint)
  canvas.restore()

  val speedText = if (speedKnots >= 10) "${speedKnots.roundToInt()}" else WindRoseUtils.formatKnots(speedKnots)
  val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = android.graphics.Color.WHITE
    textAlign = Paint.Align.CENTER
    textSize = (if (isSelected || isPrimary) 13.5f else 11.5f) * density
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
  }
  canvas.drawText(speedText, cx, cy + 2f * density, numPaint)

  val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = statusColor
    textAlign = Paint.Align.CENTER
    textSize = 7.5f * density
    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
  }
  canvas.drawText("KTN", cx, cy + 11f * density, unitPaint)

  val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = if (alertLevel == AlertLevel.STORM) statusColor else if (isPrimary) goldColor else bgFill
    alpha = 248
  }
  val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = if (isPrimary && alertLevel != AlertLevel.STORM) bgFill else android.graphics.Color.WHITE
    textAlign = Paint.Align.CENTER
    textSize = (if (isPrimary) 9f else 9f) * density
    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
  }

  if (isPrimary && logoBitmap != null && !logoBitmap.isRecycled) {
    val logoSize = 20f * density
    val textW = pillTextPaint.measureText(shortLabel)
    val gap = 4f * density
    val padH = 6f * density
    val pillW = (logoSize + gap + textW + padH * 2f).coerceAtMost(widthPx - 2f)
    val pillH = 22f * density
    val pillTop = discPx - 3f * density
    val pillBottom = pillTop + pillH
    val pillLeft = cx - pillW / 2f
    canvas.drawRoundRect(
      pillLeft,
      pillTop,
      pillLeft + pillW,
      pillBottom,
      pillH / 2f,
      pillH / 2f,
      pillPaint
    )
    val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val logoTop = pillTop + (pillH - logoSize) / 2f
    val logoLeft = pillLeft + padH - 2f * density
    canvas.drawBitmap(
      logoBitmap,
      null,
      RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize),
      logoPaint
    )
    pillTextPaint.textAlign = Paint.Align.LEFT
    canvas.drawText(shortLabel, logoLeft + logoSize + gap, pillTop + pillH * 0.67f, pillTextPaint)
  } else {
    val labelW = (pillTextPaint.measureText(shortLabel) + 12f * density).coerceAtMost(widthPx - 2f)
    val pillTop = discPx - 2f * density
    val pillBottom = pillTop + 16f * density
    canvas.drawRoundRect(
      cx - labelW / 2f,
      pillTop,
      cx + labelW / 2f,
      pillBottom,
      6f * density,
      6f * density,
      pillPaint
    )
    canvas.drawText(shortLabel, cx, pillTop + 11.5f * density, pillTextPaint)
  }

  return bitmap
}
