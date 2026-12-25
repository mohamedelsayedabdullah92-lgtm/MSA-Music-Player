package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.AppThemeMode

@Immutable
data class DeckPalette(
  val mode: AppThemeMode,
  val isLight: Boolean,
  val supportsArtworkBackdrop: Boolean,
  val background: Color,
  val bgGradientTop: Color,
  val bgGradientMid: Color,
  val bgGradientBottom: Color,
  val backdropScrimTop: Color,
  val backdropScrimMid: Color,
  val backdropScrimBottom: Color,
  val showAuroraOrbs: Boolean,
  val auroraPrimary: Color,
  val auroraSecondary: Color,
  val auroraWarm: Color,
  val surface: Color,
  val navGlassFill: Color,
  val cardTop: Color,
  val cardBottom: Color,
  val cardTail: Color,
  val cardTopHighlight: Color,
  val cardBottomRim: Color,
  val cardEdgeSoft: Color,
  val cardGlint: Color,
  val wellTop: Color,
  val wellBottom: Color,
  val wellBorder: Color,
  val wellEmptySegment: Color,
  val border: Color,
  val borderBright: Color,
  val chipInactiveFill: Color,
  val chipInactiveBorder: Color,
  val rowGlassFill: Color,
  val rowGlassBorder: Color,
  val dialogBg: Color,
  val inputFocusedFill: Color,
  val inputUnfocusedFill: Color,
  val faderRail: Color,
  val faderKnobTop: Color,
  val faderKnobBottom: Color,
  // Harmonized 2-accent luxury palette + analogous indigo for spatial effects
  val cyan: Color,       // Primary accent (Glacier Cyan / Ocean Blue)
  val onCyan: Color,
  val cyanDim: Color,
  val cyanGlow: Color,
  val amber: Color,      // Secondary warm accent (Champagne Gold)
  val amberGlow: Color,
  val emerald: Color,    // Analogous spatial accent (Periwinkle / Sky Indigo — harmonized with cyan!)
  val crimson: Color,    // Subtle overload / destructive coral-rose
  val violet: Color,     // Harmonized soft indigo for Echo
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
)

// Unified Deep Navy + Cyan — calm layered surfaces, subtle hairlines, limited Champagne Amber cues
val DarkGlassPalette = DeckPalette(
  mode = AppThemeMode.DARK_GLASS,
  isLight = false,
  supportsArtworkBackdrop = true,
  background = Color(0xFF081120),
  bgGradientTop = Color(0xFF0C182D),
  bgGradientMid = Color(0xFF091324),
  bgGradientBottom = Color(0xFF060D19),
  backdropScrimTop = Color(0xAD091324),
  backdropScrimMid = Color(0xC2081120),
  backdropScrimBottom = Color(0xD6060D19),
  showAuroraOrbs = false,
  auroraPrimary = Color(0x1A38BDF8),
  auroraSecondary = Color(0x140EA5E9),
  auroraWarm = Color.Transparent,
  surface = Color(0xFF0E1A2E),
  navGlassFill = Color(0xE6081120),
  cardTop = Color(0xD9122138),
  cardBottom = Color(0xCC0F1C31),
  cardTail = Color(0xC20C172A),
  cardTopHighlight = Color(0x1FFFFFFF),
  cardBottomRim = Color(0x1438BDF8),
  cardEdgeSoft = Color(0x0DFFFFFF),
  cardGlint = Color(0x1AFFFFFF),
  wellTop = Color(0xCC091322),
  wellBottom = Color(0xE0070F1C),
  wellBorder = Color(0x1AFFFFFF),
  wellEmptySegment = Color(0x45223552),
  border = Color(0xFF1F324D),
  borderBright = Color(0xFF334E73),
  chipInactiveFill = Color(0x80101D33),
  chipInactiveBorder = Color(0x1AFFFFFF),
  rowGlassFill = Color(0x99111E34),
  rowGlassBorder = Color(0x16FFFFFF),
  dialogBg = Color(0xF5101D31),
  inputFocusedFill = Color(0x990D182B),
  inputUnfocusedFill = Color(0x800A1424),
  faderRail = Color(0x8020324C),
  faderKnobTop = Color(0xFFE2E8F0),
  faderKnobBottom = Color(0xFF94A3B8),
  cyan = Color(0xFF38BDF8),     // Primary Sky Cyan
  onCyan = Color(0xFF04131E),
  cyanDim = Color(0xFF0C4A6E),
  cyanGlow = Color(0x3338BDF8),
  amber = Color(0xFFF5C451),    // Limited Alert / Active Cue (connection dot & LOUD only)
  amberGlow = Color(0x26F5C451),
  emerald = Color(0xFF7DD3FC),  // Soft Ice Sky (harmonized with cyan)
  crimson = Color(0xFFFB7185),  // Destructive actions only
  violet = Color(0xFF60A5FA),   // Harmonized Soft Blue (Echo)
  textPrimary = Color(0xFFF1F5F9),
  textSecondary = Color(0xFFA8BACF),
  textMuted = Color(0xFF6D829C),
)

// True-Black AMOLED — zero waste light, surgical Glacier Cyan + soft Gold accents
val AmoledPalette = DeckPalette(
  mode = AppThemeMode.AMOLED,
  isLight = false,
  supportsArtworkBackdrop = true,
  background = Color(0xFF000000),
  bgGradientTop = Color(0xFF000000),
  bgGradientMid = Color(0xFF000000),
  bgGradientBottom = Color(0xFF000000),
  backdropScrimTop = Color(0x9E000000),
  backdropScrimMid = Color(0xBD000000),
  backdropScrimBottom = Color(0xD9000000),
  showAuroraOrbs = false,
  auroraPrimary = Color.Transparent,
  auroraSecondary = Color.Transparent,
  auroraWarm = Color.Transparent,
  surface = Color(0xFF000000),
  navGlassFill = Color(0xDC000000),
  cardTop = Color(0xD40A0D12),
  cardBottom = Color(0xCC050608),
  cardTail = Color(0xC4000000),
  cardTopHighlight = Color(0x2BFFFFFF),
  cardBottomRim = Color(0x2B38BDF8),
  cardEdgeSoft = Color(0x14FFFFFF),
  cardGlint = Color(0x24FFFFFF),
  wellTop = Color(0xCC000000),
  wellBottom = Color(0xDC000000),
  wellBorder = Color(0x2EFFFFFF),
  wellEmptySegment = Color(0xFF10151D),
  border = Color(0xFF1C2430),
  borderBright = Color(0xFF334155),
  chipInactiveFill = Color(0xB8080A0E),
  chipInactiveBorder = Color(0xFF1F2937),
  rowGlassFill = Color(0xA607090D),
  rowGlassBorder = Color(0xFF1C2430),
  dialogBg = Color(0xFF0A0C10),
  inputFocusedFill = Color(0xFF0B0F16),
  inputUnfocusedFill = Color(0xFF05070A),
  faderRail = Color(0xFF141A24),
  faderKnobTop = Color(0xFFCBD5E1),
  faderKnobBottom = Color(0xFF475569),
  cyan = Color(0xFF38BDF8),     // Glacier Cyan
  onCyan = Color(0xFF000000),
  cyanDim = Color(0xFF082F49),
  cyanGlow = Color(0x3338BDF8),
  amber = Color(0xFFFBBF24),    // Champagne Gold
  amberGlow = Color(0x2EFBBF24),
  emerald = Color(0xFF7DD3FC),  // Ice Sky
  crimson = Color(0xFFFB7185),  // Soft Coral Rose
  violet = Color(0xFF818CF8),   // Soft Indigo
  textPrimary = Color(0xFFFFFFFF),
  textSecondary = Color(0xFFA0AEC0),
  textMuted = Color(0xFF5A687A),
)

// Harmonized Pearl Light Glass — crisp slate ink + ocean blue + warm bronze gold
val LightGlassPalette = DeckPalette(
  mode = AppThemeMode.LIGHT,
  isLight = true,
  supportsArtworkBackdrop = true,
  background = Color(0xFFEEF3F9),
  bgGradientTop = Color(0xFFF8FBFF),
  bgGradientMid = Color(0xFFEDF3FA),
  bgGradientBottom = Color(0xFFE4ECF6),
  backdropScrimTop = Color(0xA6FFFFFF),
  backdropScrimMid = Color(0xBEEEF3F9),
  backdropScrimBottom = Color(0xD4E4ECF6),
  showAuroraOrbs = false,
  auroraPrimary = Color(0x2B0284C7),
  auroraSecondary = Color(0x1F6366F1),
  auroraWarm = Color(0x1AD97706),
  surface = Color(0xFFF4F7FB),
  navGlassFill = Color(0xD9FFFFFF),
  cardTop = Color(0xD4FFFFFF),
  cardBottom = Color(0xB3F4F7FC),
  cardTail = Color(0xA6EBF1F8),
  cardTopHighlight = Color(0xFFFFFFFF),
  cardBottomRim = Color(0x380284C7),
  cardEdgeSoft = Color(0x140F172A),
  cardGlint = Color(0xD9FFFFFF),
  wellTop = Color(0xA6E3ECF5),
  wellBottom = Color(0xBFD9E5F2),
  wellBorder = Color(0x330369A1),
  wellEmptySegment = Color(0xFFCBD8E6),
  border = Color(0xFFCBD7E6),
  borderBright = Color(0xFF94A3B8),
  chipInactiveFill = Color(0xADFFFFFF),
  chipInactiveBorder = Color(0x240F172A),
  rowGlassFill = Color(0xC2FFFFFF),
  rowGlassBorder = Color(0x210F172A),
  dialogBg = Color(0xFFF8FAFC),
  inputFocusedFill = Color(0xEEFFFFFF),
  inputUnfocusedFill = Color(0xC2FFFFFF),
  faderRail = Color(0xFFCBD5E1),
  faderKnobTop = Color(0xFFFFFFFF),
  faderKnobBottom = Color(0xFFCBD5E1),
  cyan = Color(0xFF0284C7),     // Ocean Blue
  onCyan = Color(0xFFFFFFFF),
  cyanDim = Color(0xFFBAE6FD),
  cyanGlow = Color(0x290284C7),
  amber = Color(0xFFB45309),    // Warm Bronze Gold
  amberGlow = Color(0x24D97706),
  emerald = Color(0xFF0369A1),  // Deep Sky
  crimson = Color(0xFFE11D48),  // Crisp Rose Red
  violet = Color(0xFF4F46E5),   // Deep Indigo
  textPrimary = Color(0xFF0F172A),
  textSecondary = Color(0xFF475569),
  textMuted = Color(0xFF64748B),
)

val LocalDeckPalette = staticCompositionLocalOf { DarkGlassPalette }

fun paletteFor(mode: AppThemeMode): DeckPalette =
  when (mode) {
    AppThemeMode.DARK_GLASS -> DarkGlassPalette
    AppThemeMode.AMOLED -> AmoledPalette
    AppThemeMode.LIGHT -> LightGlassPalette
  }
