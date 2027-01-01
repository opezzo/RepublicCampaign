package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArchivoBlackFamily
import com.example.ui.theme.BarlowFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterIceFlare
import com.example.ui.theme.PosterMidnightNavy
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterStarfieldBlack
import com.example.ui.theme.PosterSteelBlue
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class WipeStyle {
    HORIZONTAL_LEFT,
    VERTICAL_DOWN,
    DIAGONAL_SWEEP,
    CLOCK_WIPE,
    CIRCULAR_IRIS,
}

/**
 * Movie-accurate optical film wipe overlay inspired by classic 1977 theatrical wipes.
 * Uses pure starfield black with a softly feathered edge (no harsh neon borders) so
 * transitions between Campaign, Formation, Intel HQ, Armory, and Combat feel genuinely cinematic.
 */
@Composable
fun CinematicWipeOverlay(
    triggerKey: Any?,
    wipeStyle: WipeStyle,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(1f) }
    var isFirstComposition by remember { mutableStateOf(true) }

    LaunchedEffect(triggerKey) {
        if (isFirstComposition) {
            isFirstComposition = false
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 540,
                easing = CubicBezierEasing(0.18f, 0.0f, 0.82f, 1.0f),
            ),
        )
    }

    val p = progress.value
    if (p < 0.996f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val feather = (size.minDimension * 0.14f).coerceAtLeast(36f)
            val maskColor = PosterStarfieldBlack

            when (wipeStyle) {
                WipeStyle.HORIZONTAL_LEFT -> {
                    val edgeX = -feather + (w + feather * 2f) * p
                    if (edgeX + feather < w) {
                        drawRect(
                            color = maskColor,
                            topLeft = Offset((edgeX + feather).coerceAtLeast(0f), 0f),
                            size = Size((w - (edgeX + feather)).coerceAtLeast(0f), h),
                        )
                    }
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.55f to maskColor.copy(alpha = 0.62f),
                            1.0f to maskColor,
                            startX = edgeX,
                            endX = edgeX + feather,
                        ),
                        topLeft = Offset(edgeX, 0f),
                        size = Size(feather, h),
                    )
                }
                WipeStyle.VERTICAL_DOWN -> {
                    val edgeY = -feather + (h + feather * 2f) * p
                    if (edgeY + feather < h) {
                        drawRect(
                            color = maskColor,
                            topLeft = Offset(0f, (edgeY + feather).coerceAtLeast(0f)),
                            size = Size(w, (h - (edgeY + feather)).coerceAtLeast(0f)),
                        )
                    }
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to maskColor.copy(alpha = 0.62f),
                            1.0f to maskColor,
                            startY = edgeY,
                            endY = edgeY + feather,
                        ),
                        topLeft = Offset(0f, edgeY),
                        size = Size(w, feather),
                    )
                }
                WipeStyle.DIAGONAL_SWEEP -> {
                    val diag = hypot(w, h)
                    val travel = -feather + (diag + feather * 2f) * p
                    val cx = w * 0.5f
                    val cy = h * 0.5f
                    rotate(degrees = -28f, pivot = Offset(cx, cy)) {
                        val left = cx - diag * 0.85f
                        val right = cx + diag * 0.85f
                        val top = cy - diag * 0.85f
                        val edge = left + travel * 1.18f
                        drawRect(
                            color = maskColor,
                            topLeft = Offset(edge + feather, top),
                            size = Size((right - (edge + feather)).coerceAtLeast(0f), diag * 1.7f),
                        )
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.55f to maskColor.copy(alpha = 0.64f),
                                1.0f to maskColor,
                                startX = edge,
                                endX = edge + feather,
                            ),
                            topLeft = Offset(edge, top),
                            size = Size(feather, diag * 1.7f),
                        )
                    }
                }
                WipeStyle.CLOCK_WIPE -> {
                    val maxR = hypot(w, h) * 0.72f
                    val center = Offset(w * 0.5f, h * 0.5f)
                    val startAngle = -90f + 360f * p
                    val sweep = (360f * (1f - p)).coerceAtLeast(0f)
                    if (sweep > 0.5f) {
                        drawArc(
                            color = maskColor,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = Offset(center.x - maxR, center.y - maxR),
                            size = Size(maxR * 2f, maxR * 2f),
                        )
                        // Soft feathered trailing optical ray
                        val edgeRad = Math.toRadians(startAngle.toDouble())
                        val edgeEnd = Offset(
                            center.x + (cos(edgeRad) * maxR).toFloat(),
                            center.y + (sin(edgeRad) * maxR).toFloat(),
                        )
                        drawLine(
                            color = PosterSteelBlue.copy(alpha = 0.16f * (1f - p)),
                            start = center,
                            end = edgeEnd,
                            strokeWidth = feather * 0.14f,
                        )
                    }
                }
                WipeStyle.CIRCULAR_IRIS -> {
                    val maxR = hypot(w, h) * 0.60f
                    val center = Offset(w * 0.5f, h * 0.5f)
                    val holeR = maxR * p
                    val outer = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(0f, 0f, w, h))
                        if (holeR > 1f) {
                            addOval(
                                Rect(
                                    center.x - holeR,
                                    center.y - holeR,
                                    center.x + holeR,
                                    center.y + holeR,
                                ),
                            )
                        }
                    }
                    drawPath(outer, color = maskColor)
                    // Feathered soft optical ring blending the iris edge seamlessly
                    val innerR = (holeR - feather * 0.55f).coerceAtLeast(0f)
                    val ringOuterR = holeR + feather * 0.18f
                    if (ringOuterR > 2f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to Color.Transparent,
                                (innerR / ringOuterR).coerceIn(0f, 0.92f) to Color.Transparent,
                                0.88f to maskColor.copy(alpha = 0.68f),
                                1.0f to maskColor,
                                center = center,
                                radius = ringOuterR,
                            ),
                            radius = ringOuterR,
                            center = center,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Brief, skippable 1977 Silver Screen Chapter Title Card + Feathered Circular Iris Reveal
 * upon entering combat. Opens smoothly over the live advancing battlefield.
 */
@Composable
fun CinematicChapterIntroOverlay(
    chapterIndex: Int,
    theaterLabel: String,
    missionTitle: String,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val irisProgress = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(true) }

    LaunchedEffect(chapterIndex, missionTitle) {
        delay(1050)
        irisProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing),
        )
        visible = false
        onFinished()
    }

    if (!visible) return

    val roman = when (chapterIndex) {
        1 -> "EPISODE I"
        2 -> "EPISODE II"
        3 -> "EPISODE III"
        4 -> "EPISODE IV"
        else -> "EPISODE V"
    }
    val p = irisProgress.value

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                visible = false
                onFinished()
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.5f)
            val maxR = hypot(w, h) * 0.62f
            val holeR = maxR * p
            val feather = (size.minDimension * 0.14f).coerceAtLeast(36f)
            val maskPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, w, h))
                if (holeR > 1f) {
                    addOval(
                        Rect(
                            center.x - holeR,
                            center.y - holeR,
                            center.x + holeR,
                            center.y + holeR,
                        ),
                    )
                }
            }
            drawPath(
                path = maskPath,
                brush = Brush.verticalGradient(
                    listOf(PosterStarfieldBlack, PosterMidnightNavy, PosterStarfieldBlack),
                ),
            )
            if (p < 0.35f) {
                drawPosterStarfield(seedStart = 1977 + chapterIndex, starCount = 90, flareCount = 4)
            }
            if (holeR > 2f) {
                val ringOuterR = holeR + feather * 0.2f
                val innerStop = ((holeR - feather * 0.55f).coerceAtLeast(0f) / ringOuterR).coerceIn(0f, 0.9f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        innerStop to Color.Transparent,
                        0.90f to PosterStarfieldBlack.copy(alpha = 0.72f),
                        1.0f to PosterStarfieldBlack,
                        center = center,
                        radius = ringOuterR,
                    ),
                    radius = ringOuterR,
                    center = center,
                )
            }
        }

        if (p < 0.35f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
            ) {
                Text(
                    text = roman,
                    fontFamily = BarlowFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = 13.sp,
                    letterSpacing = 4.2.sp,
                    color = PosterSteelBlue,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(128.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, PosterIceFlare.copy(alpha = 0.7f), Color.Transparent),
                            ),
                        ),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = missionTitle.uppercase(),
                    fontFamily = ArchivoBlackFamily,
                    fontSize = 25.sp,
                    lineHeight = 29.sp,
                    letterSpacing = 1.6.sp,
                    color = PosterAgedCream,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = theaterLabel.uppercase(),
                    fontFamily = OswaldFamily,
                    fontSize = 13.sp,
                    letterSpacing = 2.4.sp,
                    color = PosterGoldHighlight,
                )
                Spacer(modifier = Modifier.height(26.dp))
                Text(
                    text = "MAY THE FORCE BE WITH YOU",
                    fontFamily = BarlowFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = 10.5.sp,
                    letterSpacing = 3.2.sp,
                    color = PosterMutedCream,
                )
            }
        }
    }
}
