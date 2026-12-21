package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class BlueprintExtendedColors(
  val gridLine: Color,
  val isDarkStudio: Boolean,
  val codeSurface: Color,
  val success: Color,
  val successContainer: Color,
  val warning: Color,
  val warningContainer: Color,
)

val LocalBlueprintColors = staticCompositionLocalOf {
  BlueprintExtendedColors(
    gridLine = BlueprintGridLine,
    isDarkStudio = true,
    codeSurface = BlueprintNavyDeep,
    success = PcbEmerald,
    successContainer = PcbEmeraldContainer,
    warning = SignalAmber,
    warningContainer = SignalAmberContainer,
  )
}

private val BlueprintDarkColorScheme = darkColorScheme(
  primary = BlueprintCyan,
  onPrimary = BlueprintOnCyan,
  primaryContainer = BlueprintCyanContainer,
  onPrimaryContainer = BlueprintCyanBright,
  secondary = PcbEmerald,
  onSecondary = BlueprintOnCyan,
  secondaryContainer = PcbEmeraldContainer,
  onSecondaryContainer = Color(0xFFA7F3D0),
  tertiary = SignalAmber,
  onTertiary = BlueprintOnCyan,
  tertiaryContainer = SignalAmberContainer,
  onTertiaryContainer = Color(0xFFFDE68A),
  error = TraceCoral,
  onError = Color(0xFF4C0519),
  errorContainer = TraceCoralContainer,
  onErrorContainer = Color(0xFFFFE4E6),
  background = BlueprintNavyDeep,
  onBackground = BlueprintTextPrimary,
  surface = BlueprintNavy,
  onSurface = BlueprintTextPrimary,
  surfaceVariant = BlueprintSurface,
  onSurfaceVariant = BlueprintTextSecondary,
  surfaceContainerLow = BlueprintNavy,
  surfaceContainer = BlueprintSurface,
  surfaceContainerHigh = BlueprintSurfaceElevated,
  surfaceContainerHighest = BlueprintSurfaceHighest,
  outline = BlueprintOutline,
  outlineVariant = Color(0xFF1D3250),
)

private val BlueprintLightColorScheme = lightColorScheme(
  primary = DraftsmanBlue,
  onPrimary = Color.White,
  primaryContainer = DraftsmanBlueContainer,
  onPrimaryContainer = Color(0xFF063B5C),
  secondary = Color(0xFF059669),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFD1FAE5),
  onSecondaryContainer = Color(0xFF064E3B),
  tertiary = Color(0xFFD97706),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFEF3C7),
  onTertiaryContainer = Color(0xFF78350F),
  error = Color(0xFFE11D48),
  onError = Color.White,
  errorContainer = Color(0xFFFFE4E6),
  onErrorContainer = Color(0xFF881337),
  background = DraftsmanBg,
  onBackground = DraftsmanTextPrimary,
  surface = DraftsmanSurface,
  onSurface = DraftsmanTextPrimary,
  surfaceVariant = DraftsmanSurfaceVariant,
  onSurfaceVariant = DraftsmanTextSecondary,
  surfaceContainerLow = DraftsmanSurface,
  surfaceContainer = Color(0xFFEDF2FA),
  surfaceContainerHigh = DraftsmanSurfaceVariant,
  surfaceContainerHighest = Color(0xFFD7E3F3),
  outline = DraftsmanOutline,
  outlineVariant = Color(0xFFD6E3F0),
)

private val BlueprintShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun BlueprintTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) BlueprintDarkColorScheme else BlueprintLightColorScheme
  val extendedColors = if (darkTheme) {
    BlueprintExtendedColors(
      gridLine = BlueprintGridLine,
      isDarkStudio = true,
      codeSurface = BlueprintNavyDeep,
      success = PcbEmerald,
      successContainer = PcbEmeraldContainer,
      warning = SignalAmber,
      warningContainer = SignalAmberContainer,
    )
  } else {
    BlueprintExtendedColors(
      gridLine = DraftsmanGridLine,
      isDarkStudio = false,
      codeSurface = Color(0xFF0E1B2E),
      success = Color(0xFF059669),
      successContainer = Color(0xFFD1FAE5),
      warning = Color(0xFFD97706),
      warningContainer = Color(0xFFFEF3C7),
    )
  }

  CompositionLocalProvider(LocalBlueprintColors provides extendedColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = BlueprintTypography,
      shapes = BlueprintShapes,
      content = content,
    )
  }
}
