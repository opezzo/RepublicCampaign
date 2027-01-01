package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.ArchivoBlackFamily
import com.example.ui.theme.BarlowFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
import com.example.ui.theme.PosterBorderInk
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterCreamRule
import com.example.ui.theme.PosterElectricCobalt
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterIceFlare
import com.example.ui.theme.PosterMidnightNavy
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterPanelNavy
import com.example.ui.theme.PosterStarburstCore
import com.example.ui.theme.PosterStarfieldBlack
import com.example.ui.theme.PosterSteelBlue

enum class PosterHeroMode {
    AUTH_TITLE,
    CAMPAIGN_WAR,
    ORBITAL_FLEET,
}

/**
 * Generates a subtle 96x96 tileable oil-on-canvas weave & star-dust texture once per composition
 * so all Silver Screen Edition surfaces carry authentic hand-painted poster texture.
 */
@Composable
fun rememberPosterGrainBrush(): ShaderBrush {
    return remember {
        val size = 96
        val pixels = IntArray(size * size)
        var seed = 19770525
        for (y in 0 until size) {
            for (x in 0 until size) {
                seed = seed * 1664525 + 1013904223
                val n = (seed ushr 24) and 0xFF
                val weave = (x % 4 == 0 && y % 2 == 0) || (y % 4 == 0 && x % 2 == 0)
                val argb = when {
                    n > 236 -> PosterIceFlare.copy(alpha = 0.065f).toArgb()
                    n < 24 -> PosterStarfieldBlack.copy(alpha = 0.14f).toArgb()
                    weave -> PosterAgedCream.copy(alpha = 0.022f).toArgb()
                    else -> Color.Transparent.toArgb()
                }
                pixels[y * size + x] = argb
            }
        }
        val bitmap = android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
}

/**
 * Reusable hand-painted starfield & cyan 4-point starburst helper echoing the 1977 Silver Screen sky.
 */
fun DrawScope.drawPosterStarfield(
    seedStart: Int = 1977,
    starCount: Int = 110,
    flareCount: Int = 6,
    maxHeightRatio: Float = 1f,
) {
    var seed = seedStart
    fun nextRand(): Float {
        seed = seed * 1664525 + 1013904223
        return ((seed ushr 8) and 0xFFFF) / 65535f
    }

    val hBound = size.height * maxHeightRatio
    for (i in 0 until starCount) {
        val sx = nextRand() * size.width
        val sy = nextRand() * hBound
        val sr = 0.55f + nextRand() * 1.45f
        val alpha = 0.22f + nextRand() * 0.68f
        val color = if (i % 4 == 0) PosterSteelBlue else PosterAgedCream
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = sr,
            center = Offset(sx, sy),
        )
    }

    for (i in 0 until flareCount) {
        val fx = (0.08f + nextRand() * 0.84f) * size.width
        val fy = (0.05f + nextRand() * 0.72f) * hBound
        val radius = 5.dp.toPx() + nextRand() * 9.dp.toPx()
        drawStarburstFlare(
            center = Offset(fx, fy),
            outerRadius = radius,
            glowColor = if (i % 3 == 0) PosterIceFlare else PosterSteelBlue,
            coreColor = PosterAgedCream,
            rays = 4,
            alpha = 0.65f + nextRand() * 0.30f,
        )
    }
}

/**
 * Draws a razor-crisp painted starburst flare (4-point cosmic star or 8-point saber flare).
 */
fun DrawScope.drawStarburstFlare(
    center: Offset,
    outerRadius: Float,
    glowColor: Color = PosterSteelBlue,
    coreColor: Color = PosterStarburstCore,
    rays: Int = 4,
    alpha: Float = 0.9f,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                coreColor.copy(alpha = 0.82f * alpha),
                glowColor.copy(alpha = 0.42f * alpha),
                Color.Transparent,
            ),
            center = center,
            radius = outerRadius * 0.92f,
        ),
        radius = outerRadius * 0.92f,
        center = center,
    )

    val mainSpike = Path()
    for (i in 0 until rays) {
        val angleRad = Math.toRadians((i * (360.0 / rays)).toDouble())
        val isDiagonal = rays == 8 && i % 2 == 1
        val len = if (isDiagonal) outerRadius * 0.62f else outerRadius
        val perpRad = angleRad + Math.PI / 2.0
        val baseHalf = (if (isDiagonal) 0.11f else 0.15f) * outerRadius * 0.45f
        val cosA = kotlin.math.cos(angleRad).toFloat()
        val sinA = kotlin.math.sin(angleRad).toFloat()
        val cosP = kotlin.math.cos(perpRad).toFloat()
        val sinP = kotlin.math.sin(perpRad).toFloat()

        mainSpike.reset()
        mainSpike.moveTo(center.x + cosP * baseHalf, center.y + sinP * baseHalf)
        mainSpike.lineTo(center.x + cosA * len, center.y + sinA * len)
        mainSpike.lineTo(center.x - cosP * baseHalf, center.y - sinP * baseHalf)
        mainSpike.close()
        drawPath(mainSpike, color = coreColor.copy(alpha = alpha))
    }
}

@Composable
fun PosterBackdropBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val grainBrush = rememberPosterGrainBrush()
    Box(
        modifier = modifier.drawWithCache {
            val bgBrush = Brush.verticalGradient(
                0.0f to PosterStarfieldBlack,
                0.38f to PosterMidnightNavy,
                0.78f to Color(0xFF061329),
                1.0f to PosterStarfieldBlack,
            )
            val cobaltAura = Brush.radialGradient(
                colors = listOf(
                    PosterElectricCobalt.copy(alpha = 0.24f),
                    PosterAtmosphericBlue.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.50f, size.height * 0.18f),
                radius = size.maxDimension * 0.62f,
            )
            val warmHorizon = Brush.radialGradient(
                colors = listOf(
                    PosterBurntOrange.copy(alpha = 0.12f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.84f, size.height * 0.92f),
                radius = size.maxDimension * 0.45f,
            )
            onDrawBehind {
                drawRect(brush = bgBrush)
                drawRect(brush = cobaltAura)
                drawRect(brush = warmHorizon)
                drawPosterStarfield(seedStart = 19770525, starCount = 120, flareCount = 5, maxHeightRatio = 0.92f)
                drawRect(brush = grainBrush)
            }
        },
        content = content,
    )
}

@Composable
fun PosterPanelCard(
    modifier: Modifier = Modifier,
    accentBorder: Color = PosterBorderInk,
    containerColor: Color = PosterPanelNavy,
    content: @Composable ColumnScope.() -> Unit,
) {
    val grainBrush = rememberPosterGrainBrush()
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor.copy(alpha = 0.94f)),
        border = BorderStroke(1.1.dp, accentBorder.copy(alpha = 0.85f)),
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.drawWithCache {
                val topShimmer = Brush.horizontalGradient(
                    colors = listOf(
                        PosterElectricCobalt.copy(alpha = 0.14f),
                        Color.Transparent,
                        PosterBurntOrange.copy(alpha = 0.09f),
                    ),
                )
                onDrawBehind {
                    drawRect(brush = topShimmer)
                    drawRect(brush = grainBrush)
                    // Subtle movie-lithograph corner ticks
                    val tick = 7.dp.toPx()
                    val stroke = 1.25.dp.toPx()
                    val markColor = PosterIceFlare.copy(alpha = 0.42f)
                    drawLine(markColor, Offset(4f, 4f), Offset(4f + tick, 4f), strokeWidth = stroke)
                    drawLine(markColor, Offset(4f, 4f), Offset(4f, 4f + tick), strokeWidth = stroke)
                    drawLine(markColor, Offset(size.width - 4f, size.height - 4f), Offset(size.width - 4f - tick, size.height - 4f), strokeWidth = stroke)
                    drawLine(markColor, Offset(size.width - 4f, size.height - 4f), Offset(size.width - 4f, size.height - 4f - tick), strokeWidth = stroke)
                }
            }
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun PosterSectionHeader(
    title: String,
    subtitle: String? = null,
    accentColor: Color = PosterSteelBlue,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            RepublicStarburstMark(color = accentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = PosterAgedCream,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(accentColor, PosterCreamRule.copy(alpha = 0.18f)),
                        ),
                    ),
            )
        }
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = PosterMutedCream,
            )
        }
    }
}

@Composable
fun RepublicStarburstMark(
    color: Color = PosterAgedCream,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.45f
        drawCircle(color = color, radius = r, style = Stroke(width = size.minDimension * 0.11f))
        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            val inner = r * 0.34f
            val outer = r * 0.85f
            drawLine(
                color = color,
                start = Offset(cx + (kotlin.math.cos(angle) * inner).toFloat(), cy + (kotlin.math.sin(angle) * inner).toFloat()),
                end = Offset(cx + (kotlin.math.cos(angle) * outer).toFloat(), cy + (kotlin.math.sin(angle) * outer).toFloat()),
                strokeWidth = size.minDimension * 0.09f,
                cap = StrokeCap.Square,
            )
        }
    }
}

/**
 * Painted 1977 Silver Screen hero poster banner featuring oil-on-canvas artwork,
 * smooth starfield-black title vignette, delicate silver hairline frame,
 * bold stacked white movie lettering, and thin tracked edition billing.
 */
@Composable
fun TheatricalHeroPoster(
    mode: PosterHeroMode,
    title: String,
    billingLine: String,
    yearTag: String = "SILVER SCREEN EDITION",
    modifier: Modifier = Modifier,
) {
    val grainBrush = rememberPosterGrainBrush()
    val imageRes = when (mode) {
        PosterHeroMode.ORBITAL_FLEET -> R.drawable.img_fleet_silver_1798846890020
        PosterHeroMode.AUTH_TITLE, PosterHeroMode.CAMPAIGN_WAR -> R.drawable.img_campaign_silver_1798846921868
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(imageRes) else null

    Box(
        modifier = modifier
            .background(PosterStarfieldBlack)
    ) {
        AsyncImage(
            model = imageRes,
            contentDescription = title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Deep black bottom fade for iconic crisp white movie lettering + subtle oil-canvas frame
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to PosterStarfieldBlack.copy(alpha = 0.25f),
                    0.35f to Color.Transparent,
                    0.62f to PosterStarfieldBlack.copy(alpha = 0.55f),
                    0.86f to PosterStarfieldBlack.copy(alpha = 0.94f),
                    1.0f to PosterStarfieldBlack,
                    startY = 0f,
                    endY = h,
                ),
            )
            drawRect(brush = grainBrush)

            // Subtle cobalt rim vignette + silver hairline movie-poster border
            drawRect(
                color = PosterSteelBlue.copy(alpha = 0.36f),
                topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
                size = Size(w - 12.dp.toPx(), h - 12.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = title.uppercase(),
                fontFamily = ArchivoBlackFamily,
                fontSize = if (mode == PosterHeroMode.AUTH_TITLE) 26.sp else 21.sp,
                lineHeight = if (mode == PosterHeroMode.AUTH_TITLE) 28.sp else 23.sp,
                letterSpacing = 1.6.sp,
                color = PosterAgedCream,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = billingLine.uppercase(),
                fontFamily = BarlowFamily,
                fontWeight = FontWeight.Light,
                fontSize = 11.sp,
                letterSpacing = 2.6.sp,
                color = PosterIceFlare,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = yearTag.uppercase(),
                fontFamily = BarlowFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 9.5.sp,
                letterSpacing = 2.2.sp,
                color = PosterGoldHighlight,
                textAlign = TextAlign.Center,
            )
        }
    }
}
