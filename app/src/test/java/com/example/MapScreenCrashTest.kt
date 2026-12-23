package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.model.AltinovaStations
import com.example.data.model.HourlyWindPoint
import com.example.data.model.MgmReading
import com.example.data.model.MgmStatus
import com.example.data.model.WindReading
import com.example.ui.WindUiState
import com.example.ui.screens.MapScreen
import com.example.ui.theme.AltinovaRuzgarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MapScreenCrashTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun mapScreen_renders_and_switches_layers_and_zooms_without_crash() {
    val sampleReadings = AltinovaStations.ALL.mapIndexed { idx, st ->
      WindReading(
        station = st,
        speedKnots = 12.0 + idx * 2.0,
        directionDegrees = 45.0,
        gustKnots = 18.0 + idx,
        temperatureC = 14.5,
        humidityPercent = 68,
        pressureHpa = 1014.0,
        weatherCode = 2,
        updatedAtIso = "2026-12-21T14:00",
        hourlyForecast = listOf(
          HourlyWindPoint("2026-12-21T14:00", "14:00", "21.12", 14.0, 45.0, 20.0)
        )
      )
    }
    val state = WindUiState(
      readings = sampleReadings,
      selectedStationId = sampleReadings.first().station.id,
      mgmStatus = MgmStatus.Success(
        MgmReading(
          stationLabel = "MGM Altınova",
          merkezId = 97701,
          speedKnots = 13.5,
          speedKmh = 25.0,
          directionDegrees = 40.0,
          temperatureC = 14.0,
          humidityPercent = 70,
          pressureHpa = 1015.0,
          conditionCode = "PB",
          conditionText = "Parçalı Bulutlu",
          updatedClockTr = "14:00"
        )
      ),
      isLoading = false,
    )

    composeTestRule.setContent {
      AltinovaRuzgarTheme(darkTheme = true) {
        MapScreen(
          uiState = state,
          onSelectStation = {},
          onRefresh = {},
          onInspectGauge = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    // Open station detail sheet from compact chip and close via action button
    composeTestRule.onNodeWithTag("map_station_summary_chip").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("map_selected_station_card").assertExists()
    composeTestRule.onNodeWithTag("map_open_gauge_button").performClick()
    composeTestRule.waitForIdle()

    // Test zoom controls on unobstructed map
    composeTestRule.onNodeWithTag("map_zoom_in_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("map_zoom_out_button").performClick()
    composeTestRule.waitForIdle()

    // Open collapsible Katmanlar sheet and switch layers + zoom presets
    composeTestRule.onNodeWithTag("map_layers_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("map_layer_dark").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("map_layer_standard").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("map_layer_satellite").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("zoom_preset_gulf").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("map_layers_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("zoom_preset_region").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("map_layers_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("zoom_preset_ari").performClick()
    composeTestRule.waitForIdle()
  }
}
