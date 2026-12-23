package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassSociety
import com.example.data.model.CoatingAnalysis
import com.example.data.model.CoatingBrand
import com.example.data.model.CoatingCheckItem
import com.example.data.model.CoatingMethod
import com.example.data.model.CoatingOperation
import com.example.data.model.CoatingProfile
import com.example.data.model.CoatingStandardsReference
import com.example.data.model.CoatingStatus
import com.example.data.model.CoatingWindow
import com.example.data.model.HourlyCoatingEval
import com.example.data.model.RainRiskLevel
import com.example.data.model.WindRoseUtils
import com.example.ui.theme.LocalWindColors

@Composable
fun CoatingContent(
  analysis: CoatingAnalysis,
  steelTempOffsetC: Double,
  onSteelOffsetChanged: (Double) -> Unit,
  onBrandChanged: (String) -> Unit = {},
  onProfileChanged: (String) -> Unit = {},
  onMethodChanged: (String) -> Unit = {},
  onClassChanged: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  var activeOp by rememberSaveable { mutableStateOf(CoatingOperation.PAINTING) }
  var showStandardsGuide by rememberSaveable { mutableStateOf(false) }

  val current = analysis.current
  val currentStatus = analysis.overallStatusFor(activeOp)
  val checks = current.checksFor(activeOp)
  val upcomingRisk = analysis.upcomingRiskFor(activeOp)
  val windows = analysis.windowsFor(activeOp)
  val statusColor = coatingColor(currentStatus)
  val statusBg = coatingContainer(currentStatus)

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .widthIn(max = 680.dp),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // Operation switcher: Boya vs Raspa
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        CoatingOperation.entries.forEach { op ->
          val active = activeOp == op
          val opStatus = analysis.overallStatusFor(op)
          val opColor = coatingColor(opStatus)
          Surface(
            onClick = { activeOp = op },
            shape = RoundedCornerShape(14.dp),
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              width = if (active) 1.5.dp else 1.dp,
              color = if (active) opColor else windColors.cardBorder
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("coating_op_${op.name.lowercase()}")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(
                imageVector = if (op == CoatingOperation.PAINTING) Icons.Rounded.FormatPaint else Icons.Rounded.Hardware,
                contentDescription = op.label,
                tint = if (active) opColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.size(6.dp))
              Text(
                text = "${op.label} • ${opStatus.shortLabel}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (active) opColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }

    // Immediate Overall Verdict Card (Brand + Class + 6h Rain combined!)
    item {
      val rain = analysis.rainExpectation
      val reasons = buildList {
        addAll(current.reasonsFor(activeOp))
        if (rain.level == RainRiskLevel.RISK && none { it.startsWith("Yağış") }) {
          add("6 sa içinde yağmur (${rain.firstRainHourLabel ?: "yakın"})")
        }
      }
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("coating_hero_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.8.dp, statusColor.copy(alpha = 0.7f))
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = when (currentStatus) {
                  CoatingStatus.SUITABLE -> "${activeOp.label} İçin UYGUN"
                  CoatingStatus.CAUTION -> "${activeOp.label} İçin RİSKLİ"
                  CoatingStatus.UNSUITABLE -> "${activeOp.label} İçin UYGUN DEĞİL"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = statusColor
              )
              Text(
                text = "${analysis.brand.shortName} • ${analysis.classSociety.shortName} • Maks.%${analysis.effectiveMaxRhPercent} RH • ΔT≥+${fmt1(analysis.effectiveMinDewMarginC)}°C",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
            Surface(
              shape = RoundedCornerShape(50),
              color = statusBg,
              border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
            ) {
              Text(
                text = currentStatus.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = statusColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
              )
            }
          }

          Text(
            text = if (reasons.isEmpty()) {
              "Seçili ${analysis.brand.shortName} TDS ve ${analysis.classSociety.organization} kuralları karşılanıyor; önümüzdeki 6 saatte engelleyici yağış yok."
            } else {
              "Engel / Uyarı: ${reasons.joinToString(" • ")}"
            },
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = if (reasons.isEmpty()) windColors.calm else MaterialTheme.colorScheme.onSurface
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            MiniMetricBox(
              label = "ΔT (Sac−Çiğ)",
              value = "${fmt1(current.dewPointDeltaC)}°C",
              color = if (current.dewPointDeltaC >= analysis.effectiveMinDewMarginC) windColors.calm else if (current.dewPointDeltaC >= 1.5) windColors.caution else windColors.storm,
              modifier = Modifier.weight(1f)
            )
            MiniMetricBox(
              label = "Nem / Limit",
              value = "%${current.humidityPercent}/${analysis.effectiveMaxRhPercent}",
              color = if (current.humidityPercent <= analysis.effectiveMaxRhPercent - 5) {
                windColors.calm
              } else if (current.humidityPercent <= analysis.effectiveMaxRhPercent) {
                windColors.caution
              } else {
                windColors.storm
              },
              modifier = Modifier.weight(1f)
            )
            MiniMetricBox(
              label = "Yağış (6 sa)",
              value = "%${rain.maxProbabilityNext6h}",
              color = when (rain.level) {
                RainRiskLevel.CLEAR -> windColors.calm
                RainRiskLevel.CAUTION -> windColors.caution
                RainRiskLevel.RISK -> windColors.storm
              },
              modifier = Modifier.weight(1f)
            )
          }
        }
      }
    }

    // Dedicated 6-Hour Rain & Curing Expectation Card
    item {
      val rain = analysis.rainExpectation
      val rainFg = when (rain.level) {
        RainRiskLevel.CLEAR -> windColors.calm
        RainRiskLevel.CAUTION -> windColors.caution
        RainRiskLevel.RISK -> windColors.storm
      }
      val rainBg = when (rain.level) {
        RainRiskLevel.CLEAR -> windColors.calmContainer
        RainRiskLevel.CAUTION -> windColors.cautionContainer
        RainRiskLevel.RISK -> windColors.stormContainer
      }
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("coating_rain_card"),
        shape = RoundedCornerShape(16.dp),
        color = rainBg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, rainFg.copy(alpha = 0.5f))
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.WaterDrop,
            contentDescription = "Yağmur beklentisi",
            tint = rainFg,
            modifier = Modifier.size(22.dp)
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = when (rain.level) {
                RainRiskLevel.CLEAR -> "Yağmur Beklentisi: TEMİZ (6 saat kuruma güvenli)"
                RainRiskLevel.CAUTION -> "Yağmur Beklentisi: DİKKAT (${fmt1(rain.totalRainNext6hMm)} mm)"
                RainRiskLevel.RISK -> "Yağmur Beklentisi: RİSKLİ (${fmt1(rain.totalRainNext6hMm)} mm)"
              },
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = rainFg
            )
            Text(
              text = rain.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }
      }
    }

    // Active Brand / Class Society / TDS Profile / Method Config Card
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, windColors.cardBorder)
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = "Klas Kuruluşu / Sörvey Kuralı",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ClassSociety.entries) { cls ->
              val sel = analysis.classSociety == cls
              Surface(
                onClick = { onClassChanged(cls.id) },
                shape = RoundedCornerShape(10.dp),
                color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else windColors.cardBorder),
                modifier = Modifier.testTag("coating_class_${cls.id}")
              ) {
                Text(
                  text = cls.shortName,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                  maxLines = 1
                )
              }
            }
          }
          Text(
            text = "${analysis.classSociety.organization} (${analysis.classSociety.code}): ${analysis.classSociety.surveyNote}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          HorizontalDivider(color = windColors.cardBorder)

          Text(
            text = "Üretici Marka (TDS / Karışım Sıcaklığı)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            CoatingBrand.entries.forEach { brand ->
              val sel = analysis.brand == brand
              Surface(
                onClick = { onBrandChanged(brand.id) },
                shape = RoundedCornerShape(10.dp),
                color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else windColors.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("coating_brand_${brand.id}")
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = brand.shortName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
          Text(
            text = "Karışım hedefi: ${analysis.brand.mixTempRangeText} • ${analysis.brand.windApproachNote}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          HorizontalDivider(color = windColors.cardBorder)

          Text(
            text = "Boya Kimyası & Maks. Bağıl Nem (RH) Sınırı",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CoatingProfile.entries) { profile ->
              val sel = analysis.profile == profile
              Surface(
                onClick = { onProfileChanged(profile.id) },
                shape = RoundedCornerShape(10.dp),
                color = if (sel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.secondary else windColors.cardBorder),
                modifier = Modifier.testTag("coating_profile_${profile.id}")
              ) {
                Text(
                  text = profile.shortLabel,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (sel) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                  maxLines = 1
                )
              }
            }
          }
          Text(
            text = "${analysis.profile.label} (Maks. %${analysis.profile.maxRhPercent} RH) • Örnek: ${analysis.profile.exampleProducts}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          if (activeOp == CoatingOperation.PAINTING) {
            HorizontalDivider(color = windColors.cardBorder)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Air,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = "Uygulama Yöntemi (Saha Rüzgar Sınırı)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              CoatingMethod.entries.forEach { method ->
                val sel = analysis.method == method
                Surface(
                  onClick = { onMethodChanged(method.id) },
                  shape = RoundedCornerShape(10.dp),
                  color = if (sel) windColors.calmContainer else MaterialTheme.colorScheme.background,
                  border = BorderStroke(1.dp, if (sel) windColors.calm else windColors.cardBorder),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("coating_method_${method.id}")
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                  ) {
                    Text(
                      text = method.label,
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = if (sel) windColors.calm else MaterialTheme.colorScheme.onSurface,
                      maxLines = 1
                    )
                    Text(
                      text = "Sınır ≤ ${method.stopWindKnots.toInt()} ktn",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
            Text(
              text = analysis.method.fieldNote,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }

    // Upcoming Risk Warning Banner (1..4 hours ahead)
    if (upcomingRisk != null) {
      item {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("coating_risk_banner"),
          shape = RoundedCornerShape(16.dp),
          color = windColors.stormContainer,
          border = BorderStroke(1.2.dp, windColors.storm.copy(alpha = 0.65f))
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = "Yaklaşan risk",
              tint = windColors.storm,
              modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${upcomingRisk.hoursAhead} saat sonra ${upcomingRisk.operation.label} riski (${upcomingRisk.hourLabel})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = windColors.storm
              )
              Text(
                text = "Neden: ${upcomingRisk.primaryReason}. Açık yüzey işlerini bu saatten önce güvene alın.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
          }
        }
      }
    }

    // Upcoming Risk Warning Banner removed duplicate hero card below

    // Best Work Windows Card
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, windColors.cardBorder)
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.Schedule,
              contentDescription = null,
              tint = windColors.calm,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "24 Saatte En Uygun ${activeOp.label} Pencereleri",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
          }
          if (windows.isEmpty()) {
            Text(
              text = "Önümüzdeki 24 saatte kesintisiz tamamen uygun saat bulunamadı. Aşağıdaki saatlik tabloda koşullu saatleri inceleyin.",
              style = MaterialTheme.typography.bodySmall,
              color = windColors.caution
            )
          } else {
            windows.take(3).forEach { w ->
              WindowChipRow(window = w)
            }
          }
        }
      }
    }

    // Steel Surface Temperature Offset Presets
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, windColors.cardBorder)
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.Thermostat,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "Sac Yüzey Sıcaklığı Farkı",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
          }
          Text(
            text = "Kızılötesi termometre ölçümüne göre seçin (Hava ${fmt1(current.airTempC)}°C → Sac ${fmt1(current.steelTempC)}°C).",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          val presets = listOf(
            -2.0 to "Gölge -2°",
            0.0 to "Hava 0°",
            4.0 to "Güneş +4°",
            8.0 to "Koyu Sac +8°",
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            presets.forEach { (offset, label) ->
              val selected = steelTempOffsetC == offset
              Surface(
                onClick = { onSteelOffsetChanged(offset) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                  1.dp,
                  if (selected) MaterialTheme.colorScheme.primary else windColors.cardBorder
                ),
                modifier = Modifier
                  .weight(1f)
                  .testTag("steel_offset_${offset.toInt()}")
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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

    // 5-Criteria Checklist
    item {
      Text(
        text = "Teknik Kontrol Kriterleri (${activeOp.label})",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 4.dp)
      )
    }

    items(checks, key = { it.title }) { item ->
      CoatingCheckRow(item = item)
    }

    // Expandable Brand TDS & 9 Class Societies Reference Guide
    item {
      Surface(
        onClick = { showStandardsGuide = !showStandardsGuide },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("coating_standards_toggle"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
              Icon(
                imageVector = Icons.Rounded.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
              )
              Column {
                Text(
                  text = "Marka TDS & Klas Kuruluşları Rehberi",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "Jotun, Hempel, International + 9 Klas (IMO, IACS, TL dahil)",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            Icon(
              imageVector = if (showStandardsGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
              contentDescription = "Rehberi aç veya kapat",
              tint = MaterialTheme.colorScheme.primary
            )
          }

          AnimatedVisibility(visible = showStandardsGuide) {
            Column(
              modifier = Modifier.padding(top = 12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Text(
                text = "Marka Bazlı Atmosferik Koşul Özeti",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
              )
              CoatingBrand.entries.forEach { b ->
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.background,
                  border = BorderStroke(1.dp, windColors.cardBorder)
                ) {
                  Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                  ) {
                    Text(
                      text = "${b.displayName} • Karışım: ${b.mixTempRangeText}",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                      text = "• Çiğ noktası: Sac sıcaklığı ≥ +3°C (ISO 8502-4)\n" +
                        "• ${b.standardRhText}\n" +
                        "• ${b.sensitiveRhText}\n" +
                        "• Rüzgar: ${b.windApproachNote}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "Klas Kuruluşları ve Resmi Boya Dokümanları",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
              )
              CoatingStandardsReference.CLASS_GUIDES.forEach { guide ->
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.background,
                  border = BorderStroke(1.dp, windColors.cardBorder)
                ) {
                  Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                  ) {
                    Text(
                      text = "${guide.organization} — ${guide.code}",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                      text = guide.scope,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // 24-Hour Suitability Timeline
    item {
      Text(
        text = "24 Saatlik Boya & Raspa Takvimi",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 6.dp)
      )
    }

    items(analysis.hourly, key = { "coat_${it.point.isoTime}" }) { ev ->
      HourlyCoatingRow(eval = ev, focusOp = activeOp)
    }

    item {
      Text(
        text = "Referans: IMO PSPC (MSC.215/288), IACS Rec.87/SC223, ISO 8502-4, Türk Loydu ve Jotun/Hempel/International TDS limitleri. Uygulama öncesi gerçek sac sıcaklığı ve bağıl nemi kalibre cihazla doğrulayın.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
      )
    }
  }
}

@Composable
private fun MiniMetricBox(
  label: String,
  value: String,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, windColors.cardBorder)
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = color
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun WindowChipRow(window: CoatingWindow) {
  val windColors = LocalWindColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(windColors.calmContainer.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(
        imageVector = Icons.Rounded.CheckCircle,
        contentDescription = null,
        tint = windColors.calm,
        modifier = Modifier.size(16.dp)
      )
      Text(
        text = if (window.startsNow) {
          "Şimdi – ${window.endHour} (${window.startDay})"
        } else {
          "${window.startHour} – ${window.endHour} (${window.startDay})"
        },
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface
      )
    }
    Text(
      text = "${window.hoursCount} saat uygun",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = windColors.calm
    )
  }
}

@Composable
private fun CoatingCheckRow(item: CoatingCheckItem) {
  val windColors = LocalWindColors.current
  val fg = coatingColor(item.status)
  val bg = coatingContainer(item.status)
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, if (item.status == CoatingStatus.SUITABLE) windColors.cardBorder else fg.copy(alpha = 0.45f))
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(10.dp)
          .background(fg, CircleShape)
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = "${item.note} • Hedef: ${item.targetText}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg
      ) {
        Text(
          text = item.valueText,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = fg,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
      }
    }
  }
}

@Composable
private fun HourlyCoatingRow(
  eval: HourlyCoatingEval,
  focusOp: CoatingOperation,
) {
  val windColors = LocalWindColors.current
  val focusStatus = eval.statusFor(focusOp)
  val focusColor = coatingColor(focusStatus)
  val reasons = eval.reasonsFor(focusOp)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = if (focusStatus == CoatingStatus.UNSUITABLE) {
      windColors.stormContainer.copy(alpha = 0.45f)
    } else {
      MaterialTheme.colorScheme.surface
    },
    border = BorderStroke(
      1.dp,
      if (focusStatus == CoatingStatus.UNSUITABLE) windColors.storm.copy(alpha = 0.4f) else windColors.cardBorder
    )
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Column(modifier = Modifier.widthIn(min = 48.dp)) {
            Text(
              text = eval.point.hourLabel,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = eval.point.dayLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Text(
            text = "ΔT ${fmt1(eval.dewPointDeltaC)}° • %${eval.humidityPercent} • ${WindRoseUtils.formatKnots(eval.point.speedKnots)} ktn",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          CompactStatusChip("Boya", eval.paintingStatus)
          CompactStatusChip("Raspa", eval.blastingStatus)
        }
      }
      if (reasons.isNotEmpty()) {
        Text(
          text = reasons.joinToString(" • "),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
          color = focusColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun CompactStatusChip(label: String, status: CoatingStatus) {
  val fg = coatingColor(status)
  val bg = coatingContainer(status)
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = bg
  ) {
    Text(
      text = if (status == CoatingStatus.SUITABLE) "$label ✓" else "$label !",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = fg,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
    )
  }
}

@Composable
private fun coatingColor(status: CoatingStatus): Color {
  val wc = LocalWindColors.current
  return when (status) {
    CoatingStatus.SUITABLE -> wc.calm
    CoatingStatus.CAUTION -> wc.caution
    CoatingStatus.UNSUITABLE -> wc.storm
  }
}

@Composable
private fun coatingContainer(status: CoatingStatus): Color {
  val wc = LocalWindColors.current
  return when (status) {
    CoatingStatus.SUITABLE -> wc.calmContainer
    CoatingStatus.CAUTION -> wc.cautionContainer
    CoatingStatus.UNSUITABLE -> wc.stormContainer
  }
}

private fun fmt1(v: Double): String = String.format(java.util.Locale.US, "%.1f", v)
