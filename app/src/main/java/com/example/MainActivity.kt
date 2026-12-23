package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.alerts.StormNotificationHelper
import com.example.ui.WindViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ForecastScreen
import com.example.ui.screens.ForecastSubTab
import com.example.ui.screens.MapScreen
import com.example.ui.screens.MarineSourcesScreen
import com.example.ui.screens.MarineSubTab
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AltinovaRuzgarTheme
import com.example.ui.theme.LocalWindColors

enum class AppTab(
  val label: String,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
  val testTag: String,
) {
  LIVE("Canlı", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_tab_live"),
  MAP("Harita", Icons.Rounded.Map, Icons.Outlined.Map, "nav_tab_map"),
  MARINE("Deniz", Icons.Rounded.Waves, Icons.Outlined.Waves, "nav_tab_marine"),
  FORECAST("Tahmin", Icons.Rounded.ShowChart, Icons.Outlined.ShowChart, "nav_tab_forecast"),
  SETTINGS("Ayarlar", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_tab_settings"),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: WindViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      AltinovaRuzgarTheme(darkTheme = uiState.preferences.darkThemeEnabled) {
        AltinovaRuzgarApp(viewModel = viewModel)
      }
    }
  }
}

@Composable
private fun AltinovaRuzgarApp(viewModel: WindViewModel) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val windColors = LocalWindColors.current
  var currentTab by rememberSaveable { mutableStateOf(AppTab.LIVE) }
  var marineSubTab by rememberSaveable { mutableStateOf(MarineSubTab.WAVES) }
  var forecastSubTab by rememberSaveable { mutableStateOf(ForecastSubTab.WIND) }
  var requestedPermOnce by rememberSaveable { mutableStateOf(false) }
  val snackbarHostState = remember { SnackbarHostState() }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.onAppResumed()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { /* User response handled gracefully by StormNotificationHelper */ }

  LaunchedEffect(Unit) {
    if (!requestedPermOnce &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      uiState.preferences.notificationsEnabled &&
      !StormNotificationHelper.hasNotificationPermission(context)
    ) {
      requestedPermOnce = true
      permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  LaunchedEffect(uiState.feedbackMessage) {
    val msg = uiState.feedbackMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearFeedback()
  }

  BackHandler(enabled = currentTab != AppTab.LIVE) {
    currentTab = AppTab.LIVE
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 720.dp

    if (useNavigationRail) {
      Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
      ) { innerPadding ->
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        ) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            AppTab.entries.forEach { tab ->
              val selected = currentTab == tab
              val showStormDot = uiState.hasActiveStorm && (tab == AppTab.LIVE || tab == AppTab.MAP)
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  BadgedBox(
                    badge = {
                      if (showStormDot) {
                        Badge(containerColor = windColors.storm)
                      }
                    }
                  ) {
                    Icon(
                      imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                      contentDescription = tab.label
                    )
                  }
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.testTag)
              )
            }
          }

          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            TabContent(
              currentTab = currentTab,
              marineSubTab = marineSubTab,
              forecastSubTab = forecastSubTab,
              uiState = uiState,
              viewModel = viewModel,
              onSwitchTab = { currentTab = it },
              onOpenMarineSubTab = { sub ->
                marineSubTab = sub
                currentTab = AppTab.MARINE
              },
              onMarineSubTabChanged = { marineSubTab = it },
              onOpenForecastSubTab = { sub ->
                forecastSubTab = sub
                currentTab = AppTab.FORECAST
              },
              onForecastSubTabChanged = { forecastSubTab = it },
            )
          }
        }
      }
    } else {
      Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            AppTab.entries.forEach { tab ->
              val selected = currentTab == tab
              val showStormDot = uiState.hasActiveStorm && (tab == AppTab.LIVE || tab == AppTab.MAP)
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  BadgedBox(
                    badge = {
                      if (showStormDot) {
                        Badge(containerColor = windColors.storm)
                      }
                    }
                  ) {
                    Icon(
                      imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                      contentDescription = tab.label
                    )
                  }
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.testTag)
              )
            }
          }
        }
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        ) {
          TabContent(
            currentTab = currentTab,
            marineSubTab = marineSubTab,
            forecastSubTab = forecastSubTab,
            uiState = uiState,
            viewModel = viewModel,
            onSwitchTab = { currentTab = it },
            onOpenMarineSubTab = { sub ->
              marineSubTab = sub
              currentTab = AppTab.MARINE
            },
            onMarineSubTabChanged = { marineSubTab = it },
            onOpenForecastSubTab = { sub ->
              forecastSubTab = sub
              currentTab = AppTab.FORECAST
            },
            onForecastSubTabChanged = { forecastSubTab = it },
          )
        }
      }
    }
  }
}

@Composable
private fun TabContent(
  currentTab: AppTab,
  marineSubTab: MarineSubTab,
  forecastSubTab: ForecastSubTab,
  uiState: com.example.ui.WindUiState,
  viewModel: WindViewModel,
  onSwitchTab: (AppTab) -> Unit,
  onOpenMarineSubTab: (MarineSubTab) -> Unit,
  onMarineSubTabChanged: (MarineSubTab) -> Unit,
  onOpenForecastSubTab: (ForecastSubTab) -> Unit,
  onForecastSubTabChanged: (ForecastSubTab) -> Unit,
) {
  Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
    when (tab) {
      AppTab.LIVE -> DashboardScreen(
        uiState = uiState,
        onSelectStation = viewModel::selectStation,
        onRefresh = { viewModel.refreshNow(initialLoad = false, isManual = true) },
        onRetryMgm = viewModel::refreshMgmOnly,
        onRetryWave = viewModel::refreshMarineOnly,
        onToggleAutoRefresh = viewModel::updateAutoRefreshEnabled,
        onOpenMap = { onSwitchTab(AppTab.MAP) },
        onOpenForecast = { onOpenForecastSubTab(ForecastSubTab.WIND) },
        onOpenMarineWaves = { onOpenMarineSubTab(MarineSubTab.WAVES) },
        onOpenWindy = { onOpenMarineSubTab(MarineSubTab.WINDY) },
        onOpenPassageWeather = { onOpenMarineSubTab(MarineSubTab.PASSAGE_WEATHER) },
        onOpenCoating = { onOpenForecastSubTab(ForecastSubTab.COATING) },
        onUpdateAriLocation = viewModel::updateAriLocation,
        onResetAriLocation = viewModel::resetAriLocation,
      )

      AppTab.MAP -> MapScreen(
        uiState = uiState,
        onSelectStation = viewModel::selectStation,
        onRefresh = { viewModel.refreshNow(initialLoad = false, isManual = true) },
        onInspectGauge = { onSwitchTab(AppTab.LIVE) },
        onUpdateAriLocation = viewModel::updateAriLocation,
        onResetAriLocation = viewModel::resetAriLocation,
        onOpenWindy = { onOpenMarineSubTab(MarineSubTab.WINDY) },
        onOpenPassageWeather = { onOpenMarineSubTab(MarineSubTab.PASSAGE_WEATHER) },
      )

      AppTab.MARINE -> MarineSourcesScreen(
        uiState = uiState,
        initialSubTab = marineSubTab,
        onSubTabChanged = onMarineSubTabChanged,
        onRefreshWave = viewModel::refreshMarineOnly,
        onRefreshWindGrid = { viewModel.refreshWindGridOnly() },
        onSelectWindFlowModel = viewModel::selectWindFlowModel,
      )

      AppTab.FORECAST -> ForecastScreen(
        uiState = uiState,
        initialSubTab = forecastSubTab,
        onSubTabChanged = onForecastSubTabChanged,
        onSelectStation = viewModel::selectStation,
        onSteelOffsetChanged = viewModel::updateSteelTempOffsetC,
        onBrandChanged = viewModel::updateCoatingBrandId,
        onProfileChanged = viewModel::updateCoatingProfileId,
        onMethodChanged = viewModel::updateCoatingMethodId,
        onClassChanged = viewModel::updateCoatingClassId,
        onRefresh = { viewModel.refreshNow(initialLoad = false, isManual = true) },
      )

      AppTab.SETTINGS -> SettingsScreen(
        uiState = uiState,
        onThresholdChanged = viewModel::updateStormThreshold,
        onNotificationsToggled = viewModel::updateNotificationsEnabled,
        onIncludeGustsToggled = viewModel::updateIncludeGusts,
        onDarkThemeToggled = viewModel::updateDarkTheme,
        onAutoRefreshToggled = viewModel::updateAutoRefreshEnabled,
        onRefreshIntervalChanged = viewModel::updateAutoRefreshMinutes,
        onAlarmSoundToggled = viewModel::updateAlarmSoundEnabled,
        onAlarmSoundIdChanged = viewModel::updateAlarmSoundId,
        onPreviewAlarmSound = viewModel::previewAlarmSound,
        onCoatingAlertsToggled = viewModel::updateCoatingAlertsEnabled,
        onAdvanceHoursChanged = viewModel::updateAdvanceAlertHours,
        onSendTestAlert = { viewModel.sendTestStormAlert() },
      )
    }
  }
}
