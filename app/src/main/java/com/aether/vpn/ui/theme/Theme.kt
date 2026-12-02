package com.aether.vpn.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aether.vpn.R

// ============================================================================
//  AETHER — "Obsidian & Aurora"
//
//  The palette is deliberately narrow: one deep obsidian ramp for surfaces, one
//  aurora accent family (teal -> emerald) for state, and a warm platinum text
//  ramp. A single accent used consistently is what separates a considered
//  product from a rainbow of gradients; the aurora only appears where it means
//  something (connected, active, live).
// ============================================================================

// ---- Obsidian surface ramp (each step is a real elevation) -----------------
val Ink        = Color(0xFF04060A)
val InkSoft    = Color(0xFF070A12)
val Surface1   = Color(0xFF0B0F1A)
val Surface2   = Color(0xFF111725)
val Surface3   = Color(0xFF18202F)
val Surface4   = Color(0xFF212B3D)

// ---- Hairlines: light catching an edge, never a drawn border ---------------
val Hairline       = Color(0x0FFFFFFF)
val HairlineStrong = Color(0x1FFFFFFF)
val HairlineTop    = Color(0x33FFFFFF)

// ---- Aurora accent family --------------------------------------------------
val Aurora     = Color(0xFF2FE6C8)   // primary — the "protected" signal
val AuroraDeep = Color(0xFF0E9E8A)
val AuroraSoft = Color(0xFF7CF2DE)
val Emerald    = Color(0xFF3DDC97)
val EmeraldDeep= Color(0xFF12A06B)
val Lime       = Color(0xFFB6F36B)

// ---- Supporting hues, used sparingly --------------------------------------
val Sky        = Color(0xFF5AA9FF)
val Indigo     = Color(0xFF6C7BFF)
val Violet     = Color(0xFF9B6BFF)
val Amber      = Color(0xFFFFC46B)
val Rose       = Color(0xFFFF5F7E)
val Platinum   = Color(0xFFE9EDF6)

// ---- Text ramp: warm-neutral, never pure grey ------------------------------
val TextPrimary   = Color(0xFFF6F8FC)
val TextSecondary = Color(0xFFA3ADC4)
val TextTertiary  = Color(0xFF6B7690)
val TextFaint     = Color(0xFF454E63)

// ---- Back-compat aliases (older screens import these names) ----------------
// These keep the older screens compiling while the palette is unified on the
// aurora family. They are real colours, not placeholders: each maps onto a hue
// that is actually used in the new design.
val Cyan       = Aurora
val CyanDeep   = AuroraDeep
val Mint       = Emerald
val MintDeep   = EmeraldDeep
val Violet     = Sky
val Indigo     = Sky

// ---- Gradients -------------------------------------------------------------
val BrandGradient     = listOf(Aurora, Emerald)
val ConnectedGradient = listOf(Emerald, Aurora)
val WarmGradient      = listOf(Amber, Rose)
val PlatinumGradient  = listOf(Color(0xFFFFFFFF), Color(0xFFB9C2E0))
val AuroraGradient    = listOf(AuroraSoft, Aurora, Emerald)

// ============================================================================
//  Geometry — one scale, used everywhere, so nothing looks hand-placed.
// ============================================================================

object Radius {
    val xs = 10.dp
    val sm = 14.dp
    val md = 20.dp
    val lg = 26.dp
    val xl = 32.dp
    val pill = 100.dp
}

object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val huge = 40.dp
}

// ============================================================================
//  Type — Inter, tight display ramp, generous body leading.
// ============================================================================

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold)
)

private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.ExtraBold,
        fontSize = 58.sp, letterSpacing = (-2.6).sp, lineHeight = 60.sp
    ),
    displayMedium = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Bold,
        fontSize = 42.sp, letterSpacing = (-1.6).sp, lineHeight = 46.sp
    ),
    displaySmall = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, letterSpacing = (-1.0).sp, lineHeight = 36.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Bold,
        fontSize = 29.sp, letterSpacing = (-0.9).sp, lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, letterSpacing = (-0.5).sp, lineHeight = 27.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.SemiBold,
        fontSize = 18.5.sp, letterSpacing = (-0.3).sp, lineHeight = 24.sp
    ),
    titleLarge = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.SemiBold,
        fontSize = 16.5.sp, letterSpacing = (-0.15).sp, lineHeight = 21.sp
    ),
    titleMedium = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Medium,
        fontSize = 14.5.sp, lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp, lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 19.5.sp
    ),
    bodySmall = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp, lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp, letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.SemiBold,
        fontSize = 9.5.sp, letterSpacing = 1.2.sp
    )
)

private val AppColors = darkColorScheme(
    primary = Aurora,
    onPrimary = Ink,
    primaryContainer = AuroraDeep,
    secondary = Emerald,
    onSecondary = Ink,
    secondaryContainer = EmeraldDeep,
    tertiary = Sky,
    background = Ink,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    outline = HairlineStrong,
    outlineVariant = Hairline,
    error = Rose,
    onError = Color.White
)

@Composable
fun AetherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColors,
        typography = AppTypography,
        content = content
    )
}
