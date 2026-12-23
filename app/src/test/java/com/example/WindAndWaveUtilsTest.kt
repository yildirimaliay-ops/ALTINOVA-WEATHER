package com.example

import com.example.data.model.AlertLevel
import com.example.data.model.AltinovaStations
import com.example.data.model.ClassSociety
import com.example.data.model.CoatingBrand
import com.example.data.model.CoatingEvaluator
import com.example.data.model.CoatingMethod
import com.example.data.model.CoatingOperation
import com.example.data.model.CoatingProfile
import com.example.data.model.CoatingStandardsReference
import com.example.data.model.CoatingStatus
import com.example.data.model.RainRiskLevel
import com.example.data.model.HourlyWindPoint
import com.example.data.model.StormForecastUtils
import com.example.data.model.WaveRiskUtils
import com.example.data.model.WindReading
import com.example.data.model.WindRoseUtils
import com.example.sensors.normalizeAzimuth
import com.example.sensors.shortestAngleDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WindAndWaveUtilsTest {

  @Test
  fun shortestAngleDelta_handlesNorthWrapAround() {
    assertEquals(2f, shortestAngleDelta(359f, 1f), 0.001f)
    assertEquals(-2f, shortestAngleDelta(1f, 359f), 0.001f)
    assertEquals(90f, shortestAngleDelta(0f, 90f), 0.001f)
    assertEquals(-90f, shortestAngleDelta(90f, 0f), 0.001f)
  }

  @Test
  fun normalizeAzimuth_keepsValuesWithin360() {
    assertEquals(350f, normalizeAzimuth(-10f), 0.001f)
    assertEquals(5f, normalizeAzimuth(365f), 0.001f)
    assertEquals(0f, normalizeAzimuth(360f), 0.001f)
  }

  @Test
  fun waveRiskUtils_mapsDouglasSeaStateAndWindyEmbed() {
    assertEquals(AlertLevel.CALM, WaveRiskUtils.alertLevelForWave(0.15))
    assertEquals(AlertLevel.CAUTION, WaveRiskUtils.alertLevelForWave(0.75))
    assertEquals(AlertLevel.STORM, WaveRiskUtils.alertLevelForWave(1.50))

    val embedUrl = WaveRiskUtils.buildWindyEmbedUrl(40.7221, 29.4905, "waves", "ecmwf", 10)
    assertTrue(embedUrl.contains("embed2.html"))
    assertTrue(embedUrl.contains("overlay=waves"))
    assertTrue(embedUrl.contains("zoom=10"))
  }

  @Test
  fun windRoseUtils_mapsTurkishNamesAndFlowDirection() {
    assertEquals("YILDIZ", WindRoseUtils.turkishWindName(0.0))
    assertEquals("POYRAZ", WindRoseUtils.turkishWindName(45.0))
    assertEquals("LODOS", WindRoseUtils.turkishWindName(225.0))
    assertEquals(180f, WindRoseUtils.flowTowardDegrees(0.0), 0.001f)
  }

  @Test
  fun stormForecastUtils_detectsStormAtLeastOneHourAhead() {
    val ari = AltinovaStations.ALL.first()
    val hourly = listOf(
      HourlyWindPoint("2026-12-22T12:00", "12:00", "22.12", 18.0, 45.0, 22.0), // index 0 (now, ignored by minLeadHours=1)
      HourlyWindPoint("2026-12-22T13:00", "13:00", "22.12", 12.0, 45.0, 14.0), // +1h calm
      HourlyWindPoint("2026-12-22T14:00", "14:00", "22.12", 14.2, 50.0, 17.5), // +2h gust > 15
      HourlyWindPoint("2026-12-22T15:00", "15:00", "22.12", 19.0, 55.0, 23.0), // +3h sustained > 15
    )
    val reading = WindReading(
      station = ari,
      speedKnots = 9.0,
      directionDegrees = 45.0,
      gustKnots = 12.0,
      temperatureC = 14.0,
      humidityPercent = 65,
      pressureHpa = 1013.0,
      weatherCode = 2,
      updatedAtIso = "2026-12-22T12:00",
      hourlyForecast = hourly,
    )

    // With gusts included, triggers at +2h
    val withGust = StormForecastUtils.findUpcomingStorm(listOf(reading), thresholdKnots = 15.0, includeGusts = true, minLeadHours = 1, maxLeadHours = 4)
    assertNotNull(withGust)
    assertEquals(2, withGust?.hoursAhead)
    assertEquals("14:00", withGust?.point?.hourLabel)

    // Without gusts, triggers at +3h
    val sustainedOnly = StormForecastUtils.findUpcomingStorm(listOf(reading), thresholdKnots = 15.0, includeGusts = false, minLeadHours = 1, maxLeadHours = 4)
    assertNotNull(sustainedOnly)
    assertEquals(3, sustainedOnly?.hoursAhead)
    assertEquals("15:00", sustainedOnly?.point?.hourLabel)

    // Calm threshold returns null
    val none = StormForecastUtils.findUpcomingStorm(listOf(reading), thresholdKnots = 30.0, includeGusts = true, minLeadHours = 1, maxLeadHours = 4)
    assertNull(none)
  }

  @Test
  fun coatingEvaluator_evaluatesDewPointWindAndWindows() {
    val ari = AltinovaStations.ALL.first()
    val hourly = listOf(
      // h0: Ideal (T=20, RH=55, dew=10.7 => ΔT=9.3, wind=6)
      HourlyWindPoint("2026-12-22T10:00", "10:00", "22.12", 6.0, 45.0, 8.0, 0.0, 5, 20.0, 55, 10.7),
      // h1: Ideal
      HourlyWindPoint("2026-12-22T11:00", "11:00", "22.12", 8.0, 45.0, 10.0, 0.0, 10, 21.0, 58, 12.4),
      // h2: Wind 11.5 (Painting CAUTION, Blasting SUITABLE)
      HourlyWindPoint("2026-12-22T12:00", "12:00", "22.12", 11.5, 50.0, 13.0, 0.0, 10, 22.0, 55, 12.5),
      // h3: Rain & high RH (both UNSUITABLE)
      HourlyWindPoint("2026-12-22T13:00", "13:00", "22.12", 9.0, 50.0, 12.0, 1.2, 80, 16.0, 90, 14.3),
    )
    val reading = WindReading(
      station = ari,
      speedKnots = 6.0,
      directionDegrees = 45.0,
      gustKnots = 8.0,
      temperatureC = 20.0,
      humidityPercent = 55,
      pressureHpa = 1016.0,
      weatherCode = 1,
      updatedAtIso = "2026-12-22T10:00",
      hourlyForecast = hourly,
      dewPointC = 10.7,
    )

    val analysis = CoatingEvaluator.analyze(
      reading = reading,
      steelTempOffsetC = 0.0,
      brand = CoatingBrand.JOTUN,
      profile = CoatingProfile.STANDARD_EPOXY,
      method = CoatingMethod.AIRLESS_SPRAY,
    )
    assertEquals(CoatingStatus.SUITABLE, analysis.current.paintingStatus)
    assertEquals(CoatingStatus.SUITABLE, analysis.current.blastingStatus)
    // Standard Epoxy + Airless Spray: h0, h1, h2 (11.5 ktn <= 12 ktn) are ALL suitable!
    assertEquals(3, analysis.bestPaintWindow?.hoursCount)
    assertEquals(3, analysis.bestBlastWindow?.hoursCount)
    assertEquals(CoatingStatus.SUITABLE, analysis.hourly[2].paintingStatus)
    assertEquals(CoatingStatus.SUITABLE, analysis.hourly[2].blastingStatus)
    assertNotNull(analysis.upcomingPaintRisk)
    assertEquals(3, analysis.upcomingPaintRisk?.hoursAhead)
    assertEquals("13:00", analysis.upcomingPaintRisk?.hourLabel)

    // Cargo tank (Interline 9001, max RH 50%): RH 55% is immediately UNSUITABLE!
    val cargoAnalysis = CoatingEvaluator.analyze(
      reading = reading,
      steelTempOffsetC = 0.0,
      brand = CoatingBrand.INTERNATIONAL,
      profile = CoatingProfile.CARGO_TANK,
      method = CoatingMethod.AIRLESS_SPRAY,
    )
    assertEquals(CoatingStatus.UNSUITABLE, cargoAnalysis.current.paintingStatus)

    // Wind 17 ktn: Airless Spray stops (>15 ktn), Roller/Brush stays suitable (<=20 ktn)
    val windyPt = HourlyWindPoint("2026-12-22T14:00", "14:00", "22.12", 17.0, 45.0, 19.0, 0.0, 0, 22.0, 55, 12.5)
    val sprayEval = CoatingEvaluator.evaluatePoint(windyPt, 22.0, 55, 12.5, 0.0, CoatingBrand.HEMPEL, CoatingProfile.STANDARD_EPOXY, CoatingMethod.AIRLESS_SPRAY)
    val rollerEval = CoatingEvaluator.evaluatePoint(windyPt, 22.0, 55, 12.5, 0.0, CoatingBrand.HEMPEL, CoatingProfile.STANDARD_EPOXY, CoatingMethod.ROLLER_BRUSH)
    assertEquals(CoatingStatus.UNSUITABLE, sprayEval.paintingStatus)
    assertEquals(CoatingStatus.SUITABLE, rollerEval.paintingStatus)

    // All 9 class societies selectable & reference list present (including Türk Loydu)
    assertEquals(9, ClassSociety.entries.size)
    assertEquals(9, CoatingStandardsReference.CLASS_GUIDES.size)
    assertTrue(CoatingStandardsReference.CLASS_GUIDES.any { it.organization.contains("Türk Loydu") })

    // 6-hour rain check: h0 is dry & suitable, BUT rain arrives at h3 (within 3h) -> overall verdict becomes UNSUITABLE!
    assertEquals(RainRiskLevel.RISK, analysis.rainExpectation.level)
    assertEquals(CoatingStatus.UNSUITABLE, analysis.overallStatusFor(CoatingOperation.PAINTING))
    assertEquals(ClassSociety.TURK_LOYDU, analysis.classSociety)
    assertEquals(50, cargoAnalysis.effectiveMaxRhPercent)

    // Magnus formula sanity check: 20°C, 50% RH ≈ 9.3°C
    assertEquals(9.3, CoatingEvaluator.calculateDewPointC(20.0, 50), 0.3)
  }
}
