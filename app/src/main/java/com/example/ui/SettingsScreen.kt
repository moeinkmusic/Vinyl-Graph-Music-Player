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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.CustomScanFolder
import com.example.audio.PlayerUiState
import com.example.audio.SleepTimerMinutes
import com.example.ui.components.CornerRivet
import com.example.ui.components.LedIndicatorDot
import com.example.ui.components.carbonWeaveBackground
import com.example.ui.components.createCachedImageBitmap
import com.example.ui.components.performMechanicalDetentTick
import kotlin.math.roundToInt
import com.example.ui.theme.LocalVinylColors
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.VinylColorPalette
import com.example.ui.theme.DarkVinylColors
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SettingsScreen(
    uiState: PlayerUiState,
    onBackClick: () -> Unit,
    onToggleLightTheme: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onTogglePowerSaving: (Boolean) -> Unit,
    onToggleShowAlbumArt: (Boolean) -> Unit,
    onSelectVinylSpeed: (Int) -> Unit,
    onSelectSleepTimer: (SleepTimerMinutes) -> Unit,
    onSetWidgetOpacityPercent: (Int) -> Unit = {},
    onScanLibraryClick: () -> Unit,
    onOpenScanFoldersClick: () -> Unit,
    onDismissScanFolders: () -> Unit,
    onAddScanFolderClick: () -> Unit,
    onRemoveScanFolder: (CustomScanFolder) -> Unit,
    onScanFoldersNowClick: () -> Unit,
    onOpenAboutUsClick: () -> Unit,
    onDismissAboutUs: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val colors = LocalVinylColors.current
    val headerTextColor = colors.textPrimary

    Box(
        modifier = modifier
            .fillMaxSize()
            .carbonWeaveBackground(isLightTheme = colors.isLight)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("settings_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLandscape) 1280.dp else 500.dp)
                .padding(horizontal = 16.dp, vertical = if (isLandscape) 2.dp else 4.dp),
            verticalArrangement = if (isLandscape) Arrangement.spacedBy(6.dp) else Arrangement.SpaceBetween
        ) {
            // TOP HEADER: Tactile mechanical BACK push button on top-left & centered SETTINGS title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isLandscape) 0.dp else 2.dp, bottom = if (isLandscape) 0.dp else 2.dp)
            ) {
                BackPushButton(
                    onClick = onBackClick,
                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                Text(
                    text = "SETTINGS",
                    style = TabularMonospaceStyle.copy(
                        color = headerTextColor,
                        fontSize = if (isLandscape) 20.sp else 23.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 2.8.sp
                    ),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = if (isLandscape) 2.dp else 8.dp)
                        .testTag("settings_header_title")
                )
            }

            if (isLandscape) {
                LandscapeSettingsBody(
                    uiState = uiState,
                    colors = colors,
                    onToggleLightTheme = onToggleLightTheme,
                    onToggleGapless = onToggleGapless,
                    onToggleHaptics = onToggleHaptics,
                    onTogglePowerSaving = onTogglePowerSaving,
                    onToggleShowAlbumArt = onToggleShowAlbumArt,
                    onSelectVinylSpeed = onSelectVinylSpeed,
                    onSelectSleepTimer = onSelectSleepTimer,
                    onSetWidgetOpacityPercent = onSetWidgetOpacityPercent,
                    onScanLibraryClick = onScanLibraryClick,
                    onOpenScanFoldersClick = onOpenScanFoldersClick,
                    onOpenAboutUsClick = onOpenAboutUsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {

            // ROW 1: THEME (left) & GAPLESS (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. THEME Panel
                HardwareFramedPanel(
                    modifier = Modifier
                        .weight(1f)
                        .height(94.dp)
                        .testTag("panel_theme")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "THEME",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                letterSpacing = 1.2.sp
                            )
                        )

                        MechanicalRidgeSlideSwitch(
                            isRightSelected = uiState.isLightTheme,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onToggle = { onToggleLightTheme(!uiState.isLightTheme) },
                            testTagName = "switch_theme",
                            contentDescriptionText = "Theme switch Dark or Light"
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "DARK",
                                style = TabularMonospaceStyle.copy(
                                    color = if (!uiState.isLightTheme) colors.accentText else colors.accentText.copy(alpha = 0.65f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            LedIndicatorDot(
                                isActive = true,
                                highContrast = uiState.highContrastLeds,
                                dotSize = 5.dp
                            )
                            Text(
                                text = "LIGHT",
                                style = TabularMonospaceStyle.copy(
                                    color = if (uiState.isLightTheme) colors.accentText else colors.accentText.copy(alpha = 0.65f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                // 2. GAPLESS Panel
                HardwareFramedPanel(
                    modifier = Modifier
                        .weight(1f)
                        .height(94.dp)
                        .testTag("panel_gapless")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "GAPLESS",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                letterSpacing = 1.2.sp
                            ),
                            modifier = Modifier.align(Alignment.TopCenter)
                        )

                        LedIndicatorDot(
                            isActive = uiState.gaplessPlayback,
                            highContrast = uiState.highContrastLeds,
                            dotSize = 5.5.dp,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )

                        MechanicalCircularKnobToggle(
                            checked = uiState.gaplessPlayback,
                            showInnerTrackLed = true,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onCheckedChange = onToggleGapless,
                            testTagName = "switch_gapless",
                            contentDescriptionText = "Gapless playback toggle",
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp)
                        )
                    }
                }
            }

            // ROW 2: Full-Width HAPTIC FEEDBACK Panel
            HardwareFramedPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .testTag("panel_haptic_feedback")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "HAPTIC FEEDBACK",
                        style = TabularMonospaceStyle.copy(
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            letterSpacing = 1.3.sp
                        ),
                        modifier = Modifier.align(Alignment.CenterStart)
                    )

                    LedIndicatorDot(
                        isActive = uiState.hapticFeedbackEnabled,
                        highContrast = uiState.highContrastLeds,
                        dotSize = 4.5.dp,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )

                    MechanicalCircularKnobToggle(
                        checked = uiState.hapticFeedbackEnabled,
                        showInnerTrackLed = false,
                        hapticsEnabled = true,
                        onCheckedChange = onToggleHaptics,
                        testTagName = "switch_haptic_feedback",
                        contentDescriptionText = "Haptic feedback toggle",
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp, top = 2.dp)
                    )
                }
            }

            // ROW 3: POWER SAVING (left) & SHOW ALBUM ART ON VINYL (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. POWER SAVING Panel
                HardwareFramedPanel(
                    modifier = Modifier
                        .weight(1f)
                        .height(92.dp)
                        .testTag("panel_power_saving")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "POWER SAVING",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.8.sp
                            ),
                            maxLines = 1
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MechanicalCircularKnobToggle(
                                checked = uiState.powerSavingEnabled,
                                showInnerTrackLed = false,
                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                onCheckedChange = onTogglePowerSaving,
                                testTagName = "switch_power_saving",
                                contentDescriptionText = "Power saving toggle"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LedIndicatorDot(
                                isActive = uiState.powerSavingEnabled,
                                highContrast = uiState.highContrastLeds,
                                dotSize = 5.5.dp
                            )
                        }
                    }
                }

                // 2. SHOW ALBUM ART ON VINYL Panel
                HardwareFramedPanel(
                    modifier = Modifier
                        .weight(1f)
                        .height(92.dp)
                        .testTag("panel_show_album_art")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SHOW ALBUM",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.9.sp
                            ),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                Text(
                                    text = "ART",
                                    style = TabularMonospaceStyle.copy(
                                        color = colors.textPrimary,
                                        fontSize = 11.5.sp,
                                        lineHeight = 12.sp
                                    )
                                )
                                Text(
                                    text = "ON",
                                    style = TabularMonospaceStyle.copy(
                                        color = colors.textSecondary,
                                        fontSize = 8.sp,
                                        lineHeight = 9.sp
                                    )
                                )
                                Text(
                                    text = "VINYL",
                                    style = TabularMonospaceStyle.copy(
                                        color = colors.textPrimary,
                                        fontSize = 11.sp,
                                        lineHeight = 12.sp
                                    )
                                )
                            }

                            MechanicalCircularKnobToggle(
                                checked = uiState.showAlbumArtOnVinyl,
                                showInnerTrackLed = true,
                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                onCheckedChange = onToggleShowAlbumArt,
                                testTagName = "switch_show_album_art",
                                contentDescriptionText = "Show album art on vinyl toggle"
                            )
                        }
                    }
                }
            }

            // ROW 4: VINYL SPEED (33 / 45) & SLEEP TIMER ROTARY DIAL (OFF, 10..80 MIN)
            HardwareFramedPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .testTag("panel_speed_and_sleep")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left Side: VINYL SPEED Header + 33 / 45 RPM Switch + LED + 3 calibration ticks
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "VINYL SPEED",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.8.sp
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("label_vinyl_speed")
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(88.dp)
                                    .padding(bottom = 3.dp, end = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "33",
                                    style = TabularMonospaceStyle.copy(
                                        color = if (uiState.vinylSpeedRpm == 33) colors.accentText else colors.accentText.copy(alpha = 0.6f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "45",
                                    style = TabularMonospaceStyle.copy(
                                        color = if (uiState.vinylSpeedRpm == 45) colors.accentText else colors.accentText.copy(alpha = 0.6f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MechanicalRidgeSlideSwitch(
                                    isRightSelected = uiState.vinylSpeedRpm == 45,
                                    hapticsEnabled = uiState.hapticFeedbackEnabled,
                                    onToggle = {
                                        val nextSpeed = if (uiState.vinylSpeedRpm == 33) 45 else 33
                                        onSelectVinylSpeed(nextSpeed)
                                    },
                                    testTagName = "switch_vinyl_speed",
                                    contentDescriptionText = "Vinyl speed 33 or 45 RPM"
                                )
                                LedIndicatorDot(
                                    isActive = true,
                                    highContrast = uiState.highContrastLeds,
                                    dotSize = 5.dp
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // 3 Tiny orange vertical calibration ticks under the 33/45 switch
                            Row(
                                modifier = Modifier
                                    .width(66.dp)
                                    .padding(end = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                repeat(3) {
                                    Box(
                                        modifier = Modifier
                                            .width(1.5.dp)
                                            .height(5.dp)
                                            .background(colors.accentText.copy(alpha = 0.75f))
                                    )
                                }
                            }
                        }
                    }

                    // Right Side: SLEEP TIMER Header + Tactile Rotary Sleep Timer Dial (all 9 labels: OFF, 10..80)
                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SLEEP TIMER",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.8.sp
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("label_sleep_timer")
                        )

                        SleepTimerRotaryDial(
                            selectedOption = uiState.sleepTimerOption,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onSelectOption = onSelectSleepTimer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }

            // ROW 5: HOME SCREEN WIDGET OPACITY (0% Transparent .. 100% Solid)
            HardwareFramedPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp)
                    .testTag("panel_widget_opacity")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WIDGET OPACITY",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                letterSpacing = 1.0.sp
                            ),
                            modifier = Modifier.testTag("label_widget_opacity")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = when (uiState.widgetOpacityPercent) {
                                    0 -> "0% (TRANSPARENT)"
                                    100 -> "100% (SOLID)"
                                    else -> "${uiState.widgetOpacityPercent}%"
                                },
                                style = TabularMonospaceStyle.copy(
                                    color = colors.accentText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.testTag("settings_widget_opacity_value")
                            )
                            LedIndicatorDot(
                                isActive = uiState.widgetOpacityPercent > 0,
                                highContrast = uiState.highContrastLeds,
                                dotSize = 5.dp
                            )
                        }
                    }

                    com.example.widget.MechanicalOpacityHorizontalFader(
                        opacityPercent = uiState.widgetOpacityPercent,
                        hapticsEnabled = uiState.hapticFeedbackEnabled,
                        onOpacityChanged = onSetWidgetOpacityPercent,
                        testTagName = "settings_widget_opacity_fader",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ROW 6: Tactile Push Buttons Side-by-Side (SCAN LIBRARY, FOLDERS, & ABOUT US)
            HardwareFramedPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .testTag("panel_bottom_actions")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KnurledHardwarePushButton(
                        text = "SCAN\nLIBRARY",
                        isLedFlashing = uiState.isScanLedFlashing,
                        hapticsEnabled = uiState.hapticFeedbackEnabled,
                        onClick = onScanLibraryClick,
                        testTagName = "btn_scan_library",
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                    )

                    val foldersLabel = if (uiState.customScanFolders.isNotEmpty()) {
                        "FOLDERS\n(${1 + uiState.customScanFolders.size})"
                    } else {
                        "FOLDERS"
                    }
                    KnurledHardwarePushButton(
                        text = foldersLabel,
                        isLedFlashing = uiState.isScanFoldersVisible || uiState.customScanFolders.isNotEmpty(),
                        hapticsEnabled = uiState.hapticFeedbackEnabled,
                        onClick = onOpenScanFoldersClick,
                        testTagName = "btn_scan_folders",
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                    )

                    KnurledHardwarePushButton(
                        text = "ABOUT\nUS",
                        isLedFlashing = uiState.isAboutUsVisible,
                        hapticsEnabled = uiState.hapticFeedbackEnabled,
                        onClick = onOpenAboutUsClick,
                        testTagName = "btn_about_us",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
            } // end else (Portrait settings body)

            // BOTTOM TECHNICAL FOOTER: AUDIO: DIRECT on bottom-left, BUILD 5 on bottom-right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("settings_telemetry_footer"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sleepSuffix = if (uiState.sleepTimerOption != SleepTimerMinutes.OFF && uiState.sleepTimerRemainingSec > 0) {
                    val m = uiState.sleepTimerRemainingSec / 60
                    val s = uiState.sleepTimerRemainingSec % 60
                    String.format(Locale.US, " • SLEEP %02d:%02d", m, s)
                } else {
                    ""
                }
                Text(
                    text = "AUDIO: DIRECT$sleepSuffix",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.6.sp
                    ),
                    modifier = Modifier.testTag("settings_footer_audio_direct")
                )
                Text(
                    text = "BUILD ${BuildConfig.VERSION_NAME.removeSuffix(".0")}",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.6.sp
                    ),
                    modifier = Modifier.testTag("settings_footer_build")
                )
            }
        }

        // 2. SCAN DIRECTORIES POP-UP DIALOG OVERLAY
        if (uiState.isScanFoldersVisible) {
            ScanDirectoriesPopupDialog(
                customFolders = uiState.customScanFolders,
                trackCount = uiState.allTracks.size,
                isScanLedFlashing = uiState.isScanLedFlashing,
                highContrastLed = uiState.highContrastLeds,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onAddFolderClick = onAddScanFolderClick,
                onRemoveFolder = onRemoveScanFolder,
                onScanNowClick = onScanFoldersNowClick,
                onDismiss = onDismissScanFolders
            )
        }

        // 3. ABOUT US POP-UP DIALOG OVERLAY
        if (uiState.isAboutUsVisible) {
            AboutUsPopupDialog(
                highContrastLed = uiState.highContrastLeds,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onDismiss = onDismissAboutUs
            )
        }
    }
}

/**
 * Balanced 2-Column Scrollable Landscape Settings Body matching the vintage Hi-Fi mockup:
 * - Left column: THEME, HAPTIC FEEDBACK, POWER SAVING, WIDGET OPACITY
 * - Right column: GAPLESS, SHOW ALBUM ART ON VINYL, combined VINYL SPEED + SLEEP TIMER dial
 * - Bottom row: 3 equal-width buttons (SCAN LIBRARY, FOLDERS, ABOUT US)
 */
@Composable
private fun LandscapeSettingsBody(
    uiState: PlayerUiState,
    colors: VinylColorPalette,
    onToggleLightTheme: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onTogglePowerSaving: (Boolean) -> Unit,
    onToggleShowAlbumArt: (Boolean) -> Unit,
    onSelectVinylSpeed: (Int) -> Unit,
    onSelectSleepTimer: (SleepTimerMinutes) -> Unit,
    onSetWidgetOpacityPercent: (Int) -> Unit,
    onScanLibraryClick: () -> Unit,
    onOpenScanFoldersClick: () -> Unit,
    onOpenAboutUsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .testTag("settings_landscape_body"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // LEFT COLUMN: THEME, HAPTIC FEEDBACK, POWER SAVING, WIDGET OPACITY
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. THEME
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .testTag("panel_theme")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "THEME",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                letterSpacing = 1.2.sp
                            )
                        )
                        MechanicalRidgeSlideSwitch(
                            isRightSelected = uiState.isLightTheme,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onToggle = { onToggleLightTheme(!uiState.isLightTheme) },
                            testTagName = "switch_theme",
                            contentDescriptionText = "Theme switch Dark or Light"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "DARK",
                                style = TabularMonospaceStyle.copy(
                                    color = if (!uiState.isLightTheme) colors.accentText else colors.accentText.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            LedIndicatorDot(isActive = true, highContrast = uiState.highContrastLeds, dotSize = 5.dp)
                            Text(
                                text = "LIGHT",
                                style = TabularMonospaceStyle.copy(
                                    color = if (uiState.isLightTheme) colors.accentText else colors.accentText.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                // 2. HAPTIC FEEDBACK
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("panel_haptic_feedback")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "HAPTIC FEEDBACK",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                letterSpacing = 1.1.sp
                            ),
                            modifier = Modifier.align(Alignment.CenterStart)
                        )
                        LedIndicatorDot(
                            isActive = uiState.hapticFeedbackEnabled,
                            highContrast = uiState.highContrastLeds,
                            dotSize = 4.5.dp,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                        MechanicalCircularKnobToggle(
                            checked = uiState.hapticFeedbackEnabled,
                            showInnerTrackLed = false,
                            hapticsEnabled = true,
                            onCheckedChange = onToggleHaptics,
                            testTagName = "switch_haptic_feedback",
                            contentDescriptionText = "Haptic feedback toggle",
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 10.dp)
                        )
                    }
                }

                // 3. POWER SAVING
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("panel_power_saving")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "POWER SAVING",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                letterSpacing = 1.1.sp
                            ),
                            modifier = Modifier.align(Alignment.CenterStart)
                        )
                        LedIndicatorDot(
                            isActive = uiState.powerSavingEnabled,
                            highContrast = uiState.highContrastLeds,
                            dotSize = 4.5.dp,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                        MechanicalCircularKnobToggle(
                            checked = uiState.powerSavingEnabled,
                            showInnerTrackLed = false,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onCheckedChange = onTogglePowerSaving,
                            testTagName = "switch_power_saving",
                            contentDescriptionText = "Power saving toggle",
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 10.dp)
                        )
                    }
                }

                // 4. WIDGET OPACITY
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 82.dp)
                        .testTag("panel_widget_opacity")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "WIDGET OPACITY",
                                style = TabularMonospaceStyle.copy(
                                    color = colors.textPrimary,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 1.0.sp
                                ),
                                modifier = Modifier.testTag("label_widget_opacity")
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = when (uiState.widgetOpacityPercent) {
                                        0 -> "0% (TRANSPARENT)"
                                        100 -> "100% (SOLID)"
                                        else -> "${uiState.widgetOpacityPercent}%"
                                    },
                                    style = TabularMonospaceStyle.copy(
                                        color = colors.accentText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.testTag("settings_widget_opacity_value")
                                )
                                LedIndicatorDot(
                                    isActive = uiState.widgetOpacityPercent > 0,
                                    highContrast = uiState.highContrastLeds,
                                    dotSize = 4.5.dp
                                )
                            }
                        }
                        com.example.widget.MechanicalOpacityHorizontalFader(
                            opacityPercent = uiState.widgetOpacityPercent,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onOpacityChanged = onSetWidgetOpacityPercent,
                            testTagName = "settings_widget_opacity_fader",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // RIGHT COLUMN: GAPLESS, SHOW ALBUM ART ON VINYL, combined VINYL SPEED + SLEEP TIMER
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. GAPLESS
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .testTag("panel_gapless")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "GAPLESS",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                letterSpacing = 1.2.sp
                            ),
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                        LedIndicatorDot(
                            isActive = uiState.gaplessPlayback,
                            highContrast = uiState.highContrastLeds,
                            dotSize = 5.dp,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                        MechanicalCircularKnobToggle(
                            checked = uiState.gaplessPlayback,
                            showInnerTrackLed = true,
                            hapticsEnabled = uiState.hapticFeedbackEnabled,
                            onCheckedChange = onToggleGapless,
                            testTagName = "switch_gapless",
                            contentDescriptionText = "Gapless playback toggle",
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp)
                        )
                    }
                }

                // 2. SHOW ALBUM ART ON VINYL
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .testTag("panel_show_album_art")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SHOW ALBUM",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.9.sp
                            ),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "ART",
                                    style = TabularMonospaceStyle.copy(
                                        color = colors.textPrimary,
                                        fontSize = 10.5.sp,
                                        lineHeight = 11.sp
                                    )
                                )
                                Text(
                                    text = "ON",
                                    style = TabularMonospaceStyle.copy(
                                        color = colors.textSecondary,
                                        fontSize = 7.5.sp,
                                        lineHeight = 8.5.sp
                                    )
                                )
                                Text(
                                    text = "VINYL",
                                    style = TabularMonospaceStyle.copy(
                                        color = colors.textPrimary,
                                        fontSize = 10.sp,
                                        lineHeight = 11.sp
                                    )
                                )
                            }
                            MechanicalCircularKnobToggle(
                                checked = uiState.showAlbumArtOnVinyl,
                                showInnerTrackLed = true,
                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                onCheckedChange = onToggleShowAlbumArt,
                                testTagName = "switch_show_album_art",
                                contentDescriptionText = "Show album art on vinyl toggle"
                            )
                            Spacer(modifier = Modifier.width(24.dp))
                        }
                    }
                }

                // 3. Combined VINYL SPEED (33 / 45) + SLEEP TIMER rotary dial
                HardwareFramedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .testTag("panel_speed_and_sleep")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "VINYL SPEED",
                                style = TabularMonospaceStyle.copy(
                                    color = colors.textPrimary,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("label_vinyl_speed")
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(bottom = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .width(88.dp)
                                        .padding(bottom = 3.dp, end = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "33",
                                        style = TabularMonospaceStyle.copy(
                                            color = if (uiState.vinylSpeedRpm == 33) colors.accentText else colors.accentText.copy(alpha = 0.6f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = "45",
                                        style = TabularMonospaceStyle.copy(
                                            color = if (uiState.vinylSpeedRpm == 45) colors.accentText else colors.accentText.copy(alpha = 0.6f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MechanicalRidgeSlideSwitch(
                                        isRightSelected = uiState.vinylSpeedRpm == 45,
                                        hapticsEnabled = uiState.hapticFeedbackEnabled,
                                        onToggle = {
                                            val nextSpeed = if (uiState.vinylSpeedRpm == 33) 45 else 33
                                            onSelectVinylSpeed(nextSpeed)
                                        },
                                        testTagName = "switch_vinyl_speed",
                                        contentDescriptionText = "Vinyl speed 33 or 45 RPM"
                                    )
                                    LedIndicatorDot(
                                        isActive = true,
                                        highContrast = uiState.highContrastLeds,
                                        dotSize = 5.dp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier
                                        .width(66.dp)
                                        .padding(end = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    repeat(3) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.5.dp)
                                                .height(5.dp)
                                                .background(colors.accentText.copy(alpha = 0.75f))
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "SLEEP TIMER",
                                style = TabularMonospaceStyle.copy(
                                    color = colors.textPrimary,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("label_sleep_timer")
                            )
                            SleepTimerRotaryDial(
                                selectedOption = uiState.sleepTimerOption,
                                hapticsEnabled = uiState.hapticFeedbackEnabled,
                                onSelectOption = onSelectSleepTimer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // BOTTOM ROW: 3 equal-width buttons (SCAN LIBRARY, FOLDERS, ABOUT US)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("panel_bottom_actions"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KnurledHardwarePushButton(
                text = "SCAN LIBRARY",
                isLedFlashing = uiState.isScanLedFlashing,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onClick = onScanLibraryClick,
                testTagName = "btn_scan_library",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            val foldersLabel = if (uiState.customScanFolders.isNotEmpty()) {
                "FOLDERS (${1 + uiState.customScanFolders.size})"
            } else {
                "FOLDERS"
            }
            KnurledHardwarePushButton(
                text = foldersLabel,
                isLedFlashing = uiState.isScanFoldersVisible || uiState.customScanFolders.isNotEmpty(),
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onClick = onOpenScanFoldersClick,
                testTagName = "btn_scan_folders",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            KnurledHardwarePushButton(
                text = "ABOUT US",
                isLedFlashing = uiState.isAboutUsVisible,
                hapticsEnabled = uiState.hapticFeedbackEnabled,
                onClick = onOpenAboutUsClick,
                testTagName = "btn_about_us",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

/**
 * Framed hardware sub-panel with double metallic bevel border and recessed dark faceplate,
 * pre-rendered once per panel size into an offscreen ImageBitmap.
 */
@Composable
fun HardwareFramedPanel(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalVinylColors.current
    val shadowElevation = if (colors.isLight) 4.dp else 8.dp
    Box(
        modifier = modifier
            .shadow(elevation = shadowElevation, shape = RoundedCornerShape(11.dp), ambientColor = colors.panelDropShadow, spotColor = colors.panelDropShadow)
            .clip(RoundedCornerShape(11.dp))
            .drawWithCache {
                val wPx = size.width.roundToInt().coerceAtLeast(2)
                val hPx = size.height.roundToInt().coerceAtLeast(2)
                val outerColor = if (colors.isLight) Color(0xFFB0AAA0) else Color(0xFF070707)
                val rimColors = if (colors.isLight) {
                    listOf(Color(0xFFF7F5F0), Color(0xFFCBC6BC), Color(0xFFAFA99E))
                } else {
                    listOf(Color(0xFF424242), Color(0xFF252525), Color(0xFF1A1A1A))
                }
                val grooveColor = if (colors.isLight) Color(0xFFC2BDB3) else Color(0xFF090909)
                val plateColors = if (colors.isLight) {
                    listOf(colors.panelTop, colors.panelMid, colors.panelBottom)
                } else {
                    listOf(Color(0xFF1A1A1A), Color(0xFF141414), Color(0xFF101010))
                }
                val panelBitmap = createCachedImageBitmap(
                    widthPx = wPx,
                    heightPx = hPx,
                    density = Density(density, fontScale)
                ) {
                    val outerR = CornerRadius(11.dp.toPx())
                    val midR = CornerRadius(9.dp.toPx())
                    val innerR = CornerRadius(7.5.dp.toPx())

                    drawRoundRect(
                        color = outerColor,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = outerR
                    )

                    val rimInset = 1.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(colors = rimColors),
                        topLeft = Offset(rimInset, rimInset),
                        size = Size(size.width - rimInset * 2, size.height - rimInset * 2),
                        cornerRadius = midR
                    )

                    val grooveInset = 3.5.dp.toPx()
                    drawRoundRect(
                        color = grooveColor,
                        topLeft = Offset(grooveInset, grooveInset),
                        size = Size(size.width - grooveInset * 2, size.height - grooveInset * 2),
                        cornerRadius = innerR
                    )

                    val plateInset = 4.8.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(colors = plateColors),
                        topLeft = Offset(plateInset, plateInset),
                        size = Size(size.width - plateInset * 2, size.height - plateInset * 2),
                        cornerRadius = innerR
                    )
                }
                onDrawBehind {
                    drawImage(panelBitmap)
                }
            },
        content = content
    )
}

/**
 * Reusable cached offscreen ImageBitmap modifier for pop-up dialog metallic borders and faceplates.
 */
fun Modifier.cachedPopupBorderBackground(
    colors: VinylColorPalette = DarkVinylColors
): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val outerRim = if (colors.isLight) {
        listOf(Color(0xFFF7F5F0), Color(0xFFB8B2A8), Color(0xFF9E998F))
    } else {
        listOf(Color(0xFF4A4A4A), Color(0xFF262626), Color(0xFF181818))
    }
    val trenchColor = if (colors.isLight) Color(0xFFC2BDB3) else Color(0xFF0A0A0A)
    val plateColors = if (colors.isLight) {
        listOf(Color(0xFFE3E0D8), Color(0xFFD8D4CC), Color(0xFFCBC6BC))
    } else {
        listOf(Color(0xFF1E1E1E), Color(0xFF151515), Color(0xFF101010))
    }
    val popupBitmap = createCachedImageBitmap(
        widthPx = wPx,
        heightPx = hPx,
        density = Density(density, fontScale)
    ) {
        val outerR = CornerRadius(14.dp.toPx())
        val innerR = CornerRadius(10.dp.toPx())

        drawRoundRect(
            brush = Brush.verticalGradient(colors = outerRim),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = outerR
        )

        val trench = 4.dp.toPx()
        drawRoundRect(
            color = trenchColor,
            topLeft = Offset(trench, trench),
            size = Size(size.width - trench * 2, size.height - trench * 2),
            cornerRadius = innerR
        )

        val plate = 5.5.dp.toPx()
        drawRoundRect(
            brush = Brush.verticalGradient(colors = plateColors),
            topLeft = Offset(plate, plate),
            size = Size(size.width - plate * 2, size.height - plate * 2),
            cornerRadius = innerR
        )
    }
    onDrawBehind {
        drawImage(popupBitmap)
    }
}

/**
 * Top-left BACK mechanical push button with left arrow icon and "BACK" label underneath.
 */
@Composable
private fun BackPushButton(
    onClick: () -> Unit,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = tween(60),
        label = "backBtnScale"
    )

    Column(
        modifier = modifier
            .testTag("settings_back_button")
            .semantics {
                role = Role.Button
                contentDescription = "Back to player"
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
                .size(width = 48.dp, height = 34.dp)
                .scale(scale)
                .drawBehind {
                    val outerR = CornerRadius(7.dp.toPx())
                    val innerR = CornerRadius(5.5.dp.toPx())
                    drawRoundRect(
                        color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF0A0A0A),
                        size = size,
                        cornerRadius = outerR
                    )
                    val pad = 1.8.dp.toPx()
                    drawRoundRect(
                        color = if (colors.isLight) colors.panelTopHighlight else Color(0xFF3A3A3A),
                        topLeft = Offset(pad, pad),
                        size = Size(size.width - pad * 2, size.height - pad * 2),
                        cornerRadius = innerR,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    val capPad = 2.8.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (colors.isLight) {
                                if (isPressed) {
                                    listOf(colors.capPressedTop, colors.capPressedBottom)
                                } else {
                                    listOf(colors.capTop, colors.capMid, colors.capBottom)
                                }
                            } else {
                                if (isPressed) {
                                    listOf(Color(0xFF1C1C1C), Color(0xFF282828))
                                } else {
                                    listOf(Color(0xFF474747), Color(0xFF2B2B2B), Color(0xFF1E1E1E))
                                }
                            }
                        ),
                        topLeft = Offset(capPad, capPad),
                        size = Size(size.width - capPad * 2, size.height - capPad * 2),
                        cornerRadius = innerR
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val cy = size.height / 2f
                val w = size.width
                val arrowColor = if (colors.isLight) colors.textPrimary else Color(0xFF141414)
                val arrowHead = Path().apply {
                    moveTo(w * 0.18f, cy)
                    lineTo(w * 0.48f, cy - size.height * 0.28f)
                    lineTo(w * 0.48f, cy + size.height * 0.28f)
                    close()
                }
                drawPath(arrowHead, color = arrowColor)
                drawLine(
                    color = arrowColor,
                    start = Offset(w * 0.42f, cy),
                    end = Offset(w * 0.82f, cy),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "BACK",
            style = TabularMonospaceStyle.copy(
                color = colors.accentText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp
            )
        )
    }
}

/**
 * Mechanical 2-Position Rectangular Ridge Slide Switch (used for THEME DARK/LIGHT and VINYL SPEED 33/45).
 */
@Composable
fun MechanicalRidgeSlideSwitch(
    isRightSelected: Boolean,
    hapticsEnabled: Boolean,
    onToggle: () -> Unit,
    testTagName: String,
    contentDescriptionText: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val slideFraction by animateFloatAsState(
        targetValue = if (isRightSelected) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "ridgeSlideFraction"
    )

    Canvas(
        modifier = modifier
            .size(width = 86.dp, height = 34.dp)
            .testTag(testTagName)
            .semantics {
                role = Role.Switch
                contentDescription = contentDescriptionText
            }
            .pointerInput(hapticsEnabled, onToggle) {
                detectTapGestures {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onToggle()
                }
            }
    ) {
        val trackCorner = CornerRadius(size.height / 2f, size.height / 2f)

        // Outer metallic bezel ring
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (colors.isLight) {
                    listOf(Color(0xFFF5F2EC), Color(0xFFA8A298))
                } else {
                    listOf(Color(0xFF3E3E3E), Color(0xFF1E1E1E))
                }
            ),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = trackCorner
        )

        // Recessed stadium track
        val trackInset = 2.2.dp.toPx()
        val innerTrackSize = Size(size.width - trackInset * 2, size.height - trackInset * 2)
        val innerCorner = CornerRadius(innerTrackSize.height / 2f, innerTrackSize.height / 2f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (colors.isLight) {
                    listOf(Color(0xFFAAA49A), Color(0xFFC2BDB3), Color(0xFFB5B0A6))
                } else {
                    listOf(Color(0xFF121212), Color(0xFF1F1F1F), Color(0xFF161616))
                }
            ),
            topLeft = Offset(trackInset, trackInset),
            size = innerTrackSize,
            cornerRadius = innerCorner
        )

        // Sliding metallic block thumb with vertical grip ridge
        val thumbPad = 3.6.dp.toPx()
        val thumbW = innerTrackSize.width * 0.56f
        val thumbH = size.height - thumbPad * 2
        val maxTravel = size.width - thumbPad * 2 - thumbW
        val thumbX = thumbPad + maxTravel * slideFraction
        val thumbY = thumbPad
        val thumbCorner = CornerRadius(thumbH * 0.42f, thumbH * 0.42f)

        // Drop shadow under thumb
        drawRoundRect(
            color = if (colors.isLight) Color(0x38000000) else Color.Black.copy(alpha = 0.65f),
            topLeft = Offset(thumbX + 1.dp.toPx(), thumbY + 1.5.dp.toPx()),
            size = Size(thumbW, thumbH),
            cornerRadius = thumbCorner
        )

        // Brushed metallic thumb body
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = if (colors.isLight) {
                    listOf(
                        Color(0xFFC8C3B9),
                        Color(0xFFECEAE4),
                        Color(0xFFDAD6CE),
                        Color(0xFFF2EFE9),
                        Color(0xFFC2BDB3)
                    )
                } else {
                    listOf(
                        Color(0xFF454545),
                        Color(0xFF6B6B6B),
                        Color(0xFF555555),
                        Color(0xFF727272),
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
            color = if (colors.isLight) Color(0xFF948E84).copy(alpha = 0.65f) else Color(0xFF888888).copy(alpha = 0.45f),
            topLeft = Offset(thumbX, thumbY),
            size = Size(thumbW, thumbH),
            cornerRadius = thumbCorner,
            style = Stroke(width = 0.9.dp.toPx())
        )

        // Raised center vertical grip ridge on the sliding block
        val ridgeW = 4.5.dp.toPx()
        val ridgeX = thumbX + (thumbW - ridgeW) / 2f
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = if (colors.isLight) {
                    listOf(Color(0xFF6E6A63), Color(0xFFB8B3A9), Color(0xFF6E6A63))
                } else {
                    listOf(Color(0xFF2B2B2B), Color(0xFF9E9E9E), Color(0xFF333333))
                },
                startX = ridgeX,
                endX = ridgeX + ridgeW
            ),
            topLeft = Offset(ridgeX, thumbY + 1.5.dp.toPx()),
            size = Size(ridgeW, thumbH - 3.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx())
        )
    }
}

/**
 * Stadium Circular Brushed-Metal Knob Toggle Switch (used for GAPLESS, HAPTIC FEEDBACK,
 * POWER SAVING, and SHOW ALBUM ART ON VINYL).
 */
@Composable
fun MechanicalCircularKnobToggle(
    checked: Boolean,
    showInnerTrackLed: Boolean,
    hapticsEnabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTagName: String,
    contentDescriptionText: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val thumbFraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "circularKnobFraction"
    )

    Canvas(
        modifier = modifier
            .size(width = 76.dp, height = 36.dp)
            .testTag(testTagName)
            .semantics {
                role = Role.Switch
                contentDescription = contentDescriptionText
            }
            .pointerInput(checked, hapticsEnabled) {
                detectTapGestures {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onCheckedChange(!checked)
                }
            }
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)

        // Outer metallic stadium rim
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (colors.isLight) {
                    listOf(Color(0xFFF5F2EC), Color(0xFFA8A298))
                } else {
                    listOf(Color(0xFF474747), Color(0xFF1F1F1F))
                }
            ),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner
        )

        // Recessed inner stadium track
        val inset = 2.4.dp.toPx()
        val innerSize = Size(size.width - inset * 2, size.height - inset * 2)
        val innerCorner = CornerRadius(innerSize.height / 2f, innerSize.height / 2f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (colors.isLight) {
                    listOf(Color(0xFFAAA49A), Color(0xFFC2BDB3), Color(0xFFB7B2A8))
                } else {
                    listOf(Color(0xFF181818), Color(0xFF282828), Color(0xFF1D1D1D))
                }
            ),
            topLeft = Offset(inset, inset),
            size = innerSize,
            cornerRadius = innerCorner
        )

        // Inner track indicator LED dot (visible on the opposite side of the circular knob)
        val ledX = if (checked) size.width * 0.27f else size.width * 0.73f
        val ledCenter = Offset(ledX, size.height / 2f)
        val ledRadius = 2.4.dp.toPx()

        if (showInnerTrackLed && checked) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.accentLed.copy(alpha = 0.75f),
                        colors.accentLed.copy(alpha = 0.2f),
                        Color.Transparent
                    ),
                    center = ledCenter,
                    radius = ledRadius * 3f
                ),
                radius = ledRadius * 3f,
                center = ledCenter
            )
            drawCircle(
                color = colors.accentLed,
                radius = ledRadius,
                center = ledCenter
            )
            drawCircle(
                color = colors.ledSpecular,
                radius = ledRadius * 0.4f,
                center = Offset(ledCenter.x - 0.5f, ledCenter.y - 0.5f)
            )
        } else {
            // Recessed unlit metallic socket inside track
            drawCircle(
                color = colors.ledRim,
                radius = ledRadius * 1.3f,
                center = ledCenter
            )
            drawCircle(
                color = colors.ledInactive,
                radius = ledRadius * 0.9f,
                center = ledCenter
            )
        }

        // Circular spun-metal knob
        val knobRadius = (size.height / 2f) - 3.8.dp.toPx()
        val minCenterX = 3.8.dp.toPx() + knobRadius
        val maxCenterX = size.width - 3.8.dp.toPx() - knobRadius
        val knobCenterX = minCenterX + (maxCenterX - minCenterX) * thumbFraction
        val knobCenter = Offset(knobCenterX, size.height / 2f)

        drawSpunMetalKnob(center = knobCenter, radius = knobRadius, colors = colors)
    }
}

/**
 * Draws a realistic spun-aluminum circular knob with conical anisotropic reflection and dark bevel rim.
 */
private fun DrawScope.drawSpunMetalKnob(
    center: Offset,
    radius: Float,
    drawKnurledEdge: Boolean = false,
    colors: VinylColorPalette = DarkVinylColors
) {
    // Drop shadow
    drawCircle(
        color = if (colors.isLight) Color(0x36000000) else Color.Black.copy(alpha = 0.65f),
        radius = radius + 1.5.dp.toPx(),
        center = Offset(center.x + 1.dp.toPx(), center.y + 1.8.dp.toPx())
    )

    // Outer chamfer ring
    drawCircle(
        color = if (colors.isLight) Color(0xFF9E998F) else Color(0xFF1A1A1A),
        radius = radius,
        center = center
    )

    if (drawKnurledEdge) {
        val teeth = 36
        for (i in 0 until teeth) {
            val angleRad = (i * 360f / teeth) * (Math.PI / 180.0)
            val p1 = Offset(
                center.x + (radius * 0.88f) * cos(angleRad).toFloat(),
                center.y + (radius * 0.88f) * sin(angleRad).toFloat()
            )
            val p2 = Offset(
                center.x + radius * cos(angleRad).toFloat(),
                center.y + radius * sin(angleRad).toFloat()
            )
            drawLine(
                color = if (colors.isLight) {
                    if (i % 2 == 0) Color(0xFF7D7870) else Color(0xFFD0CBC1)
                } else {
                    if (i % 2 == 0) Color(0xFF5A5A5A) else Color(0xFF141414)
                },
                start = p1,
                end = p2,
                strokeWidth = 1.3.dp.toPx()
            )
        }
    }

    val faceRadius = if (drawKnurledEdge) radius * 0.88f else radius * 0.92f

    // Conical spun-metal sweep gradient
    drawCircle(
        brush = Brush.sweepGradient(
            0.00f to if (colors.isLight) Color(0xFFCFCAC0) else Color(0xFF3E3E3E),
            0.12f to if (colors.isLight) Color(0xFFF3F0EA) else Color(0xFF8A8A8A),
            0.25f to if (colors.isLight) Color(0xFFD2CDC3) else Color(0xFF424242),
            0.38f to if (colors.isLight) Color(0xFFBEB9AF) else Color(0xFF2B2B2B),
            0.50f to if (colors.isLight) Color(0xFFCFCAC0) else Color(0xFF3E3E3E),
            0.62f to if (colors.isLight) Color(0xFFF5F2EC) else Color(0xFF8C8C8C),
            0.75f to if (colors.isLight) Color(0xFFD5D0C6) else Color(0xFF454545),
            0.88f to if (colors.isLight) Color(0xFFBCB7AD) else Color(0xFF2A2A2A),
            1.00f to if (colors.isLight) Color(0xFFCFCAC0) else Color(0xFF3E3E3E),
            center = center
        ),
        radius = faceRadius,
        center = center
    )

    // Fine concentric lathe rings
    drawCircle(
        color = if (colors.isLight) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
        radius = faceRadius * 0.72f,
        center = center,
        style = Stroke(width = 0.8.dp.toPx())
    )
    drawCircle(
        color = if (colors.isLight) Color.Black.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.25f),
        radius = faceRadius * 0.44f,
        center = center,
        style = Stroke(width = 0.8.dp.toPx())
    )
    drawCircle(
        color = if (colors.isLight) Color(0xFF8E8980) else Color(0xFF6E6E6E),
        radius = faceRadius,
        center = center,
        style = Stroke(width = 0.9.dp.toPx())
    )
}

/**
 * Tactile Rotary Sleep Timer Dial with 9 notched positions (OFF, 10, 20, 30, 40, 50, 60, 70, 80 minutes)
 * arranged evenly across a 270-degree clockwise arc (135° to 405°, 33.75° per step),
 * displaying crisp monospace labels for OFF, 10, 20, 40, 60, 80 and clean intermediate tick marks
 * for 30, 50, and 70, with tap-to-cycle and smooth rotary drag gestures + haptic detent ticks
 * and a live orange readout underneath/beside the dial.
 */
@Composable
fun SleepTimerRotaryDial(
    selectedOption: SleepTimerMinutes,
    hapticsEnabled: Boolean,
    onSelectOption: (SleepTimerMinutes) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()

    // 9 positions evenly across a 270-degree clockwise arc:
    // Start = 135° (7:30 o'clock), End = 405° / 45° (4:30 o'clock), Step = 270° / 8 = 33.75°
    // OFF (0) = 135.0°
    // 10  (1) = 168.75°
    // 20  (2) = 202.5°
    // 30  (3) = 236.25° (intermediate tick)
    // 40  (4) = 270.0°  (12:00 top center)
    // 50  (5) = 303.75° (intermediate tick)
    // 60  (6) = 337.5°
    // 70  (7) = 371.25° (intermediate tick)
    // 80  (8) = 405.0°
    val targetAngleDeg = 135f + selectedOption.ordinal * 33.75f

    val animatedAngleState = animateFloatAsState(
        targetValue = targetAngleDeg,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "sleepRotaryAngle"
    )

    fun angleToNearestOption(touchX: Float, touchY: Float, cx: Float, cy: Float): SleepTimerMinutes {
        val rawDeg = Math.toDegrees(atan2((touchY - cy).toDouble(), (touchX - cx).toDouble())).toFloat()
        val norm360 = (rawDeg + 360f) % 360f
        // Map angles into continuous [135..405] arc range (with bottom dead-zone split at 90° / 6 o'clock)
        val arcDeg = if (norm360 < 90f) norm360 + 360f else norm360
        val clampedDeg = arcDeg.coerceIn(135f, 405f)
        val stepIndex = ((clampedDeg - 135f) / 33.75f).roundToInt().coerceIn(0, SleepTimerMinutes.entries.lastIndex)
        return SleepTimerMinutes.entries[stepIndex]
    }

    val currentSelected by rememberUpdatedState(selectedOption)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentOnSelect by rememberUpdatedState(onSelectOption)

    Box(
        modifier = modifier
            .testTag("sleep_timer_rotary_dial")
            .semantics {
                contentDescription = "Sleep timer rotary dial: ${selectedOption.readoutText}"
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val cx = size.width * 0.50f
                    val cy = size.height * 0.54f
                    val dist = kotlin.math.hypot(offset.x - cx, offset.y - cy)
                    val entries = SleepTimerMinutes.entries
                    val nextOption = if (dist < 20.dp.toPx()) {
                        // Tapping knob center cycles to next 10-minute detent position
                        entries[(currentSelected.ordinal + 1) % entries.size]
                    } else {
                        angleToNearestOption(offset.x, offset.y, cx, cy)
                    }
                    if (nextOption != currentSelected && currentHaptics) {
                        performMechanicalDetentTick(view, haptic)
                    }
                    currentOnSelect(nextOption)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val cx = size.width * 0.50f
                    val cy = size.height * 0.54f
                    val nextOption = angleToNearestOption(change.position.x, change.position.y, cx, cy)
                    if (nextOption != currentSelected) {
                        if (currentHaptics) {
                            performMechanicalDetentTick(view, haptic)
                        }
                        currentOnSelect(nextOption)
                    }
                }
            }
            .drawWithCache {
                val wPx = size.width.roundToInt().coerceAtLeast(2)
                val hPx = size.height.roundToInt().coerceAtLeast(2)
                val staticDialBitmap = createCachedImageBitmap(
                    widthPx = wPx,
                    heightPx = hPx,
                    density = Density(density, fontScale)
                ) {
                    val knobCenter = Offset(size.width * 0.50f, size.height * 0.54f)
                    val knobRadius = (size.minDimension * 0.24f).coerceIn(15.dp.toPx(), 20.dp.toPx())

                    // Draw all 9 detent tick marks and all 9 scale labels (OFF, 10..80)
                    SleepTimerMinutes.entries.forEachIndexed { index, option ->
                        val angleDeg = 135f + index * 33.75f
                        val isSelected = option == selectedOption
                        val isActiveStep = selectedOption != SleepTimerMinutes.OFF && index <= selectedOption.ordinal
                        val rad = Math.toRadians(angleDeg.toDouble())
                        val cosA = cos(rad).toFloat()
                        val sinA = sin(rad).toFloat()

                        val tickInner = knobRadius + 2.8.dp.toPx()
                        val tickOuter = knobRadius + 6.4.dp.toPx()
                        drawLine(
                            color = when {
                                isSelected -> colors.accentLed
                                isActiveStep -> colors.accentText.copy(alpha = 0.92f)
                                else -> colors.accentText.copy(alpha = 0.65f)
                            },
                            start = Offset(knobCenter.x + tickInner * cosA, knobCenter.y + tickInner * sinA),
                            end = Offset(knobCenter.x + tickOuter * cosA, knobCenter.y + tickOuter * sinA),
                            strokeWidth = if (isSelected) 2.0.dp.toPx() else 1.3.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        val labelStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 9.2.sp,
                            fontFeatureSettings = "tnum",
                            color = if (isSelected) colors.accentLed else colors.accentText.copy(alpha = 0.88f)
                        )
                        val measured = textMeasurer.measure(option.label, labelStyle)
                        val labelDist = knobRadius + 14.5.dp.toPx()
                        val lx = knobCenter.x + labelDist * cosA - measured.size.width / 2f
                        val ly = knobCenter.y + labelDist * sinA - measured.size.height / 2f
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(lx, ly)
                        )
                    }

                    // Draw spun-metal knurled rotary knob
                    drawSpunMetalKnob(
                        center = knobCenter,
                        radius = knobRadius,
                        drawKnurledEdge = true,
                        colors = colors
                    )

                    // Small live orange readout underneath the dial (e.g., "30 MIN" or "OFF")
                    val readoutStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.5.sp,
                        color = if (selectedOption != SleepTimerMinutes.OFF) colors.accentLed else colors.accentText.copy(alpha = 0.78f)
                    )
                    val readoutMeasured = textMeasurer.measure(selectedOption.readoutText, readoutStyle)
                    val readoutY = (knobCenter.y + knobRadius + 10.dp.toPx())
                        .coerceAtMost(size.height - readoutMeasured.size.height - 1.dp.toPx())
                    drawText(
                        textLayoutResult = readoutMeasured,
                        topLeft = Offset(
                            knobCenter.x - readoutMeasured.size.width / 2f,
                            readoutY
                        )
                    )
                }
                onDrawBehind {
                    drawImage(staticDialBitmap)
                }
            }
    ) {
        // Rotate the physical engraved pointer notch strictly on GPU via graphicsLayer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.50f, 0.54f)
                    rotationZ = animatedAngleState.value + 90f
                }
                .drawWithCache {
                    val knobCenter = Offset(size.width * 0.50f, size.height * 0.54f)
                    val knobRadius = (size.minDimension * 0.24f).coerceIn(15.dp.toPx(), 20.dp.toPx())
                    val notchColor = if (selectedOption != SleepTimerMinutes.OFF) {
                        colors.accentLed
                    } else if (colors.isLight) {
                        colors.textPrimary
                    } else {
                        Color(0xFFD0D0D0)
                    }
                    val notchBacking = if (colors.isLight) Color(0x55FFFFFF) else Color(0xFF141414)
                    val darkStart = Offset(knobCenter.x, knobCenter.y - knobRadius * 0.78f)
                    val darkEnd = Offset(knobCenter.x, knobCenter.y - knobRadius * 0.34f)
                    val lightStart = Offset(knobCenter.x - 0.6.dp.toPx(), knobCenter.y - knobRadius * 0.78f)
                    val lightEnd = Offset(knobCenter.x - 0.6.dp.toPx(), knobCenter.y - knobRadius * 0.34f)
                    val darkStroke = 2.4.dp.toPx()
                    val lightStroke = 1.0.dp.toPx()
                    onDrawBehind {
                        drawLine(
                            color = notchBacking,
                            start = darkStart,
                            end = darkEnd,
                            strokeWidth = darkStroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = notchColor,
                            start = lightStart,
                            end = lightEnd,
                            strokeWidth = lightStroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
        )
    }
}

/**
 * Wide tactile mechanical push button with fine diamond/carbon knurled surface texture
 * used for SCAN LIBRARY, ABOUT US, and CLOSE in the About Us dialog.
 */
@Composable
fun KnurledHardwarePushButton(
    text: String,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier,
    isLedFlashing: Boolean = false
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(60),
        label = "knurledBtnScale"
    )
    val pressOffsetY by animateDpAsState(
        targetValue = if (isPressed) 1.2.dp else 0.dp,
        animationSpec = tween(60),
        label = "knurledBtnOffset"
    )

    Box(
        modifier = modifier
            .offset(y = pressOffsetY)
            .scale(pressScale)
            .testTag(testTagName)
            .semantics {
                role = Role.Button
                contentDescription = text.replace("\n", " ")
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
            }
            .drawBehind {
                drawKnurledMetalButtonPlate(
                    isPressed = isPressed,
                    isHighlighted = isLedFlashing,
                    colors = colors
                )
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TabularMonospaceStyle.copy(
                color = if (isLedFlashing) colors.accentText else if (colors.isLight) colors.textPrimary else Color(0xFFD0D0D0),
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 1.4.sp
            ),
            textAlign = TextAlign.Center
        )

        if (isLedFlashing) {
            LedIndicatorDot(
                isActive = true,
                highContrast = true,
                dotSize = 4.5.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
            )
        }
    }
}

/**
 * Draws the double-framed metallic button housing with fine micro-knurled grid pattern.
 */
fun DrawScope.drawKnurledMetalButtonPlate(
    isPressed: Boolean,
    isHighlighted: Boolean = false,
    colors: VinylColorPalette = DarkVinylColors
) {
    val outerCorner = CornerRadius(10.dp.toPx())
    val midCorner = CornerRadius(8.dp.toPx())
    val innerCorner = CornerRadius(6.5.dp.toPx())

    // Recessed cavity shadow
    drawRoundRect(
        color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF070707),
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = outerCorner
    )

    // Outer metallic collar
    val rimPad = 1.5.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (colors.isLight) {
                listOf(Color(0xFFF5F2EC), Color(0xFFCBC6BC), Color(0xFFAFA99E))
            } else {
                listOf(Color(0xFF4F4F4F), Color(0xFF292929), Color(0xFF1C1C1C))
            }
        ),
        topLeft = Offset(rimPad, rimPad),
        size = Size(size.width - rimPad * 2, size.height - rimPad * 2),
        cornerRadius = midCorner
    )

    // Inner trench
    val trenchPad = 3.6.dp.toPx()
    drawRoundRect(
        color = if (colors.isLight) Color(0xFFC2BDB3) else Color(0xFF121212),
        topLeft = Offset(trenchPad, trenchPad),
        size = Size(size.width - trenchPad * 2, size.height - trenchPad * 2),
        cornerRadius = innerCorner
    )

    // Knurled button face
    val facePad = 4.8.dp.toPx()
    val faceTopLeft = Offset(facePad, facePad)
    val faceSize = Size(
        (size.width - facePad * 2).coerceAtLeast(4f),
        (size.height - facePad * 2).coerceAtLeast(4f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (colors.isLight) {
                if (isPressed) {
                    listOf(Color(0xFFC6C1B7), Color(0xFFD4D0C7))
                } else {
                    listOf(Color(0xFFEAE7E0), Color(0xFFDCD8D0), Color(0xFFCDC8BE))
                }
            } else {
                if (isPressed) {
                    listOf(Color(0xFF222222), Color(0xFF2D2D2D))
                } else {
                    listOf(Color(0xFF3A3A3A), Color(0xFF2E2E2E), Color(0xFF242424))
                }
            }
        ),
        topLeft = faceTopLeft,
        size = faceSize,
        cornerRadius = innerCorner
    )

    // Subtle micro-knurled horizontal grooves across the button face
    val step = 3.5.dp.toPx()
    var y = faceTopLeft.y + 3.dp.toPx()
    while (y < faceTopLeft.y + faceSize.height - 3.dp.toPx()) {
        drawLine(
            color = Color.Black.copy(alpha = if (colors.isLight) 0.08f else 0.20f),
            start = Offset(faceTopLeft.x + 3.dp.toPx(), y),
            end = Offset(faceTopLeft.x + faceSize.width - 3.dp.toPx(), y),
            strokeWidth = 1.2f
        )
        y += step
    }

    // Inner metallic rim highlight
    drawRoundRect(
        color = if (isHighlighted) {
            colors.accentLed.copy(alpha = if (colors.isLight) 0.8f else 0.65f)
        } else if (colors.isLight) {
            Color(0xFFA8A298)
        } else {
            Color(0xFF5A5A5A)
        },
        topLeft = faceTopLeft,
        size = faceSize,
        cornerRadius = innerCorner,
        style = Stroke(width = 1.dp.toPx())
    )
}

/**
 * 2. About Us Pop-Up Dialog:
 * Centered matte-black metallic framed dialog with 4 corner rivets and a glowing orange status LED at the top:
 * - Header: ABOUT US
 * - Engraved inner nameplate: CLASSIC VINYL PLAYER and VERSION 5.0 (BUILD 5) in muted orange monospace font
 * - Subtitle: LIGHTWEIGHT OFFLINE AUDIO ENGINE • PURE CANVAS UI
 * - Bottom button: Wide tactile mechanical CLOSE push button to dismiss the dialog.
 */
@Composable
fun AboutUsPopupDialog(
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val colors = LocalVinylColors.current
    val backdropInteraction = remember { MutableInteractionSource() }
    val dialogInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.modalBackdrop)
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .shadow(elevation = 24.dp, shape = RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .cachedPopupBorderBackground(colors = colors)
                .clickable(
                    interactionSource = dialogInteraction,
                    indication = null,
                    onClick = {}
                )
                .testTag("about_us_popup_dialog")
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
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Glowing orange status LED at top center
                LedIndicatorDot(
                    isActive = true,
                    highContrast = highContrastLed,
                    dotSize = 5.5.dp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Header: ABOUT US
                Text(
                    text = "ABOUT US",
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.2.sp
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("about_us_header")
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Engraved Inner Nameplate: CLASSIC VINYL PLAYER / VERSION 5.0 (BUILD 5)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .drawBehind {
                            drawKnurledMetalButtonPlate(
                                isPressed = false,
                                isHighlighted = false,
                                colors = colors
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "CLASSIC VINYL PLAYER",
                            style = TabularMonospaceStyle.copy(
                                color = if (colors.isLight) colors.accentText else Color(0xFFE87A3E),
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.2.sp
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("about_us_nameplate_title")
                        )
                        Text(
                            text = "VERSION ${BuildConfig.VERSION_NAME} (BUILD ${BuildConfig.VERSION_NAME.removeSuffix(".0")})",
                            style = TabularMonospaceStyle.copy(
                                color = colors.accentText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.8.sp
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("about_us_nameplate_version")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Subtitle: LIGHTWEIGHT OFFLINE AUDIO ENGINE • PURE CANVAS UI
                Text(
                    text = "LIGHTWEIGHT OFFLINE AUDIO ENGINE\n• PURE CANVAS UI",
                    style = TabularMonospaceStyle.copy(
                        color = if (colors.isLight) colors.textSecondary else Color(0xFFD0D0D0),
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 1.sp
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("about_us_subtitle")
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Wide tactile mechanical CLOSE push button
                KnurledHardwarePushButton(
                    text = "CLOSE",
                    hapticsEnabled = hapticsEnabled,
                    onClick = onDismiss,
                    testTagName = "about_us_close_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/**
 * Centered riveted matte-black mechanical pop-up dialog (`SCAN DIRECTORIES`):
 * - Pinned Default Row: Displays `INTERNAL /Music (DEFAULT)` with a glowing orange LED indicator (always active).
 * - Custom Folder List: Scrollable list of user-added folders (e.g., `/Download/Tracks`), each inside a slim
 *   metallic frame with a small mechanical `X` button to remove that folder and revoke its URI permission.
 * - Bottom Action Buttons: Two side-by-side tactile mechanical push buttons:
 *   1. `+ ADD FOLDER` (launches the Android folder picker)
 *   2. `SCAN NOW` (triggers an immediate background library rescan, flashes the status LED, updates the track count, and closes the dialog).
 */
@Composable
fun ScanDirectoriesPopupDialog(
    customFolders: List<CustomScanFolder>,
    trackCount: Int,
    isScanLedFlashing: Boolean,
    highContrastLed: Boolean,
    hapticsEnabled: Boolean,
    onAddFolderClick: () -> Unit,
    onRemoveFolder: (CustomScanFolder) -> Unit,
    onScanNowClick: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val colors = LocalVinylColors.current
    val backdropInteraction = remember { MutableInteractionSource() }
    val dialogInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.modalBackdrop)
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 410.dp)
                .shadow(elevation = 24.dp, shape = RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .cachedPopupBorderBackground(colors = colors)
                .clickable(
                    interactionSource = dialogInteraction,
                    indication = null,
                    onClick = {}
                )
                .testTag("scan_directories_popup_dialog")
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
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Glowing orange status LED at top center
                LedIndicatorDot(
                    isActive = true,
                    highContrast = highContrastLed,
                    dotSize = 5.5.dp
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Dialog Header: SCAN DIRECTORIES
                Text(
                    text = "SCAN DIRECTORIES",
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.8.sp
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("scan_directories_header")
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Technical readout: Track count & active directory count
                Text(
                    text = "INDEXED TRACKS: $trackCount • ACTIVE DIRS: ${1 + customFolders.size}",
                    style = TabularMonospaceStyle.copy(
                        color = colors.accentText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.7.sp
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("scan_directories_track_count")
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 1. Pinned Default Row: INTERNAL /Music (DEFAULT) with glowing orange LED indicator
                SlimHardwareDirectoryFrame(
                    isPinnedDefault = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pinned_default_music_folder_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            LedIndicatorDot(
                                isActive = true,
                                highContrast = highContrastLed,
                                dotSize = 5.5.dp
                            )
                            Text(
                                text = "INTERNAL /Music (DEFAULT)",
                                style = TabularMonospaceStyle.copy(
                                    color = colors.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = "LOCKED",
                            style = TabularMonospaceStyle.copy(
                                color = colors.accentText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.6.sp
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 2. Scrollable List of User-Added Custom Folders
                if (customFolders.isEmpty()) {
                    SlimHardwareDirectoryFrame(
                        isPinnedDefault = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("empty_custom_folders_row")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "NO EXTRA FOLDERS ADDED • TAP + ADD FOLDER",
                                style = TabularMonospaceStyle.copy(
                                    color = colors.textSecondary,
                                    fontSize = 10.5.sp,
                                    letterSpacing = 0.6.sp
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .testTag("custom_folders_lazy_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = customFolders,
                            key = { it.uriString }
                        ) { folder ->
                            SlimHardwareDirectoryFrame(
                                isPinnedDefault = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("custom_folder_row_${folder.displayPath}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 12.dp, end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        LedIndicatorDot(
                                            isActive = true,
                                            highContrast = highContrastLed,
                                            dotSize = 4.5.dp
                                        )
                                        Text(
                                            text = folder.displayPath.uppercase(Locale.US),
                                            style = TabularMonospaceStyle.copy(
                                                color = colors.textPrimary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                letterSpacing = 0.6.sp
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Small mechanical 'X' button to remove folder & revoke URI permission
                                    MechanicalRemoveFolderButton(
                                        folderPath = folder.displayPath,
                                        hapticsEnabled = hapticsEnabled,
                                        onClick = { onRemoveFolder(folder) }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 3. Bottom Action Buttons: Two side-by-side tactile mechanical push buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KnurledHardwarePushButton(
                        text = "+ ADD\nFOLDER",
                        isLedFlashing = false,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onAddFolderClick,
                        testTagName = "btn_add_scan_folder",
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    )

                    KnurledHardwarePushButton(
                        text = "SCAN\nNOW",
                        isLedFlashing = isScanLedFlashing,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onScanNowClick,
                        testTagName = "btn_scan_folders_now",
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun SlimHardwareDirectoryFrame(
    isPinnedDefault: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalVinylColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .drawBehind {
                val outerR = CornerRadius(8.dp.toPx())
                val innerR = CornerRadius(6.dp.toPx())
                drawRoundRect(
                    color = if (colors.isLight) Color(0xFFB0AAA0) else Color(0xFF080808),
                    size = size,
                    cornerRadius = outerR
                )
                val pad = 1.5.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (colors.isLight) {
                            if (isPinnedDefault) {
                                listOf(Color(0xFFEDE0D4), Color(0xFFDFCEBF))
                            } else {
                                listOf(Color(0xFFDFDCD5), Color(0xFFCFCAC0))
                            }
                        } else {
                            if (isPinnedDefault) {
                                listOf(Color(0xFF251A14), Color(0xFF171310))
                            } else {
                                listOf(Color(0xFF222222), Color(0xFF151515))
                            }
                        }
                    ),
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2, size.height - pad * 2),
                    cornerRadius = innerR
                )
                drawRoundRect(
                    color = if (isPinnedDefault) {
                        colors.accentLed.copy(alpha = if (colors.isLight) 0.72f else 0.55f)
                    } else if (colors.isLight) {
                        Color(0xFFA8A298)
                    } else {
                        Color(0xFF3E3E3E)
                    },
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2, size.height - pad * 2),
                    cornerRadius = innerR,
                    style = Stroke(width = 1.dp.toPx())
                )
            },
        content = content
    )
}

@Composable
private fun MechanicalRemoveFolderButton(
    folderPath: String,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = tween(50),
        label = "removeFolderBtnScale"
    )

    // 48.dp touch target for accessibility with a crisp compact mechanical cap inside
    Box(
        modifier = Modifier
            .size(44.dp)
            .scale(scale)
            .testTag("btn_remove_folder_$folderPath")
            .semantics {
                role = Role.Button
                contentDescription = "Remove folder $folderPath"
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
                .drawBehind {
                    val r = CornerRadius(5.dp.toPx())
                    drawRoundRect(
                        color = if (colors.isLight) Color(0xFFA8A298) else Color(0xFF0A0A0A),
                        size = size,
                        cornerRadius = r
                    )
                    val inset = 1.5.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (colors.isLight) {
                                if (isPressed) {
                                    listOf(colors.capPressedTop, colors.capPressedBottom)
                                } else {
                                    listOf(colors.capTop, colors.capBottom)
                                }
                            } else {
                                if (isPressed) {
                                    listOf(Color(0xFF1E1E1E), Color(0xFF282828))
                                } else {
                                    listOf(Color(0xFF383838), Color(0xFF202020))
                                }
                            }
                        ),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                    drawRoundRect(
                        color = if (isPressed) {
                            colors.accentLed
                        } else if (colors.isLight) {
                            Color(0xFF948E84)
                        } else {
                            Color(0xFF555555)
                        },
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "X",
                style = TabularMonospaceStyle.copy(
                    color = if (isPressed) colors.accentLed else colors.accentText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

