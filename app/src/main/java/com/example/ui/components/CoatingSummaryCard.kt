package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CoatingAnalysis
import com.example.data.model.CoatingOperation
import com.example.data.model.CoatingStatus
import com.example.data.model.RainRiskLevel
import com.example.ui.theme.LocalWindColors

@Composable
fun CoatingSummaryCard(
  analysis: CoatingAnalysis,
  onOpenCoating: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  val paintStatus = analysis.overallStatusFor(CoatingOperation.PAINTING)
  val blastStatus = analysis.overallStatusFor(CoatingOperation.BLASTING)
  val risk = analysis.upcomingPaintRisk ?: analysis.upcomingBlastRisk
  val rain = analysis.rainExpectation

  val accentColor = when {
    paintStatus == CoatingStatus.UNSUITABLE && blastStatus == CoatingStatus.UNSUITABLE -> windColors.storm
    paintStatus == CoatingStatus.UNSUITABLE || blastStatus == CoatingStatus.UNSUITABLE -> windColors.caution
    paintStatus == CoatingStatus.CAUTION || blastStatus == CoatingStatus.CAUTION -> windColors.caution
    else -> windColors.calm
  }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .clickable(onClick = onOpenCoating)
      .testTag("dashboard_coating_card"),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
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
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .background(accentColor.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.FormatPaint,
              contentDescription = "Boya ve raspa uygunluk",
              tint = accentColor,
              modifier = Modifier.size(20.dp)
            )
          }
          Column {
            Text(
              text = "Boya & Raspa Uygunluk",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "${analysis.brand.shortName} • ${analysis.classSociety.shortName} • Maks.%${analysis.effectiveMaxRhPercent} • ΔT ${String.format(java.util.Locale.US, "%.1f", analysis.current.dewPointDeltaC)}°C",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        Text(
          text = "Detay ›",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        CoatingQuickPill(
          label = "BOYA",
          status = paintStatus,
          modifier = Modifier.weight(1f)
        )
        CoatingQuickPill(
          label = "RASPA",
          status = blastStatus,
          modifier = Modifier.weight(1f)
        )
      }

      val bestPaint = analysis.bestPaintWindow
      if (rain.level == RainRiskLevel.RISK) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(windColors.stormContainer.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = windColors.storm,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = rain.message,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      } else if (risk != null) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(windColors.cautionContainer.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = windColors.caution,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = "${risk.hoursAhead} sa sonra (${risk.hourLabel}) ${risk.operation.label} riski: ${risk.primaryReason}",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      } else if (bestPaint != null) {
        Text(
          text = "Yağış yok (6 sa) • En uygun boya: ${bestPaint.startHour}–${bestPaint.endHour} (${bestPaint.hoursCount} sa)",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
          color = windColors.calm
        )
      }
    }
  }
}

@Composable
private fun CoatingQuickPill(
  label: String,
  status: CoatingStatus,
  modifier: Modifier = Modifier,
) {
  val windColors = LocalWindColors.current
  val fg: Color
  val bg: Color
  when (status) {
    CoatingStatus.SUITABLE -> {
      fg = windColors.calm
      bg = windColors.calmContainer
    }
    CoatingStatus.CAUTION -> {
      fg = windColors.caution
      bg = windColors.cautionContainer
    }
    CoatingStatus.UNSUITABLE -> {
      fg = windColors.storm
      bg = windColors.stormContainer
    }
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = bg,
    border = BorderStroke(1.dp, fg.copy(alpha = 0.4f))
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 9.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
        color = fg
      )
    }
  }
}
