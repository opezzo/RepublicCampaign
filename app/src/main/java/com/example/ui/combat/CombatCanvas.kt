package com.example.ui.combat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combat.CombatSnapshot
import com.example.combat.CombatUnitVisual
import com.example.combat.DefensiveStructureKind
import com.example.combat.LANE_COUNT
import com.example.combat.SquadDeployStatus
import com.example.combat.StructureVisual
import com.example.combat.sprite.SpriteRegistry
import com.example.domain.TheaterEnvironment
import com.example.ui.combat.sprite.PixelSpriteAtlas
import com.example.ui.combat.sprite.PixelVfxRenderer
import com.example.ui.components.drawPosterStarfield
import com.example.ui.components.rememberPosterGrainBrush
import com.example.ui.theme.OswaldFamily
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
import com.example.ui.theme.PosterSageHighlight
import com.example.ui.theme.PosterSeparatistDanger
import com.example.ui.theme.PosterSeparatistOchre
import com.example.ui.theme.PosterStarfieldBlack
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TOP_MARGIN_RATIO = 0.08f
private const val BOTTOM_MARGIN_RATIO = 0.085f

/**
 * Converts simulation world coordinates (x in 0..1 across 5 lanes, y in 0..1 bottom->top)
 * to screen pixels inside the portrait five-lane battlefield canvas.
 */
private fun worldToScreen(wx: Float, wy: Float, w: Float, h: Float): Offset {
    val usableTop = h * TOP_MARGIN_RATIO
    val usableBottom = h * (1f - BOTTOM_MARGIN_RATIO)
    val sx = wx * w
    val sy = usableBottom - wy.coerceIn(0f, 1f) * (usableBottom - usableTop)
    return Offset(sx, sy)
}

@Composable
fun CombatCanvas(
    snapshot: CombatSnapshot,
    onLaneTap: (Int) -> Unit,
    onFocusTargetTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val grainBrush = rememberPosterGrainBrush()
    val reusablePath = remember { Path() }
    val dashedEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }

    val latestSnapshot by rememberUpdatedState(snapshot)
    val latestOnLaneTap by rememberUpdatedState(onLaneTap)
    val latestOnFocusTargetTap by rememberUpdatedState(onFocusTargetTap)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { tapOffset ->
                    val snap = latestSnapshot
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val laneIndex = ((tapOffset.x / w) * LANE_COUNT).toInt().coerceIn(0, LANE_COUNT - 1)

                    // Critical fix: when a READY squad is selected, tapping ANY of the five lanes
                    // immediately deploys that squad instead of letting an enemy hitbox swallow the tap.
                    val selectedSquad = snap.squadHudStates.firstOrNull { it.unitId == snap.selectedSquadId }
                    if (selectedSquad?.deployStatus == SquadDeployStatus.READY) {
                        latestOnLaneTap(laneIndex)
                        return@detectTapGestures
                    }

                    // Otherwise allow direct tap on an enemy unit or enemy structure to lock FOCUS target
                    val hitEnemy = snap.units
                        .filter { !it.isFriendly }
                        .minByOrNull { unit ->
                            val pos = worldToScreen(unit.x, unit.y, w, h)
                            hypot(pos.x - tapOffset.x, pos.y - tapOffset.y)
                        }
                    if (hitEnemy != null) {
                        val pos = worldToScreen(hitEnemy.x, hitEnemy.y, w, h)
                        if (hypot(pos.x - tapOffset.x, pos.y - tapOffset.y) < 34f * density) {
                            latestOnFocusTargetTap(hitEnemy.id)
                            return@detectTapGestures
                        }
                    }

                    val hitStruct = snap.structures
                        .filter { !it.isFriendly && it.kind != DefensiveStructureKind.CAPTURE_RELAY }
                        .minByOrNull { s ->
                            val pos = worldToScreen(s.x, s.y, w, h)
                            hypot(pos.x - tapOffset.x, pos.y - tapOffset.y)
                        }
                    if (hitStruct != null) {
                        val pos = worldToScreen(hitStruct.x, hitStruct.y, w, h)
                        if (hypot(pos.x - tapOffset.x, pos.y - tapOffset.y) < 42f * density) {
                            latestOnFocusTargetTap(hitStruct.id)
                            return@detectTapGestures
                        }
                    }

                    // Fallback: route tap straight to that vertical lane (transfer or lane select)
                    latestOnLaneTap(laneIndex)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val shakeX = if (snapshot.screenShake > 0f) sin(snapshot.elapsedSec * 65f) * 8f * snapshot.screenShake else 0f
        val shakeY = if (snapshot.screenShake > 0f) sin(snapshot.elapsedSec * 52f) * 6f * snapshot.screenShake else 0f
        val laneW = w / LANE_COUNT.toFloat()
        val usableTop = h * TOP_MARGIN_RATIO
        val usableBottom = h * (1f - BOTTOM_MARGIN_RATIO)
        val laneHeight = usableBottom - usableTop

        // 1. Unified 1977 Silver Screen Starfield Backdrop + Theater Horizon
        drawBattlefieldBackdrop(snapshot.mission.theater, w, h, shakeX, shakeY, reusablePath)

        // 2. Five Parallel Vertical Lanes + Dynamic Contested Frontline Zones
        for (lane in snapshot.lanes) {
            val idx = lane.laneIndex
            val left = idx * laneW + shakeX
            val isSelected = idx == snapshot.selectedLaneIndex
            val frontY = usableBottom - lane.frontlineY * laneHeight + shakeY

            // Alternating midnight navy / deep cobalt strips for instant portrait lane clarity
            val baseFill = if (idx % 2 == 0) {
                PosterPanelNavy.copy(alpha = 0.80f)
            } else {
                PosterMidnightNavy.copy(alpha = 0.88f)
            }
            drawRect(
                color = baseFill,
                topLeft = Offset(left, usableTop + shakeY),
                size = Size(laneW, laneHeight),
            )

            // Separatist territory wash above frontline
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to PosterVermilion.copy(alpha = 0.24f),
                    1.0f to PosterBurntOrange.copy(alpha = 0.08f),
                    startY = usableTop + shakeY,
                    endY = frontY,
                ),
                topLeft = Offset(left, usableTop + shakeY),
                size = Size(laneW, (frontY - (usableTop + shakeY)).coerceAtLeast(0f)),
            )

            // Republic territory wash below frontline
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to PosterSteelBlue.copy(alpha = 0.14f),
                    1.0f to PosterAtmosphericBlue.copy(alpha = 0.28f),
                    startY = frontY,
                    endY = usableBottom + shakeY,
                ),
                topLeft = Offset(left, frontY),
                size = Size(laneW, ((usableBottom + shakeY) - frontY).coerceAtLeast(0f)),
            )

            // Selected lane highlight frame
            if (isSelected) {
                drawRect(
                    color = PosterGoldHighlight.copy(alpha = 0.10f),
                    topLeft = Offset(left + 1.dp.toPx(), usableTop + shakeY),
                    size = Size(laneW - 2.dp.toPx(), laneHeight),
                )
                drawRect(
                    color = PosterGoldHighlight.copy(alpha = 0.55f),
                    topLeft = Offset(left + 1.dp.toPx(), usableTop + shakeY),
                    size = Size(laneW - 2.dp.toPx(), laneHeight),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }

            // Lane divider lines
            if (idx > 0) {
                drawLine(
                    color = PosterCreamRule.copy(alpha = 0.42f),
                    start = Offset(left, usableTop + shakeY),
                    end = Offset(left, usableBottom + shakeY),
                    strokeWidth = 1.1.dp.toPx(),
                    pathEffect = dashedEffect,
                )
            }

            // Dynamic Contested Frontline Boundary Marker
            val frontColor = when {
                lane.isUnderAttack -> PosterSeparatistDanger
                lane.republicStrength > lane.enemyStrength + 12f -> PosterSteelBlue
                lane.enemyStrength > lane.republicStrength + 12f -> PosterBurntOrange
                else -> PosterGoldHighlight
            }
            drawLine(
                color = frontColor.copy(alpha = 0.92f),
                start = Offset(left + 3.dp.toPx(), frontY),
                end = Offset(left + laneW - 3.dp.toPx(), frontY),
                strokeWidth = 2.6.dp.toPx(),
            )
            // Small diamond frontline crest
            reusablePath.reset()
            val midX = left + laneW * 0.5f
            val r = 4.dp.toPx()
            reusablePath.moveTo(midX, frontY - r)
            reusablePath.lineTo(midX + r, frontY)
            reusablePath.lineTo(midX, frontY + r)
            reusablePath.lineTo(midX - r, frontY)
            reusablePath.close()
            drawPath(reusablePath, color = frontColor)

            // Bottom lane header / strength badge (L1..L5)
            val badgeText = "L${idx + 1} ${lane.activeOrder.shortCode}"
            val badgeLayout = textMeasurer.measure(
                badgeText,
                style = TextStyle(
                    fontFamily = OswaldFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) PosterGoldHighlight else PosterAgedCream,
                ),
            )
            drawText(
                textLayoutResult = badgeLayout,
                topLeft = Offset(midX - badgeLayout.size.width * 0.5f, usableBottom + 4.dp.toPx()),
            )
            // Tiny tug-of-war strength ratio bar inside bottom deployment bay
            val totalStr = (lane.republicStrength + lane.enemyStrength).coerceAtLeast(1f)
            val repFrac = (lane.republicStrength / totalStr).coerceIn(0f, 1f)
            val barW = laneW - 14.dp.toPx()
            val barY = usableBottom + badgeLayout.size.height + 7.dp.toPx()
            drawRect(
                color = PosterVermilion.copy(alpha = 0.65f),
                topLeft = Offset(left + 7.dp.toPx(), barY),
                size = Size(barW, 4.dp.toPx()),
            )
            drawRect(
                color = PosterSteelBlue,
                topLeft = Offset(left + 7.dp.toPx(), barY),
                size = Size(barW * repFrac, 4.dp.toPx()),
            )

            // Top lane strategic hint tag
            if (lane.strategicTag != "OPEN") {
                val tagLayout = textMeasurer.measure(
                    lane.strategicTag,
                    style = TextStyle(
                        fontFamily = OswaldFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (lane.strategicTag) {
                            "SHIELD GEN" -> PosterGoldHighlight
                            "WEAK" -> PosterSeparatistDanger
                            "PUSH" -> PosterSageHighlight
                            else -> PosterIceFlare
                        },
                    ),
                )
                drawText(
                    textLayoutResult = tagLayout,
                    topLeft = Offset(midX - tagLayout.size.width * 0.5f, usableTop - tagLayout.size.height - 4.dp.toPx()),
                )
            }
        }

        // Top Enemy Zone & Bottom Republic Deployment Zone framing bands
        drawLine(
            color = PosterVermilion.copy(alpha = 0.85f),
            start = Offset(0f, usableTop + shakeY),
            end = Offset(w, usableTop + shakeY),
            strokeWidth = 2.dp.toPx(),
        )
        drawLine(
            color = PosterSteelBlue.copy(alpha = 0.90f),
            start = Offset(0f, usableBottom + shakeY),
            end = Offset(w, usableBottom + shakeY),
            strokeWidth = 2.dp.toPx(),
        )

        // 3. Tactical Lane Transfer Arrows (source -> destination with animated progress)
        for (transfer in snapshot.transfers) {
            val from = worldToScreen(transfer.fromX, transfer.fromY, w, h)
            val to = worldToScreen(transfer.toX, transfer.toY, w, h)
            drawLine(
                color = PosterGoldHighlight.copy(alpha = 0.82f),
                start = Offset(from.x + shakeX, from.y + shakeY),
                end = Offset(to.x + shakeX, to.y + shakeY),
                strokeWidth = 2.2.dp.toPx(),
                pathEffect = dashedEffect,
            )
            val curX = from.x + (to.x - from.x) * transfer.progress + shakeX
            val curY = from.y + (to.y - from.y) * transfer.progress + shakeY
            drawCircle(
                color = PosterGoldHighlight.copy(alpha = 0.28f),
                radius = 14.dp.toPx(),
                center = Offset(curX, curY),
            )
            drawCircle(
                color = PosterGoldHighlight,
                radius = 14.dp.toPx(),
                center = Offset(curX, curY),
                style = Stroke(width = 1.6.dp.toPx()),
            )
            // Destination target marker
            drawCircle(
                color = PosterSteelBlue,
                radius = 6.dp.toPx(),
                center = Offset(to.x + shakeX, to.y + shakeY),
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        // 4. Defensive Structures, Relays, Bases, and Escort Convoy
        for (struct in snapshot.structures) {
            val pos = worldToScreen(struct.x, struct.y, w, h)
            drawBattleStructure(
                struct = struct,
                center = Offset(pos.x + shakeX, pos.y + shakeY),
                laneWidth = laneW,
                path = reusablePath,
                textMeasurer = textMeasurer,
            )
        }

        val shakeOffset = Offset(shakeX, shakeY)

        // 5a. Defeated units playing visual DEATH collapse animation beneath active units
        for (deadUnit in snapshot.dyingUnits) {
            val pos = worldToScreen(deadUnit.x, deadUnit.y, w, h)
            drawBattleUnit(
                unit = deadUnit,
                center = pos + shakeOffset,
                laneWidth = laneW,
                isSelectedSquad = false,
                isDying = true,
            )
        }

        // 5b. Living Units (HD-2D 8-direction cached pixel-art sprites, depth sorted top -> bottom)
        val sortedUnits = snapshot.units.sortedByDescending { it.y }
        for (unit in sortedUnits) {
            val pos = worldToScreen(unit.x, unit.y, w, h)
            val isSelectedSquad = unit.isFriendly && unit.squadUnitId == snapshot.selectedSquadId
            drawBattleUnit(
                unit = unit,
                center = pos + shakeOffset,
                laneWidth = laneW,
                isSelectedSquad = isSelectedSquad,
                isDying = false,
            )
        }

        // 6. Pixel-Art Projectiles, Slashes, Explosions, Impact/Shield/Deflect VFX & Floating Text
        for (proj in snapshot.projectiles) {
            val p = worldToScreen(proj.x, proj.y, w, h)
            PixelVfxRenderer.drawProjectile(this, proj, p, shakeOffset)
        }

        for (slash in snapshot.slashes) {
            val p = worldToScreen(slash.x, slash.y, w, h)
            PixelVfxRenderer.drawSlash(this, slash, p + shakeOffset, w)
        }

        for (exp in snapshot.explosions) {
            val p = worldToScreen(exp.x, exp.y, w, h)
            PixelVfxRenderer.drawExplosion(this, exp, p + shakeOffset, w)
        }

        for (fx in snapshot.impactVfx) {
            val p = worldToScreen(fx.x, fx.y, w, h)
            PixelVfxRenderer.drawImpactVfx(this, fx, p + shakeOffset)
        }

        // LAAT/i Gunship Strafe Flyover Silhouette
        if (snapshot.gunshipFlyoverProgress in 0f..1f) {
            val gx = -80f + (w + 160f) * snapshot.gunshipFlyoverProgress
            val gy = usableTop + laneHeight * 0.42f
            drawGunshipOverlay(Offset(gx, gy), reusablePath)
        }

        for (ft in snapshot.floatingTexts) {
            val p = worldToScreen(ft.x, ft.y, w, h)
            val alpha = (1f - ft.progress).coerceIn(0f, 1f)
            val layout = textMeasurer.measure(
                ft.text,
                style = TextStyle(
                    fontFamily = OswaldFamily,
                    fontSize = if (ft.isCrit) 11.5.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        ft.isFriendlyHeal -> PosterSageHighlight.copy(alpha = alpha)
                        ft.isCrit -> PosterGoldHighlight.copy(alpha = alpha)
                        else -> PosterAgedCream.copy(alpha = alpha)
                    },
                ),
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(p.x - layout.size.width * 0.5f, p.y - layout.size.height * 0.5f),
            )
        }

        // Subtle oil-canvas printed texture overlay uniting entire battlefield
        drawRect(brush = grainBrush)
    }
}

private fun DrawScope.drawBattlefieldBackdrop(
    theater: TheaterEnvironment,
    w: Float,
    h: Float,
    shakeX: Float,
    shakeY: Float,
    path: Path,
) {
    val accent = Color(theater.accentHex)
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to PosterStarfieldBlack,
            0.12f to PosterMidnightNavy,
            0.48f to PosterPanelNavy,
            0.84f to PosterMidnightNavy,
            1.0f to PosterStarfieldBlack,
        ),
        size = Size(w, h),
    )
    drawPosterStarfield(
        seedStart = 1977 + theater.ordinal * 43,
        starCount = 55,
        flareCount = 3,
        maxHeightRatio = 0.22f,
    )
    // Subtle theater atmospheric horizon glow at top behind enemy base
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                PosterElectricCobalt.copy(alpha = 0.32f),
                accent.copy(alpha = 0.14f),
                Color.Transparent,
            ),
            center = Offset(w * 0.5f + shakeX * 0.3f, h * 0.08f + shakeY * 0.3f),
            radius = w * 0.52f,
        ),
        radius = w * 0.52f,
        center = Offset(w * 0.5f + shakeX * 0.3f, h * 0.08f + shakeY * 0.3f),
    )
    // Faint geometric silhouette ridge at the very top horizon
    path.reset()
    path.moveTo(0f, h * 0.08f)
    path.lineTo(w * 0.14f, h * 0.03f)
    path.lineTo(w * 0.28f, h * 0.07f)
    path.lineTo(w * 0.72f, h * 0.07f)
    path.lineTo(w * 0.86f, h * 0.025f)
    path.lineTo(w, h * 0.08f)
    path.close()
    drawPath(path, color = PosterCharcoalInk.copy(alpha = 0.75f))
}

private fun DrawScope.drawBattleStructure(
    struct: StructureVisual,
    center: Offset,
    laneWidth: Float,
    path: Path,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
) {
    when (struct.kind) {
        DefensiveStructureKind.COMMAND_BASE, DefensiveStructureKind.REPUBLIC_BASE -> {
            val isEnemy = !struct.isFriendly
            val barW = size.width * 0.86f
            val barH = 12.dp.toPx()
            val top = center.y - barH * 0.5f
            val left = (size.width - barW) * 0.5f
            drawRoundRect(
                color = PosterCharcoalInk,
                topLeft = Offset(left, top),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
            drawRoundRect(
                color = if (isEnemy) PosterVermilion else PosterSteelBlue,
                topLeft = Offset(left + 1.dp.toPx(), top + 1.dp.toPx()),
                size = Size((barW - 2.dp.toPx()) * struct.hpFraction, barH - 2.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
            drawRoundRect(
                color = if (struct.isFocusedTarget) PosterGoldHighlight else PosterAgedCream.copy(alpha = 0.65f),
                topLeft = Offset(left, top),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                style = Stroke(width = if (struct.isFocusedTarget) 2.2.dp.toPx() else 1.dp.toPx()),
            )
            val txt = "${struct.label} ${(struct.hpFraction * 100).roundToInt()}%"
            val layout = textMeasurer.measure(
                txt,
                style = TextStyle(fontFamily = OswaldFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = PosterAgedCream),
            )
            drawText(layout, topLeft = Offset(center.x - layout.size.width * 0.5f, top - 1.dp.toPx()))
        }
        DefensiveStructureKind.SHIELD_GENERATOR -> {
            val r = (laneWidth * 0.28f).coerceAtMost(20.dp.toPx())
            if (struct.shieldFraction > 0f && !struct.isDisabled) {
                drawCircle(
                    color = PosterSteelBlue.copy(alpha = 0.25f),
                    radius = r * 1.35f,
                    center = center,
                )
                drawCircle(
                    color = PosterSteelBlue,
                    radius = r * 1.35f,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
            path.reset()
            path.moveTo(center.x, center.y - r)
            path.lineTo(center.x + r, center.y)
            path.lineTo(center.x, center.y + r)
            path.lineTo(center.x - r, center.y)
            path.close()
            drawPath(path, color = if (struct.isDisabled) PosterMutedCream else PosterBurntOrange)
            drawPath(path, color = if (struct.isFocusedTarget) PosterGoldHighlight else PosterAgedCream, style = Stroke(width = 1.6.dp.toPx()))
            drawMiniHealthBar(center.x, center.y + r + 4.dp.toPx(), r * 1.8f, struct.hpFraction, PosterVermilion)
        }
        DefensiveStructureKind.CAPTURE_RELAY -> {
            val r = (laneWidth * 0.30f).coerceAtMost(22.dp.toPx())
            val color = when {
                struct.captureProgress >= 0.8f -> PosterSteelBlue
                struct.captureProgress <= -0.8f -> PosterVermilion
                else -> PosterGoldHighlight
            }
            drawCircle(color = color.copy(alpha = 0.22f), radius = r, center = center)
            drawCircle(color = color, radius = r, center = center, style = Stroke(width = 2.dp.toPx()))
            val frac = ((struct.captureProgress + 1f) * 0.5f).coerceIn(0f, 1f)
            drawArc(
                color = PosterSteelBlue,
                startAngle = -90f,
                sweepAngle = 360f * frac,
                useCenter = false,
                topLeft = Offset(center.x - r * 0.72f, center.y - r * 0.72f),
                size = Size(r * 1.44f, r * 1.44f),
                style = Stroke(width = 2.4.dp.toPx()),
            )
        }
        DefensiveStructureKind.TURRET_NEST, DefensiveStructureKind.FORWARD_BUNKER -> {
            val r = (laneWidth * 0.22f).coerceAtMost(15.dp.toPx())
            drawRect(
                color = PosterCharcoalInk,
                topLeft = Offset(center.x - r, center.y - r * 0.8f),
                size = Size(r * 2f, r * 1.6f),
            )
            drawRect(
                color = if (struct.isFocusedTarget) PosterGoldHighlight else PosterSeparatistOchre,
                topLeft = Offset(center.x - r, center.y - r * 0.8f),
                size = Size(r * 2f, r * 1.6f),
                style = Stroke(width = 1.6.dp.toPx()),
            )
            drawCircle(color = PosterVermilion, radius = r * 0.38f, center = center)
            drawMiniHealthBar(center.x, center.y + r + 3.dp.toPx(), r * 1.8f, struct.hpFraction, PosterVermilion)
        }
        DefensiveStructureKind.ESCORT_CONVOY -> {
            val r = (laneWidth * 0.26f).coerceAtMost(18.dp.toPx())
            drawRoundRect(
                color = PosterAtmosphericBlue,
                topLeft = Offset(center.x - r * 0.85f, center.y - r),
                size = Size(r * 1.7f, r * 2f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
            drawRoundRect(
                color = PosterAgedCream,
                topLeft = Offset(center.x - r * 0.85f, center.y - r),
                size = Size(r * 1.7f, r * 2f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 1.8.dp.toPx()),
            )
            drawMiniHealthBar(center.x, center.y + r + 4.dp.toPx(), r * 1.9f, struct.hpFraction, PosterSageHighlight)
        }
    }
}

private fun DrawScope.drawBattleUnit(
    unit: CombatUnitVisual,
    center: Offset,
    laneWidth: Float,
    isSelectedSquad: Boolean,
    isDying: Boolean,
) {
    val resolvedKey = unit.spriteKey.ifEmpty {
        if (unit.isFriendly) {
            SpriteRegistry.profileForSilhouette(unit.silhouette).spriteKey
        } else {
            unit.enemyType?.let { SpriteRegistry.profileForEnemy(it).spriteKey } ?: SpriteRegistry.KEY_B1
        }
    }
    val profile = SpriteRegistry.profileByKey(resolvedKey)
    val baseUnitH = (laneWidth * 0.56f).coerceIn(30.dp.toPx(), 46.dp.toPx())
    val drawH = baseUnitH * profile.displayScale
    val drawW = drawH * (profile.widthPx.toFloat() / profile.heightPx.toFloat())
    val shadowRx = drawW * 0.36f
    val shadowRy = (drawH * 0.12f).coerceAtLeast(3.dp.toPx())
    val footY = center.y + drawH * 0.36f

    // Grounded contact shadow anchoring every HD-2D sprite to the battlefield floor
    drawOval(
        color = PosterCharcoalInk.copy(alpha = if (isDying) 0.28f else 0.56f),
        topLeft = Offset(center.x - shadowRx, footY - shadowRy * 0.5f),
        size = Size(shadowRx * 2f, shadowRy * 2f),
    )

    if (!isDying) {
        if (isSelectedSquad) {
            drawOval(
                color = PosterGoldHighlight.copy(alpha = 0.78f),
                topLeft = Offset(center.x - shadowRx - 3.dp.toPx(), footY - shadowRy - 1.dp.toPx()),
                size = Size((shadowRx + 3.dp.toPx()) * 2f, (shadowRy + 1.dp.toPx()) * 2f),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        if (unit.isFocusedTarget) {
            drawCircle(
                color = PosterGoldHighlight.copy(alpha = 0.92f),
                radius = maxOf(drawW, drawH) * 0.52f,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        if (unit.shieldFraction > 0.05f) {
            val shieldR = maxOf(drawW, drawH) * 0.48f
            drawCircle(
                color = (if (unit.isFriendly) PosterSteelBlue else PosterBurntOrange).copy(alpha = 0.16f),
                radius = shieldR,
                center = center,
            )
            drawCircle(
                color = if (unit.isFriendly) PosterSteelBlue.copy(alpha = 0.85f) else PosterGoldHighlight.copy(alpha = 0.85f),
                radius = shieldR,
                center = center,
                style = Stroke(width = 1.1.dp.toPx()),
            )
        }
    }

    // Crisp nearest-neighbor cached HD-2D pixel-art sprite frame
    val bitmap = PixelSpriteAtlas.getFrame(
        spriteKey = resolvedKey,
        direction = unit.direction,
        animState = unit.animState,
        frameIndex = unit.animFrame,
        isFriendly = unit.isFriendly,
    )
    val bobOffset = if (!isDying) sin(unit.stridePhase) * 0.8.dp.toPx() else 0f
    val dstLeft = (center.x - drawW * 0.5f).roundToInt()
    val dstTop = (center.y - drawH * 0.5f + bobOffset).roundToInt()
    val dstW = drawW.roundToInt().coerceAtLeast(1)
    val dstH = drawH.roundToInt().coerceAtLeast(1)

    drawImage(
        image = bitmap,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(bitmap.width, bitmap.height),
        dstOffset = IntOffset(dstLeft, dstTop),
        dstSize = IntSize(dstW, dstH),
        filterQuality = FilterQuality.None,
        alpha = if (isDying) 0.78f else 1f,
    )

    if (!isDying) {
        val spriteCenter = Offset(center.x, center.y + bobOffset)
        // Subtle hit flash rim highlight (non-destructive overlay)
        if (unit.flashTimer > 0f) {
            drawRect(
                color = PosterAgedCream.copy(alpha = (unit.flashTimer / 0.12f).coerceIn(0f, 0.35f)),
                topLeft = Offset(dstLeft + dstW * 0.2f, dstTop + dstH * 0.15f),
                size = Size(dstW * 0.6f, dstH * 0.7f),
            )
        }

        // Dedicated lightsaber blade, ignition/retraction, swing arc & block flare (saber units ONLY)
        if (unit.hasLightsaber) {
            PixelVfxRenderer.drawLightsaber(this, unit, spriteCenter, drawW, drawH)
        }

        // Directional muzzle flash burst on ranged attacks
        if (unit.muzzleFlash > 0f) {
            PixelVfxRenderer.drawMuzzleFlash(this, unit, spriteCenter, drawW, drawH)
        }

        // Tactical mini health bar neatly tucked below boots
        drawMiniHealthBar(
            centerX = center.x,
            topY = footY + 3.dp.toPx(),
            width = (drawW * 0.78f).coerceAtLeast(18.dp.toPx()),
            hpFraction = unit.hpFraction,
            fillColor = if (unit.isFriendly) PosterSageHighlight else PosterVermilion,
        )
    }
}

private fun DrawScope.drawMiniHealthBar(
    centerX: Float,
    topY: Float,
    width: Float,
    hpFraction: Float,
    fillColor: Color,
) {
    val barH = 2.8.dp.toPx()
    drawRect(
        color = PosterCharcoalInk.copy(alpha = 0.85f),
        topLeft = Offset(centerX - width * 0.5f, topY),
        size = Size(width, barH),
    )
    drawRect(
        color = fillColor,
        topLeft = Offset(centerX - width * 0.5f, topY),
        size = Size(width * hpFraction.coerceIn(0f, 1f), barH),
    )
}

private fun DrawScope.drawGunshipOverlay(center: Offset, path: Path) {
    path.reset()
    path.moveTo(center.x - 28.dp.toPx(), center.y)
    path.lineTo(center.x + 28.dp.toPx(), center.y - 6.dp.toPx())
    path.lineTo(center.x + 12.dp.toPx(), center.y + 8.dp.toPx())
    path.lineTo(center.x - 20.dp.toPx(), center.y + 10.dp.toPx())
    path.close()
    drawPath(path, color = PosterAgedCream)
    drawLine(PosterVermilion, Offset(center.x - 16.dp.toPx(), center.y + 2.dp.toPx()), Offset(center.x + 16.dp.toPx(), center.y - 1.dp.toPx()), strokeWidth = 3.dp.toPx())
    drawLine(PosterSageHighlight, Offset(center.x + 26.dp.toPx(), center.y - 4.dp.toPx()), Offset(center.x + 70.dp.toPx(), center.y + 42.dp.toPx()), strokeWidth = 3.dp.toPx())
}
