package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.domain.EnemyCommanderPersonality
import com.example.domain.SilhouetteStyle
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterCreamRule
import com.example.ui.theme.PosterElectricCobalt
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterIceFlare
import com.example.ui.theme.PosterMidnightNavy
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterSeparatistOchre
import com.example.ui.theme.PosterStarburstCore
import com.example.ui.theme.PosterStarfieldBlack
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion

/**
 * Vintage 1977 framed poster portrait for every Republic clone variant, Jedi, Commander, and Starship.
 * Preserves specialized armor/helmet/weapon configurations with directional split lighting.
 */
@Composable
fun IllustratedUnitPortrait(
    silhouette: SilhouetteStyle,
    isLeader: Boolean = false,
    accentColor: Color = PosterBurntOrange,
    modifier: Modifier = Modifier,
) {
    val grainBrush = rememberPosterGrainBrush()
    val path = remember { Path() }

    Box(
        modifier = modifier
            .background(PosterCharcoalInk)
            .border(1.5.dp, if (isLeader) PosterGoldHighlight else PosterCreamRule)
            .padding(2.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Deep Silver Screen starfield backdrop fading into cobalt glow & subtle warm horizon rim
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to PosterStarfieldBlack,
                    0.46f to PosterMidnightNavy,
                    0.78f to PosterAtmosphericBlue.copy(alpha = 0.72f),
                    1.0f to accentColor.copy(alpha = 0.52f),
                ),
            )
            drawPosterStarfield(
                seedStart = silhouette.ordinal * 31 + 1977,
                starCount = 24,
                flareCount = 1,
                maxHeightRatio = 0.65f,
            )
            // Luminous electric cobalt planetary halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        PosterIceFlare.copy(alpha = 0.85f),
                        PosterElectricCobalt.copy(alpha = 0.72f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.68f, h * 0.30f),
                    radius = w * 0.34f,
                ),
                radius = w * 0.34f,
                center = Offset(w * 0.68f, h * 0.30f),
            )

            when (silhouette) {
                SilhouetteStyle.JEDI_GENERAL -> drawJediPortrait(w, h, path)
                SilhouetteStyle.FLEET_SHIP -> drawShipPortrait(w, h, path)
                else -> drawClonePortrait(w, h, silhouette, accentColor, path)
            }

            // Inner frame + oil canvas weave
            drawRect(brush = grainBrush)
            drawRect(
                color = PosterIceFlare.copy(alpha = 0.35f),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

private fun DrawScope.drawClonePortrait(
    w: Float,
    h: Float,
    style: SilhouetteStyle,
    accent: Color,
    path: Path,
) {
    val cx = w * 0.50f
    // Shoulders
    path.reset()
    path.moveTo(w * 0.10f, h)
    path.lineTo(w * 0.24f, h * 0.64f)
    path.lineTo(cx, h * 0.58f)
    path.lineTo(cx, h)
    path.close()
    drawPath(path, color = PosterMidnightNavy)

    path.reset()
    path.moveTo(cx, h * 0.58f)
    path.lineTo(w * 0.76f, h * 0.64f)
    path.lineTo(w * 0.90f, h)
    path.lineTo(cx, h)
    path.close()
    drawPath(path, color = PosterCharcoalInk)

    // Left cool rim, right warm burnt-orange/vermilion rim
    drawLine(PosterAtmosphericBlue, Offset(w * 0.24f, h * 0.65f), Offset(w * 0.14f, h), strokeWidth = w * 0.06f)
    drawLine(PosterVermilion, Offset(w * 0.76f, h * 0.65f), Offset(w * 0.86f, h), strokeWidth = w * 0.06f)

    // Variant specialization equipment silhouette behind shoulder
    when (style) {
        SilhouetteStyle.HEAVY_Z6 -> {
            drawLine(PosterAgedCream, Offset(w * 0.76f, h * 0.88f), Offset(w * 0.88f, h * 0.28f), strokeWidth = w * 0.10f, cap = StrokeCap.Square)
            drawLine(PosterCharcoalInk, Offset(w * 0.76f, h * 0.88f), Offset(w * 0.88f, h * 0.28f), strokeWidth = w * 0.04f)
        }
        SilhouetteStyle.ANTI_ARMOR -> {
            drawLine(PosterGoldHighlight, Offset(w * 0.74f, h * 0.68f), Offset(w * 0.90f, h * 0.22f), strokeWidth = w * 0.13f, cap = StrokeCap.Square)
            drawCircle(PosterVermilion, radius = w * 0.055f, center = Offset(w * 0.88f, h * 0.24f))
        }
        SilhouetteStyle.SNIPER -> {
            drawLine(PosterAgedCream, Offset(w * 0.72f, h * 0.80f), Offset(w * 0.93f, h * 0.14f), strokeWidth = w * 0.045f, cap = StrokeCap.Square)
        }
        SilhouetteStyle.SHOCK_TROOPER -> {
            // Iconic Coruscant blast shield slice on left edge
            path.reset()
            path.moveTo(w * 0.06f, h * 0.42f)
            path.lineTo(w * 0.24f, h * 0.38f)
            path.lineTo(w * 0.28f, h * 0.98f)
            path.lineTo(w * 0.06f, h * 0.98f)
            path.close()
            drawPath(path, color = PosterCharcoalInk)
            drawLine(PosterVermilion, Offset(w * 0.16f, h * 0.44f), Offset(w * 0.18f, h * 0.94f), strokeWidth = w * 0.05f)
        }
        else -> Unit
    }

    // Split-lit Helmet Dome
    if (style == SilhouetteStyle.AIRBORNE) {
        // Beehive airborne helmet silhouette
        drawOval(
            color = PosterAtmosphericBlue,
            topLeft = Offset(w * 0.26f, h * 0.16f),
            size = Size(w * 0.48f, h * 0.48f),
        )
        drawArc(
            color = PosterBurntOrange,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.26f, h * 0.16f),
            size = Size(w * 0.48f, h * 0.48f),
        )
        drawLine(PosterCharcoalInk, Offset(cx, h * 0.30f), Offset(cx, h * 0.58f), strokeWidth = w * 0.065f)
    } else {
        // Left helmet half (Atmospheric Blue shadow plane)
        path.reset()
        path.moveTo(cx, h * 0.16f)
        path.lineTo(w * 0.29f, h * 0.26f)
        path.lineTo(w * 0.27f, h * 0.57f)
        path.lineTo(cx, h * 0.62f)
        path.close()
        drawPath(path, color = PosterAtmosphericBlue)

        // Right helmet half (Vermilion / Burnt Orange rim light)
        path.reset()
        path.moveTo(cx, h * 0.16f)
        path.lineTo(w * 0.71f, h * 0.26f)
        path.lineTo(w * 0.73f, h * 0.57f)
        path.lineTo(cx, h * 0.62f)
        path.close()
        drawPath(path, color = if (style == SilhouetteStyle.COMMANDO) PosterBurntOrange else PosterVermilion)

        // Upper fin crest (Phase I / ARC / Commander)
        if (style != SilhouetteStyle.COMMANDO) {
            drawRect(
                color = PosterAgedCream,
                topLeft = Offset(cx - w * 0.035f, h * 0.10f),
                size = Size(w * 0.07f, h * 0.18f),
            )
        }

        // Rangefinder antenna for ARC & Clone Commander
        if (style == SilhouetteStyle.ARC_TROOPER || style == SilhouetteStyle.CLONE_COMMANDER) {
            drawLine(
                color = PosterAgedCream,
                start = Offset(w * 0.27f, h * 0.36f),
                end = Offset(w * 0.25f, h * 0.12f),
                strokeWidth = w * 0.035f,
            )
            drawRect(
                color = accent,
                topLeft = Offset(w * 0.22f, h * 0.10f),
                size = Size(w * 0.09f, h * 0.045f),
            )
        }

        // Distinctive T-visor / Katarn / ARF visor
        val visorColor = if (style == SilhouetteStyle.COMMANDO) PosterSteelBlue else PosterCharcoalInk
        drawLine(visorColor, Offset(w * 0.33f, h * 0.36f), Offset(w * 0.67f, h * 0.36f), strokeWidth = h * 0.065f)
        drawLine(visorColor, Offset(cx, h * 0.36f), Offset(cx, h * 0.57f), strokeWidth = w * 0.065f)

        // Crisp cream highlight across brow
        drawLine(PosterAgedCream, Offset(w * 0.33f, h * 0.32f), Offset(w * 0.67f, h * 0.32f), strokeWidth = 1.6.dp.toPx())

        // Crimson shock stripes / sniper reticle
        if (style == SilhouetteStyle.SHOCK_TROOPER) {
            drawLine(PosterVermilion, Offset(w * 0.35f, h * 0.68f), Offset(cx, h * 0.80f), strokeWidth = w * 0.05f)
            drawLine(PosterVermilion, Offset(w * 0.65f, h * 0.68f), Offset(cx, h * 0.80f), strokeWidth = w * 0.05f)
        } else if (style == SilhouetteStyle.SNIPER) {
            drawCircle(PosterGoldHighlight, radius = w * 0.06f, center = Offset(w * 0.58f, h * 0.36f), style = Stroke(width = 1.5.dp.toPx()))
        }
    }
}

private fun DrawScope.drawJediPortrait(
    w: Float,
    h: Float,
    path: Path,
) {
    // Cloak & Tunic shoulders
    path.reset()
    path.moveTo(w * 0.12f, h)
    path.lineTo(w * 0.28f, h * 0.58f)
    path.lineTo(w * 0.72f, h * 0.58f)
    path.lineTo(w * 0.88f, h)
    path.close()
    drawPath(path, color = PosterCharcoalInk)
    drawLine(PosterBurntOrange, Offset(w * 0.72f, h * 0.58f), Offset(w * 0.86f, h), strokeWidth = w * 0.07f)

    // Bearded sculpted face + hair silhouette
    drawCircle(color = PosterAgedCream.copy(alpha = 0.88f), radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.38f))
    drawArc(
        color = PosterCharcoalInk,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = true,
        topLeft = Offset(w * 0.35f, h * 0.34f),
        size = Size(w * 0.30f, h * 0.20f),
    )
    drawArc(
        color = PosterBurntOrange,
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = true,
        topLeft = Offset(w * 0.34f, h * 0.21f),
        size = Size(w * 0.32f, h * 0.22f),
    )

    // Iconic diagonal glowing lightsaber slash with incandescent 8-point starburst flare
    val base = Offset(w * 0.62f, h * 0.72f)
    val tip = Offset(w * 0.88f, h * 0.14f)
    drawLine(PosterSteelBlue, base, tip, strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
    drawLine(PosterStarburstCore, base, tip, strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
    drawStarburstFlare(
        center = Offset(w * 0.66f, h * 0.64f),
        outerRadius = w * 0.24f,
        glowColor = PosterGoldHighlight,
        coreColor = PosterStarburstCore,
        rays = 8,
        alpha = 0.95f,
    )
}

private fun DrawScope.drawShipPortrait(
    w: Float,
    h: Float,
    path: Path,
) {
    // Classic Star Destroyer / Venator dagger wedge across moon disk
    path.reset()
    path.moveTo(w * 0.14f, h * 0.64f)
    path.lineTo(w * 0.88f, h * 0.38f)
    path.lineTo(w * 0.28f, h * 0.28f)
    path.close()
    drawPath(path, color = PosterAtmosphericBlue)

    path.reset()
    path.moveTo(w * 0.14f, h * 0.64f)
    path.lineTo(w * 0.88f, h * 0.38f)
    path.lineTo(w * 0.34f, h * 0.76f)
    path.close()
    drawPath(path, color = PosterCharcoalInk)

    drawLine(PosterVermilion, Offset(w * 0.28f, h * 0.54f), Offset(w * 0.76f, h * 0.41f), strokeWidth = 3.5.dp.toPx())
    drawCircle(PosterBurntOrange, radius = w * 0.05f, center = Offset(w * 0.18f, h * 0.62f))
}

/**
 * Illustrated Separatist Commander portrait for Intel HQ dossiers.
 */
@Composable
fun IllustratedCommanderPortrait(
    personality: EnemyCommanderPersonality,
    captured: Boolean,
    modifier: Modifier = Modifier,
) {
    val grainBrush = rememberPosterGrainBrush()
    val path = remember { Path() }

    Box(
        modifier = modifier
            .background(PosterCharcoalInk)
            .border(1.5.dp, if (captured) PosterGoldHighlight else PosterVermilion)
            .padding(2.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to PosterStarfieldBlack,
                    0.50f to PosterMidnightNavy,
                    0.82f to PosterVermilion.copy(alpha = 0.68f),
                    1.0f to PosterBurntOrange.copy(alpha = 0.78f),
                ),
            )
            drawPosterStarfield(
                seedStart = personality.ordinal * 41 + 99,
                starCount = 22,
                flareCount = 1,
                maxHeightRatio = 0.58f,
            )
            // Split-lit Separatist tactical droid head & shoulders
            path.reset()
            path.moveTo(w * 0.16f, h)
            path.lineTo(w * 0.30f, h * 0.62f)
            path.lineTo(w * 0.70f, h * 0.62f)
            path.lineTo(w * 0.84f, h)
            path.close()
            drawPath(path, color = PosterMidnightNavy)

            // Angular tactical droid head
            path.reset()
            path.moveTo(w * 0.50f, h * 0.16f)
            path.lineTo(w * 0.28f, h * 0.30f)
            path.lineTo(w * 0.34f, h * 0.58f)
            path.lineTo(w * 0.50f, h * 0.62f)
            path.close()
            drawPath(path, color = PosterAtmosphericBlue)

            path.reset()
            path.moveTo(w * 0.50f, h * 0.16f)
            path.lineTo(w * 0.72f, h * 0.30f)
            path.lineTo(w * 0.66f, h * 0.58f)
            path.lineTo(w * 0.50f, h * 0.62f)
            path.close()
            drawPath(path, color = PosterSeparatistOchre)

            // Glowing red ocular sensors
            val eyeColor = if (captured) PosterMutedCream else PosterVermilion
            drawCircle(eyeColor, radius = w * 0.055f, center = Offset(w * 0.41f, h * 0.40f))
            drawCircle(eyeColor, radius = w * 0.055f, center = Offset(w * 0.59f, h * 0.40f))
            if (personality == EnemyCommanderPersonality.COUNTER_STRIKE) {
                drawLine(PosterAgedCream, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.06f), strokeWidth = 2.dp.toPx())
            }
            drawRect(brush = grainBrush)
        }
    }
}
