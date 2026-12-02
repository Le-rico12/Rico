package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.AccentPreset
import com.example.data.model.DarkModePreset

@Immutable
data class VesperExtendedColors(
  val isDark: Boolean,
  val outgoingBubble: Color,
  val onOutgoingBubble: Color,
  val incomingBubble: Color,
  val onIncomingBubble: Color,
  val encryptedBadgeBg: Color,
  val encryptedBadgeFg: Color,
  val subtleDivider: Color,
  val surfaceGlass: Color,
)

val LocalVesperColors = staticCompositionLocalOf {
  VesperExtendedColors(
    isDark = true,
    outgoingBubble = EmeraldContainer,
    onOutgoingBubble = Color(0xFFECFDF5),
    incomingBubble = ObsidianSurfaceHigh,
    onIncomingBubble = Color(0xFFE2E8F0),
    encryptedBadgeBg = Color(0xFF064E3B),
    encryptedBadgeFg = EmeraldGlow,
    subtleDivider = ObsidianOutline,
    surfaceGlass = Color(0xCC111720),
  )
}

@Composable
fun VesperTheme(
  darkModePreset: DarkModePreset = DarkModePreset.LIGHT,
  accentPreset: AccentPreset = AccentPreset.EMERALD,
  content: @Composable () -> Unit,
) {
  val isDark = darkModePreset != DarkModePreset.LIGHT

  val (accent, accentGlow, accentContainer, onAccentContainer) = when (accentPreset) {
    AccentPreset.EMERALD -> Quad(EmeraldPrimary, EmeraldGlow, EmeraldContainer, EmeraldOnContainer)
    AccentPreset.CYAN -> Quad(CyanPrimary, CyanGlow, CyanContainer, CyanOnContainer)
    AccentPreset.AMBER -> Quad(AmberPrimary, AmberGlow, AmberContainer, AmberOnContainer)
    AccentPreset.VIOLET -> Quad(VioletPrimary, VioletGlow, VioletContainer, VioletOnContainer)
  }

  val colorScheme: ColorScheme
  val extended: VesperExtendedColors

  if (isDark) {
    val (bg, surface, surfaceHigh, outline) = when (darkModePreset) {
      DarkModePreset.AMOLED -> Quad(AmoledBg, AmoledSurface, AmoledSurfaceHigh, AmoledOutline)
      DarkModePreset.MIDNIGHT_EMERALD -> Quad(MidnightBg, MidnightSurface, MidnightSurfaceHigh, MidnightOutline)
      else -> Quad(ObsidianBg, ObsidianSurface, ObsidianSurfaceHigh, ObsidianOutline)
    }

    colorScheme = darkColorScheme(
      primary = accent,
      onPrimary = Color(0xFF04130D),
      primaryContainer = accentContainer,
      onPrimaryContainer = onAccentContainer,
      secondary = accentGlow,
      onSecondary = Color(0xFF061611),
      secondaryContainer = surfaceHigh,
      onSecondaryContainer = Color(0xFFE2E8F0),
      tertiary = CyanGlow,
      background = bg,
      onBackground = Color(0xFFF1F5F9),
      surface = surface,
      onSurface = Color(0xFFF1F5F9),
      surfaceVariant = surfaceHigh,
      onSurfaceVariant = Color(0xFF94A3B8),
      outline = outline,
      outlineVariant = outline.copy(alpha = 0.55f),
      error = Color(0xFFF87171),
      onError = Color(0xFF2B0707),
    )

    extended = VesperExtendedColors(
      isDark = true,
      outgoingBubble = accentContainer,
      onOutgoingBubble = Color(0xFFF8FAFC),
      incomingBubble = surfaceHigh,
      onIncomingBubble = Color(0xFFE2E8F0),
      encryptedBadgeBg = accentContainer.copy(alpha = 0.75f),
      encryptedBadgeFg = accentGlow,
      subtleDivider = outline.copy(alpha = 0.65f),
      surfaceGlass = surface.copy(alpha = 0.92f),
    )
  } else {
    val lightPrimary = when (accentPreset) {
      AccentPreset.EMERALD -> Color(0xFF059669)
      AccentPreset.CYAN -> Color(0xFF0891B2)
      AccentPreset.AMBER -> Color(0xFFD97706)
      AccentPreset.VIOLET -> Color(0xFF7C3AED)
    }
    colorScheme = lightColorScheme(
      primary = lightPrimary,
      onPrimary = Color.White,
      primaryContainer = lightPrimary.copy(alpha = 0.12f),
      onPrimaryContainer = Color(0xFF0F172A),
      secondary = lightPrimary,
      onSecondary = Color.White,
      secondaryContainer = LightSurfaceHigh,
      onSecondaryContainer = Color(0xFF0F172A),
      background = LightBg,
      onBackground = Color(0xFF0F172A),
      surface = LightSurface,
      onSurface = Color(0xFF0F172A),
      surfaceVariant = LightSurfaceHigh,
      onSurfaceVariant = Color(0xFF475569),
      outline = Color(0xFFCBD5E1),
      outlineVariant = LightOutline,
      error = Color(0xFFDC2626),
      onError = Color.White,
    )

    extended = VesperExtendedColors(
      isDark = false,
      outgoingBubble = lightPrimary,
      onOutgoingBubble = Color.White,
      incomingBubble = LightSurfaceHigh,
      onIncomingBubble = Color(0xFF0F172A),
      encryptedBadgeBg = lightPrimary.copy(alpha = 0.12f),
      encryptedBadgeFg = lightPrimary,
      subtleDivider = LightOutline,
      surfaceGlass = LightSurface.copy(alpha = 0.96f),
    )
  }

  CompositionLocalProvider(LocalVesperColors provides extended) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = VesperTypography,
      content = content,
    )
  }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
