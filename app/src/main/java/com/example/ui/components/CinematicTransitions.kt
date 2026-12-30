package com.example.ui.components

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArchivoBlackFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterMidnightNavy
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterVermilion
import kotlinx.coroutines.delay
import kotlin.math.hypot

enum class WipeStyle {
    HORIZONTAL_LEFT,
    VERTICAL_DOWN,
    DIAGONAL_SWEEP,
    CIRCULAR_IRIS,
}

/**
 * Classic 1977 theatrical film wipe overlay triggered cleanly when [triggerKey] changes.
 * Draws horizontal, vertical, diagonal, or circular iris wipes edged with warm burnt-orange trim.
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
            animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing),
        )
    }

    val p = progress.value
    if (p < 0.995f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val rimPx = 4.dp.toPx()

            when (wipeStyle) {
                WipeStyle.HORIZONTAL_LEFT -> {
                    val revealX = w * p
                    drawRect(
                        color = PosterCharcoalInk,
                        topLeft = Offset(revealX, 0f),
                        size = Size((w - revealX).coerceAtLeast(0f), h),
                    )
                    drawLine(PosterBurntOrange, Offset(revealX, 0f), Offset(revealX, h), strokeWidth = rimPx)
                }
                WipeStyle.VERTICAL_DOWN -> {
                    val revealY = h * p
                    drawRect(
                        color = PosterCharcoalInk,
                        topLeft = Offset(0f, revealY),
                        size = Size(w, (h - revealY).coerceAtLeast(0f)),
                    )
                    drawLine(PosterVermilion, Offset(0f, revealY), Offset(w, revealY), strokeWidth = rimPx)
                }
                WipeStyle.DIAGONAL_SWEEP -> {
                    val shift = (w + h) * p
                    val path = Path().apply {
                        moveTo(shift, 0f)
                        lineTo(w + h, 0f)
                        lineTo(w + h, h)
                        lineTo(shift - h * 0.45f, h)
                        close()
                    }
                    drawPath(path, color = PosterCharcoalInk)
                    drawLine(
                        color = PosterBurntOrange,
                        start = Offset(shift, 0f),
                        end = Offset(shift - h * 0.45f, h),
                        strokeWidth = rimPx,
                    )
                }
                WipeStyle.CIRCULAR_IRIS -> {
                    val maxR = hypot(w, h) * 0.56f
                    val holeR = maxR * p
                    val outer = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                w * 0.5f - holeR,
                                h * 0.5f - holeR,
                                w * 0.5f + holeR,
                                h * 0.5f + holeR,
                            ),
                        )
                    }
                    drawPath(outer, color = PosterCharcoalInk)
                    drawCircle(
                        color = PosterGoldHighlight.copy(alpha = 1f - p),
                        radius = holeR,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = rimPx),
                    )
                }
            }
        }
    }
}

/**
 * Brief, skippable 1977 Theatrical Chapter Title Card + Circular Iris Reveal upon entering combat.
 * Opens cleanly over the live advancing battlefield without interrupting engine initialization.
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
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        )
        visible = false
        onFinished()
    }

    if (!visible) return

    val roman = when (chapterIndex) {
        1 -> "CHAPTER I"
        2 -> "CHAPTER II"
        3 -> "CHAPTER III"
        4 -> "CHAPTER IV"
        else -> "CHAPTER V"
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
            val maxR = hypot(w, h) * 0.6f
            val holeR = maxR * p
            val maskPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
                if (holeR > 1f) {
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            w * 0.5f - holeR,
                            h * 0.5f - holeR,
                            w * 0.5f + holeR,
                            h * 0.5f + holeR,
                        ),
                    )
                }
            }
            drawPath(
                path = maskPath,
                brush = Brush.verticalGradient(
                    listOf(PosterMidnightNavy, PosterCharcoalInk, PosterMidnightNavy),
                ),
            )
            if (holeR > 1f) {
                drawCircle(
                    color = PosterBurntOrange,
                    radius = holeR,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 3.dp.toPx()),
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
                    fontFamily = OswaldFamily,
                    fontSize = 15.sp,
                    letterSpacing = 3.sp,
                    color = PosterGoldHighlight,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(2.dp)
                        .background(PosterBurntOrange),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = missionTitle.uppercase(),
                    fontFamily = ArchivoBlackFamily,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    letterSpacing = 1.4.sp,
                    color = PosterAgedCream,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = theaterLabel.uppercase(),
                    fontFamily = OswaldFamily,
                    fontSize = 13.sp,
                    letterSpacing = 2.sp,
                    color = PosterVermilion,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "MAY THE FORCE BE WITH YOU",
                    fontFamily = OswaldFamily,
                    fontSize = 11.sp,
                    letterSpacing = 2.2.sp,
                    color = PosterMutedCream,
                )
            }
        }
    }
}
