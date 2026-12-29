package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LedIndicatorDot
import com.example.ui.components.MechanicalButton
import com.example.ui.components.carbonWeaveBackground
import com.example.ui.theme.LedActiveOrange
import com.example.ui.theme.LocalVinylColors
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.TelemetryOrange
import com.example.ui.theme.TextMutedGray
import com.example.ui.theme.TextOffWhite
import kotlin.math.roundToInt

/**
 * Dedicated lightweight Widget Configuration Activity (`android:configure`) that opens when placing
 * either the 1:1 Square or 2:1 Wide widget on the home screen.
 * Features a mechanical `WIDGET OPACITY` slider (`0%` Transparent to `100%` Solid), a live
 * preview over a home-screen wallpaper backdrop, and an `APPLY` button.
 */
class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        // Default result is CANCELED if the user backs out before tapping APPLY
        val cancelResult = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(Activity.RESULT_CANCELED, cancelResult)

        val manager = AppWidgetManager.getInstance(this)
        val providerInfo = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            manager.getAppWidgetInfo(appWidgetId)
        } else {
            null
        }
        val initialIsWide = providerInfo?.provider?.className?.contains("Wide", ignoreCase = true) == true
        val initialOpacity = TurntableWidgetRenderer.getWidgetOpacityPercent(this, appWidgetId)
        val initialIsLightTheme = TurntableWidgetRenderer.isLightThemeEnabled(this)

        setContent {
            MyApplicationTheme(isLightTheme = initialIsLightTheme) {
                WidgetConfigScreen(
                    initialOpacityPercent = initialOpacity,
                    initialPreviewWide = initialIsWide,
                    isLightTheme = initialIsLightTheme,
                    onApplyOpacity = { selectedOpacity ->
                        TurntableWidgetRenderer.setWidgetInstanceOpacityPercent(
                            context = this,
                            appWidgetId = appWidgetId,
                            opacityPercent = selectedOpacity
                        )
                        TurntableWidgetUpdater.updateAllWidgets(this)
                        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        setResult(Activity.RESULT_OK, resultValue)
                        finish()
                    },
                    onCancel = {
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun WidgetConfigScreen(
    initialOpacityPercent: Int,
    initialPreviewWide: Boolean,
    isLightTheme: Boolean = false,
    onApplyOpacity: (Int) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalVinylColors.current
    var opacityPercent by remember { mutableIntStateOf(initialOpacityPercent.coerceIn(0, 100)) }
    var previewWide by remember { mutableStateOf(initialPreviewWide) }

    val snapshot = remember { TurntableWidgetRenderer.loadWidgetPlaybackSnapshot(context) }
    val previewBitmap = remember(opacityPercent, previewWide, snapshot, isLightTheme) {
        if (previewWide) {
            TurntableWidgetRenderer.renderWideWidgetBitmap(
                context = context,
                snapshot = snapshot,
                opacityPercent = opacityPercent,
                isLightTheme = isLightTheme
            ).asImageBitmap()
        } else {
            TurntableWidgetRenderer.renderSquareWidgetBitmap(
                context = context,
                snapshot = snapshot,
                opacityPercent = opacityPercent,
                isLightTheme = isLightTheme
            ).asImageBitmap()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .carbonWeaveBackground(isLightTheme = isLightTheme)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("widget_config_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 500.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. TOP HEADER
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "WIDGET CONFIGURATION",
                    style = TabularMonospaceStyle.copy(
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.2.sp
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "HOME SCREEN FACEPLATE TRANSPARENCY",
                    style = TabularMonospaceStyle.copy(
                        color = if (colors.isLight) colors.accentText else TelemetryOrange,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp
                    ),
                    textAlign = TextAlign.Center
                )
            }

            // 2. LIVE PREVIEW DECK (with toggle between 1:1 SQUARE and 2:1 WIDE preview)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MechanicalButton(
                        onClick = { previewWide = false },
                        isActive = !previewWide,
                        showTopLed = true,
                        buttonHeight = 34.dp,
                        modifier = Modifier.weight(1f),
                        testTagName = "preview_mode_square_btn"
                    ) {
                        Text(
                            text = "1:1 SQUARE (2x2)",
                            style = TabularMonospaceStyle.copy(
                                color = if (!previewWide) colors.textPrimary else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    MechanicalButton(
                        onClick = { previewWide = true },
                        isActive = previewWide,
                        showTopLed = true,
                        buttonHeight = 34.dp,
                        modifier = Modifier.weight(1f),
                        testTagName = "preview_mode_wide_btn"
                    ) {
                        Text(
                            text = "2:1 WIDE (4x2)",
                            style = TabularMonospaceStyle.copy(
                                color = if (previewWide) colors.textPrimary else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                // Simulated Home Screen Wallpaper Backdrop so 0%..100% transparency is clearly visible
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (colors.isLight) {
                                    listOf(
                                        Color(0xFFC5CCD3),
                                        Color(0xFFD6CEC8),
                                        Color(0xFFBAC2C9)
                                    )
                                } else {
                                    listOf(
                                        Color(0xFF1A2430),
                                        Color(0xFF281E2C),
                                        Color(0xFF121820)
                                    )
                                }
                            )
                        )
                        .border(1.5.dp, if (colors.isLight) colors.panelBorder else Color(0xFF333333), RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gridStep = 18.dp.toPx()
                        var x = 0f
                        while (x < size.width) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.04f),
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1f
                            )
                            x += gridStep
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.04f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                            y += gridStep
                        }
                    }

                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Live widget transparency preview",
                        contentScale = ContentScale.Fit,
                        modifier = if (previewWide) {
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f)
                        } else {
                            Modifier
                                .height(190.dp)
                                .aspectRatio(1f)
                        }
                    )
                }
            }

            // 3. MECHANICAL WIDGET OPACITY FADER PANEL (0% Transparent to 100% Solid)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (colors.isLight) colors.panelFlat else Color(0xFF151515))
                    .border(1.5.dp, if (colors.isLight) colors.panelBorder else Color(0xFF343434), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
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
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                    )
                    val modeLabel = when (opacityPercent) {
                        0 -> "0% (TRANSPARENT)"
                        100 -> "100% (SOLID)"
                        else -> "$opacityPercent% OPACITY"
                    }
                    Text(
                        text = modeLabel,
                        style = TabularMonospaceStyle.copy(
                            color = if (colors.isLight) colors.accentText else TelemetryOrange,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.testTag("widget_config_opacity_readout")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                MechanicalOpacityHorizontalFader(
                    opacityPercent = opacityPercent,
                    hapticsEnabled = true,
                    onOpacityChanged = { opacityPercent = it },
                    testTagName = "widget_config_opacity_slider",
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Quick preset buttons: 0%, 25%, 50%, 75%, 100%
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 25, 50, 75, 100).forEach { preset ->
                        MechanicalButton(
                            onClick = { opacityPercent = preset },
                            isActive = opacityPercent == preset,
                            showTopLed = false,
                            buttonHeight = 32.dp,
                            modifier = Modifier.weight(1f),
                            testTagName = "widget_opacity_preset_$preset"
                        ) {
                            Text(
                                text = "$preset%",
                                style = TabularMonospaceStyle.copy(
                                    color = if (opacityPercent == preset) {
                                        if (colors.isLight) colors.accentText else TelemetryOrange
                                    } else {
                                        colors.textPrimary
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            // 4. CANCEL & APPLY MECHANICAL BUTTONS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MechanicalButton(
                    onClick = onCancel,
                    isActive = false,
                    showTopLed = false,
                    buttonHeight = 46.dp,
                    modifier = Modifier.weight(1f),
                    testTagName = "widget_config_cancel_btn"
                ) {
                    Text(
                        text = "CANCEL",
                        style = TabularMonospaceStyle.copy(
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                }

                MechanicalButton(
                    onClick = { onApplyOpacity(opacityPercent) },
                    isActive = true,
                    showTopLed = false,
                    buttonHeight = 46.dp,
                    modifier = Modifier.weight(1.35f),
                    testTagName = "widget_config_apply_btn"
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LedIndicatorDot(isActive = true, dotSize = 5.dp)
                        Text(
                            text = "APPLY",
                            style = TabularMonospaceStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared hardware horizontal fader cap for configuring Widget Opacity (`0%` Transparent to `100%` Solid).
 * Used in both [WidgetConfigActivity] and the app's Settings screen.
 */
@Composable
fun MechanicalOpacityHorizontalFader(
    opacityPercent: Int,
    hapticsEnabled: Boolean,
    onOpacityChanged: (Int) -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val clamped = opacityPercent.coerceIn(0, 100)
    val fraction = clamped / 100f
    var lastHapticBucket by remember { mutableIntStateOf(clamped / 5) }

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .testTag(testTagName)
                .pointerInput(hapticsEnabled) {
                    detectTapGestures { offset ->
                        val pad = 18.dp.toPx()
                        val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
                        val newFrac = ((offset.x - pad) / trackW).coerceIn(0f, 1f)
                        val newPercent = (newFrac * 100f).roundToInt().coerceIn(0, 100)
                        val bucket = newPercent / 5
                        if (bucket != lastHapticBucket && hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lastHapticBucket = bucket
                        }
                        onOpacityChanged(newPercent)
                    }
                }
                .pointerInput(hapticsEnabled) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val pad = 18.dp.toPx()
                        val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
                        val newFrac = ((change.position.x - pad) / trackW).coerceIn(0f, 1f)
                        val newPercent = (newFrac * 100f).roundToInt().coerceIn(0, 100)
                        val bucket = newPercent / 5
                        if (bucket != lastHapticBucket && hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lastHapticBucket = bucket
                        }
                        onOpacityChanged(newPercent)
                    }
                }
        ) {
            val padX = 18.dp.toPx()
            val trackLeft = padX
            val trackRight = size.width - padX
            val trackW = (trackRight - trackLeft).coerceAtLeast(1f)
            val cy = size.height / 2f

            // Calibration tick marks above and below track
            val tickCount = 21
            for (i in 0 until tickCount) {
                val tx = trackLeft + trackW * (i.toFloat() / (tickCount - 1))
                val isMajor = i % 5 == 0
                val tickLen = if (isMajor) 4.5.dp.toPx() else 2.8.dp.toPx()
                val tickColor = if (isMajor) {
                    (if (colors.isLight) colors.accentText else TelemetryOrange).copy(alpha = 0.78f)
                } else {
                    if (colors.isLight) colors.textSecondary.copy(alpha = 0.55f) else Color(0xFF4A4A4A)
                }
                drawLine(
                    color = tickColor,
                    start = Offset(tx, cy - 10.dp.toPx()),
                    end = Offset(tx, cy - 10.dp.toPx() + tickLen),
                    strokeWidth = if (isMajor) 1.4.dp.toPx() else 1.dp.toPx()
                )
            }

            // Recessed horizontal track slot
            val slotH = 7.dp.toPx()
            drawRoundRect(
                color = if (colors.isLight) colors.wellFill else Color(0xFF0A0A0A),
                topLeft = Offset(trackLeft, cy - slotH / 2f),
                size = Size(trackW, slotH),
                cornerRadius = CornerRadius(slotH / 2f)
            )
            if (colors.isLight) {
                drawRoundRect(
                    color = colors.wellInnerShadow,
                    topLeft = Offset(trackLeft, cy - slotH / 2f),
                    size = Size(trackW, 1.5.dp.toPx()),
                    cornerRadius = CornerRadius(slotH / 2f)
                )
            }

            // Active orange fill inside track up to fader thumb
            val thumbCenterX = trackLeft + trackW * fraction
            if (thumbCenterX > trackLeft + 2f) {
                drawRoundRect(
                    color = TelemetryOrange.copy(alpha = if (colors.isLight) 0.78f else 0.45f),
                    topLeft = Offset(trackLeft + 1.dp.toPx(), cy - slotH / 2f + 1.5.dp.toPx()),
                    size = Size((thumbCenterX - trackLeft).coerceAtLeast(2f), slotH - 3.dp.toPx()),
                    cornerRadius = CornerRadius(slotH / 2f)
                )
            }

            // Draggable metallic fader cap with center glowing orange LED
            val capW = 28.dp.toPx()
            val capH = 20.dp.toPx()
            val capLeft = thumbCenterX - capW / 2f
            val capTop = cy - capH / 2f
            val capCorner = CornerRadius(4.5.dp.toPx())

            drawRoundRect(
                color = if (colors.isLight) Color(0x38000000) else Color.Black.copy(alpha = 0.65f),
                topLeft = Offset(capLeft + 1.dp.toPx(), capTop + 1.5.dp.toPx()),
                size = Size(capW, capH),
                cornerRadius = capCorner
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = if (colors.isLight) {
                        listOf(
                            Color(0xFFC9C4BA),
                            Color(0xFFF2F0EA),
                            Color(0xFFE0DCD4),
                            Color(0xFFC2BDB3)
                        )
                    } else {
                        listOf(
                            Color(0xFF444444),
                            Color(0xFF6E6E6E),
                            Color(0xFF555555),
                            Color(0xFF3B3B3B)
                        )
                    },
                    startX = capLeft,
                    endX = capLeft + capW
                ),
                topLeft = Offset(capLeft, capTop),
                size = Size(capW, capH),
                cornerRadius = capCorner
            )

            // Center orange LED on the fader cap
            val ledR = 2.4.dp.toPx()
            val ledCenter = Offset(thumbCenterX, cy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LedActiveOrange.copy(alpha = 0.85f),
                        LedActiveOrange.copy(alpha = 0.2f),
                        Color.Transparent
                    ),
                    center = ledCenter,
                    radius = ledR * 3f
                ),
                radius = ledR * 3f,
                center = ledCenter
            )
            drawCircle(
                color = LedActiveOrange,
                radius = ledR,
                center = ledCenter
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val labelColor = if (colors.isLight) colors.textSecondary else TextMutedGray
            Text(
                text = "0% TRANSPARENT",
                style = TabularMonospaceStyle.copy(
                    color = labelColor,
                    fontSize = 9.5.sp
                )
            )
            Text(
                text = "50%",
                style = TabularMonospaceStyle.copy(
                    color = labelColor,
                    fontSize = 9.5.sp
                )
            )
            Text(
                text = "100% SOLID",
                style = TabularMonospaceStyle.copy(
                    color = labelColor,
                    fontSize = 9.5.sp
                )
            )
        }
    }
}
