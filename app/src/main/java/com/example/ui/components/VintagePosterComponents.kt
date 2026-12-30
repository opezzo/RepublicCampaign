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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArchivoBlackFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
import com.example.ui.theme.PosterBorderInk
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterCreamRule
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterMidnightNavy
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterPanelNavy
import com.example.ui.theme.PosterSlateSurface
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion

enum class PosterHeroMode {
    AUTH_TITLE,
    CAMPAIGN_WAR,
    ORBITAL_FLEET,
}

/**
 * Generates a compact 96x96 tileable vintage screen-print paper grain texture once per composition
 * so all poster surfaces get authentic 1977 printed texture without per-frame allocation.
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
                val fiber = (y * 3 + x) % 23 == 0
                val argb = when {
                    n > 226 -> PosterAgedCream.copy(alpha = 0.085f).toArgb()
                    n < 28 -> Color(0xFF070A10).copy(alpha = 0.16f).toArgb()
                    fiber -> PosterAgedCream.copy(alpha = 0.04f).toArgb()
                    else -> Color.Transparent.toArgb()
                }
                pixels[y * size + x] = argb
            }
        }
        val bitmap = android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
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
                colors = listOf(
                    PosterMidnightNavy,
                    PosterPanelNavy,
                    PosterCharcoalInk,
                ),
            )
            val cornerGlow = Brush.radialGradient(
                colors = listOf(PosterBurntOrange.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.14f),
                radius = size.maxDimension * 0.65f,
            )
            onDrawBehind {
                drawRect(brush = bgBrush)
                drawRect(brush = cornerGlow)
                drawRect(brush = grainBrush)
            }
        },
        content = content,
    )
}

@Composable
fun PosterPanelCard(
    modifier: Modifier = Modifier,
    accentBorder: Color = PosterCreamRule,
    containerColor: Color = PosterPanelNavy,
    content: @Composable ColumnScope.() -> Unit,
) {
    val grainBrush = rememberPosterGrainBrush()
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.2.dp, accentBorder.copy(alpha = 0.82f)),
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.drawWithCache {
                val topWarm = Brush.horizontalGradient(
                    colors = listOf(
                        PosterAtmosphericBlue.copy(alpha = 0.10f),
                        Color.Transparent,
                        PosterBurntOrange.copy(alpha = 0.10f),
                    ),
                )
                onDrawBehind {
                    drawRect(brush = topWarm)
                    drawRect(brush = grainBrush)
                    // Print registration corner marks
                    val tick = 7.dp.toPx()
                    val stroke = 1.4.dp.toPx()
                    val markColor = accentBorder.copy(alpha = 0.55f)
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
    accentColor: Color = PosterBurntOrange,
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
                            colors = listOf(accentColor, PosterCreamRule.copy(alpha = 0.3f)),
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
            val inner = r * 0.35f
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
 * Custom illustrated 1977 Star Wars theatrical poster composition for hero headers,
 * featuring split atmospheric-blue / vermilion-orange directional lighting,
 * warm cream planetary disk, starfighters, and classic lithograph border framing.
 */
@Composable
fun TheatricalHeroPoster(
    mode: PosterHeroMode,
    title: String,
    billingLine: String,
    yearTag: String = "1977 EDITION",
    modifier: Modifier = Modifier,
) {
    val grainBrush = rememberPosterGrainBrush()
    val reusablePath = remember { Path() }

    Box(
        modifier = modifier
            .background(PosterCharcoalInk)
            .padding(4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Cream outer lithograph margin border
            drawRect(color = PosterAgedCream, size = size)
            val pad = 4.dp.toPx()
            val innerW = (w - pad * 2f).coerceAtLeast(1f)
            val innerH = (h - pad * 2f).coerceAtLeast(1f)

            // 1977 Poster Sky Gradient: Midnight Navy -> Atmospheric Blue -> Vermilion -> Burnt Orange -> Charcoal Base
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to PosterMidnightNavy,
                    0.34f to PosterAtmosphericBlue.copy(alpha = 0.88f),
                    0.62f to PosterVermilion,
                    0.78f to PosterBurntOrange,
                    0.90f to PosterCharcoalInk,
                    1.0f to PosterCharcoalInk,
                    startY = pad,
                    endY = pad + innerH,
                ),
                topLeft = Offset(pad, pad),
                size = Size(innerW, innerH),
            )

            // Iconic Warm Aged Cream Planetary Sphere / Moon Disk (upper right)
            val moonR = innerH * 0.29f
            val moonCenter = Offset(pad + innerW * 0.74f, pad + innerH * 0.30f)
            drawCircle(color = PosterAgedCream, radius = moonR, center = moonCenter)
            drawCircle(
                color = PosterAtmosphericBlue.copy(alpha = 0.88f),
                radius = moonR * 0.24f,
                center = Offset(moonCenter.x + moonR * 0.22f, moonCenter.y - moonR * 0.25f),
            )
            drawLine(
                color = PosterCharcoalInk.copy(alpha = 0.32f),
                start = Offset(moonCenter.x - moonR * 0.92f, moonCenter.y + moonR * 0.14f),
                end = Offset(moonCenter.x + moonR * 0.92f, moonCenter.y + moonR * 0.14f),
                strokeWidth = 2.dp.toPx(),
            )

            // Distant starfighters banking past the moon disk
            drawMiniPosterStarfighter(
                center = Offset(moonCenter.x + moonR * 0.48f, moonCenter.y + moonR * 0.26f),
                scale = innerH * 0.0028f,
                path = reusablePath,
            )
            drawMiniPosterStarfighter(
                center = Offset(pad + innerW * 0.18f, pad + innerH * 0.22f),
                scale = innerH * 0.0020f,
                path = reusablePath,
            )

            when (mode) {
                PosterHeroMode.AUTH_TITLE, PosterHeroMode.CAMPAIGN_WAR -> {
                    drawPosterSplitLitCloneTrooper(
                        centerX = pad + innerW * 0.48f,
                        bottomY = pad + innerH * 0.79f,
                        scale = innerH * 0.0033f,
                        path = reusablePath,
                    )
                    // Secondary Jedi silhouette blade accent on left flank
                    val saberStart = Offset(pad + innerW * 0.14f, pad + innerH * 0.66f)
                    val saberTip = Offset(pad + innerW * 0.31f, pad + innerH * 0.26f)
                    drawLine(
                        color = PosterSteelBlue.copy(alpha = 0.65f),
                        start = saberStart,
                        end = saberTip,
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = PosterAgedCream,
                        start = saberStart,
                        end = saberTip,
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                PosterHeroMode.ORBITAL_FLEET -> {
                    drawPosterVenatorFlagship(
                        center = Offset(pad + innerW * 0.48f, pad + innerH * 0.52f),
                        scale = innerH * 0.0040f,
                        path = reusablePath,
                    )
                }
            }

            // Dark ink lower theater plaque band for crisp title contrast
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, PosterCharcoalInk.copy(alpha = 0.94f), PosterCharcoalInk),
                    startY = pad + innerH * 0.62f,
                    endY = pad + innerH * 0.86f,
                ),
                topLeft = Offset(pad, pad + innerH * 0.62f),
                size = Size(innerW, innerH * 0.38f),
            )

            // Printed grain texture + fold crease line
            drawRect(brush = grainBrush, topLeft = Offset(pad, pad), size = Size(innerW, innerH))
            drawLine(
                color = PosterAgedCream.copy(alpha = 0.08f),
                start = Offset(pad, pad + innerH * 0.5f),
                end = Offset(pad + innerW, pad + innerH * 0.5f),
                strokeWidth = 1.dp.toPx(),
            )
            // Inner cream hairline frame
            drawRect(
                color = PosterAgedCream.copy(alpha = 0.45f),
                topLeft = Offset(pad + 3.dp.toPx(), pad + 3.dp.toPx()),
                size = Size(innerW - 6.dp.toPx(), innerH - 6.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        // Stacked 1977 Theatrical Display Typography Billing
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = title.uppercase(),
                fontFamily = ArchivoBlackFamily,
                fontSize = if (mode == PosterHeroMode.AUTH_TITLE) 26.sp else 20.sp,
                lineHeight = if (mode == PosterHeroMode.AUTH_TITLE) 28.sp else 22.sp,
                letterSpacing = 1.6.sp,
                color = PosterAgedCream,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = billingLine.uppercase(),
                fontFamily = OswaldFamily,
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp,
                color = PosterGoldHighlight,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = yearTag,
                fontFamily = OswaldFamily,
                fontSize = 10.sp,
                letterSpacing = 1.8.sp,
                color = PosterMutedCream,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun DrawScope.drawMiniPosterStarfighter(
    center: Offset,
    scale: Float,
    path: Path,
) {
    // Bold angular starfighter silhouette
    path.reset()
    path.moveTo(center.x - 16f * scale, center.y - 10f * scale)
    path.lineTo(center.x - 4f * scale, center.y - 4f * scale)
    path.lineTo(center.x + 14f * scale, center.y - 14f * scale)
    path.lineTo(center.x + 6f * scale, center.y + 4f * scale)
    path.lineTo(center.x + 16f * scale, center.y + 12f * scale)
    path.lineTo(center.x - 10f * scale, center.y + 8f * scale)
    path.close()
    drawPath(path, color = PosterCharcoalInk)
    drawCircle(color = PosterBurntOrange, radius = 2.4f * scale, center = center)
}

private fun DrawScope.drawPosterSplitLitCloneTrooper(
    centerX: Float,
    bottomY: Float,
    scale: Float,
    path: Path,
) {
    val h = 155f * scale
    val w = 135f * scale
    val topY = bottomY - h

    // Broad armored shoulders (midnight navy left, vermilion rim right)
    path.reset()
    path.moveTo(centerX - w * 0.92f, bottomY)
    path.lineTo(centerX - w * 0.62f, topY + h * 0.60f)
    path.lineTo(centerX, topY + h * 0.54f)
    path.lineTo(centerX, bottomY)
    path.close()
    drawPath(path, color = PosterMidnightNavy)

    path.reset()
    path.moveTo(centerX, topY + h * 0.54f)
    path.lineTo(centerX + w * 0.62f, topY + h * 0.60f)
    path.lineTo(centerX + w * 0.92f, bottomY)
    path.lineTo(centerX, bottomY)
    path.close()
    drawPath(path, color = PosterCharcoalInk)

    // Dramatic vermilion/burnt-orange rim highlight on right shoulder
    path.reset()
    path.moveTo(centerX + w * 0.38f, topY + h * 0.57f)
    path.lineTo(centerX + w * 0.62f, topY + h * 0.60f)
    path.lineTo(centerX + w * 0.86f, bottomY)
    path.lineTo(centerX + w * 0.64f, bottomY)
    path.close()
    drawPath(path, color = PosterVermilion)

    // Cool atmospheric blue left shoulder rim
    path.reset()
    path.moveTo(centerX - w * 0.62f, topY + h * 0.60f)
    path.lineTo(centerX - w * 0.42f, topY + h * 0.57f)
    path.lineTo(centerX - w * 0.64f, bottomY)
    path.lineTo(centerX - w * 0.84f, bottomY)
    path.close()
    drawPath(path, color = PosterAtmosphericBlue)

    // Phase I Clone Helmet Dome — Left Side (Atmospheric Blue shadow plane)
    path.reset()
    path.moveTo(centerX, topY)
    path.lineTo(centerX - w * 0.34f, topY + h * 0.14f)
    path.lineTo(centerX - w * 0.40f, topY + h * 0.52f)
    path.lineTo(centerX, topY + h * 0.58f)
    path.close()
    drawPath(path, color = PosterAtmosphericBlue)

    // Phase I Clone Helmet Dome — Right Side (Burnt Orange / Vermilion rim-lit)
    path.reset()
    path.moveTo(centerX, topY)
    path.lineTo(centerX + w * 0.34f, topY + h * 0.14f)
    path.lineTo(centerX + w * 0.40f, topY + h * 0.52f)
    path.lineTo(centerX, topY + h * 0.58f)
    path.close()
    drawPath(path, color = PosterVermilion)

    // Helmet Upper Fin Crest in Warm Aged Cream
    path.reset()
    path.moveTo(centerX - w * 0.05f, topY - h * 0.07f)
    path.lineTo(centerX + w * 0.05f, topY - h * 0.07f)
    path.lineTo(centerX + w * 0.07f, topY + h * 0.22f)
    path.lineTo(centerX - w * 0.07f, topY + h * 0.22f)
    path.close()
    drawPath(path, color = PosterAgedCream)

    // Iconic Charcoal Ink T-Visor & Cheek Shadow Planes
    path.reset()
    path.moveTo(centerX - w * 0.28f, topY + h * 0.26f)
    path.lineTo(centerX + w * 0.28f, topY + h * 0.26f)
    path.lineTo(centerX + w * 0.25f, topY + h * 0.34f)
    path.lineTo(centerX + w * 0.05f, topY + h * 0.34f)
    path.lineTo(centerX + w * 0.05f, topY + h * 0.54f)
    path.lineTo(centerX - w * 0.05f, topY + h * 0.54f)
    path.lineTo(centerX - w * 0.05f, topY + h * 0.34f)
    path.lineTo(centerX - w * 0.25f, topY + h * 0.34f)
    path.close()
    drawPath(path, color = PosterCharcoalInk)

    // Cream cheek brow highlights (just like the graphic light catch on the 1977 helmet)
    drawLine(
        color = PosterAgedCream,
        start = Offset(centerX - w * 0.26f, topY + h * 0.24f),
        end = Offset(centerX + w * 0.26f, topY + h * 0.24f),
        strokeWidth = 2.5f * scale,
    )
    drawLine(
        color = PosterAgedCream,
        start = Offset(centerX - w * 0.14f, topY + h * 0.45f),
        end = Offset(centerX - w * 0.08f, topY + h * 0.45f),
        strokeWidth = 2.5f * scale,
    )
    drawLine(
        color = PosterBurntOrange,
        start = Offset(centerX + w * 0.08f, topY + h * 0.45f),
        end = Offset(centerX + w * 0.16f, topY + h * 0.45f),
        strokeWidth = 2.5f * scale,
    )
}

private fun DrawScope.drawPosterVenatorFlagship(
    center: Offset,
    scale: Float,
    path: Path,
) {
    // Sweeping Venator Star Destroyer dagger wedge in split atmospheric blue & burnt-orange lighting
    path.reset()
    path.moveTo(center.x - 115f * scale, center.y + 18f * scale)
    path.lineTo(center.x + 125f * scale, center.y - 26f * scale)
    path.lineTo(center.x - 52f * scale, center.y - 52f * scale)
    path.close()
    drawPath(path, color = PosterAtmosphericBlue)

    path.reset()
    path.moveTo(center.x - 115f * scale, center.y + 18f * scale)
    path.lineTo(center.x + 125f * scale, center.y - 26f * scale)
    path.lineTo(center.x - 35f * scale, center.y + 42f * scale)
    path.close()
    drawPath(path, color = PosterCharcoalInk)

    // Classic Republic dorsal vermilion stripe
    path.reset()
    path.moveTo(center.x - 50f * scale, center.y + 2f * scale)
    path.lineTo(center.x + 88f * scale, center.y - 22f * scale)
    path.lineTo(center.x - 42f * scale, center.y - 14f * scale)
    path.close()
    drawPath(path, color = PosterVermilion)

    // Twin command bridges
    drawRect(
        color = PosterAgedCream,
        topLeft = Offset(center.x - 55f * scale, center.y - 34f * scale),
        size = Size(16f * scale, 18f * scale),
    )
    // Thruster glow
    drawCircle(
        color = PosterBurntOrange,
        radius = 8f * scale,
        center = Offset(center.x - 102f * scale, center.y + 16f * scale),
    )
}
