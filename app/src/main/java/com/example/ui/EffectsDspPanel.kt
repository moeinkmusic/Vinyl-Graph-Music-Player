package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.PlayerUiState
import com.example.ui.components.CornerRivet
import com.example.ui.components.createCachedImageBitmap
import com.example.ui.components.performMechanicalDetentTick
import com.example.ui.theme.DarkVinylColors
import com.example.ui.theme.LedActiveOrange
import com.example.ui.theme.LedInactiveDark
import com.example.ui.theme.LedRimDark
import com.example.ui.theme.LocalVinylColors
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.TelemetryOrange
import com.example.ui.theme.TextMutedGray
import com.example.ui.theme.TextOffWhite
import com.example.ui.theme.VinylColorPalette
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val DialScaleMuted = Color(0xFF9E9E9E)
private val DialTickMajor = Color(0xFFDCDCDC)
private val DialTickMinor = Color(0xFF8C8C8C)
private val EffectPanelTop = Color(0xFF252525)
private val EffectPanelMid = Color(0xFF171717)
private val EffectPanelBottom = Color(0xFF111111)
private val EffectAccentOrange = Color(0xFFFF7A26)
private val EffectGlowOrange = Color(0xFFFF6E1A)

/**
 * Tactile dark metallic segmented tab bar (`12-BAND EQ` | `EFFECTS & DSP`)
 * with glowing orange LED indicator above the active tab and orange bottom highlight bar.
 */
@Composable
fun EqSegmentedTabBar(
    selectedTabIndex: Int,
    hapticsEnabled: Boolean,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    barHeight: androidx.compose.ui.unit.Dp = 48.dp,
    compactMode: Boolean = false
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val tabs = remember { listOf("12-BAND EQ", "EFFECTS & DSP") }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (compactMode) 0.dp else 2.dp)
            .testTag("eq_segmented_tab_bar")
    ) {
        // Metallic outer recessed housing
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (compactMode) 3.dp else 5.dp)
                .height(barHeight)
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(9.dp))
                .clip(RoundedCornerShape(9.dp))
                .drawWithCache {
                    val outerCorner = CornerRadius(9.dp.toPx())
                    val inset = 1.5.dp.toPx()
                    val innerCorner = CornerRadius(8.dp.toPx())
                    val innerSize = Size(size.width - inset * 2, size.height - inset * 2)
                    val outerColor = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF070707)
                    val innerBrush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            listOf(Color(0xFFF7F5F0), Color(0xFFD0CBC2), Color(0xFFB5B0A6))
                        } else {
                            listOf(Color(0xFF434343), Color(0xFF202020), Color(0xFF141414))
                        }
                    )
                    val trackColor = if (colors.isLight) colors.wellFill else Color(0xFF0F0F0F)
                    val trackInset = 3.dp.toPx()
                    val trackSize = Size(size.width - trackInset * 2, size.height - trackInset * 2)
                    val trackCorner = CornerRadius(6.5.dp.toPx())
                    onDrawBehind {
                        drawRoundRect(
                            color = outerColor,
                            size = size,
                            cornerRadius = outerCorner
                        )
                        drawRoundRect(
                            brush = innerBrush,
                            topLeft = Offset(inset, inset),
                            size = innerSize,
                            cornerRadius = innerCorner
                        )
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(trackInset, trackInset),
                            size = trackSize,
                            cornerRadius = trackCorner
                        )
                    }
                }
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                val isSelected = selectedTabIndex == index
                val textColor by animateColorAsState(
                    targetValue = when {
                        isSelected -> colors.textPrimary
                        colors.isLight -> colors.textSecondary
                        else -> Color(0xFFB5B5B5)
                    },
                    animationSpec = tween(140),
                    label = "eqTabTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .semantics {
                            role = Role.Tab
                            contentDescription = "$title tab"
                        }
                        .testTag(if (index == 0) "eq_tab_12band" else "eq_tab_effects")
                        .clickable {
                            if (!isSelected && hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectTab(index)
                        }
                        .drawWithCache {
                            val corner = CornerRadius(6.dp.toPx())
                            val selectedBrush = Brush.verticalGradient(
                                colors = if (colors.isLight) {
                                    listOf(Color(0xFFEBE8E1), Color(0xFFDDD9D1), Color(0xFFD2CEC5))
                                } else {
                                    listOf(Color(0xFF2B2B2B), Color(0xFF1F1F1F), Color(0xFF191919))
                                }
                            )
                            val unselectedBrush = Brush.verticalGradient(
                                colors = if (colors.isLight) {
                                    listOf(Color(0xFFC9C4BA), Color(0xFFBEB9AF))
                                } else {
                                    listOf(Color(0xFF1A1A1A), Color(0xFF121212))
                                }
                            )
                            val strokeColor = if (colors.isLight) {
                                Color(0xFFF7F5F0).copy(alpha = 0.85f)
                            } else {
                                Color(0xFF565656).copy(alpha = 0.6f)
                            }
                            val strokeStyle = Stroke(width = 0.8.dp.toPx())
                            val lineH = 2.6.dp.toPx()
                            val lineY = size.height - lineH
                            val glowBrush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, EffectGlowOrange.copy(alpha = 0.36f)),
                                startY = size.height - 10.dp.toPx(),
                                endY = size.height
                            )
                            val glowTopLeft = Offset(4.dp.toPx(), size.height - 10.dp.toPx())
                            val glowSize = Size(size.width - 8.dp.toPx(), 10.dp.toPx())
                            val lineBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    EffectAccentOrange.copy(alpha = 0.65f),
                                    Color(0xFFFFA552),
                                    EffectAccentOrange.copy(alpha = 0.65f)
                                )
                            )
                            val lineTopLeft = Offset(2.dp.toPx(), lineY)
                            val lineSize = Size(size.width - 4.dp.toPx(), lineH)
                            val lineCorner = CornerRadius(lineH / 2f)
                            onDrawBehind {
                                if (isSelected) {
                                    drawRoundRect(
                                        brush = selectedBrush,
                                        size = size,
                                        cornerRadius = corner
                                    )
                                    drawRoundRect(
                                        color = strokeColor,
                                        size = size,
                                        cornerRadius = corner,
                                        style = strokeStyle
                                    )
                                    drawRect(
                                        brush = glowBrush,
                                        topLeft = glowTopLeft,
                                        size = glowSize
                                    )
                                    drawRoundRect(
                                        brush = lineBrush,
                                        topLeft = lineTopLeft,
                                        size = lineSize,
                                        cornerRadius = lineCorner
                                    )
                                } else {
                                    drawRoundRect(
                                        brush = unselectedBrush,
                                        size = size,
                                        cornerRadius = corner
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = TabularMonospaceStyle.copy(
                            color = textColor,
                            fontSize = if (compactMode) 12.sp else 13.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            letterSpacing = if (compactMode) 0.9.sp else 1.1.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Glowing orange LED dot floating centered above the active tab edge
        Row(modifier = Modifier.fillMaxWidth()) {
            tabs.indices.forEach { index ->
                val isSelected = selectedTabIndex == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compactMode) 7.dp else 10.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (isSelected) {
                        Canvas(modifier = Modifier.size(if (compactMode) 12.dp else 16.dp)) {
                            val center = Offset(size.width / 2f, size.height * 0.34f)
                            val dotR = (if (compactMode) 2.4f else 3.2f).dp.toPx()
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        EffectGlowOrange.copy(alpha = 0.85f),
                                        EffectGlowOrange.copy(alpha = 0.25f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = dotR * 2.8f
                                ),
                                radius = dotR * 2.8f,
                                center = center
                            )
                            drawCircle(color = EffectAccentOrange, radius = dotR, center = center)
                            drawCircle(
                                color = Color(0xFFFFDFC2),
                                radius = dotR * 0.4f,
                                center = Offset(center.x - 0.5f, center.y - 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tab 2 body: 2×2 riveted rotary knob grid (BASS, TREBLE, MIDS, COMPRESSOR),
 * 2 stacked riveted horizontal sliders (BALANCE, SPEED RPM), and 3-button action bar (RESET | BYPASS | MONO).
 */
@Composable
fun EffectsDspPanel(
    uiState: PlayerUiState,
    onBassDbChanged: (Float) -> Unit,
    onTrebleDbChanged: (Float) -> Unit,
    onMidsDbChanged: (Float) -> Unit,
    onCompressorChanged: (Float) -> Unit,
    onBalanceChanged: (Float) -> Unit,
    onSpeedRpmChanged: (Int) -> Unit,
    onResetEffects: () -> Unit,
    onToggleEffectsBypass: (Boolean) -> Unit,
    onToggleMono: (Boolean) -> Unit,
    isLandscape: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (isLandscape) {
        val colors = LocalVinylColors.current
        Row(
            modifier = modifier
                .fillMaxSize()
                .testTag("effects_dsp_panel"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT PANE (~50% width): Single riveted enclosure containing 2×2 rotary dials
            Box(
                modifier = Modifier
                    .weight(0.50f)
                    .fillMaxHeight()
                    .shadow(elevation = 8.dp, shape = RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .cachedRivetedEffectPlate(colors)
                    .testTag("effects_landscape_knob_enclosure")
            ) {
                CornerRivet(modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
                CornerRivet(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                CornerRivet(modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
                CornerRivet(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RivetedRotaryKnobCard(
                            label = "BASS",
                            value = uiState.bassDb,
                            minValue = -12f,
                            maxValue = 12f,
                            isBipolar = true,
                            minLabel = "-12dB",
                            centerLabel = "0",
                            maxLabel = "+12dB",
                            readoutText = formatSignedDb(uiState.bassDb),
                            isEnabled = uiState.isEqEnabled,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onValueChange = onBassDbChanged,
                            testTagName = "knob_bass",
                            showOuterPlate = false,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        RivetedRotaryKnobCard(
                            label = "TREBLE",
                            value = uiState.trebleDb,
                            minValue = -12f,
                            maxValue = 12f,
                            isBipolar = true,
                            minLabel = "-12dB",
                            centerLabel = "0",
                            maxLabel = "+12dB",
                            readoutText = formatSignedDb(uiState.trebleDb),
                            isEnabled = uiState.isEqEnabled,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onValueChange = onTrebleDbChanged,
                            testTagName = "knob_treble",
                            showOuterPlate = false,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RivetedRotaryKnobCard(
                            label = "MIDS",
                            value = uiState.midsDb,
                            minValue = -12f,
                            maxValue = 12f,
                            isBipolar = true,
                            minLabel = "-12dB",
                            centerLabel = "0",
                            maxLabel = "+12dB",
                            readoutText = formatSignedDb(uiState.midsDb),
                            isEnabled = uiState.isEqEnabled,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onValueChange = onMidsDbChanged,
                            testTagName = "knob_mids",
                            showOuterPlate = false,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        RivetedRotaryKnobCard(
                            label = "COMPRESSOR",
                            value = uiState.compressorAmount,
                            minValue = 0f,
                            maxValue = 10f,
                            isBipolar = false,
                            minLabel = "OFF",
                            centerLabel = null,
                            maxLabel = "MAX",
                            readoutText = formatCompressorReadout(uiState.compressorAmount),
                            isEnabled = uiState.isEqEnabled,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onValueChange = onCompressorChanged,
                            testTagName = "knob_compressor",
                            showOuterPlate = false,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            // RIGHT PANE (~50% width): BALANCE slider, SPEED RPM slider, RESET | BYPASS | MONO
            Column(
                modifier = Modifier
                    .weight(0.50f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RivetedHorizontalEffectSliderCard(
                    title = "BALANCE",
                    scaleTags = "[ L • CENTER • R ]",
                    readoutText = formatBalanceReadout(uiState.balance),
                    value = uiState.balance,
                    fillFromStart = false,
                    isEnabled = uiState.isEqEnabled,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    onValueChange = onBalanceChanged,
                    testTagName = "slider_balance",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                RivetedSpeedRpmSliderCard(
                    speedRpm = uiState.effectsSpeedRpm,
                    isEnabled = true,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    onSpeedRpmChange = onSpeedRpmChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                EffectsBottomActionRow(
                    bypassEnabled = uiState.effectsBypassEnabled,
                    monoEnabled = uiState.monoEnabled,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    onResetClick = onResetEffects,
                    onToggleBypassClick = { onToggleEffectsBypass(!uiState.effectsBypassEnabled) },
                    onToggleMonoClick = { onToggleMono(!uiState.monoEnabled) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        return
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .testTag("effects_dsp_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: BASS & TREBLE rotary knobs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RivetedRotaryKnobCard(
                label = "BASS",
                value = uiState.bassDb,
                minValue = -12f,
                maxValue = 12f,
                isBipolar = true,
                minLabel = "-12dB",
                centerLabel = "0",
                maxLabel = "+12dB",
                readoutText = formatSignedDb(uiState.bassDb),
                isEnabled = uiState.isEqEnabled,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onValueChange = onBassDbChanged,
                testTagName = "knob_bass",
                modifier = Modifier.weight(1f)
            )
            RivetedRotaryKnobCard(
                label = "TREBLE",
                value = uiState.trebleDb,
                minValue = -12f,
                maxValue = 12f,
                isBipolar = true,
                minLabel = "-12dB",
                centerLabel = "0",
                maxLabel = "+12dB",
                readoutText = formatSignedDb(uiState.trebleDb),
                isEnabled = uiState.isEqEnabled,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onValueChange = onTrebleDbChanged,
                testTagName = "knob_treble",
                modifier = Modifier.weight(1f)
            )
        }

        // Row 2: MIDS & COMPRESSOR rotary knobs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RivetedRotaryKnobCard(
                label = "MIDS",
                value = uiState.midsDb,
                minValue = -12f,
                maxValue = 12f,
                isBipolar = true,
                minLabel = "-12dB",
                centerLabel = "0",
                maxLabel = "+12dB",
                readoutText = formatSignedDb(uiState.midsDb),
                isEnabled = uiState.isEqEnabled,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onValueChange = onMidsDbChanged,
                testTagName = "knob_mids",
                modifier = Modifier.weight(1f)
            )
            RivetedRotaryKnobCard(
                label = "COMPRESSOR",
                value = uiState.compressorAmount,
                minValue = 0f,
                maxValue = 10f,
                isBipolar = false,
                minLabel = "OFF",
                centerLabel = null,
                maxLabel = "MAX",
                readoutText = formatCompressorReadout(uiState.compressorAmount),
                isEnabled = uiState.isEqEnabled,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onValueChange = onCompressorChanged,
                testTagName = "knob_compressor",
                modifier = Modifier.weight(1f)
            )
        }

        // Slider 1: BALANCE [ L • CENTER • R ]
        RivetedHorizontalEffectSliderCard(
            title = "BALANCE",
            scaleTags = "[ L • CENTER • R ]",
            readoutText = formatBalanceReadout(uiState.balance),
            value = uiState.balance,
            fillFromStart = false,
            isEnabled = uiState.isEqEnabled,
            hapticsEnabled = uiState.hapticFeedbackEnabled,
            onValueChange = onBalanceChanged,
            testTagName = "slider_balance",
            modifier = Modifier.fillMaxWidth()
        )

        // Slider 2: SPEED [ RPM ] (discrete 3-step turntable speed/pitch: 33 / 45 / 78)
        RivetedSpeedRpmSliderCard(
            speedRpm = uiState.effectsSpeedRpm,
            isEnabled = true,
            hapticsEnabled = uiState.hapticFeedbackEnabled,
            onSpeedRpmChange = onSpeedRpmChanged,
            modifier = Modifier.fillMaxWidth()
        )

        // Bottom row: Three equal-width riveted mechanical buttons (RESET | BYPASS | MONO)
        EffectsBottomActionRow(
            bypassEnabled = uiState.effectsBypassEnabled,
            monoEnabled = uiState.monoEnabled,
            hapticsEnabled = uiState.hapticFeedbackEnabled,
            onResetClick = onResetEffects,
            onToggleBypassClick = { onToggleEffectsBypass(!uiState.effectsBypassEnabled) },
            onToggleMonoClick = { onToggleMono(!uiState.monoEnabled) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        )
    }
}

@Composable
private fun RivetedRotaryKnobCard(
    label: String,
    value: Float,
    minValue: Float,
    maxValue: Float,
    isBipolar: Boolean,
    minLabel: String,
    centerLabel: String?,
    maxLabel: String,
    readoutText: String,
    isEnabled: Boolean,
    hapticsEnabled: Boolean,
    onValueChange: (Float) -> Unit,
    testTagName: String,
    showOuterPlate: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val scaleMutedColor = if (colors.isLight) colors.textSecondary else DialScaleMuted
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val currentValue by rememberUpdatedState(value)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val range = (maxValue - minValue).coerceAtLeast(0.001f)
    val normalized = ((value - minValue) / range).coerceIn(0f, 1f)
    val valueAngle = 135f + normalized * 270f

    // Debounced detent notch tracking so holding near 0.0 dB never buzzes
    var wasInZeroDetent by remember { mutableStateOf(abs(value) < 0.25f) }
    var lastEndDetent by remember { mutableIntStateOf(if (value <= minValue + 0.05f) -1 else if (value >= maxValue - 0.05f) 1 else 0) }
    var lastRawDragValue by remember { mutableFloatStateOf(value) }

    val resetValue = if (isBipolar) 0f else minValue

    val cardModifier = if (showOuterPlate) {
        modifier
            .height(186.dp)
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .cachedRivetedEffectPlate(colors)
    } else {
        modifier
    }

    Box(
        modifier = cardModifier
            .semantics {
                contentDescription = "$label rotary control, $readoutText. Drag up or down to adjust, double tap to reset."
            }
            .testTag(testTagName)
    ) {
        if (showOuterPlate) {
            // 4 corner screws/rivets
            CornerRivet(modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
            CornerRivet(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
            CornerRivet(modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
            CornerRivet(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (showOuterPlate) 8.dp else 4.dp,
                    vertical = if (showOuterPlate) 10.dp else 2.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Optional top "0" marker
            Box(
                modifier = Modifier.height(if (showOuterPlate) 14.dp else 12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (centerLabel != null) {
                    Text(
                        text = centerLabel,
                        style = TabularMonospaceStyle.copy(
                            color = scaleMutedColor,
                            fontSize = if (showOuterPlate) 10.5.sp else 9.sp,
                            letterSpacing = 0.4.sp
                        )
                    )
                }
            }

            // Rotary knob interactive dial + min/max scale labels
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val knobSize = if (showOuterPlate) {
                    112.dp
                } else {
                    minOf(maxHeight * 0.96f, maxWidth * 0.72f, 96.dp).coerceAtLeast(48.dp)
                }
                val dragAccum = remember { mutableFloatStateOf(0f) }
                Box(
                    modifier = Modifier
                        .size(knobSize)
                        .pointerInput(minValue, maxValue, resetValue, isBipolar) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (currentHaptics) {
                                        performMechanicalDetentTick(view, haptic)
                                    }
                                    wasInZeroDetent = abs(resetValue) < 0.25f
                                    lastEndDetent = if (resetValue <= minValue + 0.05f) -1 else 0
                                    lastRawDragValue = resetValue
                                    currentOnValueChange(resetValue)
                                },
                                onTap = { offset ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val dx = offset.x - cx
                                    val dy = offset.y - cy
                                    val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                                    if (dist > size.width * 0.24f) {
                                        // Map radial tap angle (135°..405°) to value
                                        var deg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
                                        if (deg < 0f) deg += 360f
                                        val rel = when {
                                            deg >= 135f -> deg - 135f
                                            deg <= 45f -> deg + 225f
                                            deg < 90f -> 270f
                                            else -> 0f
                                        }.coerceIn(0f, 270f)
                                        val raw = minValue + (rel / 270f) * range
                                        val snapped = (raw * 2f).roundToInt() / 2f
                                        val clamped = snapped.coerceIn(minValue, maxValue)
                                        if (isBipolar) {
                                            val prevVal = currentValue
                                            val crossedZero = (prevVal < 0f && clamped >= 0f) || (prevVal > 0f && clamped <= 0f) || (abs(clamped) < 0.25f && !wasInZeroDetent)
                                            if (crossedZero && currentHaptics) {
                                                performMechanicalDetentTick(view, haptic)
                                            }
                                            wasInZeroDetent = abs(clamped) < 0.25f
                                        } else {
                                            val edge = if (clamped <= minValue + 0.05f) -1 else if (clamped >= maxValue - 0.05f) 1 else 0
                                            if (edge != 0 && edge != lastEndDetent && currentHaptics) {
                                                performMechanicalDetentTick(view, haptic)
                                            }
                                            lastEndDetent = edge
                                        }
                                        lastRawDragValue = clamped
                                        currentOnValueChange(clamped)
                                    }
                                }
                            )
                        }
                        .pointerInput(minValue, maxValue, isBipolar) {
                            detectDragGestures(
                                onDragStart = {
                                    dragAccum.floatValue = currentValue
                                    lastRawDragValue = currentValue
                                    wasInZeroDetent = abs(currentValue) < 0.25f
                                    lastEndDetent = if (currentValue <= minValue + 0.05f) -1 else if (currentValue >= maxValue - 0.05f) 1 else 0
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val deltaNorm = (-dragAmount.y + dragAmount.x * 0.35f) / 145f
                                    val nextRaw = (dragAccum.floatValue + deltaNorm * range)
                                        .coerceIn(minValue, maxValue)
                                    dragAccum.floatValue = nextRaw
                                    val snapped = ((nextRaw * 2f).roundToInt() / 2f).coerceIn(minValue, maxValue)

                                    if (isBipolar) {
                                        val crossedZero = (lastRawDragValue < -0.01f && snapped >= 0f) ||
                                            (lastRawDragValue > 0.01f && snapped <= 0f) ||
                                            (abs(snapped) < 0.05f && !wasInZeroDetent)
                                        if (crossedZero && currentHaptics) {
                                            performMechanicalDetentTick(view, haptic)
                                            wasInZeroDetent = true
                                        } else if (abs(snapped) >= 0.6f) {
                                            wasInZeroDetent = false
                                        }
                                    } else {
                                        val edge = if (snapped <= minValue + 0.05f) -1 else if (snapped >= maxValue - 0.05f) 1 else 0
                                        if (edge != 0 && edge != lastEndDetent && currentHaptics) {
                                            performMechanicalDetentTick(view, haptic)
                                        }
                                        if (edge != 0 || (snapped > minValue + 0.5f && snapped < maxValue - 0.5f)) {
                                            lastEndDetent = edge
                                        }
                                    }
                                    lastRawDragValue = snapped
                                    currentOnValueChange(snapped)
                                }
                            )
                        }
                ) {
                    // Layer 1: Static ticks, dark recessed arc track, cast shadow & bezel cached in drawWithCache
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val wPx = size.width.roundToInt().coerceAtLeast(2)
                                val hPx = size.height.roundToInt().coerceAtLeast(2)
                                val baseBitmap = createCachedImageBitmap(
                                    widthPx = wPx,
                                    heightPx = hPx,
                                    density = Density(density, fontScale)
                                ) {
                                    drawHardwareRotaryKnobStaticBase(isBipolar = isBipolar, colors = colors)
                                }
                                onDrawBehind {
                                    drawImage(baseBitmap)
                                }
                            }
                    )

                    // Layer 2: Lightweight dynamic glowing orange active arc
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val baseRadius = size.minDimension * 0.44f
                        val startAngle = 135f
                        val arcR = baseRadius * 0.80f
                        val arcTopLeft = Offset(cx - arcR, cy - arcR)
                        val arcSize = Size(arcR * 2f, arcR * 2f)
                        val arcStart = if (isBipolar) 270f else startAngle
                        val arcSweep = valueAngle - arcStart
                        if (isEnabled && abs(arcSweep) > 0.8f) {
                            drawArc(
                                color = EffectGlowOrange.copy(alpha = 0.28f),
                                startAngle = arcStart,
                                sweepAngle = arcSweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = 7.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = EffectAccentOrange,
                                startAngle = arcStart,
                                sweepAngle = arcSweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color(0xFFFFCF9E),
                                startAngle = arcStart,
                                sweepAngle = arcSweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Layer 3: Cached metallic knob cap + needle rotated strictly on GPU via graphicsLayer
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = valueAngle + 90f
                            }
                            .drawWithCache {
                                val wPx = size.width.roundToInt().coerceAtLeast(2)
                                val hPx = size.height.roundToInt().coerceAtLeast(2)
                                val capBitmap = createCachedImageBitmap(
                                    widthPx = wPx,
                                    heightPx = hPx,
                                    density = Density(density, fontScale)
                                ) {
                                    drawHardwareRotaryKnobCapWithNeedle(isActive = isEnabled, colors = colors)
                                }
                                onDrawBehind {
                                    drawImage(capBitmap)
                                }
                            }
                    )
                }

                // Bottom-left / bottom-right scale markings
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = minLabel,
                        style = TabularMonospaceStyle.copy(
                            color = scaleMutedColor,
                            fontSize = 10.sp
                        )
                    )
                    Text(
                        text = maxLabel,
                        style = TabularMonospaceStyle.copy(
                            color = scaleMutedColor,
                            fontSize = 10.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Bold label + orange tabular readout
            Text(
                text = label,
                style = TabularMonospaceStyle.copy(
                    color = colors.textPrimary,
                    fontSize = if (showOuterPlate) 13.5.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = if (showOuterPlate) 1.2.sp else 0.8.sp
                ),
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            Text(
                text = readoutText,
                style = TabularMonospaceStyle.copy(
                    color = if (isEnabled) {
                        if (colors.isLight) colors.accentText else TelemetryOrange
                    } else {
                        if (colors.isLight) colors.textSecondary else TextMutedGray
                    },
                    fontSize = if (showOuterPlate) 11.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp
                ),
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun DrawScope.drawHardwareRotaryKnobStaticBase(
    isBipolar: Boolean,
    colors: VinylColorPalette = DarkVinylColors
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val center = Offset(cx, cy)
    val baseRadius = size.minDimension * 0.44f
    val startAngle = 135f
    val sweepTotal = 270f

    // 1. Radial calibration ticks (29 ticks around 270°)
    val tickCount = 28
    val tickOuterR = baseRadius * 1.07f
    val tickInnerMinorR = baseRadius * 0.94f
    val tickInnerMajorR = baseRadius * 0.90f
    val majorTickColor = if (colors.isLight) colors.dialTickMajor else DialTickMajor
    val minorTickColor = if (colors.isLight) colors.dialTickInactive else DialTickMinor.copy(alpha = 0.72f)
    for (i in 0..tickCount) {
        val frac = i.toFloat() / tickCount
        val angleDeg = startAngle + frac * sweepTotal
        val rad = angleDeg * (PI / 180.0)
        val isMajor = i == 0 || i == tickCount || (isBipolar && i == tickCount / 2)
        val rInner = if (isMajor) tickInnerMajorR else tickInnerMinorR
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        drawLine(
            color = if (isMajor) majorTickColor else minorTickColor,
            start = Offset(cx + cosA * rInner, cy + sinA * rInner),
            end = Offset(cx + cosA * tickOuterR, cy + sinA * tickOuterR),
            strokeWidth = if (isMajor) 1.4.dp.toPx() else 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // 2. Background recessed arc track
    val arcR = baseRadius * 0.80f
    val arcTopLeft = Offset(cx - arcR, cy - arcR)
    val arcSize = Size(arcR * 2f, arcR * 2f)
    drawArc(
        color = if (colors.isLight) Color(0xFFAEA99F) else Color(0xFF0B0B0B),
        startAngle = startAngle,
        sweepAngle = sweepTotal,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round)
    )
    drawArc(
        color = if (colors.isLight) Color(0xFFCBC6BC) else Color(0xFF333333),
        startAngle = startAngle,
        sweepAngle = sweepTotal,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
    )

    // 3. Cast shadow underneath rotary dial
    val knobR = baseRadius * 0.68f
    drawCircle(
        color = if (colors.isLight) Color(0x3D000000) else Color.Black.copy(alpha = 0.72f),
        radius = knobR * 1.04f,
        center = Offset(cx + 1.5.dp.toPx(), cy + 3.dp.toPx())
    )

    // 4. Outer chamfered knurled bezel ring
    drawCircle(
        brush = Brush.verticalGradient(
            colors = if (colors.isLight) {
                listOf(Color(0xFFF2F0EA), Color(0xFFC4BFB5), Color(0xFF9E998F))
            } else {
                listOf(Color(0xFF606060), Color(0xFF282828), Color(0xFF141414))
            }
        ),
        radius = knobR,
        center = center
    )
    drawCircle(
        color = if (colors.isLight) Color(0xFF8C877D) else Color(0xFF0A0A0A),
        radius = knobR * 0.92f,
        center = center
    )
}

private fun DrawScope.drawHardwareRotaryKnobCapWithNeedle(
    isActive: Boolean,
    colors: VinylColorPalette = DarkVinylColors
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val center = Offset(cx, cy)
    val baseRadius = size.minDimension * 0.44f
    val knobR = baseRadius * 0.68f
    val capR = knobR * 0.87f

    // Brushed radial-conic metallic cap face (machined aluminum look)
    drawCircle(
        brush = Brush.sweepGradient(
            colors = if (colors.isLight) {
                listOf(
                    Color(0xFFCBC6BC),
                    Color(0xFFF4F2EC),
                    Color(0xFFD4D0C7),
                    Color(0xFFB8B3A8),
                    Color(0xFFEDEAE3),
                    Color(0xFFC7C2B8),
                    Color(0xFFF7F5F0),
                    Color(0xFFCBC6BC)
                )
            } else {
                listOf(
                    Color(0xFF2F2F2F),
                    Color(0xFF6A6A6A),
                    Color(0xFF323232),
                    Color(0xFF1E1E1E),
                    Color(0xFF5D5D5D),
                    Color(0xFF282828),
                    Color(0xFF727272),
                    Color(0xFF2F2F2F)
                )
            },
            center = center
        ),
        radius = capR,
        center = center
    )

    // Subtle concentric bevel rim on metallic cap
    drawCircle(
        color = if (colors.isLight) {
            Color.White.copy(alpha = 0.62f)
        } else {
            Color(0xFF8C8C8C).copy(alpha = 0.35f)
        },
        radius = capR,
        center = center,
        style = Stroke(width = 0.9.dp.toPx())
    )
    drawCircle(
        color = if (colors.isLight) {
            Color(0xFF8C877D).copy(alpha = 0.42f)
        } else {
            Color.Black.copy(alpha = 0.35f)
        },
        radius = capR * 0.82f,
        center = center,
        style = Stroke(width = 0.7.dp.toPx())
    )

    // Pointer notch line oriented at 12 o'clock (rotated via Modifier.graphicsLayer { rotationZ = ... })
    val notchStart = cy - capR * 0.84f
    val notchEnd = cy - capR * 0.30f
    if (isActive) {
        drawLine(
            color = EffectGlowOrange.copy(alpha = 0.45f),
            start = Offset(cx, notchStart),
            end = Offset(cx, notchEnd),
            strokeWidth = 5.4.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = EffectAccentOrange,
            start = Offset(cx, notchStart),
            end = Offset(cx, notchEnd),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFFFE2C4),
            start = Offset(cx, notchStart + 1.dp.toPx()),
            end = Offset(cx, notchEnd - 2.dp.toPx()),
            strokeWidth = 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )
    } else {
        drawLine(
            color = if (colors.isLight) Color(0xFF6E6A63) else Color(0xFF4A4A4A),
            start = Offset(cx, notchStart),
            end = Offset(cx, notchEnd),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun RivetedHorizontalEffectSliderCard(
    title: String,
    scaleTags: String,
    readoutText: String,
    value: Float, // -1f .. +1f
    fillFromStart: Boolean,
    isEnabled: Boolean,
    hapticsEnabled: Boolean,
    onValueChange: (Float) -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)
    var wasInCenterDetent by remember { mutableStateOf(abs(value) < 0.05f) }
    var lastRawValue by remember { mutableFloatStateOf(value) }

    Box(
        modifier = modifier
            .height(84.dp)
            .shadow(elevation = 7.dp, shape = RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .cachedRivetedEffectPlate(colors)
            .testTag(testTagName)
    ) {
        CornerRivet(modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
        CornerRivet(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
        CornerRivet(modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
        CornerRivet(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header row: TITLE [ TAGS ]     READOUT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = TabularMonospaceStyle.copy(
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp
                        )
                    )
                    Text(
                        text = scaleTags,
                        style = TabularMonospaceStyle.copy(
                            color = if (colors.isLight) colors.textSecondary else DialScaleMuted,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = readoutText,
                    style = TabularMonospaceStyle.copy(
                        color = if (isEnabled) {
                            if (colors.isLight) colors.accentText else TelemetryOrange
                        } else {
                            if (colors.isLight) colors.textSecondary else TextMutedGray
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp
                    ),
                    maxLines = 1
                )
            }

            // Interactive horizontal recessed fader track with cached ticks/rail & metallic thumb cap
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .semantics {
                        contentDescription = "$title slider, $readoutText. Drag horizontally or double tap to center."
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (currentHaptics) {
                                    performMechanicalDetentTick(view, haptic)
                                }
                                wasInCenterDetent = true
                                lastRawValue = 0f
                                currentOnValueChange(0f)
                            },
                            onTap = { offset ->
                                val pad = 16.dp.toPx()
                                val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                val norm = ((offset.x - pad) / usableW).coerceIn(0f, 1f)
                                val mapped = (norm * 2f - 1f).coerceIn(-1f, 1f)
                                val snapped = if (abs(mapped) < 0.045f) 0f else mapped
                                val crossedCenter = (currentValue < -0.01f && snapped >= 0f) ||
                                    (currentValue > 0.01f && snapped <= 0f) ||
                                    (abs(snapped) < 0.01f && !wasInCenterDetent)
                                if (crossedCenter && currentHaptics) {
                                    performMechanicalDetentTick(view, haptic)
                                }
                                wasInCenterDetent = abs(snapped) < 0.05f
                                lastRawValue = snapped
                                currentOnValueChange(snapped)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                lastRawValue = currentValue
                                wasInCenterDetent = abs(currentValue) < 0.05f
                            }
                        ) { change, _ ->
                            change.consume()
                            val pad = 16.dp.toPx()
                            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                            val norm = ((change.position.x - pad) / usableW).coerceIn(0f, 1f)
                            val mapped = (norm * 2f - 1f).coerceIn(-1f, 1f)
                            val snapped = if (abs(mapped) < 0.045f) 0f else mapped
                            val crossedCenter = (lastRawValue < -0.01f && snapped >= 0f) ||
                                (lastRawValue > 0.01f && snapped <= 0f) ||
                                (abs(snapped) < 0.01f && !wasInCenterDetent)
                            if (crossedCenter && currentHaptics) {
                                performMechanicalDetentTick(view, haptic)
                                wasInCenterDetent = true
                            } else if (abs(snapped) >= 0.085f) {
                                wasInCenterDetent = false
                            }
                            lastRawValue = snapped
                            currentOnValueChange(snapped)
                        }
                    }
            ) {
                // Static ticks + recessed track slot cached once via drawWithCache
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val wPx = size.width.roundToInt().coerceAtLeast(2)
                            val hPx = size.height.roundToInt().coerceAtLeast(2)
                            val trackBitmap = createCachedImageBitmap(
                                widthPx = wPx,
                                heightPx = hPx,
                                density = Density(density, fontScale)
                            ) {
                                drawHorizontalSliderStaticTrack(tickOffsetY = 11.dp.toPx(), colors = colors)
                            }
                            onDrawBehind {
                                drawImage(trackBitmap)
                            }
                        }
                )

                // Dynamic orange fill bar + fader thumb cap
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val trackLeft = 16.dp.toPx()
                    val trackRight = size.width - 16.dp.toPx()
                    val trackW = (trackRight - trackLeft).coerceAtLeast(10f)
                    val trackY = size.height * 0.50f
                    val norm = ((value.coerceIn(-1f, 1f) + 1f) * 0.5f).coerceIn(0f, 1f)
                    val thumbX = trackLeft + norm * trackW

                    if (isEnabled) {
                        val fillLeft: Float
                        val fillRight: Float
                        if (fillFromStart) {
                            fillLeft = trackLeft
                            fillRight = thumbX
                        } else {
                            val centerTrackX = trackLeft + trackW * 0.5f
                            fillLeft = minOf(centerTrackX, thumbX)
                            fillRight = maxOf(centerTrackX, thumbX)
                        }
                        if (fillRight - fillLeft > 2f) {
                            drawRoundRect(
                                color = EffectGlowOrange.copy(alpha = 0.35f),
                                topLeft = Offset(fillLeft, trackY - 3.6.dp.toPx()),
                                size = Size(fillRight - fillLeft, 7.2.dp.toPx()),
                                cornerRadius = CornerRadius(3.6.dp.toPx())
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(EffectAccentOrange, Color(0xFFFFA755)),
                                    startX = fillLeft,
                                    endX = fillRight
                                ),
                                topLeft = Offset(fillLeft, trackY - 1.7.dp.toPx()),
                                size = Size(fillRight - fillLeft, 3.4.dp.toPx()),
                                cornerRadius = CornerRadius(1.7.dp.toPx())
                            )
                        }
                    }

                    drawEffectFaderCap(
                        center = Offset(thumbX, trackY),
                        capW = 34.dp.toPx(),
                        capH = 26.dp.toPx(),
                        isLedActive = isEnabled,
                        colors = colors
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawHorizontalSliderStaticTrack(
    tickOffsetY: Float,
    colors: VinylColorPalette = DarkVinylColors
) {
    val trackLeft = 16.dp.toPx()
    val trackRight = size.width - 16.dp.toPx()
    val trackW = (trackRight - trackLeft).coerceAtLeast(10f)
    val trackY = size.height * 0.50f

    // Ticks above and below track
    val tickCount = 16
    val tickBaseColor = if (colors.isLight) colors.textSecondary else DialTickMinor
    for (i in 0..tickCount) {
        val f = i.toFloat() / tickCount
        val x = trackLeft + f * trackW
        val isMajor = i == 0 || i == tickCount / 2 || i == tickCount
        val tickH = if (isMajor) 5.dp.toPx() else 3.2.dp.toPx()
        val tickColor = tickBaseColor.copy(alpha = if (isMajor) 0.9f else 0.55f)
        val tickStroke = if (isMajor) 1.25.dp.toPx() else 0.85.dp.toPx()
        drawLine(
            color = tickColor,
            start = Offset(x, trackY - tickOffsetY - tickH),
            end = Offset(x, trackY - tickOffsetY),
            strokeWidth = tickStroke
        )
        drawLine(
            color = tickColor,
            start = Offset(x, trackY + tickOffsetY),
            end = Offset(x, trackY + tickOffsetY + tickH),
            strokeWidth = tickStroke
        )
    }

    // Recessed slot rail
    val railH = 6.dp.toPx()
    val slotLeft = trackLeft - 8.dp.toPx()
    val slotRight = trackRight + 8.dp.toPx()
    drawRoundRect(
        color = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF060606),
        topLeft = Offset(slotLeft, trackY - railH / 2f - 0.8.dp.toPx()),
        size = Size(slotRight - slotLeft, railH + 1.6.dp.toPx()),
        cornerRadius = CornerRadius(railH / 2f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (colors.isLight) {
                listOf(Color(0xFFB5B0A6), Color(0xFFDAD6CE), Color(0xFFABA59B))
            } else {
                listOf(Color(0xFF282828), Color(0xFF424242), Color(0xFF1F1F1F))
            },
            startY = trackY - railH / 2f,
            endY = trackY + railH / 2f
        ),
        topLeft = Offset(slotLeft + 1.dp.toPx(), trackY - railH / 2f + 0.5.dp.toPx()),
        size = Size(slotRight - slotLeft - 2.dp.toPx(), railH - 1.dp.toPx()),
        cornerRadius = CornerRadius(railH / 2f)
    )

    // Inner groove
    val innerH = 2.8.dp.toPx()
    drawRoundRect(
        color = if (colors.isLight) Color(0xFF7E7970) else Color(0xFF090909),
        topLeft = Offset(trackLeft - 2.dp.toPx(), trackY - innerH / 2f),
        size = Size(trackW + 4.dp.toPx(), innerH),
        cornerRadius = CornerRadius(innerH / 2f)
    )
}

private fun DrawScope.drawEffectFaderCap(
    center: Offset,
    capW: Float,
    capH: Float,
    isLedActive: Boolean,
    colors: VinylColorPalette = DarkVinylColors
) {
    val topLeft = Offset(center.x - capW / 2f, center.y - capH / 2f)
    val capSize = Size(capW, capH)
    val r = CornerRadius(5.dp.toPx())

    drawRoundRect(
        color = if (colors.isLight) Color(0x3D000000) else Color.Black.copy(alpha = 0.72f),
        topLeft = Offset(topLeft.x + 1.dp.toPx(), topLeft.y + 2.5.dp.toPx()),
        size = capSize,
        cornerRadius = r
    )

    drawRoundRect(
        brush = if (colors.isLight) {
            Brush.horizontalGradient(
                0.00f to Color(0xFFF2F0EA),
                0.14f to Color(0xFFD9D5CD),
                0.22f to Color(0xFFC0BBB2),
                0.46f to Color(0xFFE4E0D8),
                0.50f to Color(0xFF8E8980),
                0.54f to Color(0xFFE4E0D8),
                0.78f to Color(0xFFC0BBB2),
                0.86f to Color(0xFFEEECE6),
                1.00f to Color(0xFFC9C4BA),
                startX = topLeft.x,
                endX = topLeft.x + capW
            )
        } else {
            Brush.horizontalGradient(
                0.00f to Color(0xFF7B7B7B),
                0.14f to Color(0xFF4F4F4F),
                0.22f to Color(0xFF282828),
                0.46f to Color(0xFF484848),
                0.50f to Color(0xFF171717),
                0.54f to Color(0xFF484848),
                0.78f to Color(0xFF282828),
                0.86f to Color(0xFF6B6B6B),
                1.00f to Color(0xFF393939),
                startX = topLeft.x,
                endX = topLeft.x + capW
            )
        },
        topLeft = topLeft,
        size = capSize,
        cornerRadius = r
    )

    val gripFracs = floatArrayOf(0.25f, 0.34f, 0.66f, 0.75f)
    for (frac in gripFracs) {
        val gx = topLeft.x + capW * frac
        drawLine(
            color = if (colors.isLight) Color(0xFF6E6A63).copy(alpha = 0.54f) else Color.Black.copy(alpha = 0.38f),
            start = Offset(gx, topLeft.y + 2.5.dp.toPx()),
            end = Offset(gx, topLeft.y + capH - 2.5.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = if (colors.isLight) 0.45f else 0.14f),
            start = Offset(gx + 1.dp.toPx(), topLeft.y + 2.5.dp.toPx()),
            end = Offset(gx + 1.dp.toPx(), topLeft.y + capH - 2.5.dp.toPx()),
            strokeWidth = 0.8.dp.toPx()
        )
    }

    drawLine(
        color = if (colors.isLight) Color(0xFF6E6A63) else Color(0xFF131313),
        start = Offset(center.x, topLeft.y + 1.6.dp.toPx()),
        end = Offset(center.x, topLeft.y + capH - 1.6.dp.toPx()),
        strokeWidth = 2.dp.toPx()
    )

    drawRoundRect(
        color = if (colors.isLight) Color(0xFF8E8980).copy(alpha = 0.75f) else Color(0xFF838383).copy(alpha = 0.56f),
        topLeft = topLeft,
        size = capSize,
        cornerRadius = r,
        style = Stroke(width = 0.9.dp.toPx())
    )

    val ledR = 2.4.dp.toPx()
    if (isLedActive) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LedActiveOrange.copy(alpha = 0.9f),
                    LedActiveOrange.copy(alpha = 0.3f),
                    Color.Transparent
                ),
                center = center,
                radius = ledR * 3.1f
            ),
            radius = ledR * 3.1f,
            center = center
        )
        drawCircle(color = LedActiveOrange, radius = ledR, center = center)
        drawCircle(
            color = Color(0xFFFFD8B8),
            radius = ledR * 0.42f,
            center = Offset(center.x - 0.4f, center.y - 0.4f)
        )
    } else {
        drawCircle(color = if (colors.isLight) colors.ledRim else LedRimDark, radius = ledR * 1.15f, center = center)
        drawCircle(color = if (colors.isLight) colors.ledInactive else LedInactiveDark, radius = ledR * 0.85f, center = center)
    }
}

private fun Modifier.cachedRivetedEffectPlate(
    colors: VinylColorPalette = DarkVinylColors
): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val plateBitmap = createCachedImageBitmap(
        widthPx = wPx,
        heightPx = hPx,
        density = Density(density, fontScale)
    ) {
        drawRivetedEffectPlate(colors)
    }
    onDrawBehind {
        drawImage(plateBitmap)
    }
}

private fun DrawScope.drawRivetedEffectPlate(
    colors: VinylColorPalette = DarkVinylColors
) {
    val outerR = CornerRadius(10.dp.toPx())
    val midR = CornerRadius(8.5.dp.toPx())
    val innerR = CornerRadius(7.dp.toPx())

    drawRoundRect(
        color = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF070707),
        size = size,
        cornerRadius = outerR
    )
    val rim = 1.1.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (colors.isLight) {
                listOf(Color(0xFFF7F5F0), Color(0xFFC9C4BA), Color(0xFFAEA99F))
            } else {
                listOf(Color(0xFF4D4D4D), Color(0xFF282828), Color(0xFF171717))
            }
        ),
        topLeft = Offset(rim, rim),
        size = Size(size.width - rim * 2, size.height - rim * 2),
        cornerRadius = midR
    )
    val plate = 2.5.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (colors.isLight) {
                listOf(Color(0xFFE3E0D8), Color(0xFFD8D4CC), Color(0xFFCBC6BC))
            } else {
                listOf(EffectPanelTop, EffectPanelMid, EffectPanelBottom)
            }
        ),
        topLeft = Offset(plate, plate),
        size = Size(size.width - plate * 2, size.height - plate * 2),
        cornerRadius = innerR
    )
}

@Composable
private fun RivetedSpeedRpmSliderCard(
    speedRpm: Int,
    isEnabled: Boolean,
    hapticsEnabled: Boolean,
    onSpeedRpmChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val scaleMutedColor = if (colors.isLight) colors.textSecondary else DialScaleMuted
    val activeAccent = if (colors.isLight) colors.accentText else TelemetryOrange
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentOnSpeedRpmChange by rememberUpdatedState(onSpeedRpmChange)
    val validRpm = if (speedRpm == 33 || speedRpm == 78) speedRpm else 45
    var lastHapticRpm by remember { mutableIntStateOf(validRpm) }
    val readout = "$validRpm RPM"

    Box(
        modifier = modifier
            .height(92.dp)
            .shadow(elevation = 7.dp, shape = RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .cachedRivetedEffectPlate(colors)
            .testTag("slider_speed_rpm")
    ) {
        CornerRivet(modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
        CornerRivet(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
        CornerRivet(modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
        CornerRivet(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SPEED",
                        style = TabularMonospaceStyle.copy(
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp
                        )
                    )
                    Text(
                        text = "[ RPM ]",
                        style = TabularMonospaceStyle.copy(
                            color = scaleMutedColor,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = readout,
                    style = TabularMonospaceStyle.copy(
                        color = if (isEnabled) activeAccent else (if (colors.isLight) colors.textSecondary else TextMutedGray),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp
                    ),
                    maxLines = 1,
                    modifier = Modifier.testTag("speed_rpm_readout")
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .semantics {
                        contentDescription = "Turntable speed slider, $readout. Snap between 33, 45, and 78 RPM. Double tap to reset to 45 RPM."
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (currentHaptics && lastHapticRpm != 45) {
                                    performMechanicalDetentTick(view, haptic)
                                }
                                lastHapticRpm = 45
                                currentOnSpeedRpmChange(45)
                            },
                            onTap = { offset ->
                                val pad = 16.dp.toPx()
                                val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                val norm = ((offset.x - pad) / usableW).coerceIn(0f, 1f)
                                val nextRpm = normToSpeedRpm(norm)
                                if (nextRpm != lastHapticRpm && currentHaptics) {
                                    performMechanicalDetentTick(view, haptic)
                                }
                                lastHapticRpm = nextRpm
                                currentOnSpeedRpmChange(nextRpm)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val pad = 16.dp.toPx()
                            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                            val norm = ((change.position.x - pad) / usableW).coerceIn(0f, 1f)
                            val nextRpm = normToSpeedRpm(norm)
                            if (nextRpm != lastHapticRpm) {
                                if (currentHaptics) {
                                    performMechanicalDetentTick(view, haptic)
                                }
                                lastHapticRpm = nextRpm
                            }
                            currentOnSpeedRpmChange(nextRpm)
                        }
                    }
            ) {
                // Static ticks + recessed track cached once via drawWithCache
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val wPx = size.width.roundToInt().coerceAtLeast(2)
                            val hPx = size.height.roundToInt().coerceAtLeast(2)
                            val trackBitmap = createCachedImageBitmap(
                                widthPx = wPx,
                                heightPx = hPx,
                                density = Density(density, fontScale)
                            ) {
                                drawHorizontalSliderStaticTrack(tickOffsetY = 10.5.dp.toPx(), colors = colors)
                            }
                            onDrawBehind {
                                drawImage(trackBitmap)
                            }
                        }
                )

                // Metallic rectangular fader cap with vertical grip ridges and glowing orange center LED dot
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val trackLeft = 16.dp.toPx()
                    val trackRight = size.width - 16.dp.toPx()
                    val trackW = (trackRight - trackLeft).coerceAtLeast(10f)
                    val trackY = size.height * 0.50f
                    val norm = speedRpmToNorm(validRpm)
                    val thumbX = trackLeft + norm * trackW

                    drawEffectFaderCap(
                        center = Offset(thumbX, trackY),
                        capW = 34.dp.toPx(),
                        capH = 25.dp.toPx(),
                        isLedActive = isEnabled,
                        colors = colors
                    )
                }
            }

            // Discrete RPM scale markings (33 | 45 | 78) aligned along the track
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "33",
                    style = TabularMonospaceStyle.copy(
                        color = if (validRpm == 33) activeAccent else scaleMutedColor,
                        fontSize = 10.sp,
                        fontWeight = if (validRpm == 33) FontWeight.SemiBold else FontWeight.Normal
                    )
                )
                Text(
                    text = "45",
                    style = TabularMonospaceStyle.copy(
                        color = if (validRpm == 45) activeAccent else scaleMutedColor,
                        fontSize = 10.sp,
                        fontWeight = if (validRpm == 45) FontWeight.SemiBold else FontWeight.Normal
                    )
                )
                Text(
                    text = "78",
                    style = TabularMonospaceStyle.copy(
                        color = if (validRpm == 78) activeAccent else scaleMutedColor,
                        fontSize = 10.sp,
                        fontWeight = if (validRpm == 78) FontWeight.SemiBold else FontWeight.Normal
                    )
                )
            }
        }
    }
}

private fun speedRpmToNorm(rpm: Int): Float = when (rpm) {
    33 -> 0.0f
    78 -> 1.0f
    else -> 0.5f
}

private fun normToSpeedRpm(norm: Float): Int = when {
    norm < 0.25f -> 33
    norm > 0.75f -> 78
    else -> 45
}

@Composable
private fun EffectsBottomActionRow(
    bypassEnabled: Boolean,
    monoEnabled: Boolean,
    hapticsEnabled: Boolean,
    onResetClick: () -> Unit,
    onToggleBypassClick: () -> Unit,
    onToggleMonoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("effects_bottom_action_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RivetedMechanicalEffectsButton(
            label = "RESET",
            showLed = false,
            isLedActive = false,
            hapticsEnabled = hapticsEnabled,
            onClick = onResetClick,
            testTagName = "effects_btn_reset",
            contentDescriptionText = "Reset all effects and speed to default neutral values",
            modifier = Modifier.weight(1f)
        )
        RivetedMechanicalEffectsButton(
            label = "BYPASS",
            showLed = true,
            isLedActive = bypassEnabled,
            hapticsEnabled = hapticsEnabled,
            onClick = onToggleBypassClick,
            testTagName = "effects_btn_bypass",
            contentDescriptionText = if (bypassEnabled) {
                "Effects bypass ON. Tap to re-enable Effects and DSP."
            } else {
                "Effects bypass OFF. Tap to temporarily bypass Effects and DSP."
            },
            modifier = Modifier.weight(1f)
        )
        RivetedMechanicalEffectsButton(
            label = "MONO",
            showLed = true,
            isLedActive = monoEnabled,
            hapticsEnabled = hapticsEnabled,
            onClick = onToggleMonoClick,
            testTagName = "effects_btn_mono",
            contentDescriptionText = if (monoEnabled) {
                "Mono downmix ON. Tap to return to stereo."
            } else {
                "Mono downmix OFF. Tap to sum stereo channels to mono."
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun RivetedMechanicalEffectsButton(
    label: String,
    showLed: Boolean,
    isLedActive: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    contentDescriptionText: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = tween(durationMillis = 60),
        label = "effectsBtnScale"
    )

    Box(
        modifier = modifier
            .height(56.dp)
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(9.dp))
            .clip(RoundedCornerShape(9.dp))
            .cachedRivetedEffectPlate(colors)
            .semantics {
                role = Role.Button
                contentDescription = contentDescriptionText
            }
            .testTag(testTagName)
            .pointerInput(hapticsEnabled, onClick) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if (tryAwaitRelease()) {
                            interactionSource.emit(PressInteraction.Release(press))
                        } else {
                            interactionSource.emit(PressInteraction.Cancel(press))
                        }
                    },
                    onTap = { onClick() }
                )
            }
    ) {
        CornerRivet(modifier = Modifier.align(Alignment.TopStart).padding(4.dp))
        CornerRivet(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
        CornerRivet(modifier = Modifier.align(Alignment.BottomStart).padding(4.dp))
        CornerRivet(modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))

        // Inner raised beveled metallic push-button key
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .scale(pressScale)
                .drawWithCache {
                    val outerR = CornerRadius(6.dp.toPx())
                    val innerR = CornerRadius(4.8.dp.toPx())
                    val rim = 1.2.dp.toPx()
                    val rimSize = Size(size.width - rim * 2, size.height - rim * 2)
                    val outerColor = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF060606)
                    val rimBrush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            listOf(Color(0xFFF7F5F0), Color(0xFFC9C4BA), Color(0xFFA8A298))
                        } else {
                            listOf(Color(0xFF565656), Color(0xFF2B2B2B), Color(0xFF1A1A1A))
                        }
                    )
                    val face = 2.4.dp.toPx()
                    val faceSize = Size(size.width - face * 2, size.height - face * 2)
                    val faceCorner = CornerRadius(4.dp.toPx())
                    val faceBrush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            if (isPressed) {
                                listOf(Color(0xFFC2BDB3), Color(0xFFD0CBC2))
                            } else {
                                listOf(Color(0xFFEBE8E1), Color(0xFFDDD9D1), Color(0xFFCEC9BF))
                            }
                        } else {
                            if (isPressed) {
                                listOf(Color(0xFF161616), Color(0xFF212121))
                            } else {
                                listOf(Color(0xFF2A2A2A), Color(0xFF1D1D1D), Color(0xFF151515))
                            }
                        }
                    )
                    onDrawBehind {
                        drawRoundRect(
                            color = outerColor,
                            size = size,
                            cornerRadius = outerR
                        )
                        drawRoundRect(
                            brush = rimBrush,
                            topLeft = Offset(rim, rim),
                            size = rimSize,
                            cornerRadius = innerR
                        )
                        drawRoundRect(
                            brush = faceBrush,
                            topLeft = Offset(face, face),
                            size = faceSize,
                            cornerRadius = faceCorner
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (showLed) {
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = 2.9.dp.toPx()
                        if (isLedActive) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        EffectGlowOrange.copy(alpha = 0.90f),
                                        EffectGlowOrange.copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    center = c,
                                    radius = r * 2.8f
                                ),
                                radius = r * 2.8f,
                                center = c
                            )
                            drawCircle(
                                color = EffectAccentOrange,
                                radius = r,
                                center = c
                            )
                            drawCircle(
                                color = Color(0xFFFFDFC2),
                                radius = r * 0.42f,
                                center = Offset(c.x - 0.5f, c.y - 0.5f)
                            )
                        } else {
                            drawCircle(color = if (colors.isLight) colors.ledRim else LedRimDark, radius = r * 1.18f, center = c)
                            drawCircle(color = if (colors.isLight) colors.ledInactive else LedInactiveDark, radius = r * 0.88f, center = c)
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = label,
                    style = TabularMonospaceStyle.copy(
                        color = when {
                            colors.isLight -> colors.textPrimary
                            showLed && isLedActive -> TextOffWhite
                            else -> Color(0xFFE6E6E6)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

private fun formatSignedDb(db: Float): String {
    val rounded = (db * 2f).roundToInt() / 2f
    return when {
        abs(rounded) < 0.05f -> "0.0 dB"
        rounded > 0f -> String.format(Locale.US, "+%.1f dB", rounded)
        else -> String.format(Locale.US, "%.1f dB", rounded)
    }
}

private fun formatCompressorReadout(amount: Float): String {
    return when {
        amount < 0.05f -> "OFF"
        amount >= 9.95f -> "MAX"
        else -> String.format(Locale.US, "%.1f", amount)
    }
}

private fun formatBalanceReadout(balance: Float): String {
    val pct = (abs(balance) * 100f).roundToInt().coerceIn(0, 100)
    return when {
        pct == 0 -> "L: 0% / R: 0%"
        balance < 0f -> "L: $pct%"
        else -> "R: $pct%"
    }
}
