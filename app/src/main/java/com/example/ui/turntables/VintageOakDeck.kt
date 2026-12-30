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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.example.audio.RepeatOption
import com.example.audio.rememberLazyAlbumArt
import com.example.ui.components.GearHardwareIcon
import com.example.ui.components.formatDurationMmSs
import com.example.ui.theme.LedActiveOrange
import com.example.ui.theme.TabularMonospaceStyle

private val OakTextPrimary = Color(0xFF1E160F)
private val OakTextMuted = Color(0xFF564433)
private val OakRingLight = Color(0xFFE7C799)
private val OakRingDark = Color(0xFFB48C59)

/**
 * VINTAGE OAK (Portrait turntable ref: Screenshot_20261229_185256):
 * Warm vertical light-oak wood-grain deck with clean empty wood area at top, strobe-dotted platter,
 * chrome S-shaped tonearm, square album art peeking vinyl, artist/title/album, single Repeat icon,
 * bronze/dark seek bar with timestamps, and circular wood-ringed transport buttons
 * (SETTINGS, PREV, PLAY/PAUSE, NEXT, LIBRARY).
 */
@Composable
fun VintageOakDeck(
    uiState: PlayerUiState,
    currentTrack: AudioTrack?,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSelectSpeedRpm: (Int) -> Unit,
    onOpenRepeat: () -> Unit,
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
        targetValue = if (uiState.isPlaying) 12f else -9f,
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "oakArmAngle"
    )
    val armAngleProvider = remember { { armAngleState.value } }
    val cycleRpm = {
        val next = when (uiState.effectsSpeedRpm) {
            33 -> 45
            45 -> 78
            else -> 33
        }
        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSelectSpeedRpm(next)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .cachedWoodGrainDeck(
                isVertical = true,
                baseLight = Color(0xFFDFC195),
                baseMid = Color(0xFFCFA977),
                baseDark = Color(0xFFBF9763),
                grainColor = Color(0xFF835B2D)
            )
            .testTag("theme_deck_vintage_oak")
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                VintageOakPlatterAndArm(
                    albumArt = albumArt,
                    showArt = uiState.showAlbumArtOnVinyl,
                    isPlaying = uiState.isPlaying,
                    spinAngleProvider = spinAngleProvider,
                    armAngleProvider = armAngleProvider,
                    onCycleRpm = cycleRpm,
                    onDoubleTapVinyl = onOpenEq,
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                )
                VintageOakLowerDeck(
                    uiState = uiState,
                    currentTrack = currentTrack,
                    albumArt = albumArt,
                    livePosMsState = livePosMsState,
                    onSeekFraction = onSeekFraction,
                    onOpenRepeat = onOpenRepeat,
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
                    onOpenLibrary = onOpenLibrary,
                    onOpenTrackOptions = onOpenTrackOptions,
                    modifier = Modifier.weight(0.52f)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Clean empty wood area at the top (NO top utility bar)
                Spacer(modifier = Modifier.height(42.dp))

                // Strobe-rimmed vinyl platter + chrome S-shaped tonearm + red strobe lamp + speed dial
                VintageOakPlatterAndArm(
                    albumArt = albumArt,
                    showArt = uiState.showAlbumArtOnVinyl,
                    isPlaying = uiState.isPlaying,
                    spinAngleProvider = spinAngleProvider,
                    armAngleProvider = armAngleProvider,
                    onCycleRpm = cycleRpm,
                    onDoubleTapVinyl = onOpenEq,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )

                // Lower wood console: album art + metadata + Repeat + bronze seek bar + 5 circular buttons
                VintageOakLowerDeck(
                    uiState = uiState,
                    currentTrack = currentTrack,
                    albumArt = albumArt,
                    livePosMsState = livePosMsState,
                    onSeekFraction = onSeekFraction,
                    onOpenRepeat = onOpenRepeat,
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
                    onOpenLibrary = onOpenLibrary,
                    onOpenTrackOptions = onOpenTrackOptions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun VintageOakPlatterAndArm(
    albumArt: androidx.compose.ui.graphics.ImageBitmap?,
    showArt: Boolean,
    isPlaying: Boolean,
    spinAngleProvider: () -> Float,
    armAngleProvider: () -> Float,
    onCycleRpm: () -> Unit,
    onDoubleTapVinyl: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val platterSize = minOf(maxWidth * 0.80f, maxHeight * 0.86f).coerceAtLeast(160.dp)

        // Mounting screw holes + glowing red/amber strobe prism lamp + chrome pins
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h1 = Offset(size.width * 0.11f, size.height * 0.14f)
            val h2 = Offset(size.width * 0.72f, size.height * 0.14f)
            listOf(h1, h2).forEach {
                drawCircle(Color(0xFF1D1813), 8.dp.toPx(), it)
                drawCircle(Color(0xFF0A0806), 5.dp.toPx(), it)
            }
            // Lower-left glowing strobe prism lamp
            val lampCenter = Offset(size.width * 0.08f, size.height * 0.68f)
            rotate(degrees = -26f, pivot = lampCenter) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        if (isPlaying) {
                            listOf(Color(0xFFE86A54), Color(0xFFD6B0A6))
                        } else {
                            listOf(Color(0xFF7D554E), Color(0xFF5A403A))
                        }
                    ),
                    topLeft = Offset(lampCenter.x - 10.dp.toPx(), lampCenter.y - 16.dp.toPx()),
                    size = Size(20.dp.toPx(), 32.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
            // Two small chrome indicator pins below-left
            listOf(0.055f, 0.125f).forEach { fx ->
                val p = Offset(size.width * fx, size.height * 0.87f)
                drawCircle(Color(0x66000000), 6.dp.toPx(), Offset(p.x + 1f, p.y + 1.5f))
                drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF8C8C8C)), p, 6.dp.toPx()), 5.5.dp.toPx(), p)
            }
        }

        // Spinning Strobe Platter & Vinyl Disc
        Box(
            modifier = Modifier
                .size(platterSize)
                .align(Alignment.CenterStart)
                .offset(x = 8.dp)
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
                        strobeRim = true
                    )
            )
            Box(
                modifier = Modifier
                    .size(platterSize * 0.34f)
                    .clip(CircleShape)
                    .background(Color(0xFF3E2C5E))
                    .border(1.dp, Color(0xAA000000), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (showArt && albumArt != null) {
                    Image(
                        bitmap = albumArt,
                        contentDescription = "Vinyl center art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        // Stationary anisotropic glossy vinyl sheen overlay fixed above spinning grooves
        Spacer(
            modifier = Modifier
                .size(platterSize)
                .align(Alignment.CenterStart)
                .offset(x = 8.dp)
                .cachedVinylSpecularSheenOverlay(strobeRim = true, labelRadiusFraction = 0.37f)
        )

        // Chrome S-Shaped Tonearm Assembly upper-right
        val armScale = (platterSize.value / 285f).coerceIn(0.60f, 1.15f)
        val pivotFracX = 0.86f
        val pivotFracY = 0.28f
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * pivotFracX, size.height * pivotFracY)
            val baseR = (32f * armScale).dp.toPx()
            drawCircle(Color(0x55000000), baseR + 2f, Offset(pivot.x + 2f, pivot.y + 3f))
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFEDEDED), Color(0xFFB4B4B4), Color(0xFF707070)), pivot, baseR),
                baseR,
                pivot
            )
            drawCircle(Color(0xFF282828), baseR * 0.62f, pivot, style = Stroke(1.6.dp.toPx()))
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
            val armEnd = Offset(pivot.x - (112f * armScale).dp.toPx(), size.height * 0.72f)
            val sPath = Path().apply {
                moveTo(pivot.x + (18f * armScale).dp.toPx(), pivot.y - (26f * armScale).dp.toPx())
                lineTo(pivot.x, pivot.y)
                cubicTo(
                    pivot.x - (8f * armScale).dp.toPx(), size.height * 0.45f,
                    pivot.x - (44f * armScale).dp.toPx(), size.height * 0.64f,
                    armEnd.x, armEnd.y
                )
            }
            // Counterweight stub
            drawLine(
                color = Color(0xFF8C8C8C),
                start = pivot,
                end = Offset(pivot.x + (26f * armScale).dp.toPx(), pivot.y - (32f * armScale).dp.toPx()),
                strokeWidth = (15f * armScale).dp.toPx(),
                cap = StrokeCap.Butt
            )
            drawPath(sPath, Color(0x55000000), style = Stroke(width = (7f * armScale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(sPath, Color(0xFF8A8A8A), style = Stroke(width = (5.5f * armScale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(sPath, Color(0xFFF2F2F2), style = Stroke(width = (2.4f * armScale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(
                Brush.radialGradient(listOf(Color.White, Color(0xFF9A9A9A)), pivot, (10f * armScale).dp.toPx()),
                (9f * armScale).dp.toPx(),
                pivot
            )
            // Silver headshell cartridge
            rotate(degrees = 58f, pivot = armEnd) {
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFFE6E6E6), Color(0xFF9E9E9E))),
                    topLeft = Offset(armEnd.x - (6f * armScale).dp.toPx(), armEnd.y - 2.dp.toPx()),
                    size = Size((12f * armScale).dp.toPx(), (26f * armScale).dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
            }
        }

        // Silver Speed/Pitch Knob on lower-right edge (tap cycles 33/45/78 RPM)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 14.dp)
                .size(44.dp)
                .shadow(5.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFF4F4F4), Color(0xFFBCBCBC), Color(0xFF7B7B7B))))
                .border(1.5.dp, Color(0xFF2B241D), CircleShape)
                .clickable(onClick = onCycleRpm)
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun VintageOakLowerDeck(
    uiState: PlayerUiState,
    currentTrack: AudioTrack?,
    albumArt: androidx.compose.ui.graphics.ImageBitmap?,
    livePosMsState: State<Long>,
    onSeekFraction: (Float) -> Unit,
    onOpenRepeat: () -> Unit,
    onOpenSettings: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenTrackOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRepeatActive = uiState.repeatOption != RepeatOption.DONT_REPEAT

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Album Art (with peeking mini vinyl) + Artist / Title / Album + single Repeat icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(126.dp)
                    .height(112.dp)
                    .combinedClickable(
                        onClick = onOpenLibrary,
                        onLongClick = onOpenTrackOptions
                    )
            ) {
                // Peeking black vinyl arc behind album sleeve
                Canvas(
                    modifier = Modifier
                        .size(92.dp)
                        .align(Alignment.CenterEnd)
                ) {
                    drawCircle(Color(0xFF0A0A0A))
                }
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .align(Alignment.CenterStart)
                        .shadow(6.dp)
                        .background(Color(0xFF281D38))
                ) {
                    if (albumArt != null) {
                        Image(
                            bitmap = albumArt,
                            contentDescription = currentTrack?.album ?: "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .combinedClickable(
                        onClick = onOpenLibrary,
                        onLongClick = onOpenTrackOptions
                    ),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = currentTrack?.artist ?: "ARTIST",
                    color = OakTextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentTrack?.title ?: "TITLE",
                    color = OakTextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentTrack?.album ?: "ALBUM",
                    color = OakTextMuted,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Single circular wood-tinted Repeat icon button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(OakRingLight, OakRingDark)))
                    .border(
                        width = if (isRepeatActive) 1.5.dp else 0.8.dp,
                        color = if (isRepeatActive) LedActiveOrange else Color(0xFF8C683E),
                        shape = CircleShape
                    )
                    .testTag("transport_btn_repeat")
                    .clickable(onClick = onOpenRepeat),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val col = if (isRepeatActive) Color(0xFFC4460A) else OakTextPrimary
                    val pad = 3.dp.toPx()
                    val r = (size.minDimension - pad * 2) / 2f
                    drawArc(
                        color = col,
                        startAngle = 35f,
                        sweepAngle = 290f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val tip = Path().apply {
                        moveTo(size.width * 0.80f, size.height * 0.42f)
                        lineTo(size.width * 0.96f, size.height * 0.24f)
                        lineTo(size.width * 0.68f, size.height * 0.24f)
                        close()
                    }
                    drawPath(tip, col)
                }
            }
        }

        // Horizontal Bronze/Dark Seek Bar + Tabular Timestamps (isolated read of livePosMsState)
        VintageOakSeekSection(
            durationMs = uiState.durationMs,
            livePosMsState = livePosMsState,
            onSeekFraction = onSeekFraction
        )

        // Bottom Row: 5 circular wood-ringed buttons (SETTINGS, PREV, PLAY/PAUSE, NEXT, LIBRARY/PLAYLIST)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OakCircularButton(size = 54.dp, onClick = onOpenSettings, testTag = "nav_btn_settings") {
                GearHardwareIcon(modifier = Modifier.size(24.dp), tint = OakTextPrimary)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OakCircularButton(size = 56.dp, onClick = onSkipPrevious, testTag = "transport_btn_prev") {
                    OakSkipIcon(isNext = false)
                }
                OakCircularButton(size = 74.dp, onClick = onTogglePlayPause, testTag = "transport_btn_play_pause") {
                    OakPlayPauseIcon(isPlaying = uiState.isPlaying)
                }
                OakCircularButton(size = 56.dp, onClick = onSkipNext, testTag = "transport_btn_next") {
                    OakSkipIcon(isNext = true)
                }
            }

            OakCircularButton(size = 54.dp, onClick = onOpenLibrary, testTag = "btn_open_library_oak") {
                Canvas(modifier = Modifier.size(22.dp)) {
                    listOf(0.22f, 0.50f, 0.78f).forEach { fy ->
                        drawLine(
                            color = OakTextPrimary,
                            start = Offset(size.width * 0.10f, size.height * fy),
                            end = Offset(size.width * 0.90f, size.height * fy),
                            strokeWidth = 3.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VintageOakSeekSection(
    durationMs: Long,
    livePosMsState: State<Long>,
    onSeekFraction: (Float) -> Unit
) {
    val livePosMs by livePosMsState
    val duration = durationMs.coerceAtLeast(1L)
    val progress = (livePosMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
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
            val trackH = 8.dp.toPx()
            // Unplayed warm bronze recessed track
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF7D5C38), Color(0xFFD5B387))),
                topLeft = Offset(0f, y - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = CornerRadius(trackH / 2f)
            )
            // Played dark espresso track
            val playedW = (size.width * progress).coerceIn(0f, size.width)
            drawRoundRect(
                color = Color(0xFF231A12),
                topLeft = Offset(0f, y - trackH / 2f),
                size = Size(playedW, trackH),
                cornerRadius = CornerRadius(trackH / 2f)
            )
            // Spherical dark knob
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF473729), Color(0xFF1A130D)),
                    center = Offset(playedW - 1.5f, y - 1.5f),
                    radius = 10.dp.toPx()
                ),
                radius = 7.dp.toPx(),
                center = Offset(playedW.coerceIn(7.dp.toPx(), size.width - 7.dp.toPx()), y)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDurationMmSs(livePosMs),
                style = TabularMonospaceStyle.copy(
                    color = OakTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = formatDurationMmSs(durationMs),
                style = TabularMonospaceStyle.copy(
                    color = OakTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun OakCircularButton(
    size: Dp,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Color(0xFF1A130D))
            .padding(3.5.dp)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(OakRingLight, Color(0xFFD2AE7D), OakRingDark)))
            .border(1.dp, Color(0xFF3A2918), CircleShape)
            .testTag(testTag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun OakSkipIcon(isNext: Boolean) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val c = OakTextPrimary
        if (isNext) {
            val p1 = Path().apply {
                moveTo(size.width * 0.12f, size.height * 0.22f)
                lineTo(size.width * 0.52f, size.height * 0.50f)
                lineTo(size.width * 0.12f, size.height * 0.78f)
                close()
            }
            val p2 = Path().apply {
                moveTo(size.width * 0.50f, size.height * 0.22f)
                lineTo(size.width * 0.90f, size.height * 0.50f)
                lineTo(size.width * 0.50f, size.height * 0.78f)
                close()
            }
            drawPath(p1, c)
            drawPath(p2, c)
        } else {
            val p1 = Path().apply {
                moveTo(size.width * 0.88f, size.height * 0.22f)
                lineTo(size.width * 0.48f, size.height * 0.50f)
                lineTo(size.width * 0.88f, size.height * 0.78f)
                close()
            }
            val p2 = Path().apply {
                moveTo(size.width * 0.50f, size.height * 0.22f)
                lineTo(size.width * 0.10f, size.height * 0.50f)
                lineTo(size.width * 0.50f, size.height * 0.78f)
                close()
            }
            drawPath(p1, c)
            drawPath(p2, c)
        }
    }
}

@Composable
private fun OakPlayPauseIcon(isPlaying: Boolean) {
    Canvas(modifier = Modifier.size(26.dp)) {
        val c = OakTextPrimary
        if (isPlaying) {
            val w = size.width * 0.26f
            drawRoundRect(
                color = c,
                topLeft = Offset(size.width * 0.18f, size.height * 0.14f),
                size = Size(w, size.height * 0.72f),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = Stroke(width = 2.dp.toPx())
            )
            drawRoundRect(
                color = c,
                topLeft = Offset(size.width * 0.56f, size.height * 0.14f),
                size = Size(w, size.height * 0.72f),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = Stroke(width = 2.dp.toPx())
            )
        } else {
            val p = Path().apply {
                moveTo(size.width * 0.26f, size.height * 0.14f)
                lineTo(size.width * 0.84f, size.height * 0.50f)
                lineTo(size.width * 0.26f, size.height * 0.86f)
                close()
            }
            drawPath(p, c)
        }
    }
}
