package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

private val FolioDarkColorScheme = darkColorScheme(
  primary = FolioPrimaryBright,
  onPrimary = Color.White,
  primaryContainer = FolioPrimaryDark,
  onPrimaryContainer = FolioPrimaryLight,
  secondary = FolioCyanBright,
  onSecondary = Color(0xFF04222B),
  secondaryContainer = Color(0xFF0D2D3D),
  onSecondaryContainer = Color(0xFFA5F3FC),
  tertiary = FolioEmerald,
  onTertiary = Color(0xFF002114),
  background = FolioObsidianDark,
  onBackground = FolioInkDark,
  surface = FolioSurfaceDark,
  onSurface = FolioInkDark,
  surfaceVariant = FolioSurfaceVariantDark,
  onSurfaceVariant = FolioInkMutedDark,
  outline = FolioBorderDark,
  outlineVariant = Color(0xFF1A253D),
  error = Color(0xFFFB7185),
  onError = Color(0xFF4C0519)
)

private val FolioLightColorScheme = lightColorScheme(
  primary = FolioPrimary,
  onPrimary = Color.White,
  primaryContainer = FolioPrimaryLight,
  onPrimaryContainer = Color(0xFF1E1B4B),
  secondary = FolioCyan,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFCFFAFE),
  onSecondaryContainer = Color(0xFF083344),
  tertiary = FolioEmerald,
  onTertiary = Color.White,
  background = FolioPaperLight,
  onBackground = FolioInkLight,
  surface = FolioSurfaceLight,
  onSurface = FolioInkLight,
  surfaceVariant = FolioSurfaceVariantLight,
  onSurfaceVariant = FolioInkMutedLight,
  outline = FolioBorderLight,
  outlineVariant = Color(0xFFE5EAF4),
  error = Color(0xFFE11D48),
  onError = Color.White
)

val FolioShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(26.dp),
  extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun FolioPdfTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  content: @Composable () -> Unit
) {
  val isDark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }
  val colorScheme = if (isDark) FolioDarkColorScheme else FolioLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = FolioShapes,
    content = content
  )
}
