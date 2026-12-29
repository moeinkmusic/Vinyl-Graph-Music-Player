package com.example.ui.components

import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.ui.theme.DarkVinylColors
import com.example.ui.theme.LightVinylColors
import com.example.ui.theme.LocalVinylColors
import com.example.ui.theme.TabularMonospaceStyle
import com.example.ui.theme.VinylColorPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Triggers a crisp, subtle mechanical detent tick (`CLOCK_TICK`) using [ViewCompat.performHapticFeedback],
 * falling back cleanly to Compose [HapticFeedbackType.TextHandleMove] if unavailable.
 */
fun performMechanicalDetentTick(
    view: View,
    hapticFallback: androidx.compose.ui.hapticfeedback.HapticFeedback? = null
) {
    val performed = ViewCompat.performHapticFeedback(
        view,
        HapticFeedbackConstantsCompat.CLOCK_TICK
    )
    if (!performed) {
        hapticFallback?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}

/**
 * Helper that records arbitrary [DrawScope] commands once into an offscreen [ImageBitmap]
 * using `ComposeCanvas(imageBitmap)` so static procedural graphics are never redrawn per frame.
 */
fun createCachedImageBitmap(
    widthPx: Int,
    heightPx: Int,
    density: Density,
    config: ImageBitmapConfig = ImageBitmapConfig.Argb8888,
    block: DrawScope.() -> Unit
): ImageBitmap {
    val safeW = widthPx.coerceAtLeast(1)
    val safeH = heightPx.coerceAtLeast(1)
    val imageBitmap = ImageBitmap(safeW, safeH, config)
    val canvas = ComposeCanvas(imageBitmap)
    val drawScope = CanvasDrawScope()
    drawScope.draw(
        density = density,
        layoutDirection = LayoutDirection.Ltr,
        canvas = canvas,
        size = Size(safeW.toFloat(), safeH.toFloat()),
        block = block
    )
    return imageBitmap
}

/**
 * Draws either:
 * - DARK: Deep AMOLED black (#000000) overlaid with a repeating woven carbon grid texture (#141414 / #0A0A0A)
 * - LIGHT: Vintage Hi-Fi warm cream/off-white woven texture (#ECEAE4-#E3DFD6)
 */
fun Modifier.carbonWeaveBackground(isLightTheme: Boolean = false): Modifier = this.drawWithCache {
    val palette = if (isLightTheme) LightVinylColors else DarkVinylColors
    val wPx = size.width.roundToInt().coerceAtLeast(1)
    val hPx = size.height.roundToInt().coerceAtLeast(1)
    val stepPx = 6.dp.toPx().roundToInt().coerceAtLeast(4)
    val halfStep = (stepPx / 2).coerceAtLeast(2)
    val cellW = (stepPx * 0.72f).coerceAtLeast(2f)
    val cellH = (halfStep * 0.72f).coerceAtLeast(1.5f)

    val stampMultiple = 12
    val stampSizePx = (stepPx * stampMultiple).coerceAtLeast(24)
    val stampBitmap = ImageBitmap(stampSizePx, stampSizePx, ImageBitmapConfig.Argb8888)
    val stampCanvas = ComposeCanvas(stampBitmap)
    val paint = Paint().apply { style = PaintingStyle.Fill }

    paint.color = palette.screenBase
    stampCanvas.drawRect(0f, 0f, stampSizePx.toFloat(), stampSizePx.toFloat(), paint)

    var rowIdx = 0
    var y = 0f
    while (y < stampSizePx) {
        val xOffset = if (rowIdx % 2 == 0) 0f else halfStep.toFloat()
        var x = xOffset
        while (x < stampSizePx) {
            paint.color = palette.weaveLight
            stampCanvas.drawRect(x, y, x + cellW, y + cellH, paint)

            paint.color = palette.weaveHighlight
            stampCanvas.drawRect(x, y, x + cellW, y + 1f, paint)

            val darkX = x + halfStep
            if (darkX < stampSizePx) {
                paint.color = palette.weaveDark
                stampCanvas.drawRect(darkX, y, darkX + cellW * 0.8f, y + cellH, paint)
            }
            x += stepPx
        }
        y += halfStep
        rowIdx++
    }

    val fullScreenBitmap = ImageBitmap(wPx, hPx, ImageBitmapConfig.Argb8888)
    val screenCanvas = ComposeCanvas(fullScreenBitmap)
    val copyPaint = Paint()
    var sy = 0f
    while (sy < hPx) {
        var sx = 0f
        while (sx < wPx) {
            screenCanvas.drawImage(stampBitmap, Offset(sx, sy), copyPaint)
            sx += stampSizePx
        }
        sy += stampSizePx
    }

    onDrawBehind {
        drawImage(fullScreenBitmap)
    }
}

/**
 * Caches a static mechanical button frame into an offscreen [ImageBitmap] (both unpressed & pressed)
 * once per size/state/theme change via `drawWithCache`.
 */
fun Modifier.cachedMechanicalCapBackground(
    isPressed: Boolean,
    isActive: Boolean,
    cornerRadius: Dp = 7.dp,
    colors: VinylColorPalette = DarkVinylColors
): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val cornerRadiusPx = cornerRadius.toPx()
    val density = Density(density, fontScale)

    val normalBitmap = createCachedImageBitmap(wPx, hPx, density) {
        drawMechanicalCap(
            isPressed = false,
            isActive = isActive,
            cornerRadiusPx = cornerRadiusPx,
            colors = colors
        )
    }
    val pressedBitmap = createCachedImageBitmap(wPx, hPx, density) {
        drawMechanicalCap(
            isPressed = true,
            isActive = isActive,
            cornerRadiusPx = cornerRadiusPx,
            colors = colors
        )
    }

    onDrawBehind {
        drawImage(if (isPressed) pressedBitmap else normalBitmap)
    }
}

/**
 * Caches a riveted brushed metallic panel/enclosure using the current [VinylColorPalette].
 */
fun Modifier.hardwarePanelBackground(
    colors: VinylColorPalette,
    cornerRadius: Dp = 10.dp,
    isActive: Boolean = false
): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val cr = CornerRadius(cornerRadius.toPx())
    val strokePx = 1.dp.toPx()
    val density = Density(density, fontScale)

    val panelBitmap = createCachedImageBitmap(wPx, hPx, density) {
        // Subtle bottom drop shadow on Light mode
        if (colors.isLight) {
            drawRoundRect(
                color = colors.panelDropShadow,
                topLeft = Offset(0f, 1.5.dp.toPx()),
                size = Size(size.width, (size.height - 1.dp.toPx()).coerceAtLeast(1f)),
                cornerRadius = cr
            )
        }
        val bodyH = if (colors.isLight) (size.height - 1.5.dp.toPx()).coerceAtLeast(1f) else size.height
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.panelTop, colors.panelMid, colors.panelBottom),
                startY = 0f,
                endY = bodyH
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, bodyH),
            cornerRadius = cr
        )
        // Soft horizontal brushed texture
        val lineStep = 3.dp.toPx()
        var ly = 3.dp.toPx()
        while (ly < bodyH - 3.dp.toPx()) {
            drawLine(
                color = colors.brushedLine,
                start = Offset(4.dp.toPx(), ly),
                end = Offset(size.width - 4.dp.toPx(), ly),
                strokeWidth = 0.8f
            )
            ly += lineStep
        }
        // Top specular bevel highlight
        drawLine(
            color = colors.panelTopHighlight.copy(alpha = if (colors.isLight) 0.9f else 0.45f),
            start = Offset(cornerRadius.toPx() * 0.7f, 1.dp.toPx()),
            end = Offset(size.width - cornerRadius.toPx() * 0.7f, 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Outer border
        drawRoundRect(
            color = if (isActive) colors.panelBorderActive else colors.panelBorder,
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(
                (size.width - strokePx).coerceAtLeast(1f),
                (bodyH - strokePx).coerceAtLeast(1f)
            ),
            cornerRadius = cr,
            style = Stroke(width = strokePx)
        )
    }

    onDrawBehind {
        drawImage(panelBitmap)
    }
}

/**
 * Tiny circular LED indicator with metallic socket rim and warm Braun orange radial glow.
 */
@Composable
fun LedIndicatorDot(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    highContrast: Boolean = true,
    dotSize: Dp = 5.dp
) {
    val colors = LocalVinylColors.current
    val coreColor by animateColorAsState(
        targetValue = if (isActive) colors.accentLed else colors.ledInactive,
        animationSpec = tween(durationMillis = 150),
        label = "ledCoreColor"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isActive) (if (highContrast) 0.65f else 0.38f) else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "ledGlowAlpha"
    )

    Canvas(modifier = modifier.size(dotSize * 2.4f)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val coreRadius = (dotSize.toPx()) / 2f

        if (glowAlpha > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.accentLed.copy(alpha = glowAlpha),
                        colors.accentLed.copy(alpha = glowAlpha * 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius * 2.5f
                ),
                radius = coreRadius * 2.5f,
                center = center
            )
        }

        drawCircle(
            color = colors.ledRim,
            radius = coreRadius * 1.32f,
            center = center
        )
        drawCircle(
            color = colors.ledRimStroke,
            radius = coreRadius * 1.32f,
            center = center,
            style = Stroke(width = 0.8.dp.toPx())
        )

        drawCircle(
            color = coreColor,
            radius = coreRadius,
            center = center
        )

        if (isActive) {
            drawCircle(
                color = colors.ledSpecular,
                radius = coreRadius * 0.35f,
                center = Offset(center.x - coreRadius * 0.25f, center.y - coreRadius * 0.25f)
            )
        }
    }
}

/**
 * Tactile mechanical button with brushed metallic gradient, border, recessed socket,
 * specular bevel highlight, press depression, and haptic tick.
 */
@Composable
fun MechanicalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    showTopLed: Boolean = true,
    highContrastLed: Boolean = true,
    hapticsEnabled: Boolean = true,
    cornerRadius: Dp = 7.dp,
    buttonHeight: Dp = 36.dp,
    testTagName: String = "mechanical_button",
    contentDescriptionText: String = "",
    content: @Composable () -> Unit
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressOffsetY by animateDpAsState(
        targetValue = if (isPressed) 1.2.dp else 0.dp,
        animationSpec = tween(durationMillis = 60),
        label = "btnOffsetY"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 60),
        label = "btnScale"
    )

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
            .testTag(testTagName)
            .semantics {
                role = Role.Button
                if (contentDescriptionText.isNotEmpty()) {
                    contentDescription = contentDescriptionText
                }
            }
            .pointerInput(hapticsEnabled, onClick) {
                detectTapGestures(
                    onPress = { offset ->
                        val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        val released = tryAwaitRelease()
                        if (released) {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Release(press)
                            )
                        } else {
                            interactionSource.emit(
                                androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                            )
                        }
                    },
                    onTap = {
                        onClick()
                    }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (showTopLed) {
            LedIndicatorDot(
                isActive = isActive,
                highContrast = highContrastLed,
                dotSize = 4.dp
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(buttonHeight)
                .offset(y = pressOffsetY)
                .scale(pressScale)
                .cachedMechanicalCapBackground(
                    isPressed = isPressed,
                    isActive = isActive,
                    cornerRadius = cornerRadius,
                    colors = colors
                )
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Draws the realistic brushed metal mechanical keycap using theme tokens.
 */
fun DrawScope.drawMechanicalCap(
    isPressed: Boolean,
    isActive: Boolean,
    cornerRadiusPx: Float,
    colors: VinylColorPalette = DarkVinylColors
) {
    val outerRadius = CornerRadius(cornerRadiusPx + 2.dp.toPx())
    val capRadius = CornerRadius(cornerRadiusPx)
    val inset = 1.5.dp.toPx()

    // Outer recessed cavity bezel
    drawRoundRect(
        color = colors.capOuterBezel,
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = outerRadius
    )

    val capTopLeft = Offset(inset, inset)
    val capSize = Size(
        (size.width - inset * 2).coerceAtLeast(2f),
        (size.height - inset * 2).coerceAtLeast(2f)
    )

    // Subtle bottom drop shadow inside light socket
    if (colors.isLight && !isPressed) {
        drawRoundRect(
            color = colors.panelDropShadow,
            topLeft = Offset(capTopLeft.x, capTopLeft.y + 1.dp.toPx()),
            size = capSize,
            cornerRadius = capRadius
        )
    }

    // Metallic vertical gradient fill
    val topColor = if (isPressed) colors.capPressedTop else colors.capTop
    val bottomColor = if (isPressed) colors.capPressedBottom else colors.capBottom
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(topColor, bottomColor),
            startY = capTopLeft.y,
            endY = capTopLeft.y + capSize.height
        ),
        topLeft = capTopLeft,
        size = capSize,
        cornerRadius = capRadius
    )

    // Subtle horizontal brushed-aluminum texture lines inside keycap
    val lineStep = 2.5.dp.toPx()
    var ly = capTopLeft.y + 3.dp.toPx()
    while (ly < capTopLeft.y + capSize.height - 3.dp.toPx()) {
        drawLine(
            color = colors.brushedLine,
            start = Offset(capTopLeft.x + 3.dp.toPx(), ly),
            end = Offset(capTopLeft.x + capSize.width - 3.dp.toPx(), ly),
            strokeWidth = 1f
        )
        ly += lineStep
    }

    // Top inner specular highlight line (dims when depressed)
    if (!isPressed) {
        drawLine(
            color = if (isActive) {
                colors.capHighlight.copy(alpha = if (colors.isLight) 0.95f else 0.85f)
            } else {
                colors.capHighlight.copy(alpha = if (colors.isLight) 0.82f else 0.55f)
            },
            start = Offset(capTopLeft.x + cornerRadiusPx * 0.7f, capTopLeft.y + 1.dp.toPx()),
            end = Offset(capTopLeft.x + capSize.width - cornerRadiusPx * 0.7f, capTopLeft.y + 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // 1dp border
    drawRoundRect(
        color = if (isActive) colors.capBorderActive else colors.capBorder,
        topLeft = capTopLeft,
        size = capSize,
        cornerRadius = capRadius,
        style = Stroke(width = 1.dp.toPx())
    )
}

/**
 * Self-contained, isolated SeekBarSection composable that owns the 1 Hz `player.currentPosition` loop.
 */
@Composable
fun SeekBarSection(
    trackId: Long,
    isPlaying: Boolean,
    durationMs: Long,
    initialPositionMs: Long,
    seekGeneration: Int,
    onPollPositionMs: () -> Long,
    onSeekFraction: (Float) -> Unit,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val isAtLeastStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED)

    val localPositionState = remember(trackId, seekGeneration) {
        mutableLongStateOf(initialPositionMs)
    }

    LaunchedEffect(isPlaying, isAtLeastStarted, trackId, seekGeneration) {
        if (!isPlaying || !isAtLeastStarted) return@LaunchedEffect
        localPositionState.longValue = onPollPositionMs()
        while (isActive && isPlaying && isAtLeastStarted) {
            delay(1000L)
            localPositionState.longValue = onPollPositionMs()
        }
    }

    LedSegmentedSeekBar(
        positionMsProvider = { localPositionState.longValue },
        durationMs = durationMs,
        onSeekFraction = { fraction ->
            val safeDuration = durationMs.coerceAtLeast(1000L)
            localPositionState.longValue = (safeDuration * fraction.coerceIn(0f, 1f)).toLong()
            onSeekFraction(fraction)
        },
        hapticsEnabled = hapticsEnabled,
        modifier = modifier
    )
}

/**
 * Classic LED Equalizer-Style Segmented Seek Bar with smooth drag/tap scrubbing and haptic ticks.
 */
@Composable
fun LedSegmentedSeekBar(
    positionMsProvider: () -> Long,
    durationMs: Long,
    onSeekFraction: (Float) -> Unit,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier,
    segmentCount: Int = 38
) {
    val colors = LocalVinylColors.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val safeDuration = durationMs.coerceAtLeast(1000L)
    val totalDurationText = remember(safeDuration) { formatDurationMmSs(safeDuration) }
    var lastHapticSegment by remember { mutableIntStateOf(-1) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .testTag("led_seek_bar")
                .semantics {
                    contentDescription = "Track progress seek bar"
                }
                .pointerInput(hapticsEnabled, segmentCount) {
                    detectTapGestures { offset ->
                        val safeWidth = size.width.toFloat().coerceAtLeast(1f)
                        val fraction = (offset.x / safeWidth).coerceIn(0f, 1f)
                        val newSeg = (fraction * (segmentCount - 1)).roundToInt()
                        if (newSeg != lastHapticSegment && hapticsEnabled) {
                            performMechanicalDetentTick(view, haptic)
                            lastHapticSegment = newSeg
                        }
                        onSeekFraction(fraction)
                    }
                }
                .pointerInput(hapticsEnabled, segmentCount) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val safeWidth = size.width.toFloat().coerceAtLeast(1f)
                        val fraction = (change.position.x / safeWidth).coerceIn(0f, 1f)
                        val newSeg = (fraction * (segmentCount - 1)).roundToInt()
                        if (newSeg != lastHapticSegment && hapticsEnabled) {
                            performMechanicalDetentTick(view, haptic)
                            lastHapticSegment = newSeg
                        }
                        onSeekFraction(fraction)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val posMs = positionMsProvider()
                val progress = (posMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                val activeSegmentIndex = (progress * (segmentCount - 1)).roundToInt().coerceIn(0, segmentCount - 1)

                val totalWidth = size.width
                val gapPx = 2.6.dp.toPx()
                val totalGapWidth = gapPx * (segmentCount - 1)
                val segWidth = ((totalWidth - totalGapWidth) / segmentCount).coerceAtLeast(2f)
                val segHeight = size.height
                val corner = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())

                for (i in 0 until segmentCount) {
                    val x = i * (segWidth + gapPx)
                    val isPlayed = i < activeSegmentIndex
                    val isCursor = i == activeSegmentIndex

                    val segmentColor = when {
                        isCursor -> colors.seekCursor
                        isPlayed -> colors.seekPlayed
                        else -> colors.seekUnplayed
                    }

                    // Recessed slot shadow behind each LED block
                    drawRoundRect(
                        color = colors.seekSlotShadow,
                        topLeft = Offset(x - 0.5f, -0.5f),
                        size = Size(segWidth + 1f, segHeight + 1f),
                        cornerRadius = corner
                    )

                    // Vertical LED block
                    drawRoundRect(
                        color = segmentColor,
                        topLeft = Offset(x, 0f),
                        size = Size(segWidth, segHeight),
                        cornerRadius = corner
                    )

                    // Subtle top glow on active segments
                    if (isPlayed || isCursor) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = if (isCursor) 0.35f else 0.2f),
                            topLeft = Offset(x, 0f),
                            size = Size(segWidth, segHeight * 0.25f),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ElapsedTimeReadout(positionMsProvider = positionMsProvider)
            Text(
                text = totalDurationText,
                style = TabularMonospaceStyle.copy(
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.testTag("total_duration_text")
            )
        }
    }
}

@Composable
private fun ElapsedTimeReadout(
    positionMsProvider: () -> Long
) {
    val colors = LocalVinylColors.current
    val elapsedText by remember(positionMsProvider) {
        derivedStateOf { formatDurationMmSs(positionMsProvider()) }
    }
    Text(
        text = elapsedText,
        style = TabularMonospaceStyle.copy(
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        ),
        modifier = Modifier.testTag("elapsed_time_text")
    )
}

fun formatDurationMmSs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

/**
 * Custom Canvas Hardware Icons for the Top Nav & Primary Transport Buttons.
 */
@Composable
fun GearHardwareIcon(modifier: Modifier = Modifier, tint: Color = LocalVinylColors.current.textSecondary) {
    val colors = LocalVinylColors.current
    Canvas(modifier = modifier.size(16.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.42f
        val innerR = size.minDimension * 0.18f
        val toothCount = 8

        for (i in 0 until toothCount) {
            val angleRad = (i * 360f / toothCount) * (Math.PI / 180.0)
            val x1 = cx + (innerR * 1.2f) * cos(angleRad).toFloat()
            val y1 = cy + (innerR * 1.2f) * sin(angleRad).toFloat()
            val x2 = cx + outerR * cos(angleRad).toFloat()
            val y2 = cy + outerR * sin(angleRad).toFloat()
            drawLine(
                color = tint,
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = tint,
            radius = outerR * 0.72f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = colors.capBottom,
            radius = innerR * 0.85f,
            center = Offset(cx, cy)
        )
    }
}

/**
 * Crisp vertical three-dot (`⋮`) hardware icon for the Main Player Track Options menu button.
 */
@Composable
fun VerticalThreeDotsHardwareIcon(
    modifier: Modifier = Modifier,
    tint: Color = LocalVinylColors.current.textPrimary
) {
    val colors = LocalVinylColors.current
    Canvas(modifier = modifier.size(16.dp)) {
        val cx = size.width / 2f
        val dotRadius = 1.65.dp.toPx()
        val yPositions = floatArrayOf(
            size.height * 0.22f,
            size.height * 0.50f,
            size.height * 0.78f
        )
        for (cy in yPositions) {
            drawCircle(
                color = if (colors.isLight) Color.White.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.55f),
                radius = dotRadius * 1.15f,
                center = Offset(cx, cy + 0.6.dp.toPx())
            )
            drawCircle(
                color = tint,
                radius = dotRadius,
                center = Offset(cx, cy)
            )
        }
    }
}

/**
 * Compact playlist icon (horizontal bars + eighth note + glowing orange LED dot).
 */
@Composable
fun PlaylistHardwareIcon(
    modifier: Modifier = Modifier,
    tint: Color = LocalVinylColors.current.textPrimary,
    ledActive: Boolean = true
) {
    val colors = LocalVinylColors.current
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val barStroke = 1.65.dp.toPx()

        drawLine(
            color = tint,
            start = Offset(w * 0.10f, h * 0.28f),
            end = Offset(w * 0.54f, h * 0.28f),
            strokeWidth = barStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.10f, h * 0.52f),
            end = Offset(w * 0.54f, h * 0.52f),
            strokeWidth = barStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.10f, h * 0.76f),
            end = Offset(w * 0.42f, h * 0.76f),
            strokeWidth = barStroke,
            cap = StrokeCap.Round
        )

        val stemX = w * 0.72f
        val stemTop = h * 0.24f
        val stemBottom = h * 0.75f
        drawLine(
            color = tint,
            start = Offset(stemX, stemTop),
            end = Offset(stemX, stemBottom),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(stemX, stemTop),
            end = Offset(w * 0.88f, stemTop + h * 0.13f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = tint,
            radius = 2.2.dp.toPx(),
            center = Offset(stemX - 1.3.dp.toPx(), stemBottom)
        )

        val ledCenter = Offset(w * 0.86f, h * 0.16f)
        val ledR = 1.9.dp.toPx()
        if (ledActive) {
            drawCircle(
                color = colors.accentLed.copy(alpha = 0.40f),
                radius = ledR * 2.1f,
                center = ledCenter
            )
            drawCircle(
                color = colors.accentLed,
                radius = ledR,
                center = ledCenter
            )
        } else {
            drawCircle(
                color = colors.ledInactive,
                radius = ledR,
                center = ledCenter
            )
        }
    }
}

@Composable
fun PrevTransportIcon(
    modifier: Modifier = Modifier,
    tint: Color = LocalVinylColors.current.iconMuted
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val triH = h * 0.52f

        val rightTri = Path().apply {
            moveTo(w * 0.50f, cy)
            lineTo(w * 0.88f, cy - triH / 2f)
            lineTo(w * 0.88f, cy + triH / 2f)
            close()
        }
        val leftTri = Path().apply {
            moveTo(w * 0.12f, cy)
            lineTo(w * 0.50f, cy - triH / 2f)
            lineTo(w * 0.50f, cy + triH / 2f)
            close()
        }
        drawPath(leftTri, color = tint)
        drawPath(rightTri, color = tint)
    }
}

@Composable
fun NextTransportIcon(
    modifier: Modifier = Modifier,
    tint: Color = LocalVinylColors.current.iconMuted
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val triH = h * 0.52f

        val leftTri = Path().apply {
            moveTo(w * 0.50f, cy)
            lineTo(w * 0.12f, cy - triH / 2f)
            lineTo(w * 0.12f, cy + triH / 2f)
            close()
        }
        val rightTri = Path().apply {
            moveTo(w * 0.88f, cy)
            lineTo(w * 0.50f, cy - triH / 2f)
            lineTo(w * 0.50f, cy + triH / 2f)
            close()
        }
        drawPath(leftTri, color = tint)
        drawPath(rightTri, color = tint)
    }
}

@Composable
fun PlayPauseTransportIcon(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val playTint = if (isPlaying) colors.textPrimary else colors.iconMuted
    val pauseTint = if (!isPlaying) {
        if (colors.isLight) colors.textPrimary else Color(0xFF8C8C8C)
    } else {
        colors.iconMuted
    }

    Canvas(modifier = modifier.size(width = 36.dp, height = 22.dp)) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val iconH = h * 0.56f

        val playPath = Path().apply {
            moveTo(w * 0.14f, cy - iconH / 2f)
            lineTo(w * 0.46f, cy)
            lineTo(w * 0.14f, cy + iconH / 2f)
            close()
        }
        drawPath(playPath, color = playTint)

        val barWidth = 3.2.dp.toPx()
        val barTop = cy - iconH / 2f
        drawRoundRect(
            color = pauseTint,
            topLeft = Offset(w * 0.60f, barTop),
            size = Size(barWidth, iconH),
            cornerRadius = CornerRadius(1.dp.toPx())
        )
        drawRoundRect(
            color = pauseTint,
            topLeft = Offset(w * 0.76f, barTop),
            size = Size(barWidth, iconH),
            cornerRadius = CornerRadius(1.dp.toPx())
        )
    }
}

@Composable
fun RepeatTransportIcon(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val tint = if (isActive) colors.textPrimary else colors.iconMuted
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = 2.1.dp.toPx()

        val topPath = Path().apply {
            moveTo(w * 0.22f, h * 0.45f)
            lineTo(w * 0.22f, h * 0.30f)
            lineTo(w * 0.75f, h * 0.30f)
        }
        drawPath(
            path = topPath,
            color = tint,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val topHead = Path().apply {
            moveTo(w * 0.84f, h * 0.30f)
            lineTo(w * 0.67f, h * 0.18f)
            lineTo(w * 0.67f, h * 0.42f)
            close()
        }
        drawPath(topHead, color = tint)

        val bottomPath = Path().apply {
            moveTo(w * 0.78f, h * 0.55f)
            lineTo(w * 0.78f, h * 0.70f)
            lineTo(w * 0.25f, h * 0.70f)
        }
        drawPath(
            path = bottomPath,
            color = tint,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val bottomHead = Path().apply {
            moveTo(w * 0.16f, h * 0.70f)
            lineTo(w * 0.33f, h * 0.58f)
            lineTo(w * 0.33f, h * 0.82f)
            close()
        }
        drawPath(bottomHead, color = tint)
    }
}

@Composable
fun EqSlidersTransportIcon(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalVinylColors.current
    val tint = if (isActive) colors.textPrimary else colors.iconMuted
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val trackTop = h * 0.16f
        val trackBottom = h * 0.84f
        val trackStroke = 1.7.dp.toPx()
        val knobW = 4.6.dp.toPx()
        val knobH = 2.8.dp.toPx()

        val xPositions = floatArrayOf(w * 0.24f, w * 0.50f, w * 0.76f)
        val knobFractions = floatArrayOf(0.35f, 0.66f, 0.42f)

        for (i in 0..2) {
            val x = xPositions[i]
            drawLine(
                color = tint.copy(alpha = 0.7f),
                start = Offset(x, trackTop),
                end = Offset(x, trackBottom),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round
            )
            val knobY = trackTop + (trackBottom - trackTop) * knobFractions[i]
            drawRoundRect(
                color = tint,
                topLeft = Offset(x - knobW / 2f, knobY - knobH / 2f),
                size = Size(knobW, knobH),
                cornerRadius = CornerRadius(0.8.dp.toPx())
            )
        }
    }
}

/**
 * Corner metallic rivet with screw slot. Uses [LocalVinylColors] and caches via `drawWithCache`.
 */
@Composable
fun CornerRivet(modifier: Modifier = Modifier) {
    val colors = LocalVinylColors.current
    Spacer(
        modifier = modifier
            .size(10.dp)
            .drawWithCache {
                val wPx = size.width.roundToInt().coerceAtLeast(2)
                val hPx = size.height.roundToInt().coerceAtLeast(2)
                val rivetBitmap = createCachedImageBitmap(
                    widthPx = wPx,
                    heightPx = hPx,
                    density = Density(density, fontScale)
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension / 2f
                    drawCircle(
                        color = colors.rivetShadow,
                        radius = r,
                        center = center
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.rivetTop, colors.rivetBottom),
                            center = Offset(center.x - r * 0.2f, center.y - r * 0.2f),
                            radius = r * 0.9f
                        ),
                        radius = r * 0.78f,
                        center = center
                    )
                    drawLine(
                        color = colors.rivetSlot,
                        start = Offset(center.x - r * 0.45f, center.y - r * 0.25f),
                        end = Offset(center.x + r * 0.45f, center.y + r * 0.25f),
                        strokeWidth = 1.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                onDrawBehind {
                    drawImage(rivetBitmap)
                }
            }
    )
}
