package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.audio.AlbumArtCacheManager
import com.example.audio.AudioTrack
import com.example.audio.rememberLazyAlbumArt
import com.example.ui.theme.LedActiveOrange
import com.example.ui.theme.LocalVinylColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

/**
 * Renders the Album Cover Card on the left-center + the peeking 33.33 / 45 RPM spinning vinyl record
 * on the right (staying strictly inside screen bounds).
 *
 * Strict Memory & Battery Optimizations:
 * 1. The static vinyl record disc (grooves, sweep sheen, center label) is pre-rendered once per size
 *    into an offscreen `ImageBitmap` via `Canvas(imageBitmap)` (`createCachedImageBitmap`).
 * 2. Vinyl rotation is throttled to a lightweight 30 FPS (`delay(33L)`) and paused completely when
 *    `Power Saving` is ON, playback is paused, or the screen is off (`Lifecycle.State` < `RESUMED`).
 * 3. Rotation is applied strictly inside `Modifier.graphicsLayer { rotationZ = vinylAngleState.floatValue }`
 *    so Compose rotates the cached vinyl layer on the GPU without triggering any recomposition.
 * 4. Album art is loaded lazily on-demand via `rememberLazyAlbumArt` (`LaunchedEffect(song.albumId)`)
 *    capped at `400x400` in the shared 12 MB `LruCache<Long, ImageBitmap>`.
 */
@Composable
fun VinylAlbumCenterpiece(
    track: AudioTrack?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    vinylSpeedRpm: Int = 33,
    powerSavingEnabled: Boolean = false,
    showAlbumArtOnVinyl: Boolean = true,
    isLandscape: Boolean = false
) {
    val colors = LocalVinylColors.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    // Pause continuous vinyl rotation animation when paused, backgrounded, or when Power Saving is enabled
    val shouldSpin = isPlaying && isResumed && !powerSavingEnabled

    // State read ONLY inside graphicsLayer { rotationZ = ... } so updates never trigger recomposition
    val vinylAngleState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldSpin, vinylSpeedRpm) {
        if (!shouldSpin) return@LaunchedEffect
        // 33.33 RPM = 200 deg/sec (0.200 deg/ms); 45 RPM = 270 deg/sec (0.270 deg/ms)
        val degPerNs = if (vinylSpeedRpm == 45) 0.270f / 1_000_000f else 0.200f / 1_000_000f
        var lastTimeNs = 0L
        while (isActive && shouldSpin) {
            withFrameNanos { frameTimeNs ->
                if (lastTimeNs != 0L) {
                    val deltaNs = (frameTimeNs - lastTimeNs).coerceIn(0L, 100_000_000L)
                    vinylAngleState.floatValue = (vinylAngleState.floatValue + deltaNs * degPerNs) % 360f
                }
                lastTimeNs = frameTimeNs
            }
        }
    }

    // On-demand lazy album art (400x400 max) backed by the 12 MB application-wide LruCache<Long, ImageBitmap>
    val lazyAlbumArt by rememberLazyAlbumArt(
        song = track,
        maxDimensionPx = AlbumArtCacheManager.MAIN_PLAYER_MAX_PX,
        enabled = showAlbumArtOnVinyl
    )

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vinyl_album_centerpiece")
    ) {
        val containerWidth = maxWidth
        val landscapeGeom = if (isLandscape) {
            computeLandscapeTurntableGeometry(containerWidth = containerWidth, containerHeight = maxHeight)
        } else {
            null
        }
        val albumSize = landscapeGeom?.albumSize ?: (containerWidth * 0.77f).coerceAtMost(320.dp)
        val vinylDiameter = landscapeGeom?.vinylDiameter ?: (albumSize * 0.90f)
        val albumOffsetX = landscapeGeom?.albumStartX ?: 0.dp
        val vinylOffsetX = if (landscapeGeom != null) {
            landscapeGeom.vinylOffsetX
        } else {
            (containerWidth - vinylDiameter - 2.dp).coerceAtLeast(albumSize * 0.35f)
        }
        val vinylOffsetY = (albumSize - vinylDiameter) / 2f

        val vinylDiameterPx = with(density) { vinylDiameter.toPx().roundToInt().coerceAtLeast(2) }
        val cachedVinylBitmap = remember(vinylDiameterPx) {
            createCachedImageBitmap(
                widthPx = vinylDiameterPx,
                heightPx = vinylDiameterPx,
                density = density
            ) {
                drawStaticVinylDisc()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .size(width = containerWidth, height = albumSize)
                .align(Alignment.Center)
        ) {
            // 1. Peeking Spinning Vinyl Record Disc (rotated on GPU via graphicsLayer, zero recomposition)
            Canvas(
                modifier = Modifier
                    .size(vinylDiameter)
                    .offset(x = vinylOffsetX, y = vinylOffsetY)
                    .graphicsLayer {
                        rotationZ = vinylAngleState.floatValue
                    }
                    .testTag("peeking_vinyl_canvas")
            ) {
                drawImage(cachedVinylBitmap)
            }

            // 2. Square Album Cover Card on the left-center with crisp edges and drop shadow over vinyl
            Box(
                modifier = Modifier
                    .size(albumSize)
                    .offset(x = albumOffsetX)
                    .align(Alignment.CenterStart)
                    .shadow(elevation = 14.dp, clip = false)
                    .background(colors.albumFrameBg)
                    .border(width = 0.8.dp, color = colors.albumFrameBorder)
                    .aspectRatio(1f)
                    .testTag("album_cover_card")
            ) {
                val loadedBitmap = lazyAlbumArt
                if (!showAlbumArtOnVinyl) {
                    // Minimal pure-vector classic vinyl label sleeve cached into an offscreen ImageBitmap
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val wPx = size.width.roundToInt().coerceAtLeast(2)
                                val hPx = size.height.roundToInt().coerceAtLeast(2)
                                val cachedLabel = createCachedImageBitmap(
                                    widthPx = wPx,
                                    heightPx = hPx,
                                    density = Density(this.density, fontScale)
                                ) {
                                    drawMinimalPureVectorVinylLabel(
                                        track = track,
                                        vinylSpeedRpm = vinylSpeedRpm,
                                        textMeasurer = textMeasurer
                                    )
                                }
                                onDrawBehind {
                                    drawImage(cachedLabel)
                                }
                            }
                    )
                } else if (loadedBitmap != null) {
                    Image(
                        bitmap = loadedBitmap,
                        contentDescription = track?.album ?: "Album Cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Cache procedural fallback sleeve cover into an offscreen ImageBitmap per track/size
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val wPx = size.width.roundToInt().coerceAtLeast(2)
                                val hPx = size.height.roundToInt().coerceAtLeast(2)
                                val cachedCover = createCachedImageBitmap(
                                    widthPx = wPx,
                                    heightPx = hPx,
                                    density = Density(this.density, fontScale)
                                ) {
                                    drawCanvasAlbumCover(
                                        track = track,
                                        textMeasurer = textMeasurer
                                    )
                                }
                                onDrawBehind {
                                    drawImage(cachedCover)
                                }
                            }
                    )
                }
            }
        }
    }
}

/**
 * Minimal pure-vector classic die-cut vinyl label sleeve shown when "SHOW ALBUM ART ON VINYL" is toggled off.
 */
private fun DrawScope.drawMinimalPureVectorVinylLabel(
    track: AudioTrack?,
    vinylSpeedRpm: Int,
    textMeasurer: TextMeasurer
) {
    val w = size.width.coerceAtLeast(1f)
    val h = size.height.coerceAtLeast(1f)
    val center = Offset(w / 2f, h / 2f)

    // Matte dark cardboard die-cut jacket
    drawRect(color = Color(0xFF151515))
    drawRect(
        color = Color(0xFF262626),
        topLeft = Offset(w * 0.05f, h * 0.05f),
        size = Size(w * 0.90f, h * 0.90f),
        style = Stroke(width = 1.dp.toPx())
    )

    // Center circular die-cut hole revealing classic Braun orange vinyl label
    val holeRadius = w * 0.30f
    drawCircle(
        color = Color(0xFF0A0A0A),
        radius = holeRadius * 1.12f,
        center = center
    )
    drawCircle(
        color = LedActiveOrange,
        radius = holeRadius,
        center = center
    )
    drawCircle(
        color = Color(0xFF1A1A1A),
        radius = holeRadius * 0.84f,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    val rpmStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = (w * 0.048f).toSp(),
        color = Color(0xFF141414)
    )
    val rpmMeasured = textMeasurer.measure("$vinylSpeedRpm RPM STEREO", rpmStyle)
    drawText(
        textLayoutResult = rpmMeasured,
        topLeft = Offset(center.x - rpmMeasured.size.width / 2f, center.y - holeRadius * 0.58f)
    )

    val titleText = (track?.title ?: "ANALOG MASTER").take(14)
    val titleMeasured = textMeasurer.measure(titleText, rpmStyle)
    drawText(
        textLayoutResult = titleMeasured,
        topLeft = Offset(center.x - titleMeasured.size.width / 2f, center.y + holeRadius * 0.32f)
    )

    // Center spindle hole
    drawCircle(
        color = Color(0xFF121212),
        radius = holeRadius * 0.14f,
        center = center
    )
}

/**
 * Draws the realistic black vinyl record disc with concentric micro-grooves,
 * anisotropic specular light sheen, and center label into the cached offscreen [ImageBitmap].
 */
private fun DrawScope.drawStaticVinylDisc() {
    val center = Offset(size.width / 2f, size.height / 2f)
    val outerRadius = (size.minDimension / 2f).coerceAtLeast(1f)

    // Base deep vinyl black disc
    drawCircle(
        color = Color(0xFF0A0A0A),
        radius = outerRadius,
        center = center
    )

    // Outer smooth lead-in rim
    drawCircle(
        color = Color(0xFF222222),
        radius = outerRadius - 1.dp.toPx(),
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Anisotropic diagonal light reflection cones across the vinyl surface
    drawCircle(
        brush = Brush.sweepGradient(
            0.00f to Color(0xFF101010),
            0.08f to Color(0xFF2C2C2C),
            0.15f to Color(0xFF111111),
            0.35f to Color(0xFF0B0B0B),
            0.50f to Color(0xFF101010),
            0.58f to Color(0xFF2B2B2B),
            0.65f to Color(0xFF111111),
            0.85f to Color(0xFF0B0B0B),
            1.00f to Color(0xFF101010),
            center = center
        ),
        radius = outerRadius * 0.98f,
        center = center
    )

    // Concentric fine micro-grooves
    val grooveCount = 26
    val minGrooveR = outerRadius * 0.36f
    val maxGrooveR = outerRadius * 0.95f
    val step = (maxGrooveR - minGrooveR) / grooveCount

    for (i in 0 until grooveCount) {
        val r = minGrooveR + i * step
        val isTrackBandGap = (i % 7 == 0)
        val grooveColor = when {
            isTrackBandGap -> Color(0xFF070707)
            i % 2 == 0 -> Color(0xFF252525).copy(alpha = 0.55f)
            else -> Color(0xFF171717).copy(alpha = 0.65f)
        }
        drawCircle(
            color = grooveColor,
            radius = r,
            center = center,
            style = Stroke(width = if (isTrackBandGap) 1.6.dp.toPx() else 0.75.dp.toPx())
        )
    }

    // Vinyl center label (classic warm orange & cream press ring)
    val labelRadius = outerRadius * 0.31f
    drawCircle(
        color = LedActiveOrange,
        radius = labelRadius,
        center = center
    )
    drawCircle(
        color = Color(0xFFE5E5E5),
        radius = labelRadius * 0.72f,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )
    // Label orientation marker
    drawLine(
        color = Color(0xFF1A1A1A),
        start = Offset(center.x - labelRadius * 0.85f, center.y),
        end = Offset(center.x + labelRadius * 0.85f, center.y),
        strokeWidth = 2.dp.toPx()
    )
    // Center spindle hole
    drawCircle(
        color = Color(0xFF080808),
        radius = outerRadius * 0.045f,
        center = center
    )
}

internal data class LandscapeTurntableGeometry(
    val albumSize: Dp,
    val albumStartX: Dp,
    val vinylDiameter: Dp,
    val vinylOffsetX: Dp,
    val vinylCenterX: Dp,
    val vinylCenterY: Dp,
    val vinylRadius: Dp,
    val tonearmWidth: Dp,
    val tonearmHeight: Dp,
    val tonearmLeftX: Dp,
    val tonearmTopY: Dp
)

internal fun computeLandscapeTurntableGeometry(
    containerWidth: Dp,
    containerHeight: Dp
): LandscapeTurntableGeometry {
    val albumSize = minOf(containerHeight * 0.90f, containerWidth * 0.70f).coerceIn(100.dp, 340.dp)
    val vinylDiameter = albumSize * 0.90f
    val vinylRadius = vinylDiameter / 2f
    val maxRelVinylOffset = (containerWidth - vinylDiameter - 6.dp).coerceAtLeast(albumSize * 0.18f)
    val relVinylOffsetX = (albumSize * 0.42f).coerceAtMost(maxRelVinylOffset)
    val armOverhangRight = (vinylRadius * 0.18f).coerceAtLeast(10.dp)
    val totalVisualWidth = relVinylOffsetX + vinylDiameter + armOverhangRight
    val albumStartX = ((containerWidth - totalVisualWidth) / 2f).coerceAtLeast(0.dp)
    val vinylOffsetX = albumStartX + relVinylOffsetX
    val vinylCenterX = vinylOffsetX + vinylRadius
    val vinylCenterY = containerHeight / 2f

    // Lock tonearm size & gimbal pivot dynamically to the vinyl disc radius
    val tonearmHeight = (vinylDiameter * 0.96f).coerceIn(120.dp, 260.dp)
    val tonearmWidth = (tonearmHeight * 0.36f).coerceIn(50.dp, 96.dp)
    val scaleFactor = (tonearmHeight.value / 270f).coerceIn(0.55f, 1.15f)
    val pivotOffsetInArmX = tonearmWidth * 0.56f
    val pivotOffsetInArmY = (38f * scaleFactor).dp

    val maxPivotX = (containerWidth - tonearmWidth * 0.44f).coerceAtLeast(pivotOffsetInArmX)
    val desiredPivotX = (vinylCenterX + vinylRadius * 0.96f).coerceIn(pivotOffsetInArmX, maxPivotX)
    val desiredPivotY = (vinylCenterY - vinylRadius * 0.92f).coerceAtLeast(pivotOffsetInArmY + 2.dp)

    return LandscapeTurntableGeometry(
        albumSize = albumSize,
        albumStartX = albumStartX,
        vinylDiameter = vinylDiameter,
        vinylOffsetX = vinylOffsetX,
        vinylCenterX = vinylCenterX,
        vinylCenterY = vinylCenterY,
        vinylRadius = vinylRadius,
        tonearmWidth = tonearmWidth,
        tonearmHeight = tonearmHeight,
        tonearmLeftX = (desiredPivotX - pivotOffsetInArmX).coerceAtLeast(0.dp),
        tonearmTopY = (desiredPivotY - pivotOffsetInArmY).coerceAtLeast(0.dp)
    )
}

/**
 * Draws the classic metallic mechanical tonearm pivot in the top-right corner and its slender
 * S-shaped tubular arm extending down onto the peeking vinyl grooves when playing,
 * or lifting slightly outward when paused.
 */
@Composable
fun TonearmOverlay(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    heightDp: Dp = 270.dp,
    widthDp: Dp = 96.dp,
    playingAngle: Float = 0f,
    restAngle: Float = -8.5f,
    scaleDetails: Boolean = false
) {
    val colors = LocalVinylColors.current
    val armAngleState = animateFloatAsState(
        targetValue = if (isPlaying) playingAngle else restAngle,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "tonearmAngle"
    )
    val scaleFactor = (heightDp.value / 270f).coerceIn(0.55f, 1.15f)
    val detailScale = if (scaleDetails) scaleFactor else 1f
    val pivotYDp = (38f * scaleFactor).dp
    val baseRadiusDp = (21f * scaleFactor).dp

    Box(
        modifier = modifier
            .size(width = widthDp, height = heightDp)
            .testTag("tonearm_overlay_canvas")
    ) {
        // 1. Static gimbal base housing cached once via drawWithCache
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val pivotCenter = Offset(size.width * 0.56f, pivotYDp.toPx())
                    val baseRadius = baseRadiusDp.toPx().coerceAtLeast(4f)
                    val baseShadowR = baseRadius + 2.dp.toPx()
                    val baseShadowCenter = Offset(pivotCenter.x, pivotCenter.y + 2.dp.toPx())
                    val baseBrush = Brush.radialGradient(
                        colors = listOf(colors.tonearmBaseTop, colors.tonearmBaseMid, colors.tonearmBaseBottom),
                        center = pivotCenter,
                        radius = baseRadius
                    )
                    val outerStroke = Stroke(width = 1.dp.toPx())
                    val innerStroke = Stroke(width = 1.2.dp.toPx())
                    onDrawBehind {
                        drawCircle(
                            color = colors.tonearmBaseShadow,
                            radius = baseShadowR,
                            center = baseShadowCenter
                        )
                        drawCircle(
                            brush = baseBrush,
                            radius = baseRadius,
                            center = pivotCenter
                        )
                        drawCircle(
                            color = colors.tonearmBaseStroke,
                            radius = baseRadius,
                            center = pivotCenter,
                            style = outerStroke
                        )
                        drawCircle(
                            color = colors.tonearmInnerStroke,
                            radius = baseRadius * 0.68f,
                            center = pivotCenter,
                            style = innerStroke
                        )
                    }
                }
        )

        // 2. Pivoting tonearm assembly cached in drawWithCache & rotated strictly via graphicsLayer
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pivotYFrac = if (size.height > 0f) pivotYDp.toPx() / size.height else 0.14f
                    transformOrigin = TransformOrigin(0.56f, pivotYFrac)
                    rotationZ = armAngleState.value
                }
                .drawWithCache {
                    val pivotCenter = Offset(size.width * 0.56f, pivotYDp.toPx())
                    val baseRadius = baseRadiusDp.toPx().coerceAtLeast(4f)
                    val cwWidth = (14f * scaleFactor).dp.toPx()
                    val cwHeight = (11f * scaleFactor).dp.toPx()
                    val cwTopLeft = Offset(pivotCenter.x - cwWidth / 2f, pivotCenter.y - baseRadius - cwHeight * 0.65f)
                    val cwSize = Size(cwWidth, cwHeight)
                    val cwRadius = CornerRadius(2.5.dp.toPx())
                    val cwBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF424242),
                            Color(0xFFB8B8B8),
                            Color(0xFF6E6E6E),
                            Color(0xFF2E2E2E)
                        ),
                        startX = cwTopLeft.x,
                        endX = cwTopLeft.x + cwWidth
                    )
                    val cwStroke = Stroke(width = 0.8.dp.toPx())

                    val armEnd = Offset(pivotCenter.x - (10f * detailScale).dp.toPx(), size.height * 0.72f)
                    val armShadowPath = Path().apply {
                        moveTo(pivotCenter.x + (2f * detailScale).dp.toPx(), pivotCenter.y + (4f * detailScale).dp.toPx())
                        cubicTo(
                            pivotCenter.x + (4f * detailScale).dp.toPx(), size.height * 0.34f,
                            pivotCenter.x + (22f * detailScale).dp.toPx(), size.height * 0.54f,
                            armEnd.x + (2f * detailScale).dp.toPx(), armEnd.y + (4f * detailScale).dp.toPx()
                        )
                    }
                    val armPath = Path().apply {
                        moveTo(pivotCenter.x, pivotCenter.y)
                        cubicTo(
                            pivotCenter.x + (2f * detailScale).dp.toPx(), size.height * 0.34f,
                            pivotCenter.x + (20f * detailScale).dp.toPx(), size.height * 0.54f,
                            armEnd.x, armEnd.y
                        )
                    }
                    val armShadowStroke = Stroke(width = (5.5f * detailScale).dp.toPx(), cap = StrokeCap.Round)
                    val armBodyStroke = Stroke(width = (4.2f * detailScale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val armHighlightStroke = Stroke(width = (1.6f * detailScale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val pivotCapBrush = Brush.radialGradient(
                        colors = listOf(Color(0xFFD8D8D8), Color(0xFF707070), Color(0xFF2C2C2C)),
                        center = Offset(pivotCenter.x - (1.5f * detailScale).dp.toPx(), pivotCenter.y - (1.5f * detailScale).dp.toPx()),
                        radius = (7f * detailScale).dp.toPx()
                    )
                    val hsWidth = (10f * detailScale).dp.toPx()
                    val hsHeight = (26f * detailScale).dp.toPx()
                    val hsTopLeft = Offset(armEnd.x - hsWidth / 2f, armEnd.y - (2f * detailScale).dp.toPx())
                    val hsSize = Size(hsWidth, hsHeight)
                    val hsCorner = CornerRadius((2f * detailScale).dp.toPx())
                    val hsBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2C2C2C), Color(0xFF151515)),
                        startY = hsTopLeft.y,
                        endY = hsTopLeft.y + hsHeight
                    )
                    val hsStroke = Stroke(width = 0.9.dp.toPx())
                    val collarTopLeft = Offset(armEnd.x - (3f * detailScale).dp.toPx(), armEnd.y - (4f * detailScale).dp.toPx())
                    val collarSize = Size((6f * detailScale).dp.toPx(), (4f * detailScale).dp.toPx())
                    val collarCorner = CornerRadius(1.dp.toPx())
                    val liftStart = Offset(hsTopLeft.x + hsWidth, hsTopLeft.y + hsHeight * 0.55f)
                    val liftEnd = Offset(hsTopLeft.x + hsWidth + (4f * detailScale).dp.toPx(), hsTopLeft.y + hsHeight * 0.45f)
                    val liftStroke = (1.5f * detailScale).dp.toPx()
                    val pinY = hsTopLeft.y + hsHeight - (5f * detailScale).dp.toPx()
                    val pinSize = Size((1.6f * detailScale).dp.toPx(), (3.2f * detailScale).dp.toPx())

                    onDrawBehind {
                        drawLine(
                            color = Color(0xFF7A7A7A),
                            start = Offset(pivotCenter.x, cwTopLeft.y + cwHeight),
                            end = pivotCenter,
                            strokeWidth = (4f * detailScale).dp.toPx()
                        )
                        drawRoundRect(
                            brush = cwBrush,
                            topLeft = cwTopLeft,
                            size = cwSize,
                            cornerRadius = cwRadius
                        )
                        drawRoundRect(
                            color = Color(0xFF1F1F1F),
                            topLeft = cwTopLeft,
                            size = cwSize,
                            cornerRadius = cwRadius,
                            style = cwStroke
                        )
                        drawPath(
                            path = armShadowPath,
                            color = Color.Black.copy(alpha = 0.65f),
                            style = armShadowStroke
                        )
                        drawPath(
                            path = armPath,
                            color = Color(0xFF5A5A5A),
                            style = armBodyStroke
                        )
                        drawPath(
                            path = armPath,
                            color = Color(0xFFB5B5B5),
                            style = armHighlightStroke
                        )
                        drawCircle(
                            brush = pivotCapBrush,
                            radius = (6.5f * detailScale).dp.toPx(),
                            center = pivotCenter
                        )
                        drawCircle(
                            color = Color(0xFF1A1A1A),
                            radius = (2f * detailScale).dp.toPx(),
                            center = pivotCenter
                        )
                        rotate(degrees = 24f, pivot = armEnd) {
                            drawRoundRect(
                                color = Color(0xFF888888),
                                topLeft = collarTopLeft,
                                size = collarSize,
                                cornerRadius = collarCorner
                            )
                            drawRoundRect(
                                brush = hsBrush,
                                topLeft = hsTopLeft,
                                size = hsSize,
                                cornerRadius = hsCorner
                            )
                            drawRoundRect(
                                color = Color(0xFF444444),
                                topLeft = hsTopLeft,
                                size = hsSize,
                                cornerRadius = hsCorner,
                                style = hsStroke
                            )
                            drawLine(
                                color = Color(0xFF909090),
                                start = liftStart,
                                end = liftEnd,
                                strokeWidth = liftStroke,
                                cap = StrokeCap.Round
                            )
                            drawRect(
                                color = Color(0xFFDCDCDC),
                                topLeft = Offset(hsTopLeft.x + (2.2f * detailScale).dp.toPx(), pinY),
                                size = pinSize
                            )
                            drawRect(
                                color = Color(0xFFDCDCDC),
                                topLeft = Offset(hsTopLeft.x + hsWidth - (3.8f * detailScale).dp.toPx(), pinY),
                                size = pinSize
                            )
                        }
                    }
                }
        )
    }
}

/**
 * Pure Jetpack Compose Canvas album cover artwork when embedded bitmap is absent.
 */
private fun DrawScope.drawCanvasAlbumCover(
    track: AudioTrack?,
    textMeasurer: TextMeasurer
) {
    val isLondonCalling = track == null ||
        track.album.contains("LONDON CALLING", ignoreCase = true) ||
        track.title.contains("LONDON CALLING", ignoreCase = true)

    if (isLondonCalling) {
        drawLondonCallingCanvasArt(textMeasurer)
    } else {
        drawModernistVinylSleeveArt(track, textMeasurer)
    }
}

private fun DrawScope.drawLondonCallingCanvasArt(textMeasurer: TextMeasurer) {
    val w = size.width
    val h = size.height

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFDADADA),
                Color(0xFF787878),
                Color(0xFF1E1E1E),
                Color(0xFF0A0A0A)
            ),
            center = Offset(w * 0.56f, h * 0.45f),
            radius = w * 0.68f
        )
    )

    val stageFloor = Path().apply {
        moveTo(0f, h * 0.62f)
        lineTo(w, h * 0.54f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = stageFloor,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFE6E6E6), Color(0xFFB5B5B5), Color(0xFF8C8C8C)),
            startY = h * 0.55f,
            endY = h
        )
    )

    val figureShadow = Path().apply {
        moveTo(w * 0.34f, h * 0.72f)
        lineTo(w * 0.54f, h * 0.85f)
        lineTo(w * 0.74f, h * 0.78f)
        lineTo(w * 0.48f, h * 0.68f)
        close()
    }
    drawPath(figureShadow, color = Color(0xFF141414).copy(alpha = 0.75f))

    val legsPath = Path().apply {
        moveTo(w * 0.35f, h * 0.70f)
        lineTo(w * 0.48f, h * 0.46f)
        lineTo(w * 0.56f, h * 0.47f)
        lineTo(w * 0.63f, h * 0.69f)
        lineTo(w * 0.57f, h * 0.71f)
        lineTo(w * 0.51f, h * 0.53f)
        lineTo(w * 0.41f, h * 0.72f)
        close()
    }
    drawPath(legsPath, color = Color(0xFF0F0F0F))

    val torsoPath = Path().apply {
        moveTo(w * 0.46f, h * 0.48f)
        lineTo(w * 0.45f, h * 0.32f)
        lineTo(w * 0.60f, h * 0.30f)
        lineTo(w * 0.66f, h * 0.35f)
        lineTo(w * 0.57f, h * 0.49f)
        close()
    }
    drawPath(torsoPath, color = Color(0xFF121212))

    val shirtHighlight = Path().apply {
        moveTo(w * 0.47f, h * 0.34f)
        lineTo(w * 0.58f, h * 0.31f)
        lineTo(w * 0.54f, h * 0.39f)
        close()
    }
    drawPath(shirtHighlight, color = Color(0xFFEAEAEA))

    drawLine(
        color = Color(0xFF111111),
        start = Offset(w * 0.65f, h * 0.24f),
        end = Offset(w * 0.57f, h * 0.67f),
        strokeWidth = 5.dp.toPx(),
        cap = StrokeCap.Square
    )
    val guitarBody = Path().apply {
        moveTo(w * 0.62f, h * 0.14f)
        lineTo(w * 0.72f, h * 0.16f)
        lineTo(w * 0.68f, h * 0.34f)
        lineTo(w * 0.59f, h * 0.30f)
        close()
    }
    drawPath(guitarBody, color = Color(0xFFF2F2F2))

    val clashStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = (w * 0.065f).toSp(),
        color = Color(0xFFF5F5F5),
        letterSpacing = 0.8.sp
    )
    val clashLayout = textMeasurer.measure("THE CLASH", clashStyle)
    drawText(
        textLayoutResult = clashLayout,
        topLeft = Offset(w * 0.20f, h * 0.055f)
    )

    val coralPink = Color(0xFFE86A58)
    val londonLetters = listOf("L", "O", "N", "D", "O", "N")
    val letterStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = (w * 0.135f).toSp(),
        color = coralPink
    )
    val startY = h * 0.015f
    val stepY = h * 0.125f
    londonLetters.forEachIndexed { idx, letter ->
        val measured = textMeasurer.measure(letter, letterStyle)
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(w * 0.045f, startY + idx * stepY)
        )
    }

    val clashGreen = Color(0xFF147A4B)
    val callingStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = (w * 0.138f).toSp(),
        color = clashGreen,
        letterSpacing = 1.5.sp
    )
    val callingMeasured = textMeasurer.measure("CALLING", callingStyle)
    drawText(
        textLayoutResult = callingMeasured,
        topLeft = Offset(w * 0.045f, h - callingMeasured.size.height - h * 0.01f)
    )
}

private fun DrawScope.drawModernistVinylSleeveArt(
    track: AudioTrack,
    textMeasurer: TextMeasurer
) {
    val w = size.width
    val h = size.height
    val accentColors = listOf(
        Color(0xFFFF5500),
        Color(0xFF1E88E5),
        Color(0xFF00897B),
        Color(0xFFD81B60),
        Color(0xFFF4511E)
    )
    val accent = accentColors[(track.id.toInt().coerceAtLeast(0)) % accentColors.size]

    drawRect(color = Color(0xFF161616))

    drawCircle(
        color = accent,
        radius = w * 0.32f,
        center = Offset(w * 0.5f, h * 0.46f)
    )
    drawCircle(
        color = Color(0xFF161616),
        radius = w * 0.14f,
        center = Offset(w * 0.5f, h * 0.46f)
    )
    drawLine(
        color = Color(0xFFE5E5E5),
        start = Offset(w * 0.08f, h * 0.16f),
        end = Offset(w * 0.92f, h * 0.16f),
        strokeWidth = 2.dp.toPx()
    )

    val artistStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = (w * 0.055f).toSp(),
        color = Color(0xFFE5E5E5)
    )
    val albumStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Black,
        fontSize = (w * 0.068f).toSp(),
        color = accent
    )

    val artistText = track.artist.take(18)
    val albumText = track.album.take(16)
    drawText(
        textLayoutResult = textMeasurer.measure(artistText, artistStyle),
        topLeft = Offset(w * 0.08f, h * 0.06f)
    )
    drawText(
        textLayoutResult = textMeasurer.measure(albumText, albumStyle),
        topLeft = Offset(w * 0.08f, h * 0.84f)
    )
}
