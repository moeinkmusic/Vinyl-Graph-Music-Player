package com.example.ui.turntables

import android.content.res.Configuration
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AlbumArtCacheManager
import com.example.audio.AudioTrack
import com.example.audio.PlayerUiState
import com.example.audio.rememberLazyAlbumArt
import com.example.ui.components.GearHardwareIcon

/**
 * MINIMAL MATTE (Portrait turntable ref: Screenshot_20261229_185330):
 * Flat matte dark charcoal surface with NO top back arrow clutter, large black vinyl disc
 * with circular white-ringed centered album art, minimalist straight silver/matte-black tonearm,
 * bold title + muted artist subtitle, and a single row of 4 recessed pill/oval buttons:
 * SETTINGS (left) followed by PREV, PLAY/PAUSE, NEXT (right).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MinimalMatteDeck(
    uiState: PlayerUiState,
    currentTrack: AudioTrack?,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenEq: () -> Unit,
    onOpenTrackOptions: () -> Unit,
    onPollPositionMs: () -> Long,
    modifier: Modifier = Modifier
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val haptic = LocalHapticFeedback.current
    val spinAngleProvider = rememberVinylSpinAngleProvider(
        isPlaying = uiState.isPlaying,
        speedRpm = uiState.effectsSpeedRpm,
        powerSavingEnabled = uiState.powerSavingEnabled
    )
    val livePosMsState = rememberLiveTrackPositionMs(
        trackId = currentTrack?.id ?: 0L,
        isPlaying = uiState.isPlaying,
        initialPositionMs = uiState.currentPositionMs,
        seekGeneration = uiState.seekGeneration,
        onPollPositionMs = onPollPositionMs
    )
    val albumArt by rememberLazyAlbumArt(
        song = currentTrack,
        maxDimensionPx = AlbumArtCacheManager.MAIN_PLAYER_MAX_PX,
        enabled = uiState.showAlbumArtOnVinyl
    )
    val armAngleState = animateFloatAsState(
        targetValue = if (uiState.isPlaying) 14f else 0f,
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "minimalArmAngle"
    )
    val armAngleProvider = remember { { armAngleState.value } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .cachedMatteCharcoalDeck()
            .testTag("theme_deck_minimal_matte")
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                MinimalVinylAndArm(
                    albumArt = albumArt,
                    showArt = uiState.showAlbumArtOnVinyl,
                    spinAngleProvider = spinAngleProvider,
                    armAngleProvider = armAngleProvider,
                    onDoubleTapVinyl = onOpenEq,
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                )
                MinimalBottomMetadataAndControls(
                    title = currentTrack?.title ?: "NO TRACK",
                    artist = currentTrack?.artist ?: "SELECT MUSIC",
                    isPlaying = uiState.isPlaying,
                    durationMs = uiState.durationMs,
                    livePosMsState = livePosMsState,
                    onSeekFraction = onSeekFraction,
                    onTitleClick = onOpenLibrary,
                    onTitleLongClick = onOpenTrackOptions,
                    onOpenSettings = onOpenSettings,
                    onSkipPrevious = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipPrevious()
                    },
                    onTogglePlayPause = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    },
                    onSkipNext = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                    },
                    modifier = Modifier.weight(0.48f)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Upper massive matte vinyl disc + straight silver/black tonearm (NO top header bar)
                MinimalVinylAndArm(
                    albumArt = albumArt,
                    showArt = uiState.showAlbumArtOnVinyl,
                    spinAngleProvider = spinAngleProvider,
                    armAngleProvider = armAngleProvider,
                    onDoubleTapVinyl = onOpenEq,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 18.dp)
                )

                // Bottom ultra-clean metadata & 4 recessed oval pills
                MinimalBottomMetadataAndControls(
                    title = currentTrack?.title ?: "NO TRACK",
                    artist = currentTrack?.artist ?: "SELECT MUSIC",
                    isPlaying = uiState.isPlaying,
                    durationMs = uiState.durationMs,
                    livePosMsState = livePosMsState,
                    onSeekFraction = onSeekFraction,
                    onTitleClick = onOpenLibrary,
                    onTitleLongClick = onOpenTrackOptions,
                    onOpenSettings = onOpenSettings,
                    onSkipPrevious = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipPrevious()
                    },
                    onTogglePlayPause = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    },
                    onSkipNext = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                )
            }
        }
    }
}

@Composable
private fun MinimalVinylAndArm(
    albumArt: androidx.compose.ui.graphics.ImageBitmap?,
    showArt: Boolean,
    spinAngleProvider: () -> Float,
    armAngleProvider: () -> Float,
    onDoubleTapVinyl: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val discSize = minOf(maxWidth * 0.96f, maxHeight * 0.92f).coerceAtLeast(180.dp)

        // Shift disc slightly left so straight tonearm glides neatly on right side
        val discOffsetX = (-discSize * 0.14f)
        Box(
            modifier = Modifier
                .size(discSize)
                .align(Alignment.CenterStart)
                .offset(x = discOffsetX)
                .graphicsLayer { rotationZ = spinAngleProvider() }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { onDoubleTapVinyl() })
                },
            contentAlignment = Alignment.Center
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .cachedDeckVinylDisc(
                        showYellowLabel = false,
                        showWoodStabilizerPuck = false,
                        strobeRim = false,
                        rimColor = Color(0xFF141414),
                        grooveCount = 30
                    )
            )
            val labelSize = discSize * 0.44f
            Box(
                modifier = Modifier
                    .size(labelSize)
                    .clip(CircleShape)
                    .background(Color(0xFF171717))
                    .border(width = 2.2.dp, color = Color(0xFFEDEDED), shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (showArt && albumArt != null) {
                    Image(
                        bitmap = albumArt,
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(labelSize * 0.12f)
                            .clip(CircleShape)
                            .background(Color(0xFF282828))
                    )
                }
            }
        }
        // Stationary anisotropic glossy vinyl sheen overlay fixed above spinning grooves
        Spacer(
            modifier = Modifier
                .size(discSize)
                .align(Alignment.CenterStart)
                .offset(x = discOffsetX)
                .cachedVinylSpecularSheenOverlay(strobeRim = false, labelRadiusFraction = 0.46f)
        )

        // Minimalist recessed rounded-pill gimbal base + straight silver/matte-black tonearm
        val armScale = (discSize.value / 340f).coerceIn(0.55f, 1.15f)
        val pivotFracX = 0.87f
        val pivotFracY = 0.18f
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * pivotFracX, size.height * pivotFracY)
            val baseW = (62f * armScale).dp.toPx()
            val baseH = (118f * armScale).dp.toPx()
            drawRoundRect(
                color = Color(0xFF232323),
                topLeft = Offset(pivot.x - baseW / 2f, pivot.y - baseH * 0.34f),
                size = Size(baseW, baseH),
                cornerRadius = CornerRadius(baseW / 2f),
                style = Stroke(width = 1.6.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF1D1D1D),
                topLeft = Offset(pivot.x - baseW / 2f, pivot.y - baseH * 0.34f),
                size = Size(baseW, baseH),
                cornerRadius = CornerRadius(baseW / 2f)
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(pivotFracX, pivotFracY)
                    rotationZ = armAngleProvider()
                }
        ) {
            val pivot = Offset(size.width * pivotFracX, size.height * pivotFracY)
            val armEnd = Offset(pivot.x, size.height * 0.62f)
            // Matte black gimbal head block
            val blockW = (28f * armScale).dp.toPx()
            val blockH = (18f * armScale).dp.toPx()
            drawRoundRect(
                color = Color(0xFF141414),
                topLeft = Offset(pivot.x - blockW * 0.62f, pivot.y - blockH / 2f),
                size = Size(blockW, blockH),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
            // Straight brushed silver tube
            drawLine(
                color = Color(0xFF555555),
                start = pivot,
                end = armEnd,
                strokeWidth = (8.5f * armScale).dp.toPx(),
                cap = StrokeCap.Butt
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF7B7B7B), Color(0xFFEBEBEB), Color(0xFF8A8A8A)),
                    startX = pivot.x - (4.2f * armScale).dp.toPx(),
                    endX = pivot.x + (4.2f * armScale).dp.toPx()
                ),
                start = pivot,
                end = armEnd,
                strokeWidth = (7.2f * armScale).dp.toPx(),
                cap = StrokeCap.Butt
            )
            // Matte-black angled headshell
            val hsW = (14f * armScale).dp.toPx()
            val hsH = (32f * armScale).dp.toPx()
            val hsPath = Path().apply {
                moveTo(armEnd.x - hsW * 0.45f, armEnd.y)
                lineTo(armEnd.x + hsW * 0.45f, armEnd.y)
                lineTo(armEnd.x - hsW * 0.15f, armEnd.y + hsH)
                lineTo(armEnd.x - hsW * 1.15f, armEnd.y + hsH * 0.85f)
                close()
            }
            drawPath(hsPath, Color(0xFF151515))
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MinimalBottomMetadataAndControls(
    title: String,
    artist: String,
    isPlaying: Boolean,
    durationMs: Long,
    livePosMsState: State<Long>,
    onSeekFraction: (Float) -> Unit,
    onTitleClick: () -> Unit,
    onTitleLongClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Bold Title + Muted Artist (tap opens Library, long-press opens Track Options)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onTitleClick,
                    onLongClick = onTitleLongClick
                ),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                color = Color(0xFFF3F3F3),
                fontFamily = FontFamily.SansSerif,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artist,
                color = Color(0xFF8C8C8C),
                fontFamily = FontFamily.SansSerif,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Isolated hairline scrub line so 450ms position ticks never recompose the vinyl platter
        MinimalScrubBar(
            durationMs = durationMs,
            livePosMsState = livePosMsState,
            onSeekFraction = onSeekFraction
        )

        // Single row of 4 minimalist recessed oval/pill buttons: SETTINGS (left), PREV/PLAY/NEXT (right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            MinimalOvalPillButton(
                label = "SETTINGS",
                pillWidth = 64.dp,
                onClick = onOpenSettings,
                testTag = "nav_btn_settings",
                insideContent = {
                    GearHardwareIcon(modifier = Modifier.size(16.dp), tint = Color(0xFFEAEAEA))
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MinimalOvalPillButton(
                    label = "",
                    belowIcon = MinimalGlyph.PREV,
                    pillWidth = 58.dp,
                    onClick = onSkipPrevious,
                    testTag = "transport_btn_prev"
                )
                MinimalOvalPillButton(
                    label = if (isPlaying) "PAUSE" else "PLAY",
                    pillWidth = 58.dp,
                    onClick = onTogglePlayPause,
                    testTag = "transport_btn_play_pause",
                    insideContent = {
                        MinimalPlayPauseGlyph(isPlaying = isPlaying)
                    }
                )
                MinimalOvalPillButton(
                    label = "",
                    belowIcon = MinimalGlyph.NEXT,
                    pillWidth = 58.dp,
                    onClick = onSkipNext,
                    testTag = "transport_btn_next"
                )
            }
        }
    }
}

@Composable
private fun MinimalScrubBar(
    durationMs: Long,
    livePosMsState: State<Long>,
    onSeekFraction: (Float) -> Unit
) {
    val livePosMs by livePosMsState
    val progress = (livePosMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeekFraction((offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeekFraction((change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f))
                }
            }
    ) {
        val y = size.height / 2f
        drawLine(Color(0xFF3E3E3E), Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color(0xFFCFCFCF), Offset(0f, y), Offset(size.width * progress, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}

private enum class MinimalGlyph { PREV, NEXT }

@Composable
private fun MinimalOvalPillButton(
    label: String,
    pillWidth: Dp,
    onClick: () -> Unit,
    testTag: String,
    belowIcon: MinimalGlyph? = null,
    insideContent: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(50)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(pillWidth)
                .height(30.dp)
                .shadow(4.dp, shape)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF171717), Color(0xFF282828))))
                .border(1.2.dp, Color(0xFF0A0A0A), shape),
            contentAlignment = Alignment.Center
        ) {
            insideContent?.invoke()
        }

        if (belowIcon != null) {
            Canvas(modifier = Modifier.size(16.dp)) {
                val c = Color(0xFFE6E6E6)
                if (belowIcon == MinimalGlyph.PREV) {
                    drawRect(c, Offset(size.width * 0.14f, size.height * 0.18f), Size(2.dp.toPx(), size.height * 0.64f))
                    val p = Path().apply {
                        moveTo(size.width * 0.30f, size.height * 0.50f)
                        lineTo(size.width * 0.86f, size.height * 0.18f)
                        lineTo(size.width * 0.86f, size.height * 0.82f)
                        close()
                    }
                    drawPath(p, c)
                } else {
                    val p = Path().apply {
                        moveTo(size.width * 0.70f, size.height * 0.50f)
                        lineTo(size.width * 0.14f, size.height * 0.18f)
                        lineTo(size.width * 0.14f, size.height * 0.82f)
                        close()
                    }
                    drawPath(p, c)
                    drawRect(c, Offset(size.width * 0.74f, size.height * 0.18f), Size(2.dp.toPx(), size.height * 0.64f))
                }
            }
        } else if (label.isNotEmpty()) {
            Text(
                text = label,
                color = Color(0xFFE6E6E6),
                fontFamily = FontFamily.SansSerif,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.7.sp
            )
        }
    }
}

@Composable
private fun MinimalPlayPauseGlyph(isPlaying: Boolean) {
    Canvas(modifier = Modifier.size(13.dp)) {
        val c = Color(0xFFF0F0F0)
        if (isPlaying) {
            val barW = size.width * 0.28f
            drawRect(c, Offset(size.width * 0.16f, size.height * 0.10f), Size(barW, size.height * 0.80f))
            drawRect(c, Offset(size.width * 0.56f, size.height * 0.10f), Size(barW, size.height * 0.80f))
        } else {
            val p = Path().apply {
                moveTo(size.width * 0.20f, size.height * 0.08f)
                lineTo(size.width * 0.90f, size.height * 0.50f)
                lineTo(size.width * 0.20f, size.height * 0.92f)
                close()
            }
            drawPath(p, c)
        }
    }
}
