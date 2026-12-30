package com.example.ui.turntables

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AlbumArtCacheManager
import com.example.audio.AudioTrack
import com.example.audio.PlayerUiState
import com.example.audio.rememberLazyAlbumArt
import com.example.ui.components.formatDurationMmSs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2

// Photorealistic cyan LCD color tokens
private val SmokeLcdCyan = Color(0xFF38BDF8)
private val SmokeLcdCyanDim = Color(0xFF0EA5E9)
private val SmokeLcdGlow = Shadow(
    color = Color(0xAA38BDF8),
    offset = Offset.Zero,
    blurRadius = 10f
)

// Percentage coordinates calibrated to the 16:10 bg_turntable.png platter well & gimbal socket
private const val PLATTER_CENTER_X_FRAC = 0.268f
private const val PLATTER_CENTER_Y_FRAC = 0.500f
private const val PLATTER_DIAMETER_H_FRAC = 0.815f
private const val DISC_LABEL_DIAMETER_FRAC = 0.335f

// Tonearm gimbal pivot calibrated to tonearm.png (175x1024) circular bearing center
private const val TONEARM_ASPECT_W_OVER_H = 175f / 1024f
private const val TONEARM_PIVOT_ORIGIN_X = 0.50f
private const val TONEARM_PIVOT_ORIGIN_Y = 0.222f
private const val TONEARM_HEIGHT_H_FRAC = 0.860f
private const val GIMBAL_MOUNT_X_FRAC = 0.556f
private const val GIMBAL_MOUNT_Y_FRAC = 0.215f

// Physical stylus swing angles mapping outer vinyl groove -> inner runout groove -> parked rest
private const val ARM_REST_ANGLE_DEG = -2f
private const val ARM_OUTER_GROOVE_DEG = 20f
private const val ARM_INNER_GROOVE_DEG = 46f

/**
 * Photorealistic Landscape Turntable UI ("FV-33 Smoke") built strictly via layered drawable assets:
 * - [R.drawable.bg_turntable]
 * - [R.drawable.vinyl_disc]
 * - [R.drawable.tonearm]
 * - [R.drawable.btn_metal]
 * - [R.drawable.btn_records_leather]
 */
@Composable
fun Fv33SmokeDeck(
    uiState: PlayerUiState,
    currentTrack: AudioTrack?,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSelectSpeedRpm: (Int) -> Unit,
    onLoadTrackParked: (AudioTrack) -> Unit,
    onOpenSettings: () -> Unit,
    onPollPositionMs: () -> Long,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Tracks whether a vinyl record is currently seated on the platter (supports long-press eject)
    var hasDiscOnPlatter by remember { mutableStateOf(currentTrack != null) }
    var isDrawerOpen by remember { mutableStateOf(false) }

    // Slide offset fraction of deck width: 0f = seated on platter, -1.25f = ejected off-screen left
    val discSlideFrac = remember { Animatable(if (currentTrack != null) 0f else -1.25f) }

    // Ensure platter loads cleanly if an external track appears while empty (e.g. Open With / first load)
    var lastLoadedTrackId by remember { mutableStateOf(currentTrack?.id) }
    LaunchedEffect(currentTrack?.id) {
        val incomingId = currentTrack?.id
        if (incomingId != null && incomingId != lastLoadedTrackId) {
            lastLoadedTrackId = incomingId
            hasDiscOnPlatter = true
            discSlideFrac.snapTo(-1.25f)
            discSlideFrac.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    val isEffectivelyPlaying = uiState.isPlaying && hasDiscOnPlatter

    // 120Hz zero-recomposition vinyl platter rotation clock synced with RPM speed
    val spinAngleProvider = rememberVinylSpinAngleProvider(
        isPlaying = isEffectivelyPlaying,
        speedRpm = uiState.effectsSpeedRpm,
        powerSavingEnabled = uiState.powerSavingEnabled
    )

    // Live track position polled locally so parent deck does not recompose on 450ms timer ticks
    val livePosMsState = rememberLiveTrackPositionMs(
        trackId = currentTrack?.id ?: 0L,
        isPlaying = isEffectivelyPlaying,
        initialPositionMs = uiState.currentPositionMs,
        seekGeneration = uiState.seekGeneration,
        onPollPositionMs = onPollPositionMs
    )

    val albumArt by rememberLazyAlbumArt(
        song = currentTrack,
        maxDimensionPx = AlbumArtCacheManager.MAIN_PLAYER_MAX_PX,
        enabled = true
    )

    // Manual drag override state for tonearm scrubbing
    var isDraggingTonearm by remember { mutableStateOf(false) }
    var dragArmAngleDeg by remember { mutableFloatStateOf(ARM_OUTER_GROOVE_DEG) }

    val progressFraction = if (hasDiscOnPlatter) {
        val duration = uiState.durationMs.coerceAtLeast(1L)
        (livePosMsState.value.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val targetArmAngleDeg = when {
        !hasDiscOnPlatter || !isEffectivelyPlaying -> ARM_REST_ANGLE_DEG
        else -> ARM_OUTER_GROOVE_DEG + (ARM_INNER_GROOVE_DEG - ARM_OUTER_GROOVE_DEG) * progressFraction
    }
    val animatedArmAngleState = animateFloatAsState(
        targetValue = targetArmAngleDeg,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "fv33TonearmAngle"
    )
    val armAngleProvider = remember {
        {
            if (isDraggingTonearm) dragArmAngleDeg else animatedArmAngleState.value
        }
    }

    val trackCode = remember(currentTrack, uiState.activeQueue) {
        if (!hasDiscOnPlatter || currentTrack == null) {
            "--"
        } else {
            val idx = uiState.activeQueue.indexOfFirst { it.id == currentTrack.id }
            if (idx >= 0) "A${idx + 1}" else "A1"
        }
    }
    val rpmLabel = when (uiState.effectsSpeedRpm) {
        33 -> "33⅓ RPM"
        78 -> "78 RPM"
        else -> "45 RPM"
    }
    val lcdStateText = when {
        !hasDiscOnPlatter || currentTrack == null -> "NO DISC"
        isEffectivelyPlaying -> "PLAY"
        else -> "STOP"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0D))
            .testTag("theme_deck_fv33_smoke"),
        contentAlignment = Alignment.Center
    ) {
        // Fixed 16:10 photorealistic chassis container scaled cleanly across landscape sizes
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 1.6f
            val deckModifier = if (containerRatio >= 1.6f) {
                Modifier.fillMaxHeight().aspectRatio(1.6f)
            } else {
                Modifier.fillMaxWidth().aspectRatio(1.6f)
            }

            BoxWithConstraints(
                modifier = deckModifier
                    .shadow(20.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
            ) {
                val deckW = maxWidth
                val deckH = maxHeight
                val deckWPx = with(density) { deckW.toPx().coerceAtLeast(1f) }
                val deckHPx = with(density) { deckH.toPx().coerceAtLeast(1f) }

                // Layer 1: Brushed dark gunmetal chassis background asset
                Image(
                    painter = painterResource(id = R.drawable.bg_turntable),
                    contentDescription = "FV-33 Smoke turntable chassis",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )

                // Layer 2: Vinyl Disc + Centered Circular Album Art + Metallic Spindle Dot
                val discDiameter = deckH * PLATTER_DIAMETER_H_FRAC
                val discLeft = deckW * PLATTER_CENTER_X_FRAC - discDiameter / 2f
                val discTop = deckH * PLATTER_CENTER_Y_FRAC - discDiameter / 2f

                Box(
                    modifier = Modifier
                        .size(discDiameter)
                        .offset(x = discLeft, y = discTop)
                        .graphicsLayer {
                            translationX = discSlideFrac.value * deckWPx
                            rotationZ = spinAngleProvider()
                            alpha = if (hasDiscOnPlatter || discSlideFrac.value > -1.2f) 1f else 0f
                        }
                        .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                        .pointerInput(isEffectivelyPlaying, hasDiscOnPlatter) {
                            detectTapGestures(
                                onLongPress = {
                                    // Strict eject condition: only allowed when playback is STOPPED
                                    if (!isEffectivelyPlaying && hasDiscOnPlatter) {
                                        if (uiState.hapticFeedbackEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        scope.launch {
                                            discSlideFrac.animateTo(
                                                targetValue = -1.25f,
                                                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                                            )
                                            hasDiscOnPlatter = false
                                        }
                                    }
                                }
                            )
                        }
                        .testTag("fv33_vinyl_disc"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.vinyl_disc),
                        contentDescription = if (hasDiscOnPlatter) "Vinyl record disc" else "Empty platter",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Circular album cover art centered on label rotating with vinyl disc
                    val labelSize = discDiameter * DISC_LABEL_DIAMETER_FRAC
                    Box(
                        modifier = Modifier
                            .size(labelSize)
                            .clip(CircleShape)
                            .background(Color(0xFF1A1B1F))
                            .border(1.dp, Color(0x66000000), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val currentArt = albumArt
                        if (currentArt != null) {
                            Image(
                                bitmap = currentArt,
                                contentDescription = currentTrack?.album ?: "Album artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        // Tiny realistic metallic center spindle cap
                        Box(
                            modifier = Modifier
                                .size(labelSize * 0.14f)
                                .shadow(3.dp, CircleShape)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFFF5F6F8), Color(0xFF9EA1A8), Color(0xFF3A3C42))
                                    )
                                )
                                .border(0.6.dp, Color(0xAA000000), CircleShape)
                        )
                    }
                }

                // Subtle hint overlay when platter is empty
                if (!hasDiscOnPlatter) {
                    Box(
                        modifier = Modifier
                            .size(discDiameter * 0.56f)
                            .offset(
                                x = deckW * PLATTER_CENTER_X_FRAC - discDiameter * 0.28f,
                                y = deckH * PLATTER_CENTER_Y_FRAC - discDiameter * 0.28f
                            )
                            .clickable { isDrawerOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "NO DISC\nTAP RECORDS",
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.5.sp,
                                color = SmokeLcdCyan.copy(alpha = 0.78f),
                                shadow = SmokeLcdGlow
                            )
                        )
                    }
                }

                // Layer 3: Right-Side Control Column (Recessed Cyan LCD + Hardware Metal Buttons)
                val panelLeft = deckW * 0.675f
                val panelTop = deckH * 0.105f
                val panelWidth = deckW * 0.280f
                val panelHeight = deckH * 0.790f

                Column(
                    modifier = Modifier
                        .offset(x = panelLeft, y = panelTop)
                        .size(width = panelWidth, height = panelHeight),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Recessed Dark LCD Display with Glowing Cyan Monospace Readout
                    Fv33SmokeLcdDisplay(
                        trackCode = trackCode,
                        title = if (hasDiscOnPlatter && currentTrack != null) {
                            currentTrack.title.uppercase()
                        } else {
                            "INSERT VINYL"
                        },
                        rpmLabel = rpmLabel,
                        stateLabel = lcdStateText,
                        hasDisc = hasDiscOnPlatter,
                        livePosMsState = livePosMsState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.32f)
                    )

                    // Row 1: A / B Buttons (Previous / Next track)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.14f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetalAssetButton(
                            label = "A",
                            subLabel = "PREV",
                            isActive = false,
                            enabled = true,
                            onClick = {
                                if (uiState.hapticFeedbackEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSkipPrevious()
                                if (!hasDiscOnPlatter && currentTrack != null) {
                                    hasDiscOnPlatter = true
                                    scope.launch {
                                        discSlideFrac.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessLow
                                            )
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            testTag = "fv33_btn_prev"
                        )
                        MetalAssetButton(
                            label = "B",
                            subLabel = "NEXT",
                            isActive = false,
                            enabled = true,
                            onClick = {
                                if (uiState.hapticFeedbackEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSkipNext()
                                if (!hasDiscOnPlatter && currentTrack != null) {
                                    hasDiscOnPlatter = true
                                    scope.launch {
                                        discSlideFrac.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessLow
                                            )
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            testTag = "fv33_btn_next"
                        )
                    }

                    // Row 2: 33⅓ / 45 / 78 RPM Speed Buttons (syncs vinyl spin + ExoPlayer speed & pitch)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.14f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            33 to "33⅓",
                            45 to "45",
                            78 to "78"
                        ).forEach { (rpm, label) ->
                            MetalAssetButton(
                                label = label,
                                subLabel = null,
                                isActive = uiState.effectsSpeedRpm == rpm,
                                enabled = true,
                                showLed = true,
                                onClick = {
                                    if (uiState.hapticFeedbackEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelectSpeedRpm(rpm)
                                },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                testTag = "fv33_btn_rpm_$rpm"
                            )
                        }
                    }

                    // Row 3: START · STOP Hardware Button (disabled when platter is empty)
                    MetalAssetButton(
                        label = "START · STOP",
                        subLabel = if (!hasDiscOnPlatter) "NO DISC" else if (isEffectivelyPlaying) "RUNNING" else "STANDBY",
                        isActive = isEffectivelyPlaying,
                        enabled = hasDiscOnPlatter && currentTrack != null,
                        showLed = true,
                        ledColor = if (isEffectivelyPlaying) Color(0xFFFF6B1A) else SmokeLcdCyan,
                        onClick = {
                            if (hasDiscOnPlatter && currentTrack != null) {
                                if (uiState.hapticFeedbackEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onTogglePlayPause()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.19f),
                        testTag = "transport_btn_play_pause"
                    )

                    // Row 4: SETTINGS Button
                    MetalAssetButton(
                        label = "SETTINGS",
                        subLabel = null,
                        isActive = false,
                        enabled = true,
                        onClick = {
                            if (uiState.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onOpenSettings()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.13f),
                        testTag = "nav_btn_settings"
                    )
                }

                // Layer 4: Interactive Gimbal Tonearm Asset (Auto Seek Bar + Manual Drag Gesture)
                val armHeight = deckH * TONEARM_HEIGHT_H_FRAC
                val armWidth = armHeight * TONEARM_ASPECT_W_OVER_H
                val armLeft = deckW * GIMBAL_MOUNT_X_FRAC - armWidth * TONEARM_PIVOT_ORIGIN_X
                val armTop = deckH * GIMBAL_MOUNT_Y_FRAC - armHeight * TONEARM_PIVOT_ORIGIN_Y

                val pivotAbsX = deckWPx * GIMBAL_MOUNT_X_FRAC
                val pivotAbsY = deckHPx * GIMBAL_MOUNT_Y_FRAC

                // Transparent interaction box sized around tonearm for effortless finger dragging
                Box(
                    modifier = Modifier
                        .size(width = armWidth * 1.4f, height = armHeight)
                        .offset(x = armLeft - armWidth * 0.2f, y = armTop)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(TONEARM_PIVOT_ORIGIN_X, TONEARM_PIVOT_ORIGIN_Y)
                            rotationZ = armAngleProvider()
                        }
                        .pointerInput(hasDiscOnPlatter) {
                            if (!hasDiscOnPlatter) return@pointerInput
                            detectDragGestures(
                                onDragStart = {
                                    isDraggingTonearm = true
                                    dragArmAngleDeg = animatedArmAngleState.value
                                },
                                onDragEnd = {
                                    val fraction = ((dragArmAngleDeg - ARM_OUTER_GROOVE_DEG) /
                                        (ARM_INNER_GROOVE_DEG - ARM_OUTER_GROOVE_DEG))
                                        .coerceIn(0f, 1f)
                                    onSeekFraction(fraction)
                                    isDraggingTonearm = false
                                },
                                onDragCancel = {
                                    isDraggingTonearm = false
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    // Convert horizontal/diagonal pointer displacement relative to pivot into arm rotation
                                    val localX = change.position.x
                                    val localY = change.position.y
                                    val approxDeckX = pivotAbsX + (localX - (size.width * 0.5f))
                                    val approxDeckY = pivotAbsY + (localY - (size.height * TONEARM_PIVOT_ORIGIN_Y))
                                    val dx = pivotAbsX - approxDeckX
                                    val dy = (approxDeckY - pivotAbsY).coerceAtLeast(24f)
                                    val rawDeg = (atan2(dx.toDouble(), dy.toDouble()) * 180.0 / PI).toFloat()
                                    val deltaStep = (-dragAmount.x * 0.14f)
                                    val candidate = if (rawDeg.isFinite()) {
                                        (dragArmAngleDeg + deltaStep).coerceIn(ARM_OUTER_GROOVE_DEG, ARM_INNER_GROOVE_DEG)
                                    } else {
                                        dragArmAngleDeg
                                    }
                                    dragArmAngleDeg = candidate
                                    val liveFrac = ((candidate - ARM_OUTER_GROOVE_DEG) /
                                        (ARM_INNER_GROOVE_DEG - ARM_OUTER_GROOVE_DEG))
                                        .coerceIn(0f, 1f)
                                    onSeekFraction(liveFrac)
                                }
                            )
                        }
                        .testTag("fv33_tonearm"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.tonearm),
                        contentDescription = "Interactive tonearm seek bar",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = armWidth, height = armHeight)
                    )
                }

                // Layer 5: Vertical Stitched Leather RECORDS Tab along the left edge
                val tabWidth = (deckW * 0.048f).coerceAtLeast(28.dp)
                val tabHeight = deckH * 0.34f
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .minimumInteractiveComponentSize()
                        .size(width = tabWidth, height = tabHeight)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Open records library drawer"
                        }
                        .testTag("fv33_leather_records_tab")
                        .clickable {
                            if (uiState.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            isDrawerOpen = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.btn_records_leather),
                        contentDescription = "Leather records tab",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "RECORDS",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFF0DCC2),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.2.sp,
                            shadow = Shadow(color = Color(0xAA000000), offset = Offset(0f, 1f), blurRadius = 2f)
                        ),
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(
                                    constraints.copy(
                                        minWidth = 0,
                                        maxWidth = constraints.maxHeight.coerceAtLeast(1),
                                        minHeight = 0,
                                        maxHeight = constraints.maxWidth.coerceAtLeast(1)
                                    )
                                )
                                layout(placeable.height, placeable.width) {
                                    placeable.place(
                                        x = (placeable.height - placeable.width) / 2,
                                        y = (placeable.width - placeable.height) / 2
                                    )
                                }
                            }
                            .graphicsLayer { rotationZ = -90f }
                    )
                }

                // Layer 6: Sliding Records Library Drawer
                AnimatedVisibility(
                    visible = isDrawerOpen,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(160))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x88000000))
                            .clickable { isDrawerOpen = false }
                    )
                }
                AnimatedVisibility(
                    visible = isDrawerOpen,
                    enter = slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(260, easing = FastOutSlowInEasing)),
                    exit = slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    RecordsSlidingDrawer(
                        tracks = uiState.allTracks,
                        activeTrackId = if (hasDiscOnPlatter) currentTrack?.id else null,
                        onClose = { isDrawerOpen = false },
                        onSelectRecord = { track ->
                            if (uiState.hapticFeedbackEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            isDrawerOpen = false
                            lastLoadedTrackId = track.id
                            onLoadTrackParked(track)
                            scope.launch {
                                hasDiscOnPlatter = true
                                discSlideFrac.snapTo(-1.25f)
                                delay(40L)
                                discSlideFrac.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessLow
                                    )
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .width((deckW * 0.44f).coerceIn(220.dp, 360.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun Fv33SmokeLcdDisplay(
    trackCode: String,
    title: String,
    rpmLabel: String,
    stateLabel: String,
    hasDisc: Boolean,
    livePosMsState: State<Long>,
    modifier: Modifier = Modifier
) {
    val livePosMs by livePosMsState
    val timerText = if (hasDisc) formatDurationMmSs(livePosMs) else "--:--"

    Box(
        modifier = modifier
            .shadow(insetShadowElevation(), RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF050C12))
            .border(1.5.dp, Color(0xFF23272E), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("fv33_lcd_display")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trackCode,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        color = SmokeLcdCyan,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        shadow = SmokeLcdGlow
                    )
                )
                Text(
                    text = timerText,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        color = SmokeLcdCyan,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        shadow = SmokeLcdGlow
                    )
                )
            }
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    color = SmokeLcdCyan.copy(alpha = 0.94f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.7.sp,
                    shadow = SmokeLcdGlow
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = rpmLabel,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        color = SmokeLcdCyanDim,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        shadow = SmokeLcdGlow
                    )
                )
                Text(
                    text = stateLabel,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        color = if (stateLabel == "PLAY") SmokeLcdCyan else SmokeLcdCyan.copy(alpha = 0.70f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                        shadow = SmokeLcdGlow
                    )
                )
            }
        }
    }
}

private fun insetShadowElevation() = 2.dp

@Composable
private fun MetalAssetButton(
    label: String,
    subLabel: String?,
    isActive: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLed: Boolean = false,
    ledColor: Color = SmokeLcdCyan,
    testTag: String? = null
) {
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else 0.44f)
            .shadow(if (isActive) 6.dp else 3.dp, shape)
            .clip(shape)
            .border(
                width = if (isActive) 1.4.dp else 0.8.dp,
                color = if (isActive) ledColor.copy(alpha = 0.88f) else Color(0xFF45484F),
                shape = shape
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.btn_metal),
            contentDescription = label,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )
        if (isActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ledColor.copy(alpha = 0.14f))
            )
        }
        if (showLed) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (isActive) ledColor else Color(0xFF2B2D33))
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    color = if (isActive) ledColor else Color(0xFFE7E9EE),
                    fontSize = if (label.length > 6) 10.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    shadow = if (isActive) Shadow(ledColor.copy(alpha = 0.7f), Offset.Zero, 6f) else Shadow(Color.Black, Offset(0f, 1f), 2f)
                )
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    maxLines = 1,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        color = if (isActive) ledColor.copy(alpha = 0.9f) else Color(0xFF9EA2AB),
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun RecordsSlidingDrawer(
    tracks: List<AudioTrack>,
    activeTrackId: Long?,
    onClose: () -> Unit,
    onSelectRecord: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .shadow(18.dp)
            .background(Color(0xF2121316))
            .border(width = 1.dp, color = Color(0xFF2C2F36))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("fv33_records_drawer")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "RECORDS (${tracks.size})",
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    color = SmokeLcdCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    shadow = SmokeLcdGlow
                )
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("fv33_drawer_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close records drawer",
                    tint = Color(0xFFC5C9D1)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (tracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "NO TRACKS IN LIBRARY",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF888D96),
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(
                    items = tracks,
                    key = { _, track -> track.id }
                ) { _, track ->
                    RecordSleeveRow(
                        track = track,
                        isLoaded = track.id == activeTrackId,
                        onClick = { onSelectRecord(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordSleeveRow(
    track: AudioTrack,
    isLoaded: Boolean,
    onClick: () -> Unit
) {
    val coverBitmap by rememberLazyAlbumArt(
        song = track,
        maxDimensionPx = 160,
        enabled = true
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (isLoaded) Color(0xFF162531) else Color(0xFF1B1C20))
            .border(
                width = if (isLoaded) 1.dp else 0.7.dp,
                color = if (isLoaded) SmokeLcdCyan else Color(0xFF2D3037),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mini vinyl sleeve + peeking record disc thumbnail
        Box(
            modifier = Modifier.size(width = 52.dp, height = 40.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Image(
                painter = painterResource(id = R.drawable.vinyl_disc),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(36.dp)
                    .align(Alignment.CenterEnd)
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .shadow(4.dp, RoundedCornerShape(3.dp))
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF25272E))
                    .border(0.6.dp, Color(0xFF42464F), RoundedCornerShape(3.dp))
            ) {
                val currentCover = coverBitmap
                if (currentCover != null) {
                    Image(
                        bitmap = currentCover,
                        contentDescription = track.album,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    color = if (isLoaded) SmokeLcdCyan else Color(0xFFEBEDF2),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = track.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF9196A0),
                    fontSize = 9.5.sp
                )
            )
        }
    }
}
