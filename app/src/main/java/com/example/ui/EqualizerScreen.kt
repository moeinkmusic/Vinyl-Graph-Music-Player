package com.example.ui

import android.content.res.Configuration
import com.example.BuildConfig

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.CustomEqProfile
import com.example.audio.EqBandState
import com.example.audio.EqPreset
import com.example.audio.PlayerUiState
import com.example.ui.components.CornerRivet
import com.example.ui.components.LedIndicatorDot
import com.example.ui.components.carbonWeaveBackground
import com.example.ui.components.createCachedImageBitmap
import com.example.ui.components.performMechanicalDetentTick
import com.example.ui.theme.BraunLightTextPrimary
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
import kotlin.math.abs
import kotlin.math.roundToInt

private val WarmHardwareScaleColor = Color(0xFFD4976A)

@Composable
fun EqualizerScreen(
    uiState: PlayerUiState,
    onBackClick: () -> Unit,
    onToggleEqEnabled: (Boolean) -> Unit,
    onPreampChanged: (Float) -> Unit,
    onBandLevelChanged: (Int, Float) -> Unit,
    onOpenPresetsDialog: () -> Unit,
    onDismissPresetsDialog: () -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onSelectCustomProfile: (CustomEqProfile) -> Unit,
    onSaveNamedCustomProfile: (String) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onResetToDefault: () -> Unit,
    onBassDbChanged: (Float) -> Unit = {},
    onMidsDbChanged: (Float) -> Unit = {},
    onTrebleDbChanged: (Float) -> Unit = {},
    onCompressorChanged: (Float) -> Unit = {},
    onBalanceChanged: (Float) -> Unit = {},
    onSpeedRpmChanged: (Int) -> Unit = {},
    onResetEffects: () -> Unit = {},
    onToggleEffectsBypass: (Boolean) -> Unit = {},
    onToggleMono: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val colors = LocalVinylColors.current
    val headerTextColor = if (uiState.isLightTheme) BraunLightTextPrimary else TextOffWhite

    Box(
        modifier = modifier
            .fillMaxSize()
            .carbonWeaveBackground(isLightTheme = uiState.isLightTheme)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("equalizer_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLandscape) 1280.dp else 500.dp)
                .padding(horizontal = 14.dp, vertical = if (isLandscape) 1.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 2.dp else 6.dp)
        ) {
            // 1. TOP HEADER: BACK button (left), EQ & EFFECTS title (center), EQ ON/OFF switch (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isLandscape) Modifier.height(36.dp) else Modifier.padding(top = 2.dp)),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EqBackPushButton(
                    onClick = onBackClick,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    compactMode = isLandscape
                )

                Text(
                    text = "EQ & EFFECTS",
                    style = TabularMonospaceStyle.copy(
                        color = headerTextColor,
                        fontSize = if (isLandscape) 16.sp else 20.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = if (isLandscape) 1.8.sp else 2.2.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(bottom = if (isLandscape) 0.dp else 10.dp)
                        .testTag("equalizer_header_title")
                )

                EqPowerSlideSwitch(
                    isEqEnabled = uiState.isEqEnabled,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    onToggle = { onToggleEqEnabled(!uiState.isEqEnabled) },
                    compactMode = isLandscape
                )
            }

            // 1b. TWO-TAB MECHANICAL SWITCHER (`12-BAND EQ` | `EFFECTS & DSP`)
            EqSegmentedTabBar(
                selectedTabIndex = selectedTabIndex,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onSelectTab = { selectedTabIndex = it },
                barHeight = if (isLandscape) 29.dp else 48.dp,
                compactMode = isLandscape,
                modifier = Modifier.fillMaxWidth()
            )

            if (selectedTabIndex == 0) {
                // 2. HORIZONTAL PREAMP PANEL (Full-width framed metallic panel with -12, 0 dB, +12 scale)
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isLandscape) 44.dp else 68.dp)
                        .testTag("panel_preamp")
                ) {
                    PreampHorizontalFaderPanel(
                        preampDb = uiState.preampDb,
                        isEqEnabled = uiState.isEqEnabled,
                        hapticsEnabled = uiState.hapticFeedbackEnabled,
                        onPreampChanged = onPreampChanged,
                        compactMode = isLandscape,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 3. 12-CHANNEL HORIZONTAL FADER RACK
                // Landscape: 2-column split riveted panel (Left: 32Hz..1kHz | Right: 2kHz..16kHz)
                // Portrait: single vertical stack of all 12 channels
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("panel_twelve_band_eq")
                ) {
                    if (isLandscape) {
                        val leftBands = remember(uiState.eqBands) { uiState.eqBands.take(6) }
                        val rightBands = remember(uiState.eqBands) { uiState.eqBands.drop(6) }
                        val rackScrollState = rememberScrollState()
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val minRackHeight = 28.dp * 6 + 8.dp
                            val needsScroll = maxHeight < minRackHeight
                            val effectiveRackHeight = if (needsScroll) minRackHeight else maxHeight
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (needsScroll) {
                                            Modifier.verticalScroll(rackScrollState)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .height(effectiveRackHeight),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TwelveBandHorizontalEqRack(
                                    bands = leftBands,
                                    isEqEnabled = uiState.isEqEnabled,
                                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                                    onBandLevelChanged = onBandLevelChanged,
                                    bandIndexOffset = 0,
                                    compactMode = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                Canvas(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .padding(vertical = 8.dp)
                                ) {
                                    drawLine(
                                        color = if (colors.isLight) Color(0xFFB5B0A6) else Color(0xFF060606),
                                        start = Offset(0f, 0f),
                                        end = Offset(0f, size.height),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    drawLine(
                                        color = if (colors.isLight) Color(0xFFF7F5F0) else Color(0xFF2B2B2B),
                                        start = Offset(1.dp.toPx(), 0f),
                                        end = Offset(1.dp.toPx(), size.height),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                                TwelveBandHorizontalEqRack(
                                    bands = rightBands,
                                    isEqEnabled = uiState.isEqEnabled,
                                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                                    onBandLevelChanged = onBandLevelChanged,
                                    bandIndexOffset = 6,
                                    compactMode = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    } else {
                        TwelveBandHorizontalEqRack(
                            bands = uiState.eqBands,
                            isEqEnabled = uiState.isEqEnabled,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onBandLevelChanged = onBandLevelChanged,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // 4. SIMPLIFIED TWO-BUTTON BOTTOM CONTROL BAR:
                // Left: PRESET: [ACTIVE_NAME] | Right: RESET TO DEFAULT
                TwoButtonEqControlShelf(
                    activePresetName = uiState.activeEqPresetDisplayName,
                    isEqEnabled = uiState.isEqEnabled,
                    isPresetsDialogOpen = uiState.isEqPresetsDialogVisible,
                    isFlatActive = uiState.activeCustomPresetName == null && uiState.selectedEqPreset == EqPreset.FLAT,
                    highContrastLed = uiState.highContrastLeds,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    onOpenPresetsClick = onOpenPresetsDialog,
                    onResetToDefaultClick = onResetToDefault,
                    compactMode = isLandscape,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // TAB 2: EFFECTS & DSP (4 rotary knobs + Balance/Speed sliders + 3 action buttons)
                EffectsDspPanel(
                    uiState = uiState,
                    onBassDbChanged = onBassDbChanged,
                    onTrebleDbChanged = onTrebleDbChanged,
                    onMidsDbChanged = onMidsDbChanged,
                    onCompressorChanged = onCompressorChanged,
                    onBalanceChanged = onBalanceChanged,
                    onSpeedRpmChanged = onSpeedRpmChanged,
                    onResetEffects = onResetEffects,
                    onToggleEffectsBypass = onToggleEffectsBypass,
                    onToggleMono = onToggleMono,
                    isLandscape = isLandscape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }

            // 5. BOTTOM TECHNICAL TELEMETRY FOOTER
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = if (isLandscape) 0.dp else 1.dp)
                    .testTag("equalizer_telemetry_footer"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val leftTelemetry = if (selectedTabIndex == 1) {
                    val sr = uiState.currentTrack?.sampleRateHz ?: 48000
                    "${sr}Hz"
                } else {
                    when {
                        uiState.eqSaveStatusMessage != null -> "AUDIO: ${uiState.eqSaveStatusMessage}"
                        uiState.isEqEnabled -> "AUDIO: EQ ON"
                        else -> "AUDIO: BYPASS"
                    }
                }
                val footerFontSize = if (isLandscape) 10.sp else 11.5.sp
                Text(
                    text = leftTelemetry,
                    style = TabularMonospaceStyle.copy(
                        color = if (colors.isLight) colors.accentText else TelemetryOrange,
                        fontSize = footerFontSize,
                        lineHeight = if (isLandscape) 12.sp else 14.sp,
                        letterSpacing = 0.6.sp
                    ),
                    modifier = Modifier.testTag("eq_footer_status")
                )
                Text(
                    text = "BUILD ${BuildConfig.VERSION_NAME.removeSuffix(".0")}",
                    style = TabularMonospaceStyle.copy(
                        color = if (selectedTabIndex == 1) {
                            if (colors.isLight) colors.textSecondary else TextMutedGray
                        } else {
                            if (colors.isLight) colors.accentText else TelemetryOrange
                        },
                        fontSize = footerFontSize,
                        lineHeight = if (isLandscape) 12.sp else 14.sp,
                        letterSpacing = 0.6.sp
                    ),
                    modifier = Modifier.testTag("eq_footer_build")
                )
                if (selectedTabIndex == 1) {
                    val bitrateText = uiState.currentTrack?.let {
                        if (it.isLossless) "FLAC" else "${it.bitrateKbps}kbps"
                    } ?: "320kbps"
                    Text(
                        text = bitrateText,
                        style = TabularMonospaceStyle.copy(
                            color = if (colors.isLight) colors.accentText else TelemetryOrange,
                            fontSize = footerFontSize,
                            lineHeight = if (isLandscape) 12.sp else 14.sp,
                            letterSpacing = 0.6.sp
                        ),
                        modifier = Modifier.testTag("eq_footer_bitrate")
                    )
                }
            }
        }

        // 6. RIVETED MECHANICAL POP-UP DIALOG (EQ PRESETS)
        if (uiState.isEqPresetsDialogVisible) {
            EqPresetsPopupDialog(
                selectedBuiltInPreset = uiState.selectedEqPreset,
                activeCustomPresetName = uiState.activeCustomPresetName,
                customProfiles = uiState.customEqProfiles,
                highContrastLed = uiState.highContrastLeds,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onSelectBuiltInPreset = onSelectPreset,
                onSelectCustomProfile = onSelectCustomProfile,
                onSaveCustomProfile = onSaveNamedCustomProfile,
                onDeleteCustomProfile = onDeleteCustomProfile,
                onDismiss = onDismissPresetsDialog
            )
        }
    }
}

/**
 * Top-left BACK push button matching the Equalizer mockup.
 */
@Composable
private fun EqBackPushButton(
    onClick: () -> Unit,
    hapticsEnabled: Boolean,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = tween(60),
        label = "eqBackScale"
    )

    Column(
        modifier = modifier
            .testTag("eq_back_button")
            .semantics {
                role = Role.Button
                contentDescription = "Back to main player"
            }
            .pointerInput(hapticsEnabled, onClick) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if (tryAwaitRelease()) {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Release(press)
                            )
                        } else {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                            )
                        }
                    },
                    onTap = { onClick() }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(
                    width = if (compactMode) 46.dp else 48.dp,
                    height = if (compactMode) 23.dp else 34.dp
                )
                .scale(scale)
                .drawWithCache {
                    val outerR = CornerRadius(7.dp.toPx())
                    val innerR = CornerRadius(5.5.dp.toPx())
                    val pad = 1.8.dp.toPx()
                    val strokeW = 1.2.dp.toPx()
                    val capPad = 2.8.dp.toPx()
                    val outerColor = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF0A0A0A)
                    val rimColor = if (colors.isLight) Color(0xFFF7F5F0) else Color(0xFF3A3A3A)
                    val capBrush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            if (isPressed) {
                                listOf(Color(0xFFC0BBB1), Color(0xFFD0CBC2))
                            } else {
                                listOf(Color(0xFFF0EDE7), Color(0xFFDEDAD2), Color(0xFFC9C4BA))
                            }
                        } else {
                            if (isPressed) {
                                listOf(Color(0xFF1C1C1C), Color(0xFF282828))
                            } else {
                                listOf(Color(0xFF474747), Color(0xFF2B2B2B), Color(0xFF1E1E1E))
                            }
                        }
                    )
                    val innerSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val capSize = Size(size.width - capPad * 2, size.height - capPad * 2)
                    onDrawBehind {
                        drawRoundRect(
                            color = outerColor,
                            size = size,
                            cornerRadius = outerR
                        )
                        drawRoundRect(
                            color = rimColor,
                            topLeft = Offset(pad, pad),
                            size = innerSize,
                            cornerRadius = innerR,
                            style = Stroke(width = strokeW)
                        )
                        drawRoundRect(
                            brush = capBrush,
                            topLeft = Offset(capPad, capPad),
                            size = capSize,
                            cornerRadius = innerR
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .drawWithCache {
                        val cy = size.height / 2f
                        val w = size.width
                        val arrowHead = Path().apply {
                            moveTo(w * 0.18f, cy)
                            lineTo(w * 0.48f, cy - size.height * 0.28f)
                            lineTo(w * 0.48f, cy + size.height * 0.28f)
                            close()
                        }
                        val lineStart = Offset(w * 0.42f, cy)
                        val lineEnd = Offset(w * 0.82f, cy)
                        val lineWidth = 2.6.dp.toPx()
                        val arrowColor = if (colors.isLight) colors.textPrimary else Color(0xFF141414)
                        onDrawBehind {
                            drawPath(arrowHead, color = arrowColor)
                            drawLine(
                                color = arrowColor,
                                start = lineStart,
                                end = lineEnd,
                                strokeWidth = lineWidth,
                                cap = StrokeCap.Round
                            )
                        }
                    }
            )
        }
        Spacer(modifier = Modifier.height(if (compactMode) 1.dp else 3.dp))
        Text(
            text = "BACK",
            style = TabularMonospaceStyle.copy(
                color = if (colors.isLight) colors.accentText else TelemetryOrange,
                fontSize = if (compactMode) 8.5.sp else 10.sp,
                lineHeight = if (compactMode) 9.5.sp else 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp
            )
        )
    }
}

/**
 * Top-right EQ ON/OFF mechanical slide switch with embedded glowing orange LED indicator.
 */
@Composable
private fun EqPowerSlideSwitch(
    isEqEnabled: Boolean,
    hapticsEnabled: Boolean,
    onToggle: () -> Unit,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val slideFraction by animateFloatAsState(
        targetValue = if (isEqEnabled) 0f else 1f,
        animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
        label = "eqPowerSlide"
    )

    Column(
        modifier = modifier
            .testTag("eq_on_off_switch")
            .semantics {
                role = Role.Switch
                contentDescription = if (isEqEnabled) "Equalizer On" else "Equalizer Off"
            }
            .pointerInput(hapticsEnabled, onToggle) {
                detectTapGestures {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onToggle()
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier.size(
                width = if (compactMode) 60.dp else 66.dp,
                height = if (compactMode) 23.dp else 34.dp
            )
        ) {
            val outerCorner = CornerRadius(10.dp.toPx())
            val innerCorner = CornerRadius(8.dp.toPx())

            // Outer metallic housing
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = if (colors.isLight) {
                        listOf(Color(0xFFF2F0EA), Color(0xFFABA59B))
                    } else {
                        listOf(Color(0xFF424242), Color(0xFF1E1E1E))
                    }
                ),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = outerCorner
            )

            // Recessed track
            val inset = 2.4.dp.toPx()
            val innerSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = if (colors.isLight) {
                        listOf(Color(0xFFB5B0A6), Color(0xFFC7C2B8), Color(0xFFB9B4AA))
                    } else {
                        listOf(Color(0xFF171717), Color(0xFF2A2A2A), Color(0xFF1D1D1D))
                    }
                ),
                topLeft = Offset(inset, inset),
                size = innerSize,
                cornerRadius = innerCorner
            )

            // Glowing orange LED dot inside track (on right when thumb is left, or left when thumb is right)
            val ledX = if (isEqEnabled) size.width * 0.77f else size.width * 0.23f
            val ledCenter = Offset(ledX, size.height / 2f)
            val ledR = 2.6.dp.toPx()

            if (isEqEnabled) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LedActiveOrange.copy(alpha = 0.85f),
                            LedActiveOrange.copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = ledCenter,
                        radius = ledR * 3.2f
                    ),
                    radius = ledR * 3.2f,
                    center = ledCenter
                )
                drawCircle(
                    color = LedActiveOrange,
                    radius = ledR,
                    center = ledCenter
                )
                drawCircle(
                    color = Color(0xFFFFD0B0),
                    radius = ledR * 0.4f,
                    center = Offset(ledCenter.x - 0.5f, ledCenter.y - 0.5f)
                )
            } else {
                drawCircle(
                    color = if (colors.isLight) colors.ledRim else LedRimDark,
                    radius = ledR * 1.25f,
                    center = ledCenter
                )
                drawCircle(
                    color = if (colors.isLight) colors.ledInactive else LedInactiveDark,
                    radius = ledR * 0.9f,
                    center = ledCenter
                )
            }

            // Sliding rounded-rectangular metallic thumb with center vertical grip ridge
            val thumbPad = 4.dp.toPx()
            val thumbW = innerSize.width * 0.52f
            val thumbH = size.height - thumbPad * 2
            val maxTravel = size.width - thumbPad * 2 - thumbW
            val thumbX = thumbPad + maxTravel * slideFraction
            val thumbY = thumbPad
            val thumbCorner = CornerRadius(6.dp.toPx())

            drawRoundRect(
                color = if (colors.isLight) Color(0x38000000) else Color.Black.copy(alpha = 0.6f),
                topLeft = Offset(thumbX + 1.dp.toPx(), thumbY + 1.2.dp.toPx()),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = if (colors.isLight) {
                        listOf(
                            Color(0xFFD0CBC2),
                            Color(0xFFF4F2EC),
                            Color(0xFFE1DDD6),
                            Color(0xFFC7C2B8)
                        )
                    } else {
                        listOf(
                            Color(0xFF4A4A4A),
                            Color(0xFF757575),
                            Color(0xFF5C5C5C),
                            Color(0xFF424242)
                        )
                    },
                    startX = thumbX,
                    endX = thumbX + thumbW
                ),
                topLeft = Offset(thumbX, thumbY),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner
            )
            drawRoundRect(
                color = if (colors.isLight) {
                    Color(0xFF9A948A).copy(alpha = 0.72f)
                } else {
                    Color(0xFF8C8C8C).copy(alpha = 0.5f)
                },
                topLeft = Offset(thumbX, thumbY),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner,
                style = Stroke(width = 0.8.dp.toPx())
            )

            // Center vertical grip slot on thumb
            val ridgeW = 3.2.dp.toPx()
            val ridgeX = thumbX + (thumbW - ridgeW) / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = if (colors.isLight) {
                        listOf(Color(0xFF8E8980), Color(0xFFF7F5F0), Color(0xFF9B968C))
                    } else {
                        listOf(Color(0xFF282828), Color(0xFF989898), Color(0xFF323232))
                    },
                    startX = ridgeX,
                    endX = ridgeX + ridgeW
                ),
                topLeft = Offset(ridgeX, thumbY + 3.dp.toPx()),
                size = Size(ridgeW, thumbH - 6.dp.toPx()),
                cornerRadius = CornerRadius(1.2.dp.toPx())
            )
        }

        Spacer(modifier = Modifier.height(if (compactMode) 1.dp else 3.dp))
        Text(
            text = "EQ ON/OFF",
            style = TabularMonospaceStyle.copy(
                color = if (colors.isLight) colors.accentText else TelemetryOrange,
                fontSize = if (compactMode) 8.5.sp else 10.sp,
                lineHeight = if (compactMode) 9.5.sp else 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp
            )
        )
    }
}

/**
 * Horizontal PREAMP Panel:
 * Full-width framed metallic panel directly below the header with "PREAMP" label on the left,
 * top calibration tick marks, horizontal recessed track slot with metallic fader cap & center orange LED,
 * and "-12", "0 dB", and "+12" scale markings below the track.
 */
@Composable
private fun PreampHorizontalFaderPanel(
    preampDb: Float,
    isEqEnabled: Boolean,
    hapticsEnabled: Boolean,
    onPreampChanged: (Float) -> Unit,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val scaleColor = if (colors.isLight) Color(0xFF9C4A1A) else WarmHardwareScaleColor
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()
    val currentPreampDb by rememberUpdatedState(preampDb)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentOnPreampChanged by rememberUpdatedState(onPreampChanged)

    Row(
        modifier = modifier.padding(horizontal = 12.dp, vertical = if (compactMode) 2.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "PREAMP",
            style = TabularMonospaceStyle.copy(
                color = scaleColor,
                fontSize = if (compactMode) 12.5.sp else 14.5.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = if (compactMode) 0.8.sp else 1.0.sp
            ),
            modifier = Modifier.width(if (compactMode) 60.dp else 68.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("preamp_fader_canvas")
                .semantics {
                    contentDescription = "Preamp gain fader ${preampDb.roundToInt()} dB"
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val leftPad = 14.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val norm = ((offset.x - leftPad) / usableW).coerceIn(0f, 1f)
                        val prevDb = currentPreampDb
                        val newDb = (-12f + norm * 24f).coerceIn(-12f, 12f)
                        val crossedZero = (prevDb < -0.25f && newDb > 0.25f) ||
                            (prevDb > 0.25f && newDb < -0.25f) ||
                            (abs(prevDb) > 0.75f && abs(newDb) <= 0.35f)
                        if (crossedZero && currentHaptics) {
                            performMechanicalDetentTick(view, haptic)
                        }
                        currentOnPreampChanged(newDb)
                    }
                }
                .pointerInput(Unit) {
                    var prevDb = 0f
                    var wasInZeroZone = false
                    detectHorizontalDragGestures(
                        onDragStart = {
                            prevDb = currentPreampDb
                            wasInZeroZone = abs(prevDb) <= 0.25f
                        }
                    ) { change, _ ->
                        change.consume()
                        val leftPad = 14.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val norm = ((change.position.x - leftPad) / usableW).coerceIn(0f, 1f)
                        val newDb = (-12f + norm * 24f).coerceIn(-12f, 12f)
                        val inZeroZone = abs(newDb) <= 0.25f
                        val jumpedOverZero = (prevDb < -0.25f && newDb > 0.25f) ||
                            (prevDb > 0.25f && newDb < -0.25f)
                        if ((jumpedOverZero || (inZeroZone && !wasInZeroZone)) && currentHaptics) {
                            performMechanicalDetentTick(view, haptic)
                            wasInZeroZone = true
                        } else if (abs(newDb) >= 0.75f) {
                            wasInZeroZone = false
                        }
                        prevDb = newDb
                        currentOnPreampChanged(newDb)
                    }
                }
                .drawWithCache {
                    val wPx = size.width.roundToInt().coerceAtLeast(2)
                    val hPx = size.height.roundToInt().coerceAtLeast(2)
                    val staticBitmap = createCachedImageBitmap(
                        widthPx = wPx,
                        heightPx = hPx,
                        density = Density(density, fontScale)
                    ) {
                        val trackLeft = 14.dp.toPx()
                        val trackRight = size.width - 14.dp.toPx()
                        val trackWidth = (trackRight - trackLeft).coerceAtLeast(10f)
                        val trackCenterY = size.height * (if (compactMode) 0.46f else 0.45f)

                        // 1. Top row of 17 vertical scale tick marks above the horizontal PREAMP track
                        val tickCount = 16
                        val tickBottomY = trackCenterY - (if (compactMode) 7.dp else 8.5.dp).toPx()
                        for (i in 0..tickCount) {
                            val frac = i.toFloat() / tickCount
                            val x = trackLeft + frac * trackWidth
                            val isMajor = i == 0 || i == tickCount / 2 || i == tickCount
                            val tickH = if (compactMode) {
                                if (isMajor) 4.2.dp.toPx() else 2.6.dp.toPx()
                            } else {
                                if (isMajor) 5.5.dp.toPx() else 3.5.dp.toPx()
                            }
                            drawLine(
                                color = scaleColor.copy(alpha = if (isMajor) 0.88f else 0.52f),
                                start = Offset(x, tickBottomY - tickH),
                                end = Offset(x, tickBottomY),
                                strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.9.dp.toPx()
                            )
                        }

                        // 2. Horizontal recessed metallic track slot
                        drawHorizontalFaderTrackSlot(
                            leftX = trackLeft - 10.dp.toPx(),
                            rightX = trackRight + 10.dp.toPx(),
                            centerY = trackCenterY,
                            outerHeight = (if (compactMode) 7.2.dp else 9.dp).toPx(),
                            colors = colors
                        )

                        // 3. Bottom scale markings (-12, 0 dB, +12) directly below the track
                        val scaleStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Normal,
                            fontSize = if (compactMode) 9.5.sp else 10.5.sp,
                            fontFeatureSettings = "tnum",
                            color = scaleColor
                        )
                        val scaleY = trackCenterY + (if (compactMode) 6.5.dp else 9.5.dp).toPx()

                        val minMeasured = textMeasurer.measure("-12", scaleStyle)
                        drawText(
                            textLayoutResult = minMeasured,
                            topLeft = Offset(
                                (trackLeft - minMeasured.size.width / 2f).coerceAtLeast(0f),
                                scaleY
                            )
                        )

                        val zeroMeasured = textMeasurer.measure("0 dB", scaleStyle)
                        drawText(
                            textLayoutResult = zeroMeasured,
                            topLeft = Offset(
                                trackLeft + trackWidth * 0.5f - zeroMeasured.size.width / 2f,
                                scaleY
                            )
                        )

                        val maxMeasured = textMeasurer.measure("+12", scaleStyle)
                        drawText(
                            textLayoutResult = maxMeasured,
                            topLeft = Offset(
                                (trackRight - maxMeasured.size.width / 2f)
                                    .coerceAtMost((size.width - maxMeasured.size.width).coerceAtLeast(0f)),
                                scaleY
                            )
                        )
                    }
                    onDrawBehind {
                        drawImage(staticBitmap)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackLeft = 14.dp.toPx()
                val trackRight = size.width - 14.dp.toPx()
                val trackWidth = (trackRight - trackLeft).coerceAtLeast(10f)
                val trackCenterY = size.height * (if (compactMode) 0.46f else 0.45f)
                val thumbNorm = ((preampDb.coerceIn(-12f, 12f) + 12f) / 24f).coerceIn(0f, 1f)
                val thumbCenterX = trackLeft + thumbNorm * trackWidth
                drawHorizontalHardwareFaderCap(
                    center = Offset(thumbCenterX, trackCenterY),
                    capWidth = (if (compactMode) 28.dp else 31.dp).toPx(),
                    capHeight = (if (compactMode) 15.dp else 19.dp).toPx(),
                    isLedActive = isEqEnabled,
                    colors = colors
                )
            }
        }
    }
}

/**
 * 12-Channel Horizontal Fader Rack:
 * Single framed hardware panel containing 12 evenly spaced horizontal fader tracks stacked vertically
 * from top to bottom (32Hz, 64Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 12kHz, 14kHz, 16kHz),
 * with -12 dB (left) to 0 dB (center) to +12 dB (right) inter-track tick marks and metallic slider caps
 * with glowing orange LEDs. All 12 rows fit comfortably on portrait screens without vertical scrolling.
 */
@Composable
private fun TwelveBandHorizontalEqRack(
    bands: List<EqBandState>,
    isEqEnabled: Boolean,
    hapticsEnabled: Boolean,
    onBandLevelChanged: (Int, Float) -> Unit,
    bandIndexOffset: Int = 0,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val scaleColor = if (colors.isLight) Color(0xFF9C4A1A) else WarmHardwareScaleColor
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()
    val currentBands by rememberUpdatedState(bands)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentOnBandLevelChanged by rememberUpdatedState(onBandLevelChanged)
    val currentOffset by rememberUpdatedState(bandIndexOffset)
    val freqLabelsKey = remember(bands) { bands.joinToString("|") { it.freqLabel } }

    Box(
        modifier = modifier
            .padding(horizontal = if (compactMode) 10.dp else 12.dp, vertical = if (compactMode) 4.dp else 6.dp)
            .testTag(if (compactMode) "twelve_band_eq_col_$bandIndexOffset" else "twelve_band_eq_canvas")
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val activeBands = currentBands
                    if (activeBands.isEmpty()) return@detectTapGestures
                    val safeHeight = size.height.toFloat().coerceAtLeast(1f)
                    val labelMargin = if (compactMode) 46.dp.toPx() else 54.dp.toPx()
                    val trackLeft = labelMargin + 14.dp.toPx()
                    val trackRight = size.width - 14.dp.toPx()
                    val usableW = (trackRight - trackLeft).coerceAtLeast(1f)

                    val localIdx = ((offset.y / safeHeight) * activeBands.size)
                        .toInt()
                        .coerceIn(0, activeBands.lastIndex)
                    val norm = ((offset.x - trackLeft) / usableW).coerceIn(0f, 1f)
                    val prevDb = activeBands[localIdx].levelDb
                    val newDb = (-12f + norm * 24f).coerceIn(-12f, 12f)
                    val crossedZero = (prevDb < -0.25f && newDb > 0.25f) ||
                        (prevDb > 0.25f && newDb < -0.25f) ||
                        (abs(prevDb) > 0.75f && abs(newDb) <= 0.35f)
                    if (crossedZero && currentHaptics) {
                        performMechanicalDetentTick(view, haptic)
                    }
                    currentOnBandLevelChanged(currentOffset + localIdx, newDb)
                }
            }
            .pointerInput(Unit) {
                var activeDragBand = -1
                var prevDb = 0f
                var wasInZeroZone = false
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        val activeBands = currentBands
                        if (activeBands.isNotEmpty()) {
                            val safeHeight = size.height.toFloat().coerceAtLeast(1f)
                            activeDragBand = ((startOffset.y / safeHeight) * activeBands.size)
                                .toInt()
                                .coerceIn(0, activeBands.lastIndex)
                            prevDb = activeBands.getOrNull(activeDragBand)?.levelDb ?: 0f
                            wasInZeroZone = abs(prevDb) <= 0.25f
                        }
                    }
                ) { change, _ ->
                    val activeBands = currentBands
                    if (activeBands.isEmpty()) return@detectHorizontalDragGestures
                    change.consume()
                    val labelMargin = if (compactMode) 46.dp.toPx() else 54.dp.toPx()
                    val trackLeft = labelMargin + 14.dp.toPx()
                    val trackRight = size.width - 14.dp.toPx()
                    val usableW = (trackRight - trackLeft).coerceAtLeast(1f)

                    val localIdx = activeDragBand.coerceIn(0, activeBands.lastIndex)
                    val norm = ((change.position.x - trackLeft) / usableW).coerceIn(0f, 1f)
                    val newDb = (-12f + norm * 24f).coerceIn(-12f, 12f)
                    val inZeroZone = abs(newDb) <= 0.25f
                    val jumpedOverZero = (prevDb < -0.25f && newDb > 0.25f) ||
                        (prevDb > 0.25f && newDb < -0.25f)
                    if ((jumpedOverZero || (inZeroZone && !wasInZeroZone)) && currentHaptics) {
                        performMechanicalDetentTick(view, haptic)
                        wasInZeroZone = true
                    } else if (abs(newDb) >= 0.75f) {
                        wasInZeroZone = false
                    }
                    prevDb = newDb
                    currentOnBandLevelChanged(currentOffset + localIdx, newDb)
                }
            }
            .drawWithCache {
                val labelList = if (freqLabelsKey.isEmpty()) emptyList() else freqLabelsKey.split("|")
                val wPx = size.width.roundToInt().coerceAtLeast(2)
                val hPx = size.height.roundToInt().coerceAtLeast(2)
                val staticRackBitmap = if (labelList.isEmpty()) {
                    null
                } else {
                    createCachedImageBitmap(
                        widthPx = wPx,
                        heightPx = hPx,
                        density = Density(density, fontScale)
                    ) {
                        val labelMargin = if (compactMode) 46.dp.toPx() else 54.dp.toPx()
                        val trackLeft = labelMargin + 14.dp.toPx()
                        val trackRight = size.width - 14.dp.toPx()
                        val trackWidth = (trackRight - trackLeft).coerceAtLeast(10f)
                        val rowHeight = size.height.coerceAtLeast(1f) / labelList.size.toFloat()
                        val freqLabelStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum",
                            color = scaleColor
                        )
                        val tickSubdivisions = 16
                        val trackOuterHeight = (rowHeight * 0.25f).coerceIn(6.5.dp.toPx(), 8.8.dp.toPx())

                        labelList.forEachIndexed { idx, freqLabel ->
                            val rowTop = idx * rowHeight
                            val trackCenterY = rowTop + rowHeight * 0.42f

                            // 1. Left frequency label (32Hz, 64Hz, 125Hz, ..., 16kHz)
                            val freqMeasured = textMeasurer.measure(freqLabel, freqLabelStyle)
                            drawText(
                                textLayoutResult = freqMeasured,
                                topLeft = Offset(
                                    (labelMargin - freqMeasured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                                    trackCenterY - freqMeasured.size.height / 2f
                                )
                            )

                            // 2. Horizontal recessed metallic fader track slot
                            drawHorizontalFaderTrackSlot(
                                leftX = trackLeft - 10.dp.toPx(),
                                rightX = trackRight + 10.dp.toPx(),
                                centerY = trackCenterY,
                                outerHeight = trackOuterHeight,
                                colors = colors
                            )

                            // 3. Inter-row horizontal calibration tick marks below each track
                            if (idx < labelList.lastIndex) {
                                val tickCenterY = rowTop + rowHeight * 0.86f
                                for (t in 0..tickSubdivisions) {
                                    val frac = t.toFloat() / tickSubdivisions
                                    val x = trackLeft + frac * trackWidth
                                    val isMajor = t == 0 || t == tickSubdivisions / 2 || t == tickSubdivisions
                                    val halfTickH = if (isMajor) 2.5.dp.toPx() else 1.5.dp.toPx()
                                    drawLine(
                                        color = scaleColor.copy(alpha = if (isMajor) 0.85f else 0.46f),
                                        start = Offset(x, tickCenterY - halfTickH),
                                        end = Offset(x, tickCenterY + halfTickH),
                                        strokeWidth = if (isMajor) 1.15.dp.toPx() else 0.85.dp.toPx()
                                    )
                                }
                            }
                        }
                    }
                }
                onDrawBehind {
                    if (staticRackBitmap != null) {
                        drawImage(staticRackBitmap)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (bands.isEmpty()) return@Canvas
            val labelMargin = if (compactMode) 46.dp.toPx() else 54.dp.toPx()
            val trackLeft = labelMargin + 14.dp.toPx()
            val trackRight = size.width - 14.dp.toPx()
            val trackWidth = (trackRight - trackLeft).coerceAtLeast(10f)
            val rowHeight = size.height.coerceAtLeast(1f) / bands.size.toFloat()
            val capWidth = if (compactMode) 26.dp.toPx() else 29.dp.toPx()
            val capHeight = (rowHeight * 0.56f).coerceIn(12.dp.toPx(), 18.5.dp.toPx())

            bands.forEachIndexed { idx, band ->
                val trackCenterY = idx * rowHeight + rowHeight * 0.42f
                val norm = ((band.levelDb.coerceIn(-12f, 12f) + 12f) / 24f).coerceIn(0f, 1f)
                val thumbCenterX = trackLeft + norm * trackWidth
                drawHorizontalHardwareFaderCap(
                    center = Offset(thumbCenterX, trackCenterY),
                    capWidth = capWidth,
                    capHeight = capHeight,
                    isLedActive = isEqEnabled,
                    colors = colors
                )
            }
        }
    }
}

/**
 * Draws a horizontal recessed mixer track slot with raised brushed-metallic rails and a dark inner channel.
 */
private fun DrawScope.drawHorizontalFaderTrackSlot(
    leftX: Float,
    rightX: Float,
    centerY: Float,
    outerHeight: Float,
    colors: VinylColorPalette = DarkVinylColors
) {
    val slotWidth = (rightX - leftX).coerceAtLeast(10f)
    val outerCorner = CornerRadius(outerHeight / 2f, outerHeight / 2f)

    // Outer dark shadow trench
    drawRoundRect(
        color = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF060606),
        topLeft = Offset(leftX - 1.dp.toPx(), centerY - outerHeight / 2f - 1.dp.toPx()),
        size = Size(slotWidth + 2.dp.toPx(), outerHeight + 2.dp.toPx()),
        cornerRadius = outerCorner
    )

    // Raised metallic track rail
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (colors.isLight) {
                listOf(Color(0xFFB5B0A6), Color(0xFFE0DCD4), Color(0xFFABA59B))
            } else {
                listOf(Color(0xFF3E3E3E), Color(0xFF6B6B6B), Color(0xFF3A3A3A))
            },
            startY = centerY - outerHeight / 2f,
            endY = centerY + outerHeight / 2f
        ),
        topLeft = Offset(leftX, centerY - outerHeight / 2f),
        size = Size(slotWidth, outerHeight),
        cornerRadius = outerCorner
    )

    // Deep recessed inner fader slit
    val innerHeight = (outerHeight * 0.42f).coerceAtLeast(2.6.dp.toPx())
    val innerPad = 3.dp.toPx()
    drawRoundRect(
        color = if (colors.isLight) Color(0xFF7E7970) else Color(0xFF080808),
        topLeft = Offset(leftX + innerPad, centerY - innerHeight / 2f),
        size = Size((slotWidth - innerPad * 2).coerceAtLeast(4f), innerHeight),
        cornerRadius = CornerRadius(innerHeight / 2f, innerHeight / 2f)
    )
}

/**
 * Draws the realistic 3D horizontal brushed-metal mixer fader cap with beveled left/right metallic shoulders,
 * vertical grip ridges, and a glowing warm orange LED dot in the center vertical groove.
 */
private fun DrawScope.drawHorizontalHardwareFaderCap(
    center: Offset,
    capWidth: Float,
    capHeight: Float,
    isLedActive: Boolean,
    colors: VinylColorPalette = DarkVinylColors
) {
    val topLeft = Offset(center.x - capWidth / 2f, center.y - capHeight / 2f)
    val capSize = Size(capWidth, capHeight)
    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

    // 1. Cast drop shadow onto the fader track
    drawRoundRect(
        color = if (colors.isLight) Color(0x3D000000) else Color.Black.copy(alpha = 0.72f),
        topLeft = Offset(topLeft.x + 1.dp.toPx(), topLeft.y + 2.2.dp.toPx()),
        size = capSize,
        cornerRadius = corner
    )

    // 2. Main fader cap body with horizontal contoured metallic gradient
    drawRoundRect(
        brush = if (colors.isLight) {
            Brush.horizontalGradient(
                0.00f to Color(0xFFF2F0EA),
                0.13f to Color(0xFFD9D5CD),
                0.17f to Color(0xFFC0BBB2),
                0.45f to Color(0xFFE4E0D8),
                0.50f to Color(0xFF8E8980),
                0.55f to Color(0xFFE4E0D8),
                0.83f to Color(0xFFC0BBB2),
                0.87f to Color(0xFFEEECE6),
                1.00f to Color(0xFFC9C4BA),
                startX = topLeft.x,
                endX = topLeft.x + capWidth
            )
        } else {
            Brush.horizontalGradient(
                0.00f to Color(0xFF7E7E7E), // Left bevel shoulder
                0.13f to Color(0xFF525252),
                0.17f to Color(0xFF2B2B2B),
                0.45f to Color(0xFF4A4A4A),
                0.50f to Color(0xFF1A1A1A), // Center recessed vertical groove for LED
                0.55f to Color(0xFF4A4A4A),
                0.83f to Color(0xFF2B2B2B),
                0.87f to Color(0xFF6B6B6B), // Right bevel shoulder
                1.00f to Color(0xFF3A3A3A),
                startX = topLeft.x,
                endX = topLeft.x + capWidth
            )
        },
        topLeft = topLeft,
        size = capSize,
        cornerRadius = corner
    )

    // 3. Subtle vertical grip serrations on left and right slopes
    val gripOffsets = floatArrayOf(0.24f, 0.33f, 0.67f, 0.76f)
    for (frac in gripOffsets) {
        val gx = topLeft.x + capWidth * frac
        drawLine(
            color = if (colors.isLight) Color(0xFF6E6A63).copy(alpha = 0.52f) else Color.Black.copy(alpha = 0.36f),
            start = Offset(gx, topLeft.y + 1.8.dp.toPx()),
            end = Offset(gx, topLeft.y + capHeight - 1.8.dp.toPx()),
            strokeWidth = 0.9.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = if (colors.isLight) 0.45f else 0.13f),
            start = Offset(gx + 0.9.dp.toPx(), topLeft.y + 1.8.dp.toPx()),
            end = Offset(gx + 0.9.dp.toPx(), topLeft.y + capHeight - 1.8.dp.toPx()),
            strokeWidth = 0.75.dp.toPx()
        )
    }

    // 4. Center vertical dark line groove across the fader cap waist
    drawLine(
        color = if (colors.isLight) Color(0xFF6E6A63) else Color(0xFF141414),
        start = Offset(center.x, topLeft.y + 1.2.dp.toPx()),
        end = Offset(center.x, topLeft.y + capHeight - 1.2.dp.toPx()),
        strokeWidth = 1.8.dp.toPx()
    )

    // 5. Outer metallic border around fader cap
    drawRoundRect(
        color = if (colors.isLight) Color(0xFF8E8980).copy(alpha = 0.75f) else Color(0xFF787878).copy(alpha = 0.58f),
        topLeft = topLeft,
        size = capSize,
        cornerRadius = corner,
        style = Stroke(width = 0.85.dp.toPx())
    )

    // 6. Glowing warm orange LED dot right in the center of the fader cap
    val ledRadius = 2.1.dp.toPx()
    if (isLedActive) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LedActiveOrange.copy(alpha = 0.88f),
                    LedActiveOrange.copy(alpha = 0.32f),
                    Color.Transparent
                ),
                center = center,
                radius = ledRadius * 2.9f
            ),
            radius = ledRadius * 2.9f,
            center = center
        )
        drawCircle(
            color = LedActiveOrange,
            radius = ledRadius,
            center = center
        )
        drawCircle(
            color = Color(0xFFFFD8B8),
            radius = ledRadius * 0.42f,
            center = Offset(center.x - 0.35f, center.y - 0.35f)
        )
    } else {
        drawCircle(
            color = if (colors.isLight) colors.ledRim else LedRimDark,
            radius = ledRadius * 1.15f,
            center = center
        )
        drawCircle(
            color = if (colors.isLight) colors.ledInactive else LedInactiveDark,
            radius = ledRadius * 0.85f,
            center = center
        )
    }
}

/**
 * Simplified Bottom Bar on EQ Screen:
 * Two side-by-side wide tactile mechanical push buttons matching our dark metallic-matte
 * hardware style, monospace typography, and glowing orange LED indicators:
 * 1. Left Button (`PRESET: [ACTIVE_NAME]`): Displays a glowing orange LED dot above the button and
 *    the currently active preset name (e.g., `PRESET: FLAT`, `PRESET: TREBLE BOOST`, `PRESET: ELECTRO`).
 * 2. Right Button (`RESET TO DEFAULT`): Tactile mechanical push button that resets PREAMP and
 *    all 12 frequency bands back to 0 dB, sets active preset to FLAT, and updates live audio DSP.
 */
@Composable
private fun TwoButtonEqControlShelf(
    activePresetName: String,
    isEqEnabled: Boolean,
    isPresetsDialogOpen: Boolean,
    isFlatActive: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onOpenPresetsClick: () -> Unit,
    onResetToDefaultClick: () -> Unit,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    Box(
        modifier = modifier
            .drawWithCache {
                val corner = CornerRadius(10.dp.toPx())
                val deckBrush = Brush.verticalGradient(
                    colors = if (colors.isLight) {
                        listOf(Color(0xFFDAD6CE), Color(0xFFCEC9BF), Color(0xFFC5C0B6))
                    } else {
                        listOf(Color(0xFF1A1A1A), Color(0xFF121212), Color(0xFF0E0E0E))
                    }
                )
                val topColor = if (colors.isLight) Color(0xFFF7F5F0) else Color(0xFF2B2B2B)
                val botColor = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF060606)
                val padX = 6.dp.toPx()
                val topY = 0.5.dp.toPx()
                val botY = size.height - 0.5.dp.toPx()
                val topW = 1.dp.toPx()
                val botW = 1.5.dp.toPx()
                onDrawBehind {
                    drawRoundRect(
                        brush = deckBrush,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner
                    )
                    drawLine(
                        color = topColor,
                        start = Offset(padX, topY),
                        end = Offset(size.width - padX, topY),
                        strokeWidth = topW
                    )
                    drawLine(
                        color = botColor,
                        start = Offset(padX, botY),
                        end = Offset(size.width - padX, botY),
                        strokeWidth = botW
                    )
                }
            }
            .padding(horizontal = if (compactMode) 8.dp else 10.dp, vertical = if (compactMode) 2.dp else 8.dp)
            .testTag("eq_preset_save_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compactMode) 10.dp else 12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // 1. Left Wide Button: PRESET: [ACTIVE_NAME] with glowing orange LED indicator above
            WideMechanicalEqActionButton(
                label = "PRESET: $activePresetName",
                showTopLed = true,
                isLedActive = isEqEnabled || isPresetsDialogOpen,
                highContrastLed = highContrastLed,
                hapticsEnabled = hapticsEnabled,
                onClick = onOpenPresetsClick,
                testTagName = "eq_btn_open_presets",
                compactMode = compactMode,
                modifier = Modifier.weight(1f)
            )

            // 2. Right Wide Button: RESET TO DEFAULT
            WideMechanicalEqActionButton(
                label = "RESET TO DEFAULT",
                showTopLed = false,
                isLedActive = isEqEnabled && isFlatActive,
                highContrastLed = highContrastLed,
                hapticsEnabled = hapticsEnabled,
                onClick = onResetToDefaultClick,
                testTagName = "eq_btn_reset_default",
                compactMode = compactMode,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WideMechanicalEqActionButton(
    label: String,
    showTopLed: Boolean,
    isLedActive: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressOffsetY by animateDpAsState(
        targetValue = if (isPressed) 1.2.dp else 0.dp,
        animationSpec = tween(60),
        label = "eqWideBtnOffset"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(60),
        label = "eqWideBtnScale"
    )

    Column(
        modifier = modifier
            .testTag(testTagName)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .pointerInput(hapticsEnabled, onClick) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if (tryAwaitRelease()) {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Release(press)
                            )
                        } else {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                            )
                        }
                    },
                    onTap = { onClick() }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showTopLed) {
            LedIndicatorDot(
                isActive = isLedActive,
                highContrast = highContrastLed,
                dotSize = if (compactMode) 4.dp else 5.5.dp
            )
            Spacer(modifier = Modifier.height(if (compactMode) 2.dp else 6.dp))
        } else {
            Spacer(modifier = Modifier.height(if (compactMode) 6.dp else 11.5.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compactMode) 30.dp else 48.dp)
                .offset(y = pressOffsetY)
                .scale(pressScale)
                .drawWithCache {
                    val wPx = size.width.roundToInt().coerceAtLeast(2)
                    val hPx = size.height.roundToInt().coerceAtLeast(2)
                    val plateBitmap = createCachedImageBitmap(
                        widthPx = wPx,
                        heightPx = hPx,
                        density = Density(density, fontScale)
                    ) {
                        drawKnurledMetalButtonPlate(
                            isPressed = isPressed,
                            isHighlighted = false,
                            colors = colors
                        )
                    }
                    onDrawBehind {
                        drawImage(plateBitmap)
                    }
                }
                .padding(horizontal = 8.dp, vertical = if (compactMode) 2.dp else 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TabularMonospaceStyle.copy(
                    color = colors.textPrimary,
                    fontSize = if (compactMode) 11.sp else 12.sp,
                    lineHeight = if (compactMode) 12.5.sp else 14.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.7.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = if (compactMode) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Riveted Mechanical Pop-Up Dialog (`EQ PRESETS`):
 * - Header: `EQ PRESETS` in off-white monospace font with a small mechanical `X` close button on the top-right.
 * - Save Custom Preset Section (Top of Pop-Up):
 *   Compact hardware-styled text input field (`ENTER PRESET NAME...`) paired with a tactile mechanical `+ SAVE` button.
 * - Scrollable Preset List (Custom Saved Presets + 11 Built-In Presets):
 *   Each item is a framed tactile selector row with an individual orange LED indicator dot on the left.
 *   Custom presets include a `CUSTOM` badge and a small mechanical `X` button on the right to delete.
 */
@Composable
fun EqPresetsPopupDialog(
    selectedBuiltInPreset: EqPreset,
    activeCustomPresetName: String?,
    customProfiles: List<CustomEqProfile>,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onSelectBuiltInPreset: (EqPreset) -> Unit,
    onSelectCustomProfile: (CustomEqProfile) -> Unit,
    onSaveCustomProfile: (String) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var presetNameInput by remember { mutableStateOf("") }
    var isInputFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val backdropInteraction = remember { MutableInteractionSource() }
    val dialogInteraction = remember { MutableInteractionSource() }

    val triggerSaveCustom: () -> Unit = {
        val clean = presetNameInput.trim()
        if (clean.isNotEmpty()) {
            onSaveCustomProfile(clean)
            presetNameInput = ""
            focusManager.clearFocus()
        }
    }

    val colors = LocalVinylColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.modalBackdrop)
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .shadow(elevation = 24.dp, shape = RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .cachedPopupBorderBackground(colors)
                .clickable(
                    interactionSource = dialogInteraction,
                    indication = null,
                    onClick = {}
                )
                .testTag("eq_presets_popup_dialog")
                .padding(16.dp)
        ) {
            // 4 Corner Rivets
            CornerRivet(modifier = Modifier.align(Alignment.TopStart))
            CornerRivet(modifier = Modifier.align(Alignment.TopEnd))
            CornerRivet(modifier = Modifier.align(Alignment.BottomStart))
            CornerRivet(modifier = Modifier.align(Alignment.BottomEnd))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Row: Top LED + centered EQ PRESETS title + top-right mechanical X close button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LedIndicatorDot(
                            isActive = true,
                            highContrast = highContrastLed,
                            dotSize = 5.5.dp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "EQ PRESETS",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 2.0.sp
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("eq_presets_dialog_header")
                        )
                    }

                    SmallMechanicalIconButton(
                        label = "X",
                        contentDescriptionText = "Close EQ Presets",
                        testTagName = "eq_presets_close_button",
                        hapticsEnabled = hapticsEnabled,
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp)
                    )
                }

                // Save Custom Preset Section (Top of Pop-Up):
                // Compact hardware-styled text input field (`ENTER PRESET NAME...`) + tactile `+ SAVE` button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .drawWithCache {
                                val r = CornerRadius(8.dp.toPx())
                                val fillColor = if (colors.isLight) colors.wellFill else Color(0xFF090909)
                                val borderColor = if (isInputFocused) {
                                    LedActiveOrange
                                } else if (colors.isLight) {
                                    colors.wellInnerShadow
                                } else {
                                    Color(0xFF3E3E3E)
                                }
                                val borderStroke = Stroke(width = if (isInputFocused) 1.5.dp.toPx() else 1.dp.toPx())
                                onDrawBehind {
                                    drawRoundRect(
                                        color = fillColor,
                                        size = size,
                                        cornerRadius = r
                                    )
                                    drawRoundRect(
                                        color = borderColor,
                                        size = size,
                                        cornerRadius = r,
                                        style = borderStroke
                                    )
                                }
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (presetNameInput.isEmpty()) {
                            Text(
                                text = "ENTER PRESET NAME...",
                                style = TabularMonospaceStyle.copy(
                                    color = if (colors.isLight) colors.textSecondary else TextMutedGray,
                                    fontSize = 11.5.sp,
                                    letterSpacing = 0.7.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        BasicTextField(
                            value = presetNameInput,
                            onValueChange = { next ->
                                if (next.length <= 22) {
                                    presetNameInput = next.uppercase(Locale.US)
                                }
                            },
                            singleLine = true,
                            textStyle = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.8.sp
                            ),
                            cursorBrush = SolidColor(LedActiveOrange),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { triggerSaveCustom() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isInputFocused = it.isFocused }
                                .testTag("eq_preset_name_input")
                        )
                    }

                    KnurledHardwarePushButton(
                        text = "+ SAVE",
                        isLedFlashing = presetNameInput.trim().isNotEmpty(),
                        hapticsEnabled = hapticsEnabled,
                        onClick = triggerSaveCustom,
                        testTagName = "eq_btn_save_custom_preset",
                        modifier = Modifier
                            .width(92.dp)
                            .height(44.dp)
                    )
                }

                // Scrollable Preset List (Custom Saved Presets at Top + 11 Built-In Presets)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 350.dp)
                        .testTag("eq_presets_lazy_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. Custom Saved Presets
                    if (customProfiles.isNotEmpty()) {
                        items(
                            items = customProfiles,
                            key = { "custom_${it.name}" },
                            contentType = { "custom_preset" }
                        ) { profile ->
                            val isActive = activeCustomPresetName != null &&
                                activeCustomPresetName.equals(profile.name, ignoreCase = true)
                            EqPresetSelectorRow(
                                title = profile.name,
                                badgeText = "CUSTOM",
                                curveSummary = formatCurveSummary(profile.bandLevelsDb),
                                isSelected = isActive,
                                highContrastLed = highContrastLed,
                                hapticsEnabled = hapticsEnabled,
                                onSelect = { onSelectCustomProfile(profile) },
                                onDelete = { onDeleteCustomProfile(profile.name) },
                                testTagName = "eq_custom_preset_row_${profile.name}"
                            )
                        }
                    }

                    // 2. 11 Built-In Presets (FLAT, BASS BOOST, TREBLE BOOST, ELECTRO, ROCK, POP, JAZZ, RAP, COUNTRY, CLASSICAL, AUDIOBOOK)
                    items(
                        items = EqPreset.builtInPresets,
                        key = { "builtin_${it.name}" },
                        contentType = { "builtin_preset" }
                    ) { preset ->
                        val isActive = activeCustomPresetName == null && selectedBuiltInPreset == preset
                        EqPresetSelectorRow(
                            title = preset.displayName,
                            badgeText = null,
                            curveSummary = formatCurveSummary(preset.bandLevelsDb),
                            isSelected = isActive,
                            highContrastLed = highContrastLed,
                            hapticsEnabled = hapticsEnabled,
                            onSelect = { onSelectBuiltInPreset(preset) },
                            onDelete = null,
                            testTagName = "eq_builtin_preset_row_${preset.name.lowercase(Locale.US)}"
                        )
                    }
                }
            }
        }
    }
}

private fun formatCurveSummary(bandsDb: List<Float>): String {
    return bandsDb.joinToString("/") { db ->
        val rounded = db.roundToInt()
        if (rounded > 0) "+$rounded" else "$rounded"
    } + " dB"
}

@Composable
private fun EqPresetSelectorRow(
    title: String,
    badgeText: String?,
    curveSummary: String,
    isSelected: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
    testTagName: String
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = tween(50),
        label = "eqPresetRowScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .scale(scale)
            .clip(RoundedCornerShape(8.dp))
            .drawWithCache {
                val outerR = CornerRadius(8.dp.toPx())
                val innerR = CornerRadius(6.dp.toPx())
                val pad = 1.5.dp.toPx()
                val innerSize = Size(size.width - pad * 2, size.height - pad * 2)
                val outerColor = if (colors.isLight) Color(0xFFABA59B) else Color(0xFF080808)
                val fillBrush = Brush.verticalGradient(
                    colors = if (colors.isLight) {
                        when {
                            isSelected -> listOf(Color(0xFFF2E2D6), Color(0xFFE7CFC0))
                            isPressed -> listOf(Color(0xFFC7C2B8), Color(0xFFD8D4CC))
                            else -> listOf(Color(0xFFE5E2DA), Color(0xFFD0CBC2))
                        }
                    } else {
                        if (isSelected) {
                            listOf(Color(0xFF281B14), Color(0xFF1A1410))
                        } else if (isPressed) {
                            listOf(Color(0xFF1B1B1B), Color(0xFF242424))
                        } else {
                            listOf(Color(0xFF242424), Color(0xFF161616))
                        }
                    }
                )
                val borderColor = when {
                    isSelected -> LedActiveOrange.copy(alpha = if (colors.isLight) 0.88f else 0.72f)
                    colors.isLight -> colors.panelBorder
                    else -> Color(0xFF3E3E3E)
                }
                val borderStroke = Stroke(width = if (isSelected) 1.3.dp.toPx() else 1.dp.toPx())
                onDrawBehind {
                    drawRoundRect(
                        color = outerColor,
                        size = size,
                        cornerRadius = outerR
                    )
                    drawRoundRect(
                        brush = fillBrush,
                        topLeft = Offset(pad, pad),
                        size = innerSize,
                        cornerRadius = innerR
                    )
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(pad, pad),
                        size = innerSize,
                        cornerRadius = innerR,
                        style = borderStroke
                    )
                }
            }
            .testTag(testTagName)
            .semantics {
                role = Role.Button
                contentDescription = "EQ Preset $title"
            }
            .pointerInput(hapticsEnabled, onSelect) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if (tryAwaitRelease()) {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Release(press)
                            )
                        } else {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                            )
                        }
                    },
                    onTap = { onSelect() }
                )
            }
            .padding(start = 12.dp, end = if (onDelete != null) 6.dp else 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                LedIndicatorDot(
                    isActive = isSelected,
                    highContrast = highContrastLed,
                    dotSize = 5.5.dp
                )

                Column(
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = TabularMonospaceStyle.copy(
                                color = when {
                                    isSelected -> colors.textPrimary
                                    colors.isLight -> Color(0xFF2C2A27)
                                    else -> Color(0xFFD8D8D8)
                                },
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.8.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (badgeText != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (colors.isLight) Color(0xFFF0DAC9) else Color(0xFF2A1A10))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = TabularMonospaceStyle.copy(
                                        color = if (colors.isLight) colors.accentText else TelemetryOrange,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                            }
                        }
                    }

                    Text(
                        text = curveSummary,
                        style = TabularMonospaceStyle.copy(
                            color = if (isSelected) {
                                if (colors.isLight) colors.accentText else TelemetryOrange
                            } else {
                                if (colors.isLight) colors.textSecondary else TextMutedGray
                            },
                            fontSize = 9.0.sp,
                            letterSpacing = 0.2.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onDelete != null) {
                SmallMechanicalIconButton(
                    label = "X",
                    contentDescriptionText = "Delete custom preset $title",
                    testTagName = "btn_delete_custom_preset_$title",
                    hapticsEnabled = hapticsEnabled,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun SmallMechanicalIconButton(
    label: String,
    contentDescriptionText: String,
    testTagName: String,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = tween(50),
        label = "smallMechBtnScale"
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .scale(scale)
            .testTag(testTagName)
            .semantics {
                role = Role.Button
                contentDescription = contentDescriptionText
            }
            .pointerInput(hapticsEnabled, onClick) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if (tryAwaitRelease()) {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Release(press)
                            )
                        } else {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                            )
                        }
                    },
                    onTap = { onClick() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .drawWithCache {
                    val r = CornerRadius(5.dp.toPx())
                    val inset = 1.5.dp.toPx()
                    val innerR = CornerRadius(4.dp.toPx())
                    val innerSize = Size(size.width - inset * 2, size.height - inset * 2)
                    val outerColor = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF0A0A0A)
                    val capBrush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            if (isPressed) {
                                listOf(Color(0xFFC5C0B6), Color(0xFFD4D0C7))
                            } else {
                                listOf(Color(0xFFEFEDE7), Color(0xFFD1CCC3))
                            }
                        } else {
                            if (isPressed) {
                                listOf(Color(0xFF1E1E1E), Color(0xFF282828))
                            } else {
                                listOf(Color(0xFF383838), Color(0xFF202020))
                            }
                        }
                    )
                    val borderColor = when {
                        isPressed -> LedActiveOrange
                        colors.isLight -> Color(0xFF9E998F)
                        else -> Color(0xFF555555)
                    }
                    val borderStroke = Stroke(width = 1.dp.toPx())
                    onDrawBehind {
                        drawRoundRect(
                            color = outerColor,
                            size = size,
                            cornerRadius = r
                        )
                        drawRoundRect(
                            brush = capBrush,
                            topLeft = Offset(inset, inset),
                            size = innerSize,
                            cornerRadius = innerR
                        )
                        drawRoundRect(
                            color = borderColor,
                            topLeft = Offset(inset, inset),
                            size = innerSize,
                            cornerRadius = innerR,
                            style = borderStroke
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TabularMonospaceStyle.copy(
                    color = when {
                        isPressed -> LedActiveOrange
                        colors.isLight -> colors.accentText
                        else -> TelemetryOrange
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}
