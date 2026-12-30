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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import com.example.ui.theme.TabularMonospaceStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val NordicOakLight = Color(0xFFE5D7BC)
private val NordicOakMid = Color(0xFFD5C3A2)
private val NordicOakDark = Color(0xFFC4AF8B)
private val NordicBrassText = Color(0xFF473A26)
private val NordicAccentOrange = Color(0xFFE46728)

/**
 * NORDIC WOOD (Landscape turntable ref: 1000062275.jpg):
 * Light natural oak horizontal deck, brass corner screws, warm yellow vinyl label with wooden
 * stabilizer puck, animated analog VU meter + split-flap MM:SS timer, A/B round buttons,
 * 33/45/78 RPM circular buttons, REST/PLAY horizontal lever, and SETTINGS button.
 */
@Composable
fun NordicWoodDeck(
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
        label = "nordicArmAngle"
    )
    val armAngleProvider = remember { { armAngleState.value } }

    val outerShape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(if (isLandscape) 4.dp else 2.dp)
            .shadow(14.dp, outerShape)
            .clip(outerShape)
            .border(2.5.dp, Color(0xFFA68B59), outerShape)
            .cachedWoodGrainDeck(
                isVertical = false,
                baseLight = NordicOakLight,
                baseMid = NordicOakMid,
                baseDark = NordicOakDark,
                grainColor = Color(0xFF8C6E3E)
            )
            .testTag("theme_deck_nordic_wood")
    ) {
        // 4 Brushed brass corner screws
        DeckCornerScrew(isBrass = true, modifier = Modifier.align(Alignment.TopStart).padding(10.dp))
        DeckCornerScrew(isBrass = true, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
        DeckCornerScrew(isBrass = true, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
        DeckCornerScrew(isBrass = true, modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp))

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT ~66%: Vinyl platter + brass gimbal tonearm
                NordicPlatterAndArm(
                    albumArt = albumArt,
                    showAlbumArtOnVinyl = uiState.showAlbumArtOnVinyl,
                    spinAngleProvider = spinAngleProvider,
                    armAngleProvider = armAngleProvider,
                    onLabelTap = onOpenLibrary,
                    onLabelDoubleTap = onOpenEq,
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight()
                )

                // RIGHT ~34%: Analog VU Meter + Split-flap Timer, A/B, 33/45/78, REST/PLAY lever, SETTINGS
                NordicControlColumn(
                    uiState = uiState,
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
                        .weight(0.34f)
                        .fillMaxHeight()
                )
            }
        } else {
            // Vertical FV-72 NORDIC Portrait Deck (matching Portrait ref, no promo banner)
            NordicPortraitDeck(
                uiState = uiState,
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
            // Bottom-left etched wordmark (Landscape only so Portrait RECORDS tab stays clean)
            Text(
                text = "NORDIC HI-FI",
                style = TabularMonospaceStyle.copy(
                    color = NordicBrassText.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.4.sp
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
private fun NordicPortraitDeck(
    uiState: PlayerUiState,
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

    BoxWithConstraints(modifier = modifier.clip(RoundedCornerShape(10.dp))) {
        val geom = computePortraitDeckTonearmGeometry(
            maxWidthDp = maxWidth,
            maxHeightDp = maxHeight,
            density = density
        )

        // Subtle double-pinstripe bent-plywood inner border framing the deck
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = 5.dp.toPx()
            drawRoundRect(
                color = Color(0xFF9C804D).copy(alpha = 0.55f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // 1. Inward-shifted Spinning Vinyl Platter (grooves & label rotate smoothly via graphicsLayer)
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
                        showWoodStabilizerPuck = true,
                        strobeRim = false,
                        rimColor = Color(0xFF9E8350),
                        grooveCount = 34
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
                        drawVinylLabelSpindleOverlay(isBrass = true)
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

        // 2. Champagne-Gold Gimbal Base + Anti-Skate Knob + CUE Lever (same BoxWithConstraints)
        val scale = geom.scale
        val baseRDp = (36f * scale).dp
        val pivotXDp = with(density) { geom.pivotPx.x.toDp() }
        val pivotYDp = with(density) { geom.pivotPx.y.toDp() }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = geom.pivotPx
            val baseR = baseRDp.toPx()
            // Anti-skate brass knob upper-left of gimbal
            val antiSkate = Offset(pivot.x - baseR * 1.98f, pivot.y - baseR * 0.36f)
            drawCircle(Color(0x55000000), (11f * scale).dp.toPx(), Offset(antiSkate.x + 1f, antiSkate.y + 1.5f))
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFF3DE9A), Color(0xFFB5924E), Color(0xFF6B5325)), antiSkate, (12f * scale).dp.toPx()),
                (9.5f * scale).dp.toPx(),
                antiSkate
            )
            // Gimbal outer brass graduated ring
            drawCircle(Color(0x55000000), baseR + 3.dp.toPx(), Offset(pivot.x + 2.dp.toPx(), pivot.y + 4.dp.toPx()))
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFF2DE9A), Color(0xFFC3A15D), Color(0xFF7D612D)),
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
                    color = Color(0xFF4B3A1D).copy(alpha = 0.72f),
                    start = Offset(pivot.x + (cos(rad) * inner).toFloat(), pivot.y + (sin(rad) * inner).toFloat()),
                    end = Offset(pivot.x + (cos(rad) * outer).toFloat(), pivot.y + (sin(rad) * outer).toFloat()),
                    strokeWidth = if (i % 6 == 0) 1.5.dp.toPx() else 0.8.dp.toPx()
                )
            }
            drawCircle(Color(0xFF3E3019), baseR * 0.60f, pivot, style = Stroke(2.dp.toPx()))
            drawCircle(Color(0xFF1F1910), baseR * 0.56f, pivot)
            // CUE lever slot right of gimbal
            val cuePos = Offset(pivot.x + baseR * 1.48f, pivot.y + baseR * 1.15f)
            drawRoundRect(
                color = Color(0xFF8C7344),
                topLeft = Offset(cuePos.x - 5.dp.toPx(), cuePos.y - 14.dp.toPx()),
                size = Size(10.dp.toPx(), 28.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF231D14),
                topLeft = Offset(cuePos.x - 2.dp.toPx(), cuePos.y - 10.dp.toPx()),
                size = Size(4.dp.toPx(), 20.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
            drawRoundRect(
                color = NordicAccentOrange,
                topLeft = Offset(cuePos.x - 4.dp.toPx(), cuePos.y - 7.dp.toPx()),
                size = Size(8.dp.toPx(), 7.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
        }
        Text(
            text = "CUE",
            style = TabularMonospaceStyle.copy(
                color = NordicBrassText.copy(alpha = 0.78f),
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Analog VU Meter + Split-Flap Timer [M][M] : [S][S] (isolated so 180ms/450ms ticks never recompose platter)
            NordicMeterAndTimerBox(
                isPlaying = uiState.isPlaying,
                powerSavingEnabled = uiState.powerSavingEnabled,
                durationMs = uiState.durationMs,
                livePosMsState = livePosMsState,
                onSeekFraction = onSeekFraction,
                onOpenEq = onOpenEq,
                compactPadding = true
            )

            // SIDE (A / B) Round Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NordicRoundButton(label = "A", subLabel = "SIDE", isActive = true, onClick = onSkipPrevious)
                NordicRoundButton(label = "B", subLabel = "SIDE", isActive = false, onClick = onSkipNext)
            }

            // 33 / 45 / 78 RPM Round Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(33, 45, 78).forEach { rpm ->
                    NordicRoundButton(
                        label = "$rpm",
                        subLabel = "RPM",
                        isActive = uiState.effectsSpeedRpm == rpm,
                        small = true,
                        onClick = { onSelectSpeedRpm(rpm) }
                    )
                }
            }

            // Horizontal REST / PLAY Slide Lever
            NordicRestPlayLever(
                isPlaying = uiState.isPlaying,
                onTogglePlayPause = onTogglePlayPause,
                modifier = Modifier.fillMaxWidth()
            )

            // Riveted Brass SETTINGS Bar
            NordicBrassFlatButton(
                text = "SETTINGS",
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                testTag = "nav_btn_settings"
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Engraved Brass Nameplate: FV-72 NORDIC
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, RoundedCornerShape(3.dp))
                    .clip(RoundedCornerShape(3.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFCDB991), Color(0xFFE9DBBC), Color(0xFFBFA87E))))
                    .border(0.8.dp, Color(0xFF8C7344), RoundedCornerShape(3.dp))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                DeckCornerScrew(isBrass = true, size = 4.5.dp, modifier = Modifier.align(Alignment.CenterStart))
                DeckCornerScrew(isBrass = true, size = 4.5.dp, modifier = Modifier.align(Alignment.CenterEnd))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "FV-72 NORDIC",
                        style = TabularMonospaceStyle.copy(
                            color = NordicBrassText,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        )
                    )
                    Text(
                        text = "BENT-PLY BIRCH · CORK",
                        style = TabularMonospaceStyle.copy(
                            color = NordicBrassText.copy(alpha = 0.65f),
                            fontSize = 5.5.sp,
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        // 4. Tonearm Overlay (non-interactive so taps pass through to vinyl & controls)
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
                isBrass = true,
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
private fun NordicPlatterAndArm(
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
                        showWoodStabilizerPuck = true,
                        strobeRim = false,
                        rimColor = Color(0xFF8C7245)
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
                        drawVinylLabelSpindleOverlay(isBrass = true)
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

        // Brass gimbal mount + anti-skate dial + cue lever anchored dynamically to vinyl rim
        val scale = geom.scale
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = geom.pivotPx
            val baseR = (34f * scale).dp.toPx()
            // Small anti-skate brass knob tucked cleanly outside upper-right rim
            val antiSkate = Offset(pivot.x - baseR * 1.48f, pivot.y - baseR * 0.65f)
            drawCircle(Color(0x55000000), (10f * scale).dp.toPx(), Offset(antiSkate.x + 1f, antiSkate.y + 1.5f))
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFF3DE9A), Color(0xFFA78646)), antiSkate, (11f * scale).dp.toPx()),
                (8.5f * scale).dp.toPx(),
                antiSkate
            )
            // Gimbal outer brass ring
            drawCircle(Color(0x55000000), baseR + 3f, Offset(pivot.x + 2f, pivot.y + 3f))
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFF0D892), Color(0xFFB5924E), Color(0xFF6B5325)),
                    pivot,
                    baseR * 1.1f
                ),
                baseR,
                pivot
            )
            drawCircle(Color(0xFF3E3019), baseR * 0.72f, pivot, style = Stroke(2.dp.toPx()))
            // Cue lever slot
            val cuePos = Offset(pivot.x + baseR * 1.12f, pivot.y + baseR * 1.15f)
            drawRoundRect(
                color = Color(0xFF6B5325),
                topLeft = Offset(cuePos.x - 4.dp.toPx(), cuePos.y - 12.dp.toPx()),
                size = Size(8.dp.toPx(), 24.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFFE46728),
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
                isBrass = true,
                scale = scale
            )
        }
    }
}

@Composable
private fun NordicMeterAndTimerBox(
    isPlaying: Boolean,
    powerSavingEnabled: Boolean,
    durationMs: Long,
    livePosMsState: State<Long>,
    onSeekFraction: (Float) -> Unit,
    onOpenEq: () -> Unit,
    compactPadding: Boolean
) {
    val livePosMs by livePosMsState
    val duration = durationMs.coerceAtLeast(1L)
    val progress = (livePosMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val timerText = formatDurationMmSs(livePosMs)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1D1A15), Color(0xFF100E0B))))
            .border(2.dp, Color(0xFF9E8657), RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenEq)
            .padding(horizontal = if (compactPadding) 6.dp else 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NordicVuMeterGauge(
            isPlaying = isPlaying,
            powerSavingEnabled = powerSavingEnabled,
            compact = compactPadding
        )
        Spacer(modifier = Modifier.height(if (compactPadding) 4.dp else 3.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlipDigitTile(timerText.getOrElse(0) { '0' })
            FlipDigitTile(timerText.getOrElse(1) { '0' })
            Text(
                ":",
                style = TabularMonospaceStyle.copy(
                    color = Color(0xFFE5DAC4),
                    fontSize = if (compactPadding) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            FlipDigitTile(timerText.getOrElse(3) { '0' })
            FlipDigitTile(timerText.getOrElse(4) { '0' })
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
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
            val strokeW = if (compactPadding) 2.8.dp.toPx() else 3.dp.toPx()
            drawLine(Color(0xFF3E382E), Offset(0f, y), Offset(size.width, y), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(NordicAccentOrange, Offset(0f, y), Offset(size.width * progress, y), strokeWidth = strokeW, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun NordicVuMeterGauge(
    isPlaying: Boolean,
    powerSavingEnabled: Boolean,
    compact: Boolean
) {
    val needleTarget = remember { mutableFloatStateOf(-0.6f) }
    LaunchedEffect(isPlaying, powerSavingEnabled) {
        if (!isPlaying || powerSavingEnabled) {
            needleTarget.floatValue = -0.68f
            return@LaunchedEffect
        }
        var phase = 0.0
        while (isActive) {
            phase += 0.28
            needleTarget.floatValue = (sin(phase) * 0.24f + sin(phase * 2.3) * 0.14f + 0.12f).toFloat().coerceIn(-0.6f, 0.7f)
            delay(180L)
        }
    }
    val needleState = animateFloatAsState(
        targetValue = needleTarget.floatValue,
        animationSpec = tween(190),
        label = "nordicVuNeedle"
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        val pivot = Offset(size.width * 0.5f, size.height * 1.15f)
        val gaugeR = if (compact) size.height * 0.96f else size.height * 0.95f
        for (i in 0..8) {
            val deg = -140f + i * (100f / 8f)
            val rad = deg * PI / 180.0
            val inner = if (i % 2 == 0) gaugeR * 0.78f else gaugeR * 0.85f
            drawLine(
                color = if (i >= 6) NordicAccentOrange else Color(0xFF9B917E),
                start = Offset(pivot.x + (cos(rad) * inner).toFloat(), pivot.y + (sin(rad) * inner).toFloat()),
                end = Offset(pivot.x + (cos(rad) * gaugeR).toFloat(), pivot.y + (sin(rad) * gaugeR).toFloat()),
                strokeWidth = if (i % 2 == 0) 1.5.dp.toPx() else 1.dp.toPx()
            )
        }
        val nDeg = -90f + needleState.value * 42f
        val nRad = nDeg * PI / 180.0
        val nEnd = Offset(pivot.x + (cos(nRad) * gaugeR * 0.92f).toFloat(), pivot.y + (sin(nRad) * gaugeR * 0.92f).toFloat())
        drawLine(Color(0xFFEAE2CE), pivot, nEnd, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(NordicAccentOrange, if (compact) 2.8.dp.toPx() else 3.dp.toPx(), nEnd)
        drawCircle(Color(0xFFC0A060), if (compact) 3.6.dp.toPx() else 3.8.dp.toPx(), Offset(pivot.x, size.height - 2.dp.toPx()))
    }
}

@Composable
private fun NordicControlColumn(
    uiState: PlayerUiState,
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
    Column(
        modifier = modifier
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Miniature Analog Needle VU Meter + Split-Flap Digital Timer (MM:SS)
        NordicMeterAndTimerBox(
            isPlaying = uiState.isPlaying,
            powerSavingEnabled = uiState.powerSavingEnabled,
            durationMs = uiState.durationMs,
            livePosMsState = livePosMsState,
            onSeekFraction = onSeekFraction,
            onOpenEq = onOpenEq,
            compactPadding = false
        )

        // 2. A / B Round Indicator Buttons (PREV / NEXT)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            NordicRoundButton(label = "A", subLabel = "PREV", isActive = true, onClick = onSkipPrevious)
            NordicRoundButton(label = "B", subLabel = "NEXT", isActive = false, onClick = onSkipNext)
        }

        // 3. 33 / 45 / 78 Circular Speed Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(33, 45, 78).forEach { rpm ->
                NordicRoundButton(
                    label = "$rpm",
                    subLabel = "RPM",
                    isActive = uiState.effectsSpeedRpm == rpm,
                    small = true,
                    onClick = { onSelectSpeedRpm(rpm) }
                )
            }
        }

        // 4. Horizontal REST / PLAY Slide Lever
        NordicRestPlayLever(
            isPlaying = uiState.isPlaying,
            onTogglePlayPause = onTogglePlayPause,
            modifier = Modifier.fillMaxWidth()
        )

        // 5. Compact SETTINGS button + micro LIB/EQ + Brass Nameplate
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NordicBrassFlatButton("LIB", onOpenLibrary, Modifier.weight(0.5f))
                NordicBrassFlatButton("SETTINGS", onOpenSettings, Modifier.weight(1.3f), testTag = "nav_btn_settings")
                NordicBrassFlatButton("EQ", onOpenEq, Modifier.weight(0.5f))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFCDB991), Color(0xFFE7D8B8), Color(0xFFBFA87E))))
                    .border(0.7.dp, Color(0xFF8C7344), RoundedCornerShape(3.dp))
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "FV-72 NORDIC",
                    style = TabularMonospaceStyle.copy(
                        color = NordicBrassText,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun FlipDigitTile(char: Char) {
    Box(
        modifier = Modifier
            .size(width = 18.dp, height = 22.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFF3EEE3), Color(0xFFDCD3C2))))
            .border(0.6.dp, Color(0xFF7B6F5B), RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = char.toString(),
            style = TabularMonospaceStyle.copy(
                color = Color(0xFF1F1C17),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.7.dp)
                .background(Color(0x44000000))
        )
    }
}

@Composable
private fun NordicRoundButton(
    label: String,
    subLabel: String,
    isActive: Boolean,
    small: Boolean = false,
    onClick: () -> Unit
) {
    val diameter = if (small) 30.dp else 34.dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .semantics {
                role = Role.Button
                contentDescription = "$label $subLabel"
            }
            .clickable(onClick = onClick)
    ) {
        Text(
            text = subLabel,
            style = TabularMonospaceStyle.copy(
                color = NordicBrassText.copy(alpha = 0.78f),
                fontSize = 7.sp,
                letterSpacing = 0.5.sp
            )
        )
        Box(
            modifier = Modifier
                .size(diameter)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    if (isActive) {
                        Brush.radialGradient(listOf(Color(0xFFFF9A56), NordicAccentOrange, Color(0xFFB54414)))
                    } else {
                        Brush.radialGradient(listOf(Color(0xFFF0E6D2), Color(0xFFCBBBA0), Color(0xFF9F8F73)))
                    }
                )
                .border(
                    width = 1.5.dp,
                    color = if (isActive) Color(0xFFFFC599) else Color(0xFF7D6B4B),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TabularMonospaceStyle.copy(
                    color = if (isActive) Color.White else Color(0xFF2B2216),
                    fontSize = if (small) 9.5.sp else 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun NordicRestPlayLever(
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbFrac by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "nordicLeverThumb"
    )
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFD9CBAE), Color(0xFFBFA983))))
            .border(1.2.dp, Color(0xFF8C7344), RoundedCornerShape(6.dp))
            .testTag("transport_btn_play_pause")
            .clickable(onClick = onTogglePlayPause)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "REST",
                style = TabularMonospaceStyle.copy(
                    color = NordicBrassText.copy(alpha = if (!isPlaying) 1f else 0.55f),
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "PLAY",
                    style = TabularMonospaceStyle.copy(
                        color = if (isPlaying) Color(0xFFC04810) else NordicBrassText.copy(alpha = 0.6f),
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) NordicAccentOrange else Color(0xFF6B5E48))
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .align(Alignment.BottomCenter)
        ) {
            val slotY = size.height / 2f
            drawRoundRect(
                color = Color(0xFF1F1912),
                topLeft = Offset(0f, slotY - 3.dp.toPx()),
                size = Size(size.width, 6.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
            val thumbW = 18.dp.toPx()
            val thumbX = (size.width - thumbW) * thumbFrac
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFFB54414), Color(0xFFFF8F4A), Color(0xFFE46728), Color(0xFFB54414)),
                    startX = thumbX,
                    endX = thumbX + thumbW
                ),
                topLeft = Offset(thumbX, 0f),
                size = Size(thumbW, size.height),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
        }
    }
}

@Composable
private fun NordicBrassFlatButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Box(
        modifier = modifier
            .height(24.dp)
            .shadow(2.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFD8CBB0), Color(0xFFAFA082))))
            .border(0.8.dp, Color(0xFF7D6B4B), RoundedCornerShape(4.dp))
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TabularMonospaceStyle.copy(
                color = Color(0xFF2B2216),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
