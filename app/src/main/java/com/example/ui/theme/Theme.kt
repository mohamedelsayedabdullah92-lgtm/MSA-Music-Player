package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.AppThemeMode

private val DeckShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(26.dp),
)

object DeckTheme {
  val colors: DeckPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalDeckPalette.current
}

@Composable
fun CassetteDeckTheme(
  themeMode: AppThemeMode = AppThemeMode.DARK_GLASS,
  content: @Composable () -> Unit,
) {
  val palette = paletteFor(themeMode)
  val colorScheme =
    if (palette.isLight) {
      lightColorScheme(
        primary = palette.cyan,
        onPrimary = palette.onCyan,
        primaryContainer = palette.cyanDim,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.amber,
        onSecondary = palette.onCyan,
        tertiary = palette.emerald,
        onTertiary = palette.onCyan,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.cardBottom,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        outlineVariant = palette.borderBright,
        error = palette.crimson,
        onError = palette.onCyan,
      )
    } else {
      darkColorScheme(
        primary = palette.cyan,
        onPrimary = palette.onCyan,
        primaryContainer = palette.cyanDim,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.amber,
        onSecondary = palette.onCyan,
        tertiary = palette.emerald,
        onTertiary = palette.onCyan,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.cardBottom,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        outlineVariant = palette.borderBright,
        error = palette.crimson,
        onError = palette.onCyan,
      )
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = palette.isLight
      controller.isAppearanceLightNavigationBars = palette.isLight
    }
  }

  CompositionLocalProvider(LocalDeckPalette provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = DeckTypography,
      shapes = DeckShapes,
      content = content,
    )
  }
}
