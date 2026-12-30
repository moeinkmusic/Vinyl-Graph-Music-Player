package com.example.ui.turntables

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.ui.components.createCachedImageBitmap
import com.example.ui.theme.TabularMonospaceStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 120Hz zero-recomposition vinyl platter rotation clock driven strictly via [withFrameNanos].
 * Returns a stable lambda to be read ONLY inside `Modifier.graphicsLayer { rotationZ = ... }`.
 * Factors in active RPM (33⅓, 45, 78) seamlessly without restarting the coroutine or snapping to 0°.
 */
@Composable
internal fun rememberVinylSpinAngleProvider(
    isPlaying: Boolean,
    speedRpm: Int,
    powerSavingEnabled: Boolean
): () -> Float {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState = lifecycleOwner.lifecycle.currentStateAsState()
    val shouldSpin = isPlaying && lifecycleState.value.isAtLeast(Lifecycle.State.RESUMED) && !powerSavingEnabled
    val currentSpeedRpm = rememberUpdatedState(speedRpm)
    val angleState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldSpin) {
        if (!shouldSpin) return@LaunchedEffect
        var lastNs = 0L
        while (isActive) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dtNs = (nowNs - lastNs).coerceIn(0L, 100_000_000L)
                    val degPerSec = when (currentSpeedRpm.value) {
                        78 -> 468f
                        45 -> 270f
                        else -> 200f // 33⅓ RPM
                    }
                    angleState.floatValue = (angleState.floatValue + dtNs * (degPerSec / 1_000_000_000f)) % 360f
                }
                lastNs = nowNs
            }
        }
    }
    return remember { { angleState.floatValue } }
}

/**
 * Lightweight 1Hz UI-local track position poller reading directly from ExoPlayer via [onPollPositionMs]
 * without pushing per-second updates into the global ViewModel StateFlow.
 */
@Composable
internal fun rememberLiveTrackPositionMs(
    trackId: Long,
    isPlaying: Boolean,
    initialPositionMs: Long,
    seekGeneration: Int,
    onPollPositionMs: () -> Long
): State<Long> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState = lifecycleOwner.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.value.isAtLeast(Lifecycle.State.RESUMED)
    val posState = remember(trackId, seekGeneration) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }

    LaunchedEffect(trackId, seekGeneration) {
        posState.longValue = onPollPositionMs().coerceAtLeast(0L)
    }

    LaunchedEffect(trackId, isPlaying, isResumed, seekGeneration) {
        if (!isPlaying || !isResumed) {
            posState.longValue = onPollPositionMs().coerceAtLeast(0L)
            return@LaunchedEffect
        }
        while (isActive) {
            posState.longValue = onPollPositionMs().coerceAtLeast(0L)
            delay(450L)
        }
    }
    return posState
}

/**
 * Cached procedural wood-grain deck background (horizontal for Nordic Wood, vertical for Vintage Oak).
 */
internal fun Modifier.cachedWoodGrainDeck(
    isVertical: Boolean,
    baseLight: Color,
    baseMid: Color,
    baseDark: Color,
    grainColor: Color
): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val bmp = createCachedImageBitmap(
        widthPx = wPx,
        heightPx = hPx,
        density = Density(density, fontScale)
    ) {
        val brush = if (isVertical) {
            Brush.horizontalGradient(listOf(baseLight, baseMid, baseDark, baseMid, baseLight))
        } else {
            Brush.verticalGradient(listOf(baseLight, baseMid, baseDark, baseMid))
        }
        drawRect(brush)

        if (isVertical) {
            var x = 0f
            var i = 0
            while (x < size.width) {
                val wave = sin(i * 0.43f) * 3.5f
                val alpha = 0.08f + ((i * 17) % 10) * 0.015f
                val strokeW = (1.0f + (i % 3) * 0.9f).dp.toPx() * 0.45f
                drawLine(
                    color = grainColor.copy(alpha = alpha),
                    start = Offset(x, 0f),
                    end = Offset(x + wave, size.height),
                    strokeWidth = strokeW
                )
                if (i % 19 == 0) {
                    drawLine(
                        color = Color(0x16FFFFFF),
                        start = Offset(x + 1.5f, 0f),
                        end = Offset(x + wave + 1.5f, size.height),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
                x += (4.5f + (i % 5) * 1.6f)
                i++
            }
        } else {
            var y = 0f
            var i = 0
            while (y < size.height) {
                val wave = sin(i * 0.37f) * 2.5f
                val alpha = 0.07f + ((i * 13) % 11) * 0.013f
                val strokeW = (0.9f + (i % 3) * 0.7f).dp.toPx() * 0.45f
                drawLine(
                    color = grainColor.copy(alpha = alpha),
                    start = Offset(0f, y),
                    end = Offset(size.width, y + wave),
                    strokeWidth = strokeW
                )
                if (i % 17 == 0) {
                    drawLine(
                        color = Color(0x18FFFFFF),
                        start = Offset(0f, y + 1.2f),
                        end = Offset(size.width, y + wave + 1.2f),
                        strokeWidth = 0.7.dp.toPx()
                    )
                }
                y += (3.8f + (i % 4) * 1.4f)
                i++
            }
        }
    }
    onDrawBehind {
        drawImage(bmp)
    }
}

/**
 * Cached dark brushed horizontal gunmetal aluminum background for Brushed Studio deck.
 */
internal fun Modifier.cachedBrushedGunmetalDeck(): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val bmp = createCachedImageBitmap(
        widthPx = wPx,
        heightPx = hPx,
        density = Density(density, fontScale)
    ) {
        drawRect(
            brush = Brush.verticalGradient(
                0.0f to Color(0xFF3E3F44),
                0.18f to Color(0xFF28292D),
                0.55f to Color(0xFF1D1E22),
                0.88f to Color(0xFF26272B),
                1.0f to Color(0xFF151619)
            )
        )
        // Subtle horizontal brushed metallic sheen streaks
        var y = 0f
        var i = 0
        while (y < size.height) {
            val isHighlight = (i * 7) % 3 == 0
            val alpha = if (isHighlight) {
                0.03f + ((i * 11) % 7) * 0.009f
            } else {
                0.05f + ((i * 13) % 8) * 0.011f
            }
            drawLine(
                color = if (isHighlight) Color.White.copy(alpha = alpha) else Color.Black.copy(alpha = alpha),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
            y += 2.2f
            i++
        }
    }
    onDrawBehind {
        drawImage(bmp)
    }
}

/**
 * Cached ultra-clean matte dark charcoal finish for Minimal Matte deck.
 */
internal fun Modifier.cachedMatteCharcoalDeck(): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val bmp = createCachedImageBitmap(
        widthPx = wPx,
        heightPx = hPx,
        density = Density(density, fontScale)
    ) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF303030), Color(0xFF262626), Color(0xFF212121))
            )
        )
    }
    onDrawBehind {
        drawImage(bmp)
    }
}

/**
 * Reusable brass or chrome slotted corner screw head.
 */
@Composable
internal fun DeckCornerScrew(
    isBrass: Boolean,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f
        drawCircle(color = Color(0x55000000), radius = r, center = Offset(c.x + 0.6f, c.y + 0.8f))
        drawCircle(
            brush = Brush.radialGradient(
                colors = if (isBrass) {
                    listOf(Color(0xFFF0DC9E), Color(0xFFB5924E), Color(0xFF6B5325))
                } else {
                    listOf(Color(0xFFDCDDE0), Color(0xFF7A7C82), Color(0xFF2D2E32))
                },
                center = Offset(c.x - r * 0.25f, c.y - r * 0.25f),
                radius = r * 1.4f
            ),
            radius = r * 0.92f,
            center = c
        )
        rotate(degrees = 32f, pivot = c) {
            drawLine(
                color = Color(0x88000000),
                start = Offset(c.x - r * 0.55f, c.y),
                end = Offset(c.x + r * 0.55f, c.y),
                strokeWidth = (r * 0.24f).coerceAtLeast(1f)
            )
        }
    }
}

/**
 * Draws a high-craft black vinyl record disc with concentric micro-grooves,
 * diagonal anisotropic sheen, optional strobe-dotted rim, and optional warm yellow label.
 */
internal fun DrawScope.drawDeckVinylDisc(
    showYellowLabel: Boolean,
    showWoodStabilizerPuck: Boolean,
    strobeRim: Boolean,
    rimColor: Color = Color(0xFF6D6F75),
    grooveCount: Int = 28
) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val outerR = (size.minDimension / 2f).coerceAtLeast(1f)

    // Deep drop shadow ring under disc
    drawCircle(color = Color(0xFF0A0A0A), radius = outerR, center = c)

    if (strobeRim) {
        // Metallic strobe platter bezel with crisp repeating dots around perimeter
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(
                    Color(0xFF7E7E7E),
                    Color(0xFFD4D4D4),
                    Color(0xFF5A5A5A),
                    Color(0xFFCACACA),
                    Color(0xFF7E7E7E)
                ),
                center = c
            ),
            radius = outerR,
            center = c
        )
        val dotR = (outerR * 0.011f).coerceAtLeast(1.1f)
        val ringR = outerR * 0.968f
        val dots = 72
        for (i in 0 until dots) {
            val angle = i * (2.0 * PI / dots)
            val dx = c.x + (cos(angle) * ringR).toFloat()
            val dy = c.y + (sin(angle) * ringR).toFloat()
            drawCircle(
                color = if (i % 2 == 0) Color(0xFF1F1F1F) else Color(0xFFEBEBEB),
                radius = dotR,
                center = Offset(dx, dy)
            )
        }
        drawCircle(color = Color(0xFF080808), radius = outerR * 0.935f, center = c)
    } else {
        drawCircle(
            color = rimColor,
            radius = outerR - 1.dp.toPx(),
            center = c,
            style = Stroke(width = 2.6.dp.toPx())
        )
        drawCircle(color = Color(0xFF070707), radius = outerR * 0.975f, center = c)
    }

    val vinylSurfaceR = if (strobeRim) outerR * 0.93f else outerR * 0.965f

    // Deep glossy matte vinyl base (specular light sheen is drawn in a stationary overlay so it doesn't strobe when spinning)
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFF0E0E10),
            0.65f to Color(0xFF0A0A0C),
            1.00f to Color(0xFF060608),
            center = c,
            radius = vinylSurfaceR
        ),
        radius = vinylSurfaceR,
        center = c
    )

    // Fine concentric micro-grooves
    val minR = vinylSurfaceR * 0.37f
    val maxR = vinylSurfaceR * 0.955f
    val step = (maxR - minR) / grooveCount
    for (i in 0 until grooveCount) {
        val r = minR + i * step
        val isGap = i % 7 == 0
        drawCircle(
            color = when {
                isGap -> Color(0xFF050505)
                i % 2 == 0 -> Color(0xFF28282C).copy(alpha = 0.44f)
                else -> Color(0xFF151518).copy(alpha = 0.56f)
            },
            radius = r,
            center = c,
            style = Stroke(width = if (isGap) 1.5.dp.toPx() else 0.7.dp.toPx())
        )
    }

    if (showYellowLabel) {
        val labelR = vinylSurfaceR * 0.335f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF4D66D), Color(0xFFE7BD45), Color(0xFFC89B2E)),
                center = Offset(c.x - labelR * 0.2f, c.y - labelR * 0.2f),
                radius = labelR * 1.4f
            ),
            radius = labelR,
            center = c
        )
        drawCircle(
            color = Color(0x40000000),
            radius = labelR,
            center = c,
            style = Stroke(width = 1.dp.toPx())
        )
        if (showWoodStabilizerPuck) {
            // Wooden & brass record stabilizer puck for Nordic Wood
            val puckR = labelR * 0.44f
            drawCircle(color = Color(0x55000000), radius = puckR * 1.06f, center = Offset(c.x + 2f, c.y + 3f))
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFE8D8BA), Color(0xFFC2A880), Color(0xFF8C7351)),
                    center = Offset(c.x - puckR * 0.22f, c.y - puckR * 0.22f),
                    radius = puckR * 1.3f
                ),
                radius = puckR,
                center = c
            )
            drawCircle(
                color = Color(0xFF9C7E46),
                radius = puckR * 0.34f,
                center = c
            )
            drawCircle(
                color = Color(0xFFF3DE9A),
                radius = puckR * 0.16f,
                center = Offset(c.x - puckR * 0.06f, c.y - puckR * 0.06f)
            )
        } else {
            // Chrome spindle pin for Brushed Studio
            drawCircle(color = Color(0x66000000), radius = outerR * 0.055f, center = Offset(c.x + 1.5f, c.y + 2f))
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFFFFFF), Color(0xFFB2B4BA), Color(0xFF4A4B50)),
                    center = Offset(c.x - outerR * 0.015f, c.y - outerR * 0.015f),
                    radius = outerR * 0.06f
                ),
                radius = outerR * 0.048f,
                center = c
            )
        }
    }
}

/**
 * Caches the static vinyl record disc (base, rim/strobe dots, micro-grooves, optional label)
 * into an offscreen [ImageBitmap] inside [drawWithCache] so GPU rotation never redraws geometry.
 */
internal fun Modifier.cachedDeckVinylDisc(
    showYellowLabel: Boolean,
    showWoodStabilizerPuck: Boolean,
    strobeRim: Boolean,
    rimColor: Color = Color(0xFF6D6F75),
    grooveCount: Int = 28
): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val bmp = createCachedImageBitmap(
        widthPx = wPx,
        heightPx = hPx,
        density = Density(density, fontScale)
    ) {
        drawDeckVinylDisc(
            showYellowLabel = showYellowLabel,
            showWoodStabilizerPuck = showWoodStabilizerPuck,
            strobeRim = strobeRim,
            rimColor = rimColor,
            grooveCount = grooveCount
        )
    }
    onDrawBehind {
        drawImage(bmp)
    }
}

/**
 * Stationary anisotropic glossy vinyl specular reflection cached via [drawWithCache] and placed
 * directly over the spinning groove ring (outside the center label, beneath the tonearm).
 * Keeps overhead lighting fixed for smooth 120Hz platter rotation without light-band judder.
 */
internal fun Modifier.cachedVinylSpecularSheenOverlay(
    strobeRim: Boolean,
    labelRadiusFraction: Float = 0.35f
): Modifier = this.drawWithCache {
    val wPx = size.width.roundToInt().coerceAtLeast(2)
    val hPx = size.height.roundToInt().coerceAtLeast(2)
    val sheenBmp = createCachedImageBitmap(
        widthPx = wPx,
        heightPx = hPx,
        density = Density(density, fontScale)
    ) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val outerR = (size.minDimension / 2f).coerceAtLeast(1f)
        val vinylSurfaceR = if (strobeRim) outerR * 0.93f else outerR * 0.965f
        val innerR = vinylSurfaceR * labelRadiusFraction.coerceIn(0.28f, 0.55f)
        val ringOuterR = vinylSurfaceR * 0.96f
        val ringWidth = (ringOuterR - innerR).coerceAtLeast(1f)
        val midR = innerR + ringWidth / 2f

        // Two soft diagonal studio light reflection cones strictly over the grooved annulus
        drawCircle(
            brush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.06f to Color.White.copy(alpha = 0.13f),
                0.11f to Color.White.copy(alpha = 0.05f),
                0.19f to Color.Transparent,
                0.48f to Color.Transparent,
                0.56f to Color.White.copy(alpha = 0.11f),
                0.61f to Color.White.copy(alpha = 0.04f),
                0.69f to Color.Transparent,
                1.00f to Color.Transparent,
                center = c
            ),
            radius = midR,
            center = c,
            style = Stroke(width = ringWidth)
        )
        // Subtle crisp outer rim top-left specular bevel catchlight
        drawCircle(
            brush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.58f to Color.White.copy(alpha = 0.08f),
                0.70f to Color.Transparent,
                1.00f to Color.Transparent,
                center = c
            ),
            radius = vinylSurfaceR * 0.955f,
            center = c,
            style = Stroke(width = 1.dp.toPx())
        )
    }
    onDrawBehind {
        drawImage(sheenBmp)
    }
}

/**
 * Draws a slender straight gimbal tonearm (chrome or champagne brass) with calibrated counterweight
 * and angled headshell cartridge.
 */
internal fun DrawScope.drawStraightDeckTonearm(
    pivot: Offset,
    armEnd: Offset,
    isBrass: Boolean,
    scale: Float
) {
    val armShadow = Color.Black.copy(alpha = 0.55f)
    val cwDir = Offset(pivot.x - armEnd.x, pivot.y - armEnd.y)
    val cwLen = kotlin.math.sqrt(cwDir.x * cwDir.x + cwDir.y * cwDir.y).coerceAtLeast(1f)
    val ux = cwDir.x / cwLen
    val uy = cwDir.y / cwLen
    val cwEnd = Offset(pivot.x + ux * (28f * scale).dp.toPx(), pivot.y + uy * (28f * scale).dp.toPx())

    // Arm shadow
    drawLine(
        color = armShadow,
        start = Offset(cwEnd.x + 3.dp.toPx(), cwEnd.y + 5.dp.toPx()),
        end = Offset(armEnd.x + 3.dp.toPx(), armEnd.y + 5.dp.toPx()),
        strokeWidth = (5.2f * scale).dp.toPx(),
        cap = StrokeCap.Round
    )

    // Back counterweight cylinder stub
    drawLine(
        color = Color(0xFF8C8D92),
        start = pivot,
        end = cwEnd,
        strokeWidth = (13f * scale).dp.toPx(),
        cap = StrokeCap.Butt
    )
    drawLine(
        color = Color(0xFFDCDCE0),
        start = Offset(pivot.x + ux * (4f * scale).dp.toPx(), pivot.y + uy * (4f * scale).dp.toPx()),
        end = Offset(pivot.x + ux * (20f * scale).dp.toPx(), pivot.y + uy * (20f * scale).dp.toPx()),
        strokeWidth = (11f * scale).dp.toPx(),
        cap = StrokeCap.Butt
    )

    // Slender tubular shaft
    drawLine(
        color = if (isBrass) Color(0xFFA9946F) else Color(0xFF707278),
        start = pivot,
        end = armEnd,
        strokeWidth = (4.8f * scale).dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = if (isBrass) Color(0xFFEDE2C8) else Color(0xFFE4E6EC),
        start = pivot,
        end = armEnd,
        strokeWidth = (2.1f * scale).dp.toPx(),
        cap = StrokeCap.Round
    )

    // Gimbal center cap
    drawCircle(
        brush = Brush.radialGradient(
            if (isBrass) {
                listOf(Color(0xFFF3DE9A), Color(0xFFAD8B46), Color(0xFF4D3B18))
            } else {
                listOf(Color(0xFFF0F1F4), Color(0xFF8A8C92), Color(0xFF28292E))
            },
            center = Offset(pivot.x - 1.5f, pivot.y - 1.5f),
            radius = (11f * scale).dp.toPx()
        ),
        radius = (9f * scale).dp.toPx(),
        center = pivot
    )

    // Angled black/gold headshell cartridge
    val hsAngleDeg = kotlin.math.atan2((armEnd.y - pivot.y).toDouble(), (armEnd.x - pivot.x).toDouble()) * 180.0 / PI - 90.0 + 18.0
    rotate(degrees = hsAngleDeg.toFloat(), pivot = armEnd) {
        val w = (10f * scale).dp.toPx()
        val h = (26f * scale).dp.toPx()
        drawPath(
            path = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = armEnd.x - w / 2f,
                        top = armEnd.y - 2.dp.toPx(),
                        right = armEnd.x + w / 2f,
                        bottom = armEnd.y + h,
                        radiusX = 2.dp.toPx(),
                        radiusY = 2.dp.toPx()
                    )
                )
            },
            color = if (isBrass) Color(0xFF3E2B18) else Color(0xFF17181B)
        )
        // Gold cartridge tip + subtle stylus wires
        drawRect(
            color = Color(0xFFE0A83C),
            topLeft = Offset(armEnd.x - w * 0.25f, armEnd.y + h * 0.60f),
            size = Size(w * 0.50f, h * 0.28f)
        )
        drawLine(
            color = Color(0xFF4DD2FF),
            start = Offset(armEnd.x - w * 0.25f, armEnd.y + h * 0.16f),
            end = Offset(armEnd.x - w * 0.25f, armEnd.y + h * 0.52f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color(0xFFFF6B3D),
            start = Offset(armEnd.x + w * 0.25f, armEnd.y + h * 0.16f),
            end = Offset(armEnd.x + w * 0.25f, armEnd.y + h * 0.52f),
            strokeWidth = 1.dp.toPx()
        )
    }
}

/**
 * Shared dynamic geometry anchoring the tonearm pivot directly to the vinyl platter bounds
 * so the stylus reaches the grooved surface across every Landscape aspect ratio.
 */
internal data class DeckTonearmGeometry(
    val platterSizeDp: Dp,
    val platterOffsetXDp: Dp,
    val platterOffsetYDp: Dp,
    val vinylCenterPx: Offset,
    val vinylRadiusPx: Float,
    val pivotPx: Offset,
    val pivotFracX: Float,
    val pivotFracY: Float,
    val armEndRestPx: Offset,
    val scale: Float
)

internal const val DECK_TONEARM_REST_ANGLE_DEG = 0f
internal const val DECK_TONEARM_PLAY_ANGLE_DEG = 25f

internal fun computeDeckTonearmGeometry(
    maxWidthDp: Dp,
    maxHeightDp: Dp,
    density: Density
): DeckTonearmGeometry {
    // Reserve proportional horizontal clearance on the right for the gimbal pivot & cue lever
    val platterSizeDp = minOf(maxHeightDp * 0.94f, maxWidthDp * 0.78f).coerceAtLeast(120.dp)
    val radiusDp = platterSizeDp / 2f
    val totalVisualSpanDp = radiusDp * 2.52f
    val platterOffsetXDp = ((maxWidthDp - totalVisualSpanDp) / 2f).coerceAtLeast(0.dp)
    val platterOffsetYDp = ((maxHeightDp - platterSizeDp) / 2f).coerceAtLeast(0.dp)

    val boxWPx = with(density) { maxWidthDp.toPx().coerceAtLeast(1f) }
    val boxHPx = with(density) { maxHeightDp.toPx().coerceAtLeast(1f) }
    val platterPx = with(density) { platterSizeDp.toPx().coerceAtLeast(2f) }
    val radiusPx = platterPx / 2f
    val leftPx = with(density) { platterOffsetXDp.toPx() }
    val topPx = with(density) { platterOffsetYDp.toPx() }

    val vinylCenterPx = Offset(leftPx + radiusPx, topPx + radiusPx)
    // Anchor pivot tightly to upper-right quadrant of vinyl outer rim
    val pivotPx = Offset(
        x = vinylCenterPx.x + radiusPx * 1.05f,
        y = vinylCenterPx.y - radiusPx * 0.75f
    )
    // Shaft length 1.12R (+ ~0.14R headshell => ~1.26R effective reach)
    val shaftLenPx = radiusPx * 1.12f
    val restRad = 88.0 * PI / 180.0
    val armEndRestPx = Offset(
        x = pivotPx.x + (cos(restRad) * shaftLenPx).toFloat(),
        y = pivotPx.y + (sin(restRad) * shaftLenPx).toFloat()
    )

    val scale = (platterSizeDp.value / 290f).coerceIn(0.60f, 1.35f)
    return DeckTonearmGeometry(
        platterSizeDp = platterSizeDp,
        platterOffsetXDp = platterOffsetXDp,
        platterOffsetYDp = platterOffsetYDp,
        vinylCenterPx = vinylCenterPx,
        vinylRadiusPx = radiusPx,
        pivotPx = pivotPx,
        pivotFracX = (pivotPx.x / boxWPx).coerceIn(0f, 1f),
        pivotFracY = (pivotPx.y / boxHPx).coerceIn(0f, 1f),
        armEndRestPx = armEndRestPx,
        scale = scale
    )
}

/**
 * Draws the subtle inner rim ring and metallic center spindle dot over a circular-clipped
 * album art label so it reads like a real pressed vinyl record.
 */
internal fun DrawScope.drawVinylLabelSpindleOverlay(isBrass: Boolean) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val labelR = size.minDimension / 2f

    // Subtle pressed-label outer groove rim & inner concentric ring
    drawCircle(
        color = Color(0x66000000),
        radius = labelR - 0.6.dp.toPx(),
        center = c,
        style = Stroke(width = 1.4.dp.toPx())
    )
    drawCircle(
        color = Color(0x38FFFFFF),
        radius = labelR - 2.dp.toPx(),
        center = c,
        style = Stroke(width = 0.7.dp.toPx())
    )

    // Compact metallic center spindle cap + hole highlight
    val capR = (labelR * 0.16f).coerceAtLeast(4.dp.toPx())
    drawCircle(
        color = Color(0x88000000),
        radius = capR * 1.18f,
        center = Offset(c.x + 1.dp.toPx(), c.y + 1.2.dp.toPx())
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (isBrass) {
                listOf(Color(0xFFF6E6AE), Color(0xFFB5924E), Color(0xFF56401B))
            } else {
                listOf(Color(0xFFFFFFFF), Color(0xFFB4B6BC), Color(0xFF45464C))
            },
            center = Offset(c.x - capR * 0.28f, c.y - capR * 0.28f),
            radius = capR * 1.4f
        ),
        radius = capR,
        center = c
    )
    drawCircle(
        color = Color(0xFF1A1A1D),
        radius = (capR * 0.42f).coerceAtLeast(1.8.dp.toPx()),
        center = c
    )
}

internal const val PORTRAIT_TONEARM_REST_ANGLE_DEG = 0f
internal const val PORTRAIT_TONEARM_PLAY_ANGLE_DEG = 18f

/**
 * Dynamic geometry for Portrait vertical turntable decks (`FV-72 NORDIC` & `FV-33 SMOKE`).
 * Shifts the vinyl slightly inward so ~75–80% of the circular album art label is visibly revealed,
 * anchors the tonearm pivot cleanly in the upper-right, and scales the arm so the stylus lands
 * solidly on the grooved surface during playback and parks beside the outer rim when paused.
 */
internal fun computePortraitDeckTonearmGeometry(
    maxWidthDp: Dp,
    maxHeightDp: Dp,
    density: Density
): DeckTonearmGeometry {
    val platterSizeDp = minOf(maxWidthDp * 0.96f, maxHeightDp * 0.49f).coerceAtLeast(240.dp)
    val radiusDp = platterSizeDp / 2f
    // Place right rim near 57% of width so ~79% of the center label / album art stays revealed
    val rightRimDp = maxWidthDp * 0.57f
    val platterOffsetXDp = rightRimDp - platterSizeDp
    val centerYDp = maxHeightDp * 0.485f
    val platterOffsetYDp = centerYDp - radiusDp

    val boxWPx = with(density) { maxWidthDp.toPx().coerceAtLeast(1f) }
    val boxHPx = with(density) { maxHeightDp.toPx().coerceAtLeast(1f) }
    val platterPx = with(density) { platterSizeDp.toPx().coerceAtLeast(2f) }
    val radiusPx = platterPx / 2f
    val leftPx = with(density) { platterOffsetXDp.toPx() }
    val topPx = with(density) { platterOffsetYDp.toPx() }

    val vinylCenterPx = Offset(leftPx + radiusPx, topPx + radiusPx)
    val pivotPx = Offset(
        x = boxWPx * 0.695f,
        y = boxHPx * 0.255f
    )
    val shaftLenPx = radiusPx * 1.46f
    val restRad = 99.0 * PI / 180.0
    val armEndRestPx = Offset(
        x = pivotPx.x + (cos(restRad) * shaftLenPx).toFloat(),
        y = pivotPx.y + (sin(restRad) * shaftLenPx).toFloat()
    )

    val scale = (platterSizeDp.value / 340f).coerceIn(0.75f, 1.28f)
    return DeckTonearmGeometry(
        platterSizeDp = platterSizeDp,
        platterOffsetXDp = platterOffsetXDp,
        platterOffsetYDp = platterOffsetYDp,
        vinylCenterPx = vinylCenterPx,
        vinylRadiusPx = radiusPx,
        pivotPx = pivotPx,
        pivotFracX = (pivotPx.x / boxWPx).coerceIn(0f, 1f),
        pivotFracY = (pivotPx.y / boxHPx).coerceIn(0f, 1f),
        armEndRestPx = armEndRestPx,
        scale = scale
    )
}

/**
 * Tactile stitched brown leather vertical `RECORDS` tab anchored flush on the bottom-left edge
 * of Portrait `NORDIC WOOD` and `BRUSHED STUDIO` turntable decks. Tapping opens the Library.
 */
@Composable
internal fun StitchedLeatherRecordsTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabShape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(48.dp)
            .height(124.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Open records library"
            }
            .testTag("btn_records_leather_tab")
            .clickable(onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .width(29.dp)
                .fillMaxHeight()
                .shadow(6.dp, tabShape)
                .clip(tabShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF3E2615), Color(0xFF6B4426), Color(0xFF53341D))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            // Dashed cream stitching + subtle directional chevrons
            Canvas(modifier = Modifier.fillMaxHeight().width(29.dp)) {
                val inset = 3.5.dp.toPx()
                val cr = 6.5.dp.toPx()
                drawRoundRect(
                    color = Color(0xFFC8A57E),
                    topLeft = Offset(-cr, inset),
                    size = Size(size.width + cr - inset, size.height - inset * 2f),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)
                    )
                )
                // Top & bottom subtle embossed chevrons
                val cx = size.width * 0.44f
                listOf(12.dp.toPx(), size.height - 12.dp.toPx()).forEach { cy ->
                    drawLine(
                        color = Color(0xFFE7D0B3).copy(alpha = 0.72f),
                        start = Offset(cx - 2.dp.toPx(), cy - 2.5.dp.toPx()),
                        end = Offset(cx + 1.5.dp.toPx(), cy),
                        strokeWidth = 1.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFE7D0B3).copy(alpha = 0.72f),
                        start = Offset(cx + 1.5.dp.toPx(), cy),
                        end = Offset(cx - 2.dp.toPx(), cy + 2.5.dp.toPx()),
                        strokeWidth = 1.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            Text(
                text = "RECORDS",
                maxLines = 1,
                softWrap = false,
                style = TabularMonospaceStyle.copy(
                    color = Color(0xFFEDD8BE),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.0.sp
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
                    .padding(end = 2.dp)
                    .graphicsLayer { rotationZ = -90f }
            )
        }
    }
}


