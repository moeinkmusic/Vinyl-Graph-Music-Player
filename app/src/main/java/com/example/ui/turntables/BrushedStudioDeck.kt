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
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AlbumArtCacheManager
import com.example.audio.AudioTrack
import com.example.audio.PlayerUiState
import com.example.audio.rememberLazyAlbumArt
import com.example.ui.components.formatDurationMmSs
import com.example.ui.theme.LedActiveOrange
import com.example.ui.theme.TabularMonospaceStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val StudioCyan = Color(0xFF4DD2FF)
private val StudioCyanDim = Color(0xFF2896BF)

/**
 * BRUSHED STUDIO (Landscape turntable ref: 1000062273.jpg):
 * Dark brushed gunmetal aluminum deck, chrome gimbal tonearm, yellow vinyl label,
 * recessed cyan/blue OLED display, A/B square buttons, 33⅓/45/78 RPM speed buttons,
 * large START · STOP button with orange LED, and compact SETTINGS button.
 */
@Composable
fun BrushedStudioDeck(
    uiState: PlayerUiState,
    currentTrack: AudioTrack?,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSelectSpeedRpm: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenEq: () -> Unit,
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
        targetValue = if (isLandscape) {
            if (uiState.isPlaying) DECK_TONEARM_PLAY_ANGLE_DEG else DECK_TONEARM_REST_ANGLE_DEG
        } else {
            if (uiState.isPlaying) PORTRAIT_TONEARM_PLAY_ANGLE_DEG else PORTRAIT_TONEARM_REST_ANGLE_DEG
        },
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "studioArmAngle"
    )
    val armAngleProvider = remember { { armAngleState.value } }

    val outerShape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(if (isLandscape) 4.dp else 2.dp)
            .shadow(16.dp, outerShape)
            .clip(outerShape)
            .border(1.8.dp, Color(0xFF47484F), outerShape)
            .cachedBrushedGunmetalDeck()
            .testTag("theme_deck_brushed_studio")
    ) {
        DeckCornerScrew(isBrass = false, modifier = Modifier.align(Alignment.TopStart).padding(9.dp))
        DeckCornerScrew(isBrass = false, modifier = Modifier.align(Alignment.TopEnd).padding(9.dp))
        DeckCornerScrew(isBrass = false, modifier = Modifier.align(Alignment.BottomStart).padding(9.dp))
        DeckCornerScrew(isBrass = false, modifier = Modifier.align(Alignment.BottomEnd).padding(9.dp))

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioPlatterAndArm(
                    albumArt = albumArt,
                    showAlbumArtOnVinyl = uiState.showAlbumArtOnVinyl,
                    spinAngleProvider = spinAngleProvider,
                    armAngleProvider = armAngleProvider,
                    onLabelTap = onOpenLibrary,
                    onLabelDoubleTap = onOpenEq,
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxHeight()
                )

                StudioControlPanel(
                    uiState = uiState,
                    currentTrack = currentTrack,
                    livePosMsState = livePosMsState,
                    onTogglePlayPause = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    },
                    onSkipPrevious = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipPrevious()
                    },
                    onSkipNext = {
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                    },
                    onSeekFraction = onSeekFraction,
                    onSelectSpeedRpm = { rpm ->
                        if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectSpeedRpm(rpm)
                    },
                    onOpenSettings = onOpenSettings,
                    onOpenLibrary = onOpenLibrary,
                    onOpenEq = onOpenEq,
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight()
                )
            }
        } else {
            // Vertical FV-33 SMOKE Portrait Deck (matching Portrait reference screenshot)
            StudioPortraitDeck(
                uiState = uiState,
                currentTrack = currentTrack,
                albumArt = albumArt,
                livePosMsState = livePosMsState,
                spinAngleProvider = spinAngleProvider,
                armAngleProvider = armAngleProvider,
                onTogglePlayPause = {
                    if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
                onSkipPrevious = {
                    if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSkipPrevious()
                },
                onSkipNext = {
                    if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSkipNext()
                },
                onSeekFraction = onSeekFraction,
                onSelectSpeedRpm = { rpm ->
                    if (uiState.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectSpeedRpm(rpm)
                },
                onOpenSettings = onOpenSettings,
                onOpenLibrary = onOpenLibrary,
                onOpenEq = onOpenEq,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isLandscape) {
            Text(
                text = "STUDIO DECK",
                style = TabularMonospaceStyle.copy(
                    color = Color(0xFFA0A3AA).copy(alpha = 0.72f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.6.sp
                ),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 10.dp)
                    .clickable(onClick = onOpenLibrary)
            )
        }
    }
}

@Composable
private fun StudioPortraitDeck(
    uiState: PlayerUiState,
    currentTrack: AudioTrack?,
    albumArt: ImageBitmap?,
    livePosMsState: State<Long>,
    spinAngleProvider: () -> Float,
    armAngleProvider: () -> Float,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSelectSpeedRpm: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenEq: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val showArtBitmap = uiState.showAlbumArtOnVinyl && albumArt != null
    val trackIdx = remember(currentTrack, uiState.activeQueue) {
        val idx = uiState.activeQueue.indexOfFirst { it.id == currentTrack?.id }
        if (idx >= 0) "A${idx + 1}" else "A1"
    }
    val rpmText = when (uiState.effectsSpeedRpm) {
        33 -> "33⅓ RPM"
        78 -> "78 RPM"
        else -> "45 RPM"
    }
    val statusWord = if (uiState.isPlaying) "PLAYING" else "READY"

    BoxWithConstraints(modifier = modifier.clip(RoundedCornerShape(8.dp))) {
        val geom = computePortraitDeckTonearmGeometry(
            maxWidthDp = maxWidth,
            maxHeightDp = maxHeight,
            density = density
        )

        // Subtle beveled top hinge clasp matching FV-33 SMOKE dust-cover hardware
        Canvas(modifier = Modifier.fillMaxSize()) {
            val claspW = 46.dp.toPx()
            val claspH = 8.dp.toPx()
            val cx = size.width * 0.41f
            drawRoundRect(
                color = Color(0xFF141518),
                topLeft = Offset(cx - claspW / 2f, 2.dp.toPx()),
                size = Size(claspW, claspH),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF56585E),
                topLeft = Offset(cx - claspW / 2f, 2.dp.toPx()),
                size = Size(claspW, claspH),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = Stroke(width = 0.8.dp.toPx())
            )
            drawCircle(Color(0xFFA8ABB2), 1.6.dp.toPx(), Offset(cx - claspW * 0.34f, 6.dp.toPx()))
            drawCircle(Color(0xFFA8ABB2), 1.6.dp.toPx(), Offset(cx + claspW * 0.34f, 6.dp.toPx()))
        }

        // 1. Inward-shifted Strobe-Rimmed Vinyl Platter (rotates smoothly via graphicsLayer)
        Box(
            modifier = Modifier
                .size(geom.platterSizeDp)
                .offset(x = geom.platterOffsetXDp, y = geom.platterOffsetYDp)
                .graphicsLayer { rotationZ = spinAngleProvider() }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onOpenLibrary() },
                        onDoubleTap = { onOpenEq() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .cachedDeckVinylDisc(
                        showYellowLabel = !showArtBitmap,
                        showWoodStabilizerPuck = false,
                        strobeRim = true,
                        rimColor = Color(0xFF7B7D84),
                        grooveCount = 34
                    )
            )
            if (showArtBitmap) {
                val labelSizeDp = geom.platterSizeDp * (0.93f * 0.335f)
                Box(
                    modifier = Modifier
                        .size(labelSizeDp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = albumArt,
                        contentDescription = "Album art vinyl label",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawVinylLabelSpindleOverlay(isBrass = false)
                    }
                }
            }
        }
        // Stationary anisotropic glossy vinyl sheen overlay fixed above spinning grooves
        Spacer(
            modifier = Modifier
                .size(geom.platterSizeDp)
                .offset(x = geom.platterOffsetXDp, y = geom.platterOffsetYDp)
                .cachedVinylSpecularSheenOverlay(strobeRim = true, labelRadiusFraction = 0.34f)
        )

        // 2. Chrome Gimbal Base + ANTI-SKATE Silver Dial + CUE Lever (same BoxWithConstraints)
        val scale = geom.scale
        val baseRDp = (36f * scale).dp
        val pivotXDp = with(density) { geom.pivotPx.x.toDp() }
        val pivotYDp = with(density) { geom.pivotPx.y.toDp() }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = geom.pivotPx
            val baseR = baseRDp.toPx()
            // Anti-skate silver dial upper-left of gimbal
            val antiSkate = Offset(pivot.x - baseR * 1.98f, pivot.y - baseR * 0.36f)
            drawCircle(Color(0x66000000), (11f * scale).dp.toPx(), Offset(antiSkate.x + 1f, antiSkate.y + 1.5f))
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFECEEF2), Color(0xFF8C8F96), Color(0xFF3E4046)), antiSkate, (12f * scale).dp.toPx()),
                (9.5f * scale).dp.toPx(),
                antiSkate
            )
            // Chrome gimbal graduated ring
            drawCircle(Color(0x88000000), baseR + 3.dp.toPx(), Offset(pivot.x + 2.dp.toPx(), pivot.y + 4.dp.toPx()))
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFECEEF2), Color(0xFF9EA1A8), Color(0xFF474950)),
                    pivot,
                    baseR * 1.08f
                ),
                baseR,
                pivot
            )
            for (i in 0 until 24) {
                val rad = i * (2.0 * PI / 24.0)
                val inner = baseR * 0.80f
                val outer = baseR * 0.94f
                drawLine(
                    color = Color(0xFF1A1B1E).copy(alpha = 0.72f),
                    start = Offset(pivot.x + (cos(rad) * inner).toFloat(), pivot.y + (sin(rad) * inner).toFloat()),
                    end = Offset(pivot.x + (cos(rad) * outer).toFloat(), pivot.y + (sin(rad) * outer).toFloat()),
                    strokeWidth = if (i % 6 == 0) 1.5.dp.toPx() else 0.8.dp.toPx()
                )
            }
            drawCircle(Color(0xFF1D1E22), baseR * 0.60f, pivot, style = Stroke(2.dp.toPx()))
            drawCircle(Color(0xFF141518), baseR * 0.56f, pivot)
            // Chrome CUE lever right of gimbal
            val cuePos = Offset(pivot.x + baseR * 1.48f, pivot.y + baseR * 1.15f)
            drawRoundRect(
                color = Color(0xFF5D6066),
                topLeft = Offset(cuePos.x - 5.dp.toPx(), cuePos.y - 14.dp.toPx()),
                size = Size(10.dp.toPx(), 28.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF141518),
                topLeft = Offset(cuePos.x - 2.dp.toPx(), cuePos.y - 10.dp.toPx()),
                size = Size(4.dp.toPx(), 20.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFFDCDFE6),
                topLeft = Offset(cuePos.x - 4.dp.toPx(), cuePos.y - 8.dp.toPx()),
                size = Size(8.dp.toPx(), 6.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
        }
        Text(
            text = "ANTI-SKATE",
            style = TabularMonospaceStyle.copy(
                color = Color(0xFF8E9198),
                fontSize = 6.sp,
                letterSpacing = 0.5.sp
            ),
            modifier = Modifier.offset(
                x = pivotXDp - baseRDp * 2.38f,
                y = pivotYDp + baseRDp * 0.08f
            )
        )
        Text(
            text = "CUE",
            style = TabularMonospaceStyle.copy(
                color = Color(0xFF8E9198),
                fontSize = 7.sp,
                letterSpacing = 0.6.sp
            ),
            modifier = Modifier.offset(
                x = pivotXDp + baseRDp * 1.24f,
                y = pivotYDp + baseRDp * 1.62f
            )
        )

        // 3. Tightly Grouped Right Column Control Panel (below gimbal)
        val panelStartDp = maxWidth * 0.625f
        val panelWidthDp = (maxWidth - panelStartDp - 12.dp).coerceAtLeast(118.dp)
        val panelTopDp = (pivotYDp + baseRDp + 28.dp).coerceAtLeast(maxHeight * 0.34f)
        Column(
            modifier = Modifier
                .width(panelWidthDp)
                .offset(x = panelStartDp, y = panelTopDp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Recessed Cyan/Blue OLED Display (isolated read of livePosMsState so 450ms ticks never recompose platter)
            StudioOledDisplay(
                trackIdx = trackIdx,
                trackTitle = (currentTrack?.title ?: "NO TRACK").uppercase(),
                subtitle = "$statusWord · $rpmText",
                durationMs = uiState.durationMs,
                livePosMsState = livePosMsState,
                compact = true,
                onSeekFraction = onSeekFraction,
                onOpenEq = onOpenEq
            )

            // SIDE (A / B) square brushed-metal buttons
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "SIDE",
                    style = TabularMonospaceStyle.copy(
                        color = Color(0xFF8E9198),
                        fontSize = 7.sp,
                        letterSpacing = 0.8.sp
                    )
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioSquareButton("A", showBlueLed = true, onClick = onSkipPrevious)
                    StudioSquareButton("B", showBlueLed = false, onClick = onSkipNext)
                }
            }

            // 33⅓ / 45 / 78 metallic speed buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                StudioSpeedButton("33⅓", isActive = uiState.effectsSpeedRpm == 33, modifier = Modifier.weight(1f)) {
                    onSelectSpeedRpm(33)
                }
                StudioSpeedButton("45", isActive = uiState.effectsSpeedRpm == 45, modifier = Modifier.weight(1f)) {
                    onSelectSpeedRpm(45)
                }
                StudioSpeedButton("78", isActive = uiState.effectsSpeedRpm == 78, modifier = Modifier.weight(1f)) {
                    onSelectSpeedRpm(78)
                }
            }

            // Large START · STOP button with LED
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .shadow(5.dp, RoundedCornerShape(5.dp))
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF47494F), Color(0xFF2B2C30), Color(0xFF222327)))
                    )
                    .border(1.dp, Color(0xFF60626A), RoundedCornerShape(5.dp))
                    .testTag("transport_btn_play_pause")
                    .clickable(onClick = onTogglePlayPause)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(5.5.dp)
                        .clip(CircleShape)
                        .background(if (uiState.isPlaying) LedActiveOrange else Color(0xFF4B4D54))
                )
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "START · STOP",
                        style = TabularMonospaceStyle.copy(
                            color = Color(0xFFEAECEF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.0.sp
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = if (uiState.isPlaying) "RUNNING" else "STOPPED",
                        style = TabularMonospaceStyle.copy(
                            color = if (uiState.isPlaying) LedActiveOrange else Color(0xFF93969E),
                            fontSize = 7.sp,
                            letterSpacing = 0.9.sp
                        )
                    )
                }
            }

            // SETTINGS Bar
            StudioFlatButton(
                text = "SETTINGS",
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                testTag = "nav_btn_settings"
            )

            // Etched FV-33 SMOKE / STEREO TURNTABLE Nameplate
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "FV-33 SMOKE",
                    style = TabularMonospaceStyle.copy(
                        color = Color(0xFFD2D4DA),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp
                    )
                )
                Text(
                    text = "STEREO TURNTABLE",
                    style = TabularMonospaceStyle.copy(
                        color = Color(0xFF8C8F96),
                        fontSize = 6.5.sp,
                        letterSpacing = 1.2.sp
                    )
                )
            }
        }

        // 4. Chrome Tonearm Overlay (non-interactive so taps pass through to vinyl & controls)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(geom.pivotFracX, geom.pivotFracY)
                    rotationZ = armAngleProvider()
                }
        ) {
            drawStraightDeckTonearm(
                pivot = geom.pivotPx,
                armEnd = geom.armEndRestPx,
                isBrass = false,
                scale = scale
            )
        }

        // 5. Stitched Brown Leather Vertical RECORDS Tab flush on bottom-left edge
        StitchedLeatherRecordsTab(
            onClick = onOpenLibrary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 36.dp)
        )
    }
}

@Composable
private fun StudioPlatterAndArm(
    albumArt: ImageBitmap?,
    showAlbumArtOnVinyl: Boolean,
    spinAngleProvider: () -> Float,
    armAngleProvider: () -> Float,
    onLabelTap: () -> Unit,
    onLabelDoubleTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val showArtBitmap = showAlbumArtOnVinyl && albumArt != null
    BoxWithConstraints(modifier = modifier) {
        val geom = computeDeckTonearmGeometry(
            maxWidthDp = maxWidth,
            maxHeightDp = maxHeight,
            density = density
        )

        // Spinning Vinyl Platter + circular-clipped album art rotating together at 120Hz
        Box(
            modifier = Modifier
                .size(geom.platterSizeDp)
                .offset(x = geom.platterOffsetXDp, y = geom.platterOffsetYDp)
                .graphicsLayer { rotationZ = spinAngleProvider() }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onLabelTap() },
                        onDoubleTap = { onLabelDoubleTap() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .cachedDeckVinylDisc(
                        showYellowLabel = !showArtBitmap,
                        showWoodStabilizerPuck = false,
                        strobeRim = false,
                        rimColor = Color(0xFF7B7D84)
                    )
            )
            if (showArtBitmap) {
                val labelSizeDp = geom.platterSizeDp * (0.965f * 0.335f)
                Box(
                    modifier = Modifier
                        .size(labelSizeDp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = albumArt,
                        contentDescription = "Album art vinyl label",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawVinylLabelSpindleOverlay(isBrass = false)
                    }
                }
            }
        }
        // Stationary anisotropic glossy vinyl sheen overlay fixed above spinning grooves
        Spacer(
            modifier = Modifier
                .size(geom.platterSizeDp)
                .offset(x = geom.platterOffsetXDp, y = geom.platterOffsetYDp)
                .cachedVinylSpecularSheenOverlay(strobeRim = false, labelRadiusFraction = 0.34f)
        )

        // Chrome gimbal mount + anti-skate dial + cue lever anchored dynamically to vinyl rim
        val scale = geom.scale
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = geom.pivotPx
            val baseR = (34f * scale).dp.toPx()
            // Chrome anti-skate dial tucked cleanly outside upper-right rim
            val antiSkate = Offset(pivot.x - baseR * 1.48f, pivot.y - baseR * 0.65f)
            drawCircle(Color(0x66000000), (10f * scale).dp.toPx(), Offset(antiSkate.x + 1f, antiSkate.y + 1.5f))
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFE6E8EC), Color(0xFF6B6D73)), antiSkate, (11f * scale).dp.toPx()),
                (8.5f * scale).dp.toPx(),
                antiSkate
            )
            drawCircle(Color(0x88000000), baseR + 3f, Offset(pivot.x + 2f, pivot.y + 3f))
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFDCDDE2), Color(0xFF7C7E85), Color(0xFF2E3035)),
                    pivot,
                    baseR * 1.1f
                ),
                baseR,
                pivot
            )
            drawCircle(Color(0xFF1D1E22), baseR * 0.72f, pivot, style = Stroke(2.dp.toPx()))
            // Chrome cue lever slot
            val cuePos = Offset(pivot.x + baseR * 1.12f, pivot.y + baseR * 1.15f)
            drawRoundRect(
                color = Color(0xFF16171A),
                topLeft = Offset(cuePos.x - 4.dp.toPx(), cuePos.y - 12.dp.toPx()),
                size = Size(8.dp.toPx(), 24.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFFD8DADF),
                topLeft = Offset(cuePos.x - 3.dp.toPx(), cuePos.y - 4.dp.toPx()),
                size = Size(6.dp.toPx(), 10.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(geom.pivotFracX, geom.pivotFracY)
                    rotationZ = armAngleProvider()
                }
        ) {
            drawStraightDeckTonearm(
                pivot = geom.pivotPx,
                armEnd = geom.armEndRestPx,
                isBrass = false,
                scale = scale
            )
        }
    }
}

@Composable
private fun StudioOledDisplay(
    trackIdx: String,
    trackTitle: String,
    subtitle: String,
    durationMs: Long,
    livePosMsState: State<Long>,
    compact: Boolean,
    onSeekFraction: (Float) -> Unit,
    onOpenEq: () -> Unit
) {
    val livePosMs by livePosMsState
    val duration = durationMs.coerceAtLeast(1L)
    val progress = (livePosMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF060E15), Color(0xFF091824))))
            .border(1.5.dp, Color(0xFF3E424A), RoundedCornerShape(6.dp))
            .clickable(onClick = onOpenEq)
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = trackIdx,
                style = TabularMonospaceStyle.copy(
                    color = StudioCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.0.sp
                )
            )
            Text(
                text = formatDurationMmSs(livePosMs),
                style = TabularMonospaceStyle.copy(
                    color = StudioCyan,
                    fontSize = if (compact) 14.5.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (compact) 1.0.sp else 1.2.sp
                )
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = trackTitle,
            style = TabularMonospaceStyle.copy(
                color = StudioCyan.copy(alpha = 0.92f),
                fontSize = if (compact) 9.sp else 9.5.sp,
                letterSpacing = if (compact) 0.5.sp else 0.6.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = TabularMonospaceStyle.copy(
                color = StudioCyanDim,
                fontSize = if (compact) 7.5.sp else 8.sp,
                letterSpacing = if (compact) 0.5.sp else 0.6.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(5.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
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
            drawLine(Color(0xFF153447), Offset(0f, y), Offset(size.width, y), strokeWidth = 2.6.dp.toPx())
            drawLine(StudioCyan, Offset(0f, y), Offset(size.width * progress, y), strokeWidth = 2.6.dp.toPx())
        }
    }
}

@Composable
private fun StudioControlPanel(
    uiState: PlayerUiState,
    currentTrack: AudioTrack?,
    livePosMsState: State<Long>,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSelectSpeedRpm: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenEq: () -> Unit,
    modifier: Modifier = Modifier
) {
    val trackIdx = remember(currentTrack, uiState.activeQueue) {
        val idx = uiState.activeQueue.indexOfFirst { it.id == currentTrack?.id }
        if (idx >= 0) "A${idx + 1}" else "A1"
    }
    val rpmText = when (uiState.effectsSpeedRpm) {
        33 -> "33⅓ RPM"
        78 -> "78 RPM"
        else -> "45 RPM"
    }

    Column(
        modifier = modifier
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Recessed Cyan/Blue OLED Display
        StudioOledDisplay(
            trackIdx = trackIdx,
            trackTitle = (currentTrack?.title ?: "NO TRACK LOADED").uppercase(),
            subtitle = "$rpmText · SIDE A",
            durationMs = uiState.durationMs,
            livePosMsState = livePosMsState,
            compact = false,
            onSeekFraction = onSeekFraction,
            onOpenEq = onOpenEq
        )

        // 2. Small Square A / B Buttons (PREV / NEXT)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioSquareButton("A", showBlueLed = true, onClick = onSkipPrevious)
            StudioSquareButton("B", showBlueLed = false, onClick = onSkipNext)
            Text(
                text = "PREV / NEXT",
                style = TabularMonospaceStyle.copy(
                    color = Color(0xFF8E9198),
                    fontSize = 7.5.sp,
                    letterSpacing = 0.6.sp
                )
            )
        }

        // 3. Metallic 33⅓ / 45 / 78 Speed Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StudioSpeedButton("33⅓", isActive = uiState.effectsSpeedRpm == 33, modifier = Modifier.weight(1f)) {
                onSelectSpeedRpm(33)
            }
            StudioSpeedButton("45", isActive = uiState.effectsSpeedRpm == 45, modifier = Modifier.weight(1f)) {
                onSelectSpeedRpm(45)
            }
            StudioSpeedButton("78", isActive = uiState.effectsSpeedRpm == 78, modifier = Modifier.weight(1f)) {
                onSelectSpeedRpm(78)
            }
        }

        // 4. Large Rectangular START · STOP Button with Orange LED
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .shadow(5.dp, RoundedCornerShape(5.dp))
                .clip(RoundedCornerShape(5.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF47494F), Color(0xFF2B2C30), Color(0xFF222327)))
                )
                .border(1.dp, Color(0xFF60626A), RoundedCornerShape(5.dp))
                .testTag("transport_btn_play_pause")
                .clickable(onClick = onTogglePlayPause)
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            // Orange status LED top-right
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (uiState.isPlaying) LedActiveOrange else Color(0xFF423630))
            )
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "START · STOP",
                    style = TabularMonospaceStyle.copy(
                        color = Color(0xFFEAECEF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    )
                )
                Text(
                    text = if (uiState.isPlaying) "RUNNING" else "STANDBY",
                    style = TabularMonospaceStyle.copy(
                        color = if (uiState.isPlaying) LedActiveOrange else Color(0xFF8C8F96),
                        fontSize = 7.5.sp,
                        letterSpacing = 1.0.sp
                    )
                )
            }
        }

        // 5. Compact SETTINGS button + LIB & EQ micro buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            StudioFlatButton("LIB", onOpenLibrary, Modifier.weight(0.5f))
            StudioFlatButton("SETTINGS", onOpenSettings, Modifier.weight(1.3f), testTag = "nav_btn_settings")
            StudioFlatButton("EQ", onOpenEq, Modifier.weight(0.5f))
        }
    }
}

@Composable
private fun StudioSquareButton(
    label: String,
    showBlueLed: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .shadow(3.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF56585E), Color(0xFF313237))))
            .border(0.8.dp, Color(0xFF6B6D74), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
    ) {
        if (showBlueLed) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(StudioCyan)
            )
        }
        Text(
            text = label,
            style = TabularMonospaceStyle.copy(
                color = Color(0xFFE6E8EC),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Composable
private fun StudioSpeedButton(
    label: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(32.dp)
            .shadow(3.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (isActive) {
                    Brush.verticalGradient(listOf(Color(0xFF3A4B56), Color(0xFF222E36)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF47494F), Color(0xFF2A2B2F)))
                }
            )
            .border(
                width = if (isActive) 1.dp else 0.8.dp,
                color = if (isActive) StudioCyan.copy(alpha = 0.8f) else Color(0xFF5A5C63),
                shape = RoundedCornerShape(4.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(if (isActive) StudioCyan else Color(0xFF3A3C42))
        )
        Text(
            text = label,
            style = TabularMonospaceStyle.copy(
                color = if (isActive) StudioCyan else Color(0xFFDCDDE2),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Composable
private fun StudioFlatButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Box(
        modifier = modifier
            .height(26.dp)
            .shadow(2.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF43454A), Color(0xFF25262A))))
            .border(0.8.dp, Color(0xFF5A5C63), RoundedCornerShape(4.dp))
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TabularMonospaceStyle.copy(
                color = Color(0xFFDCDDE2),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.0.sp
            ),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
