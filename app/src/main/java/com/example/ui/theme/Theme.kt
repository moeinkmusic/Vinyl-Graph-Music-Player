package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Semantic vintage Hi-Fi mechanical palette providing exact Dark (AMOLED carbon) and
 * Light (brushed light aluminum / warm silver) surface, bevel, well, dial, text, and rivet tokens.
 */
@Immutable
data class VinylColorPalette(
    val isLight: Boolean,
    // Screen woven background
    val screenBase: Color,
    val weaveLight: Color,
    val weaveDark: Color,
    val weaveHighlight: Color,
    // Panels, cards, and hardware enclosures
    val panelTop: Color,
    val panelMid: Color,
    val panelBottom: Color,
    val panelFlat: Color,
    val panelBorder: Color,
    val panelBorderActive: Color,
    val panelTopHighlight: Color,
    val panelDropShadow: Color,
    val divider: Color,
    // Recessed wells (slider tracks, tab inactive area, switch cavities, inputs)
    val wellFill: Color,
    val wellFillDeep: Color,
    val wellInnerShadow: Color,
    val wellBorder: Color,
    // Buttons, knobs, and fader caps
    val capTop: Color,
    val capMid: Color,
    val capBottom: Color,
    val capPressedTop: Color,
    val capPressedBottom: Color,
    val capOuterBezel: Color,
    val capBorder: Color,
    val capBorderActive: Color,
    val capHighlight: Color,
    val brushedLine: Color,
    val gripRidge: Color,
    // Rotary dial faces & metallic rings
    val dialRingOuter: Color,
    val dialRingInner: Color,
    val dialFaceTop: Color,
    val dialFaceBottom: Color,
    val dialTickInactive: Color,
    val dialTickMajor: Color,
    // Text & icons
    val textPrimary: Color,
    val textSecondary: Color,
    val textDim: Color,
    val iconMuted: Color,
    // Accent & LEDs
    val accentLed: Color,
    val accentText: Color,
    val accentTrackGlow: Color,
    val ledInactive: Color,
    val ledRim: Color,
    val ledRimStroke: Color,
    val ledSpecular: Color,
    // Seek bar segments
    val seekPlayed: Color,
    val seekCursor: Color,
    val seekUnplayed: Color,
    val seekSlotShadow: Color,
    // Rivets
    val rivetShadow: Color,
    val rivetTop: Color,
    val rivetBottom: Color,
    val rivetSlot: Color,
    // Modal backdrop
    val modalBackdrop: Color,
    // Tab bar active surface
    val tabActiveTop: Color,
    val tabActiveBottom: Color,
    val tabInactiveFill: Color,
    // Scrollbar
    val scrollTrack: Color,
    val scrollThumb: Color,
    // Album cover border / tonearm base
    val albumFrameBg: Color,
    val albumFrameBorder: Color,
    val tonearmBaseTop: Color,
    val tonearmBaseMid: Color,
    val tonearmBaseBottom: Color,
    val tonearmBaseShadow: Color,
    val tonearmBaseStroke: Color,
    val tonearmInnerStroke: Color,
    // Chip / card row subtle surface
    val rowSurfaceTop: Color,
    val rowSurfaceBottom: Color,
    val rowSurfaceActiveTop: Color,
    val rowSurfaceActiveBottom: Color
)

/** 100% preserved Dark Mode hardware palette. */
val DarkVinylColors = VinylColorPalette(
    isLight = false,
    screenBase = AmoledBlack,
    weaveLight = CarbonWeaveLight,
    weaveDark = CarbonWeaveDark,
    weaveHighlight = CarbonWeaveHighlight,
    panelTop = Color(0xFF1A1A1A),
    panelMid = Color(0xFF121212),
    panelBottom = Color(0xFF0B0B0B),
    panelFlat = Color(0xFF151515),
    panelBorder = Color(0xFF2E2E2E),
    panelBorderActive = Color(0xFF424242),
    panelTopHighlight = Color(0xFF3E3E3E),
    panelDropShadow = Color(0xCC000000),
    divider = Color(0xFF2A2A2A),
    wellFill = Color(0xFF0D0D0D),
    wellFillDeep = Color(0xFF070707),
    wellInnerShadow = Color(0xFF050505),
    wellBorder = Color(0xFF2C2C2C),
    capTop = ButtonTopGradient,
    capMid = Color(0xFF1B1B1B),
    capBottom = ButtonBottomGradient,
    capPressedTop = ButtonPressedTop,
    capPressedBottom = ButtonPressedBottom,
    capOuterBezel = ButtonOuterBezel,
    capBorder = ButtonBorderColor,
    capBorderActive = Color(0xFF3D3D3D),
    capHighlight = ButtonInnerHighlight,
    brushedLine = Color(0x06FFFFFF),
    gripRidge = Color(0xFF0C0C0C),
    dialRingOuter = Color(0xFF2E2E2E),
    dialRingInner = Color(0xFF0A0A0A),
    dialFaceTop = Color(0xFF262626),
    dialFaceBottom = Color(0xFF0D0D0D),
    dialTickInactive = Color(0xFF4D4D4D),
    dialTickMajor = Color(0xFF8C8C8C),
    textPrimary = TextOffWhite,
    textSecondary = TextMutedGray,
    textDim = TextDimGray,
    iconMuted = Color(0xFF707070),
    accentLed = LedActiveOrange,
    accentText = TelemetryOrange,
    accentTrackGlow = LedActiveOrange,
    ledInactive = LedInactiveDark,
    ledRim = LedRimDark,
    ledRimStroke = Color(0xFF333333),
    ledSpecular = Color(0xFFFFB088),
    seekPlayed = SeekSegmentPlayed,
    seekCursor = SeekSegmentCursor,
    seekUnplayed = SeekSegmentUnplayed,
    seekSlotShadow = Color(0xFF090909),
    rivetShadow = Color(0xFF101010),
    rivetTop = Color(0xFF4A4A4A),
    rivetBottom = Color(0xFF222222),
    rivetSlot = Color(0xFF141414),
    modalBackdrop = Color(0xC7000000),
    tabActiveTop = Color(0xFF282828),
    tabActiveBottom = Color(0xFF141414),
    tabInactiveFill = Color(0xFF0D0D0D),
    scrollTrack = Color(0xFF0E0E0E),
    scrollThumb = Color(0xFF3E3E3E),
    albumFrameBg = Color(0xFF121212),
    albumFrameBorder = Color(0xFF2A2A2A),
    tonearmBaseTop = Color(0xFF2E2E2E),
    tonearmBaseMid = Color(0xFF151515),
    tonearmBaseBottom = Color(0xFF0D0D0D),
    tonearmBaseShadow = Color(0xFF050505),
    tonearmBaseStroke = Color(0xFF3A3A3A),
    tonearmInnerStroke = Color(0xFF262626),
    rowSurfaceTop = Color(0xFF1A1A1A),
    rowSurfaceBottom = Color(0xFF111111),
    rowSurfaceActiveTop = Color(0xFF26211D),
    rowSurfaceActiveBottom = Color(0xFF181411)
)

/** Cohesive Vintage Hi-Fi Brushed Light Aluminum / Warm Silver palette. */
val LightVinylColors = VinylColorPalette(
    isLight = true,
    screenBase = BraunLightFaceplate,       // #E7E4DC
    weaveLight = BraunLightWeaveB,          // #ECEAE4
    weaveDark = BraunLightWeaveA,           // #E3DFD6
    weaveHighlight = BraunLightWeaveHighlight, // #F5F3EE
    panelTop = Color(0xFFDCD8D0),
    panelMid = Color(0xFFD4D0C7),
    panelBottom = Color(0xFFCBC6BC),
    panelFlat = Color(0xFFD8D4CC),
    panelBorder = Color(0xFFB0AAA0),
    panelBorderActive = Color(0xFFD9550A),
    panelTopHighlight = Color(0xFFF7F5F0),
    panelDropShadow = Color(0x2A000000),
    divider = Color(0xFFB5AFA5),
    wellFill = Color(0xFFC2BDB3),
    wellFillDeep = Color(0xFFB5B0A5),
    wellInnerShadow = Color(0xFF9E998F),
    wellBorder = Color(0xFFA8A298),
    capTop = Color(0xFFE5E2DB),
    capMid = Color(0xFFD6D2CA),
    capBottom = Color(0xFFC8C3B9),
    capPressedTop = Color(0xFFC9C4BA),
    capPressedBottom = Color(0xFFD4D0C7),
    capOuterBezel = Color(0xFFABA59A),
    capBorder = Color(0xFFA9A398),
    capBorderActive = Color(0xFF928C82),
    capHighlight = Color(0xFFF7F5F0),
    brushedLine = Color(0x14000000),
    gripRidge = Color(0xFF6E6A63),
    dialRingOuter = Color(0xFFAAA49A),
    dialRingInner = Color(0xFF9E998F),
    dialFaceTop = Color(0xFFDFDCD5),
    dialFaceBottom = Color(0xFFC6C1B7),
    dialTickInactive = Color(0xFF8E8980),
    dialTickMajor = Color(0xFF5C5852),
    textPrimary = BraunLightTextPrimary,    // #1E1D1B
    textSecondary = BraunLightTextSecondary,// #5C5852
    textDim = Color(0xFF7B766E),
    iconMuted = Color(0xFF5C5852),
    accentLed = Color(0xFFFF6B1A),
    accentText = Color(0xFFD9550A),
    accentTrackGlow = Color(0xFFFF6B1A),
    ledInactive = Color(0xFF9E998F),
    ledRim = Color(0xFFB8B3A9),
    ledRimStroke = Color(0xFF8F8A80),
    ledSpecular = Color(0xFFFFD5BA),
    seekPlayed = Color(0xFF3A3834),
    seekCursor = Color(0xFFFF6B1A),
    seekUnplayed = Color(0xFFC2BDB3),
    seekSlotShadow = Color(0xFF9E998F),
    rivetShadow = Color(0xFF7F7A71),
    rivetTop = Color(0xFFC8C3B9),
    rivetBottom = Color(0xFF8F8A80),
    rivetSlot = Color(0xFF65615A),
    modalBackdrop = Color(0x99262420),
    tabActiveTop = Color(0xFFE7E4DC),
    tabActiveBottom = Color(0xFFD2CEC5),
    tabInactiveFill = Color(0xFFC2BDB3),
    scrollTrack = Color(0xFFC2BDB3),
    scrollThumb = Color(0xFF8F8A80),
    albumFrameBg = Color(0xFFD8D4CC),
    albumFrameBorder = Color(0xFFA8A298),
    tonearmBaseTop = Color(0xFFDEDBD4),
    tonearmBaseMid = Color(0xFFC9C4BA),
    tonearmBaseBottom = Color(0xFFABA59B),
    tonearmBaseShadow = Color(0x55000000),
    tonearmBaseStroke = Color(0xFF9B958B),
    tonearmInnerStroke = Color(0xFF7D7870),
    rowSurfaceTop = Color(0xFFDAD6CE),
    rowSurfaceBottom = Color(0xFFCEC9C0),
    rowSurfaceActiveTop = Color(0xFFE3D8CE),
    rowSurfaceActiveBottom = Color(0xFFD4C5B7)
)

val LocalVinylColors = staticCompositionLocalOf { DarkVinylColors }

object VinylTheme {
    val colors: VinylColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalVinylColors.current
}

private val HardwareDarkColorScheme = darkColorScheme(
    primary = LedActiveOrange,
    onPrimary = AmoledBlack,
    secondary = TelemetryOrange,
    onSecondary = AmoledBlack,
    background = AmoledBlack,
    onBackground = TextOffWhite,
    surface = CarbonWeaveDark,
    onSurface = TextOffWhite,
    surfaceVariant = ButtonBottomGradient,
    onSurfaceVariant = TextMutedGray,
    outline = ButtonBorderColor
)

private val HardwareLightColorScheme = lightColorScheme(
    primary = Color(0xFFFF6B1A),
    onPrimary = Color.White,
    secondary = Color(0xFFD9550A),
    onSecondary = Color.White,
    background = BraunLightFaceplate,
    onBackground = BraunLightTextPrimary,
    surface = Color(0xFFD8D4CC),
    onSurface = BraunLightTextPrimary,
    surfaceVariant = Color(0xFFCBC6BC),
    onSurfaceVariant = BraunLightTextSecondary,
    outline = Color(0xFFB0AAA0)
)

@Composable
fun MyApplicationTheme(
    isLightTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val vinylColors = if (isLightTheme) LightVinylColors else DarkVinylColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowInsetsControllerCompat(window, view)
            controller.isAppearanceLightStatusBars = isLightTheme
            controller.isAppearanceLightNavigationBars = isLightTheme
        }
    }
    CompositionLocalProvider(LocalVinylColors provides vinylColors) {
        MaterialTheme(
            colorScheme = if (isLightTheme) HardwareLightColorScheme else HardwareDarkColorScheme,
            typography = Typography,
            content = content
        )
    }
}
