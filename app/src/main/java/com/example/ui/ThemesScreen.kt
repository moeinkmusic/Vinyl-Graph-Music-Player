package com.example.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.audio.PlayerUiState
import com.example.audio.ThemeId
import com.example.ui.components.CornerRivet
import com.example.ui.components.LedIndicatorDot
import com.example.ui.components.carbonWeaveBackground
import com.example.ui.theme.LocalVinylColors
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.TelemetryOrange

/**
 * Dedicated THEMES gallery screen showcasing the 2 classic Hi-Fi themes and 4 custom
 * turntable decks with stylized preview thumbnails, orientation badges, and active orange LED.
 */
@Composable
fun ThemesScreen(
    uiState: PlayerUiState,
    onBackClick: () -> Unit,
    onSelectTheme: (ThemeId) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .carbonWeaveBackground(isLightTheme = colors.isLight)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("themes_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLandscape) 1280.dp else 540.dp)
                .padding(horizontal = 16.dp, vertical = if (isLandscape) 2.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
        ) {
            // Header: BACK push button + centered THEMES title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            ) {
                BackPushButton(
                    onClick = onBackClick,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "THEMES",
                        style = TabularMonospaceStyle.copy(
                            color = colors.textPrimary,
                            fontSize = if (isLandscape) 19.sp else 22.sp,
                            letterSpacing = 2.6.sp
                        ),
                        modifier = Modifier.testTag("themes_header_title")
                    )
                    Text(
                        text = "ACTIVE: ${uiState.selectedTheme.displayName}",
                        style = TabularMonospaceStyle.copy(
                            color = colors.accentText,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.9.sp
                        )
                    )
                }
            }

            // Responsive gallery grid: 2 columns in Portrait, 3 columns in Landscape
            val columns = if (isLandscape) 3 else 2
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("themes_preview_grid"),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = ThemeId.entries,
                    key = { it.name }
                ) { theme ->
                    ThemePreviewCard(
                        theme = theme,
                        isSelected = uiState.selectedTheme == theme,
                        highContrastLed = uiState.highContrastLeds,
                        isLandscape = isLandscape,
                        onClick = {
                            if (uiState.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectTheme(theme)
                        }
                    )
                }
            }

            // Telemetry footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "7 DECKS READY",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp
                    )
                )
                Text(
                    text = "BUILD ${BuildConfig.VERSION_NAME.removeSuffix(".0")}",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    theme: ThemeId,
    isSelected: Boolean,
    highContrastLed: Boolean,
    isLandscape: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(65),
        label = "themeCardScale"
    )
    val cardShape = RoundedCornerShape(10.dp)
    val borderColor = if (isSelected) colors.accentLed else colors.panelBorder
    val borderWidth = if (isSelected) 2.dp else 1.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .shadow(elevation = if (isSelected) 10.dp else 5.dp, shape = cardShape)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    listOf(colors.panelTop, colors.panelMid, colors.panelBottom)
                )
            )
            .border(borderWidth, borderColor, cardShape)
            .testTag("theme_card_${theme.name.lowercase()}")
            .semantics {
                role = Role.RadioButton
                contentDescription = "${theme.displayName}, ${theme.orientationLabel}. ${if (isSelected) "Selected" else "Tap to apply"}"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        CornerRivet(modifier = Modifier.align(Alignment.TopStart).padding(5.dp))
        CornerRivet(modifier = Modifier.align(Alignment.TopEnd).padding(5.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = if (isLandscape) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 7.dp)
        ) {
            // Stylized mini preview thumbnail
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isLandscape) 1.55f else 1.32f)
                    .clip(RoundedCornerShape(6.dp))
                    .border(
                        width = 0.8.dp,
                        color = if (isSelected) colors.accentLed.copy(alpha = 0.7f) else colors.wellBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawThemeMiniThumbnail(theme)
                }
            }

            // Title row + active orange LED indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = theme.displayName,
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = if (isLandscape) 10.5.sp else 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.6.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                LedIndicatorDot(
                    isActive = isSelected,
                    highContrast = highContrastLed,
                    dotSize = 5.5.dp
                )
            }

            // Subtitle
            Text(
                text = theme.subtitle,
                style = TabularMonospaceStyle.copy(
                    color = colors.textSecondary,
                    fontSize = 8.5.sp,
                    lineHeight = 10.5.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Orientation badge pill + ACTIVE badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeBg = when (theme.orientationLabel) {
                    "LANDSCAPE" -> if (colors.isLight) Color(0xFFDDE5EE) else Color(0xFF1A2633)
                    "PORTRAIT" -> if (colors.isLight) Color(0xFFEDE2D3) else Color(0xFF2B2118)
                    else -> colors.wellFill
                }
                val badgeFg = when (theme.orientationLabel) {
                    "LANDSCAPE" -> if (colors.isLight) Color(0xFF2A5A8A) else Color(0xFF70C5FF)
                    "PORTRAIT" -> if (colors.isLight) Color(0xFF8A501E) else Color(0xFFFFB074)
                    else -> colors.textSecondary
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(badgeBg)
                        .border(0.6.dp, badgeFg.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = theme.orientationLabel,
                        style = TabularMonospaceStyle.copy(
                            color = badgeFg,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    )
                }

                if (isSelected) {
                    Text(
                        text = "ACTIVE",
                        style = TabularMonospaceStyle.copy(
                            color = if (colors.isLight) colors.accentText else TelemetryOrange,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawThemeMiniThumbnail(theme: ThemeId) {
    val w = size.width
    val h = size.height
    when (theme) {
        ThemeId.CLASSIC_DARK -> {
            drawRect(Color(0xFF111111))
            // Subtle weave lines
            var x = 0f
            while (x < w) {
                drawLine(Color(0xFF1D1D1D), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                x += 6f
            }
            // Album + peeking vinyl + orange buttons
            drawCircle(Color(0xFF070707), h * 0.28f, Offset(w * 0.60f, h * 0.42f))
            drawCircle(Color(0xFFFF5500), h * 0.08f, Offset(w * 0.60f, h * 0.42f))
            drawRoundRect(Color(0xFF282828), Offset(w * 0.18f, h * 0.16f), Size(h * 0.52f, h * 0.52f), CornerRadius(3f))
            drawRoundRect(Color(0xFF4B4B4B), Offset(w * 0.20f, h * 0.20f), Size(h * 0.36f, h * 0.30f), CornerRadius(2f))
            drawRoundRect(Color(0xFF1E1E1E), Offset(w * 0.12f, h * 0.76f), Size(w * 0.76f, h * 0.14f), CornerRadius(3f))
            drawCircle(Color(0xFFFF6B1A), 3f, Offset(w * 0.50f, h * 0.83f))
        }

        ThemeId.CLASSIC_LIGHT -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFECEAE4), Color(0xFFDCD8CF))))
            drawCircle(Color(0xFF1A1A1A), h * 0.28f, Offset(w * 0.60f, h * 0.42f))
            drawCircle(Color(0xFFFF6B1A), h * 0.08f, Offset(w * 0.60f, h * 0.42f))
            drawRoundRect(Color(0xFFCFCAC0), Offset(w * 0.18f, h * 0.16f), Size(h * 0.52f, h * 0.52f), CornerRadius(3f))
            drawRoundRect(Color(0xFF9C968C), Offset(w * 0.22f, h * 0.20f), Size(h * 0.36f, h * 0.30f), CornerRadius(2f))
            drawRoundRect(Color(0xFFC9C4BA), Offset(w * 0.12f, h * 0.76f), Size(w * 0.76f, h * 0.14f), CornerRadius(3f))
            drawCircle(Color(0xFFD9550A), 3f, Offset(w * 0.50f, h * 0.83f))
        }

        ThemeId.NORDIC_WOOD -> {
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFE3D5BA), Color(0xFFD2C09D), Color(0xFFE6D8BF))))
            // Horizontal oak grain lines
            var y = 3f
            while (y < h) {
                drawLine(Color(0x289B7C4B), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                y += 4.5f
            }
            // Brass frame rivets
            val rv = Color(0xFFB59457)
            listOf(Offset(5f, 5f), Offset(w - 5f, 5f), Offset(5f, h - 5f), Offset(w - 5f, h - 5f)).forEach {
                drawCircle(rv, 2.2f, it)
            }
            // Vinyl platter left with yellow label + stabilizer puck
            val c = Offset(w * 0.36f, h * 0.50f)
            val r = h * 0.41f
            drawCircle(Color(0xFF0E0E0E), r, c)
            drawCircle(Color(0xFF7D6B4E), r, c, style = Stroke(1.8f))
            drawCircle(Color(0xFFECC956), r * 0.35f, c)
            drawCircle(Color(0xFFBBA47C), r * 0.15f, c)
            // Brass tonearm
            val p = Offset(w * 0.64f, h * 0.18f)
            drawCircle(Color(0xFFC6A562), h * 0.08f, p)
            drawLine(Color(0xFFD5C49E), p, Offset(w * 0.48f, h * 0.68f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            // VU meter + flip timer
            drawRoundRect(Color(0xFF201D18), Offset(w * 0.72f, h * 0.25f), Size(w * 0.22f, h * 0.22f), CornerRadius(3f))
            drawLine(Color(0xFFFF7A26), Offset(w * 0.79f, h * 0.38f), Offset(w * 0.85f, h * 0.29f), strokeWidth = 1.6f)
            drawRoundRect(Color(0xFFECE6D8), Offset(w * 0.74f, h * 0.41f), Size(w * 0.07f, h * 0.04f), CornerRadius(1f))
            drawRoundRect(Color(0xFFECE6D8), Offset(w * 0.84f, h * 0.41f), Size(w * 0.07f, h * 0.04f), CornerRadius(1f))
            // Orange round 33 button & REST/PLAY lever
            drawCircle(Color(0xFFE36B2C), 3.4f, Offset(w * 0.76f, h * 0.56f))
            drawCircle(Color(0xFFCAC1AE), 3.4f, Offset(w * 0.84f, h * 0.56f))
            drawCircle(Color(0xFFCAC1AE), 3.4f, Offset(w * 0.91f, h * 0.56f))
            drawRoundRect(Color(0xFFB3A487), Offset(w * 0.72f, h * 0.68f), Size(w * 0.22f, h * 0.09f), CornerRadius(2f))
            drawRoundRect(Color(0xFFE36B2C), Offset(w * 0.85f, h * 0.69f), Size(w * 0.06f, h * 0.07f), CornerRadius(1.5f))
        }

        ThemeId.BRUSHED_STUDIO -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF333438), Color(0xFF1D1E21), Color(0xFF161619))))
            var y = 2f
            while (y < h) {
                drawLine(Color(0x16FFFFFF), Offset(0f, y), Offset(w, y), strokeWidth = 0.8f)
                y += 3.5f
            }
            val c = Offset(w * 0.36f, h * 0.50f)
            val r = h * 0.41f
            drawCircle(Color(0xFF0A0A0C), r, c)
            drawCircle(Color(0xFF6B6C72), r, c, style = Stroke(1.6f))
            drawCircle(Color(0xFFECC956), r * 0.34f, c)
            drawCircle(Color(0xFF9C9DA2), r * 0.06f, c)
            // Chrome tonearm
            val p = Offset(w * 0.64f, h * 0.18f)
            drawCircle(Color(0xFF9A9DA2), h * 0.08f, p)
            drawLine(Color(0xFFD0D2D6), p, Offset(w * 0.48f, h * 0.68f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            // Cyan OLED screen
            drawRoundRect(Color(0xFF071018), Offset(w * 0.72f, h * 0.28f), Size(w * 0.22f, h * 0.20f), CornerRadius(2.5f))
            drawLine(Color(0xFF4DD2FF), Offset(w * 0.75f, h * 0.34f), Offset(w * 0.90f, h * 0.34f), strokeWidth = 2.2f)
            drawLine(Color(0xFF2AA3CC), Offset(w * 0.75f, h * 0.41f), Offset(w * 0.86f, h * 0.41f), strokeWidth = 1.4f)
            // Speed buttons + START/STOP orange LED
            drawRoundRect(Color(0xFF3E4045), Offset(w * 0.72f, h * 0.54f), Size(w * 0.06f, h * 0.07f), CornerRadius(1.5f))
            drawRoundRect(Color(0xFF3E4045), Offset(w * 0.80f, h * 0.54f), Size(w * 0.06f, h * 0.07f), CornerRadius(1.5f))
            drawRoundRect(Color(0xFF3E4045), Offset(w * 0.88f, h * 0.54f), Size(w * 0.06f, h * 0.07f), CornerRadius(1.5f))
            drawRoundRect(Color(0xFF36373C), Offset(w * 0.72f, h * 0.66f), Size(w * 0.22f, h * 0.14f), CornerRadius(2.5f))
            drawCircle(Color(0xFFFF6B1A), 2.4f, Offset(w * 0.91f, h * 0.69f))
        }

        ThemeId.MINIMAL_MATTE -> {
            drawRect(Color(0xFF262626))
            // Large clean vinyl disc with white-ringed center art
            val c = Offset(w * 0.38f, h * 0.36f)
            val r = h * 0.34f
            drawCircle(Color(0xFF0A0A0A), r, c)
            drawCircle(Color(0xFF475866), r * 0.44f, c)
            drawCircle(Color(0xFFEBEBEB), r * 0.44f, c, style = Stroke(1.6f))
            // Minimal straight silver tonearm
            drawRoundRect(Color(0xFF1E1E1E), Offset(w * 0.72f, h * 0.08f), Size(w * 0.14f, h * 0.24f), CornerRadius(10f))
            drawLine(Color(0xFFC8C8C8), Offset(w * 0.79f, h * 0.18f), Offset(w * 0.79f, h * 0.58f), strokeWidth = 2.8f, cap = StrokeCap.Round)
            // Title bars
            drawLine(Color(0xFFEDEDED), Offset(w * 0.10f, h * 0.74f), Offset(w * 0.44f, h * 0.74f), strokeWidth = 3f)
            drawLine(Color(0xFF7D7D7D), Offset(w * 0.10f, h * 0.80f), Offset(w * 0.30f, h * 0.80f), strokeWidth = 1.8f)
            // 4 recessed oval pill buttons
            drawRoundRect(Color(0xFF161616), Offset(w * 0.10f, h * 0.86f), Size(w * 0.14f, h * 0.07f), CornerRadius(8f))
            drawRoundRect(Color(0xFF161616), Offset(w * 0.46f, h * 0.86f), Size(w * 0.13f, h * 0.07f), CornerRadius(8f))
            drawRoundRect(Color(0xFF161616), Offset(w * 0.62f, h * 0.86f), Size(w * 0.13f, h * 0.07f), CornerRadius(8f))
            drawRoundRect(Color(0xFF161616), Offset(w * 0.78f, h * 0.86f), Size(w * 0.13f, h * 0.07f), CornerRadius(8f))
        }

        ThemeId.VINTAGE_OAK -> {
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFD8B88A), Color(0xFFC6A270), Color(0xFFDEC196))))
            var x = 3f
            while (x < w) {
                drawLine(Color(0x288C6432), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                x += 4.5f
            }
            // Strobe-rimmed vinyl platter
            val c = Offset(w * 0.44f, h * 0.37f)
            val r = h * 0.28f
            drawCircle(Color(0xFF0A0A0A), r, c)
            drawCircle(Color(0xFFC7C2BA), r, c, style = Stroke(3.2f))
            drawCircle(Color(0xFF7D3B98), r * 0.30f, c)
            // Red strobe lamp lower left
            drawCircle(Color(0xFFE0523C), 3.4f, Offset(w * 0.20f, h * 0.56f))
            // Chrome S-arm
            drawCircle(Color(0xFFCCCCCC), h * 0.07f, Offset(w * 0.78f, h * 0.24f))
            drawLine(Color(0xFFE2E2E2), Offset(w * 0.78f, h * 0.24f), Offset(w * 0.62f, h * 0.50f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            // Mini album cover + seek bar + circular buttons
            drawRect(Color(0xFF422C6E), Offset(w * 0.08f, h * 0.67f), Size(h * 0.16f, h * 0.16f))
            drawLine(Color(0xFF1F1812), Offset(w * 0.08f, h * 0.85f), Offset(w * 0.92f, h * 0.85f), strokeWidth = 2.2f)
            listOf(0.14f, 0.34f, 0.50f, 0.66f, 0.86f).forEachIndexed { idx, fx ->
                drawCircle(Color(0xFF1F160E), if (idx == 2) 6.5f else 5f, Offset(w * fx, h * 0.93f))
                drawCircle(Color(0xFFDAB787), if (idx == 2) 4.8f else 3.6f, Offset(w * fx, h * 0.93f))
            }
        }
        ThemeId.FV33_SMOKE -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF282B31), Color(0xFF17191D), Color(0xFF111216))))
            var y = 2f
            while (y < h) {
                drawLine(Color(0x14FFFFFF), Offset(0f, y), Offset(w, y), strokeWidth = 0.8f)
                y += 3.5f
            }
            // Strobe-rimmed vinyl platter on left
            val c = Offset(w * 0.29f, h * 0.50f)
            val r = h * 0.39f
            drawCircle(Color(0xFF07080A), r, c)
            drawCircle(Color(0xFF8C929C), r, c, style = Stroke(1.8f))
            drawCircle(Color(0xFF2A2E35), r * 0.34f, c)
            drawCircle(Color(0xFFD0D4DC), r * 0.06f, c)
            // Straight chrome gimbal tonearm adjacent to platter
            val p = Offset(w * 0.56f, h * 0.22f)
            drawCircle(Color(0xFFB5BAC4), h * 0.085f, p)
            drawLine(Color(0xFFE0E4EB), p, Offset(w * 0.43f, h * 0.68f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            // Right cyan LCD panel + metal buttons
            drawRoundRect(Color(0xFF050C12), Offset(w * 0.68f, h * 0.14f), Size(w * 0.26f, h * 0.22f), CornerRadius(2.5f))
            drawLine(Color(0xFF38BDF8), Offset(w * 0.71f, h * 0.21f), Offset(w * 0.90f, h * 0.21f), strokeWidth = 2.2f)
            drawLine(Color(0xFF0EA5E9), Offset(w * 0.71f, h * 0.29f), Offset(w * 0.86f, h * 0.29f), strokeWidth = 1.4f)
            // A/B + RPM buttons
            drawRoundRect(Color(0xFF3E424A), Offset(w * 0.68f, h * 0.42f), Size(w * 0.12f, h * 0.09f), CornerRadius(1.5f))
            drawRoundRect(Color(0xFF3E424A), Offset(w * 0.82f, h * 0.42f), Size(w * 0.12f, h * 0.09f), CornerRadius(1.5f))
            drawRoundRect(Color(0xFF383C44), Offset(w * 0.68f, h * 0.55f), Size(w * 0.075f, h * 0.09f), CornerRadius(1.5f))
            drawRoundRect(Color(0xFF383C44), Offset(w * 0.775f, h * 0.55f), Size(w * 0.075f, h * 0.09f), CornerRadius(1.5f))
            drawRoundRect(Color(0xFF383C44), Offset(w * 0.865f, h * 0.55f), Size(w * 0.075f, h * 0.09f), CornerRadius(1.5f))
            // START · STOP button with cyan/orange LED
            drawRoundRect(Color(0xFF343840), Offset(w * 0.68f, h * 0.68f), Size(w * 0.26f, h * 0.15f), CornerRadius(2.5f))
            drawCircle(Color(0xFFFF6B1A), 2.3f, Offset(w * 0.91f, h * 0.71f))
            // Vertical brown leather RECORDS tab on left edge
            drawRoundRect(Color(0xFF6B4226), Offset(0f, h * 0.34f), Size(w * 0.05f, h * 0.32f), CornerRadius(2f))
        }
    }
}
