package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
data class MuseExtendedColors(
  val httpSuccess: Color,
  val httpRedirect: Color,
  val httpError: Color,
  val codeSurface: Color,
  val userBubbleBg: Color,
  val userBubbleFg: Color,
  val assistantBubbleBg: Color,
  val assistantBubbleFg: Color,
  val cardWhite: Color,
  val disabledBlue: Color,
  val softDivider: Color,
  val toggleOffGray: Color,
)

val LocalMuseExtendedColors = staticCompositionLocalOf {
  MuseExtendedColors(
    httpSuccess = LightHttpSuccess,
    httpRedirect = LightHttpRedirect,
    httpError = LightHttpError,
    codeSurface = LightCodeSurface,
    userBubbleBg = Color(0xFF3B3E47),
    userBubbleFg = Color(0xFFFFFFFF),
    assistantBubbleBg = Color(0xFFEFEBF3),
    assistantBubbleFg = Color(0xFF111214),
    cardWhite = Color(0xFFFFFFFF),
    disabledBlue = Color(0xFFA8CAF7),
    softDivider = Color(0xFFEAE5EE),
    toggleOffGray = Color(0xFF53565F),
  )
}

private val MuseDarkColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceLowest,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
  )

private val MuseLightColorScheme =
  lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceLowest,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
  )

val MuseShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
  )

@Composable
fun MuseTheme(
  themeMode: String = "system",
  chatThemeKey: String = "default",
  content: @Composable () -> Unit,
) {
  val darkTheme =
    when (themeMode.lowercase()) {
      "dark" -> true
      "light" -> false
      else -> isSystemInDarkTheme()
    }
  val userBubbleBgLight = when (chatThemeKey.lowercase()) {
    "blue" -> Color(0xFF0064E0)
    "charcoal" -> Color(0xFF23252A)
    "taupe" -> Color(0xFF7B6D65)
    "sky" -> Color(0xFF3E84C9)
    "lavender" -> Color(0xFF7B63D6)
    "pink", "rose" -> Color(0xFFC23B6C)
    "peach" -> Color(0xFFD96432)
    "sage" -> Color(0xFF2B6F56)
    else -> Color(0xFF3B3E47)
  }
  val colorScheme = if (darkTheme) MuseDarkColorScheme else MuseLightColorScheme
  val extendedColors =
    if (darkTheme) {
      MuseExtendedColors(
        httpSuccess = DarkHttpSuccess,
        httpRedirect = DarkHttpRedirect,
        httpError = DarkHttpError,
        codeSurface = DarkCodeSurface,
        userBubbleBg = if (chatThemeKey.lowercase() == "default") Color(0xFF2E89FF) else userBubbleBgLight,
        userBubbleFg = Color(0xFFFFFFFF),
        assistantBubbleBg = Color(0xFF22242B),
        assistantBubbleFg = Color(0xFFF3F4F6),
        cardWhite = Color(0xFF1A1B1F),
        disabledBlue = Color(0xFF1E3A5F),
        softDivider = Color(0xFF2B2E36),
        toggleOffGray = Color(0xFF4A4E59),
      )
    } else {
      MuseExtendedColors(
        httpSuccess = LightHttpSuccess,
        httpRedirect = LightHttpRedirect,
        httpError = LightHttpError,
        codeSurface = LightCodeSurface,
        userBubbleBg = userBubbleBgLight,
        userBubbleFg = Color(0xFFFFFFFF),
        assistantBubbleBg = Color(0xFFEFEBF3),
        assistantBubbleFg = Color(0xFF111214),
        cardWhite = Color(0xFFFFFFFF),
        disabledBlue = LightPrimaryDisabled,
        softDivider = LightOutlineVariant,
        toggleOffGray = Color(0xFF53565F),
      )
    }

  CompositionLocalProvider(LocalMuseExtendedColors provides extendedColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = MuseShapes,
      content = content,
    )
  }
}

val MaterialTheme.museColors: MuseExtendedColors
  @Composable
  get() = LocalMuseExtendedColors.current

