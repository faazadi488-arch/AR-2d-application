package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
  primary = CoralPrimary,
  onPrimary = Color.White,
  primaryContainer = CoralContainer,
  onPrimaryContainer = Color(0xFFFFDAD2),
  secondary = MintSecondary,
  onSecondary = Color(0xFF042622),
  secondaryContainer = MintContainer,
  onSecondaryContainer = Color(0xFFA7F3D0),
  tertiary = SunGoldTertiary,
  onTertiary = Color(0xFF281F00),
  tertiaryContainer = GoldContainer,
  onTertiaryContainer = Color(0xFFFEF08A),
  background = StudioObsidian,
  onBackground = StudioOnDark,
  surface = StudioSurface,
  onSurface = StudioOnDark,
  surfaceVariant = StudioSurfaceVariant,
  onSurfaceVariant = StudioMuted,
  outline = StudioOutline,
  error = StudioError,
  onError = Color.White,
)

private val StudioLightColorScheme = lightColorScheme(
  primary = CoralPrimaryLight,
  onPrimary = Color.White,
  secondary = MintSecondaryLight,
  onSecondary = Color.White,
  tertiary = SunGoldTertiary,
  background = LightBackground,
  onBackground = LightOnSurface,
  surface = LightSurface,
  onSurface = LightOnSurface,
  surfaceVariant = LightSurfaceVariant,
  onSurfaceVariant = Color(0xFF5A566E),
)

private val StudioShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(26.dp),
  extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AR2DStudioTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = StudioTypography,
    shapes = StudioShapes,
    content = content,
  )
}
