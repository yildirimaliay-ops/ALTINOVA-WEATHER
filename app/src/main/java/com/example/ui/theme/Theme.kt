package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertLevel

data class WindSemanticColors(
  val calm: Color,
  val calmContainer: Color,
  val caution: Color,
  val cautionContainer: Color,
  val storm: Color,
  val stormContainer: Color,
  val cardBorder: Color,
  val isDark: Boolean,
) {
  fun colorFor(level: AlertLevel): Color = when (level) {
    AlertLevel.CALM -> calm
    AlertLevel.CAUTION -> caution
    AlertLevel.STORM -> storm
  }

  fun containerFor(level: AlertLevel): Color = when (level) {
    AlertLevel.CALM -> calmContainer
    AlertLevel.CAUTION -> cautionContainer
    AlertLevel.STORM -> stormContainer
  }
}

val LocalWindColors = staticCompositionLocalOf {
  WindSemanticColors(
    calm = WindCalmTeal,
    calmContainer = WindCalmTealContainer,
    caution = WindCautionAmber,
    cautionContainer = WindCautionAmberContainer,
    storm = WindStormCoral,
    stormContainer = WindStormCoralContainer,
    cardBorder = OceanSurfaceBorder,
    isDark = true,
  )
}

private val MaritimeDarkColorScheme = darkColorScheme(
  primary = WindCalmTeal,
  onPrimary = Color(0xFF022022),
  primaryContainer = WindCalmTealContainer,
  onPrimaryContainer = Color(0xFF9DF2E9),
  secondary = SkyBlueAccent,
  onSecondary = Color(0xFF001C36),
  secondaryContainer = OceanSurfaceHigh,
  onSecondaryContainer = OceanTextPrimary,
  tertiary = WindCautionAmber,
  onTertiary = Color(0xFF281900),
  error = WindStormCoral,
  onError = Color.White,
  errorContainer = WindStormCoralContainer,
  onErrorContainer = Color(0xFFFFDAD6),
  background = OceanDeepBg,
  onBackground = OceanTextPrimary,
  surface = OceanSurface,
  onSurface = OceanTextPrimary,
  surfaceVariant = OceanSurfaceHigh,
  onSurfaceVariant = OceanTextSecondary,
  outline = OceanSurfaceBorder,
)

private val MaritimeLightColorScheme = lightColorScheme(
  primary = ChartPrimary,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFCCF0F4),
  onPrimaryContainer = Color(0xFF002024),
  secondary = Color(0xFF1565C0),
  onSecondary = Color.White,
  secondaryContainer = ChartSurfaceHigh,
  onSecondaryContainer = ChartTextPrimary,
  tertiary = ChartCautionAmber,
  onTertiary = Color.White,
  error = ChartStormRed,
  onError = Color.White,
  errorContainer = Color(0xFFFFE5E6),
  onErrorContainer = Color(0xFF5A0007),
  background = ChartBg,
  onBackground = ChartTextPrimary,
  surface = ChartSurface,
  onSurface = ChartTextPrimary,
  surfaceVariant = ChartSurfaceHigh,
  onSurfaceVariant = ChartTextSecondary,
  outline = ChartSurfaceBorder,
)

private val AltinovaShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AltinovaRuzgarTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) MaritimeDarkColorScheme else MaritimeLightColorScheme
  val semanticColors = if (darkTheme) {
    WindSemanticColors(
      calm = WindCalmTeal,
      calmContainer = WindCalmTealContainer,
      caution = WindCautionAmber,
      cautionContainer = WindCautionAmberContainer,
      storm = WindStormCoral,
      stormContainer = WindStormCoralContainer,
      cardBorder = OceanSurfaceBorder,
      isDark = true,
    )
  } else {
    WindSemanticColors(
      calm = ChartPrimary,
      calmContainer = Color(0xFFD6F2F4),
      caution = ChartCautionAmber,
      cautionContainer = Color(0xFFFFF0D4),
      storm = ChartStormRed,
      stormContainer = Color(0xFFFFE3E5),
      cardBorder = ChartSurfaceBorder,
      isDark = false,
    )
  }

  CompositionLocalProvider(LocalWindColors provides semanticColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AltinovaTypography,
      shapes = AltinovaShapes,
      content = content,
    )
  }
}
