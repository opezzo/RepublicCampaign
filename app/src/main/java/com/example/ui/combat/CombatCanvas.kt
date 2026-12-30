package com.example.ui.combat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.combat.BattlefieldObstacleVisual
import com.example.combat.BattlefieldRewardVisual
import com.example.combat.CombatSnapshot
import com.example.combat.CombatUnitVisual
import com.example.combat.ObstacleKind
import com.example.combat.RewardKind
import com.example.combat.RouteLaneType
import com.example.combat.RouteSegmentVisual
import com.example.domain.EnemyUnitType
import com.example.domain.SilhouetteStyle
import com.example.domain.TheaterEnvironment
import com.example.ui.components.rememberPosterGrainBrush
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterCreamRule
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterMidnightNavy
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterPanelNavy
import com.example.ui.theme.PosterSageHighlight
import com.example.ui.theme.PosterSeparatistDanger
import com.example.ui.theme.PosterSeparatistOchre
import com.example.ui.theme.PosterSlateSurface
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion
import kotlin.math.cos
import kotlin.math.sin

/**
 * Projects world coordinates (x in -1..1, y in 0..1.15) into a rear-and-side 3/4 perspective
 * where friendly units hold the lower-left foreground and enemies/obstacles approach from upper-right.
 */
private fun projectToScreen(
    worldX: Float,
    worldY: Float,
    cameraSwayX: Float,
    width: Float,
    height: Float,
): Pair<Offset, Float> {
    val horizonY = height * 0.22f
    val groundBottom = height * 0.94f
    val depthT = worldY.coerceIn(0f, 1.15f)
    val screenY = groundBottom - (groundBottom - horizonY) * (depthT * 0.88f + depthT * depthT * 0.12f)
    val perspScale = (1.12f - depthT * 0.50f).coerceIn(0.45f, 1.20f)
    val diagonalBias = (depthT - 0.35f) * width * 0.12f
    val centerX = width * 0.46f + diagonalBias - cameraSwayX * width * 0.18f
    val spreadWidth = width * 0.44f * perspScale
    val screenX = centerX + worldX * spreadWidth
    return Offset(screenX, screenY) to perspScale
}

@Composable
fun CombatCanvas(
    snapshot: CombatSnapshot,
    onLateralDrag: (deltaNormalized: Float) -> Unit,
    onTapEnemyFocus: (worldX: Float, worldY: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val reusablePath = remember { Path() }
    val grainBrush = rememberPosterGrainBrush()

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val normDelta = (dragAmount / size.width.toFloat().coerceAtLeast(1f)) * 2.15f
                    onLateralDrag(normDelta)
                }
            }
            .pointerInput(snapshot.cameraSwayX) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val horizonY = h * 0.22f
                    val groundBottom = h * 0.94f
                    val worldY = ((groundBottom - offset.y) / (groundBottom - horizonY)).coerceIn(0f, 1f)
                    val perspScale = (1.12f - worldY * 0.50f).coerceIn(0.45f, 1.20f)
                    val diagonalBias = (worldY - 0.35f) * w * 0.12f
                    val centerX = w * 0.46f + diagonalBias - snapshot.cameraSwayX * w * 0.18f
                    val worldX = (offset.x - centerX) / (w * 0.44f * perspScale)
                    onTapEnemyFocus(worldX, worldY)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val shakeX = if (snapshot.screenShake > 0f) sin(snapshot.elapsedSec * 65f) * snapshot.screenShake * 10f else 0f
        val shakeY = if (snapshot.screenShake > 0f) cos(snapshot.elapsedSec * 53f) * snapshot.screenShake * 7f else 0f

        drawBattlefieldBackdrop(
            theater = snapshot.mission.theater,
            scrollDistance = snapshot.scrollDistance,
            cameraSwayX = snapshot.cameraSwayX,
            w = w,
            h = h,
            shakeX = shakeX,
            shakeY = shakeY,
            path = reusablePath,
            grainBrush = grainBrush,
        )

        // Draw scrolling tactical route lane guides on terrain
        for (seg in snapshot.routeChoices) {
            drawRouteSegment(
                seg = seg,
                cameraSwayX = snapshot.cameraSwayX,
                w = w,
                h = h,
                shakeX = shakeX,
                shakeY = shakeY,
                path = reusablePath,
                textMeasurer = textMeasurer,
            )
        }

        // Draw formation anchor chevron on ground
        val (anchorPos, anchorScale) = projectToScreen(snapshot.formationOffsetX, 0.24f, snapshot.cameraSwayX, w, h)
        drawFormationIndicator(
            center = anchorPos + Offset(shakeX, shakeY),
            scale = anchorScale,
            defensiveWall = snapshot.defensiveWallActiveSec > 0f,
            precisionVolley = snapshot.precisionVolleyActiveSec > 0f,
            path = reusablePath,
        )

        // Draw battlefield reward pickups
        for (rew in snapshot.rewards) {
            if (rew.y <= 1.08f) {
                val (pos, scale) = projectToScreen(rew.x, rew.y, snapshot.cameraSwayX, w, h)
                drawRewardPickup(
                    reward = rew,
                    pos = pos + Offset(shakeX, shakeY),
                    scale = scale,
                    path = reusablePath,
                    textMeasurer = textMeasurer,
                )
            }
        }

        // Interleave obstacles & units sorted back-to-front (highest y first) for 3/4 depth occlusion
        val sortedObstacles = snapshot.obstacles.filter { !it.isDisabled && it.y <= 1.08f }.sortedByDescending { it.y }
        val sortedUnits = snapshot.units.sortedByDescending { it.y }
        var obsIdx = 0
        var unitIdx = 0
        while (obsIdx < sortedObstacles.size || unitIdx < sortedUnits.size) {
            val nextObs = sortedObstacles.getOrNull(obsIdx)
            val nextUnit = sortedUnits.getOrNull(unitIdx)
            if (nextObs != null && (nextUnit == null || nextObs.y >= nextUnit.y)) {
                val (pos, scale) = projectToScreen(nextObs.x, nextObs.y, snapshot.cameraSwayX, w, h)
                drawObstacleStructure(
                    obstacle = nextObs,
                    pos = pos + Offset(shakeX, shakeY),
                    scale = scale,
                    w = w,
                    elapsedSec = snapshot.elapsedSec,
                    path = reusablePath,
                    textMeasurer = textMeasurer,
                )
                obsIdx++
            } else if (nextUnit != null) {
                val (pos, scale) = projectToScreen(nextUnit.x, nextUnit.y, snapshot.cameraSwayX, w, h)
                val drawPos = pos + Offset(shakeX, shakeY)
                if (nextUnit.isFriendly) {
                    drawFriendlySilhouette(
                        unit = nextUnit,
                        pos = drawPos,
                        scale = scale,
                        isSelected = snapshot.selectedSquadId == nextUnit.squadUnitId,
                        defensiveWall = snapshot.defensiveWallActiveSec > 0f,
                        path = reusablePath,
                    )
                } else {
                    drawEnemySilhouette(
                        unit = nextUnit,
                        pos = drawPos,
                        scale = scale,
                        path = reusablePath,
                    )
                }
                unitIdx++
            }
        }

        // Draw vintage-lit blaster bolts & missiles
        for (proj in snapshot.projectiles) {
            val (pos, scale) = projectToScreen(proj.x, proj.y, snapshot.cameraSwayX, w, h)
            val tailWorldX = proj.x - proj.vx * 0.038f
            val tailWorldY = proj.y - proj.vy * 0.038f
            val (tailPos, _) = projectToScreen(tailWorldX, tailWorldY, snapshot.cameraSwayX, w, h)
            val p1 = pos + Offset(shakeX, shakeY)
            val p2 = tailPos + Offset(shakeX, shakeY)
            val outerColor = when {
                proj.isMissile -> PosterGoldHighlight
                proj.isFriendly -> PosterSteelBlue
                else -> PosterVermilion
            }
            val strokeW = (if (proj.isHeavy || proj.isMissile) 6.5f else 4.2f) * scale
            drawLine(
                color = outerColor.copy(alpha = 0.85f),
                start = p2,
                end = p1,
                strokeWidth = strokeW * 1.6f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = PosterAgedCream,
                start = p2,
                end = p1,
                strokeWidth = strokeW * 0.65f,
                cap = StrokeCap.Round,
            )
        }

        // Draw saber slashes & LAAT Gunship strafes
        for (slash in snapshot.slashes) {
            val (pos, scale) = projectToScreen(slash.x, slash.y, snapshot.cameraSwayX, w, h)
            val drawPos = pos + Offset(shakeX, shakeY)
            val r = slash.radius * w * 0.35f * scale
            val alpha = (1f - slash.progress).coerceIn(0f, 1f)
            if (slash.isGunship) {
                drawLine(
                    color = PosterBurntOrange.copy(alpha = alpha * 0.92f),
                    start = Offset(0f, drawPos.y - 38f),
                    end = Offset(w, drawPos.y + 22f),
                    strokeWidth = 14f * alpha + 4f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = PosterAgedCream.copy(alpha = alpha),
                    start = Offset(0f, drawPos.y - 38f),
                    end = Offset(w, drawPos.y + 22f),
                    strokeWidth = 5f * alpha + 1.5f,
                    cap = StrokeCap.Round,
                )
            } else {
                val color = if (slash.isJedi) PosterSteelBlue else PosterBurntOrange
                drawArc(
                    color = color.copy(alpha = alpha),
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(drawPos.x - r, drawPos.y - r * 0.6f),
                    size = Size(r * 2f, r * 1.2f),
                    style = Stroke(width = 8f * alpha + 2f, cap = StrokeCap.Round),
                )
            }
        }

        // Draw LAAT Gunship silhouette when flyover is active
        if (snapshot.gunshipFlyoverProgress in 0f..1.1f) {
            drawGunshipSilhouette(
                progress = snapshot.gunshipFlyoverProgress,
                w = w,
                h = h,
                path = reusablePath,
            )
        }

        // Draw painted explosions & EMP waves
        for (exp in snapshot.explosions) {
            val (pos, scale) = projectToScreen(exp.x, exp.y, snapshot.cameraSwayX, w, h)
            val drawPos = pos + Offset(shakeX, shakeY)
            val maxR = exp.radius * w * 0.42f * scale
            val curR = maxR * (0.25f + exp.progress * 0.85f)
            val alpha = (1f - exp.progress).coerceIn(0f, 1f)
            val ringColor = if (exp.isEmp) PosterSteelBlue else PosterBurntOrange
            drawCircle(
                color = ringColor.copy(alpha = alpha * 0.38f),
                radius = curR,
                center = drawPos,
            )
            drawCircle(
                color = if (exp.isEmp) PosterAgedCream.copy(alpha = alpha) else PosterVermilion.copy(alpha = alpha),
                radius = curR,
                center = drawPos,
                style = Stroke(width = 5f * alpha + 1.5f),
            )
        }

        // Draw crisp floating combat damage / status feedback
        for (ft in snapshot.floatingTexts) {
            val (pos, _) = projectToScreen(ft.x, ft.y, snapshot.cameraSwayX, w, h)
            val alpha = (1f - ft.progress).coerceIn(0f, 1f)
            val color = when {
                ft.isFriendlyHeal -> PosterSageHighlight
                ft.isCrit -> PosterGoldHighlight
                else -> PosterAgedCream
            }.copy(alpha = alpha)
            drawFloatingLabel(
                textMeasurer = textMeasurer,
                text = ft.text,
                pos = pos + Offset(shakeX, shakeY - 28f - ft.progress * 26f),
                color = color,
                isCrit = ft.isCrit,
            )
        }

        // Subtle tactile 1977 screen-print ink grain pass across the whole canvas
        drawRect(brush = grainBrush)
    }
}

private fun DrawScope.drawBattlefieldBackdrop(
    theater: TheaterEnvironment,
    scrollDistance: Float,
    cameraSwayX: Float,
    w: Float,
    h: Float,
    shakeX: Float,
    shakeY: Float,
    path: Path,
    grainBrush: ShaderBrush,
) {
    val skyBottom = h * 0.25f
    val accentColor = Color(theater.accentHex)

    // 1977 Theatrical Poster Sky Gradient (Midnight Navy -> Atmospheric Blue -> Vermilion -> Burnt Orange)
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to PosterMidnightNavy,
            0.40f to PosterAtmosphericBlue.copy(alpha = 0.78f),
            0.76f to accentColor.copy(alpha = 0.78f),
            1.0f to PosterBurntOrange.copy(alpha = 0.90f),
            startY = 0f,
            endY = skyBottom + 36f,
        ),
        size = Size(w, skyBottom + 36f),
    )

    // Warm Aged Cream Planetary Disk & Starfighter Silhouettes in Upper-Right Sky
    val swayShift = -cameraSwayX * w * 0.09f + shakeX * 0.4f
    val moonR = skyBottom * 0.42f
    val moonCenter = Offset(w * 0.78f + swayShift * 0.35f, skyBottom * 0.44f + shakeY * 0.3f)
    drawCircle(
        color = PosterAgedCream.copy(alpha = 0.92f),
        radius = moonR,
        center = moonCenter,
    )
    drawCircle(
        color = PosterAtmosphericBlue.copy(alpha = 0.80f),
        radius = moonR * 0.24f,
        center = Offset(moonCenter.x + moonR * 0.22f, moonCenter.y - moonR * 0.24f),
    )
    drawLine(
        color = PosterCharcoalInk.copy(alpha = 0.30f),
        start = Offset(moonCenter.x - moonR * 0.9f, moonCenter.y + moonR * 0.14f),
        end = Offset(moonCenter.x + moonR * 0.9f, moonCenter.y + moonR * 0.14f),
        strokeWidth = 2f,
    )
    // Two miniature banking starfighter silhouettes
    drawTinyBackdropFighter(Offset(moonCenter.x + moonR * 0.56f, moonCenter.y + moonR * 0.25f), scale = 0.85f, path = path)
    drawTinyBackdropFighter(Offset(w * 0.24f + swayShift * 0.25f, skyBottom * 0.34f), scale = 0.65f, path = path)

    // Painted graphic horizon silhouettes with warm burnt-orange edge light
    path.reset()
    path.moveTo(-40f, skyBottom + 8f)
    when (theater) {
        TheaterEnvironment.MUUNILINST_SPIRE -> {
            val spires = listOf(0.06f to 0.14f, 0.18f to 0.08f, 0.34f to 0.16f, 0.52f to 0.06f, 0.70f to 0.15f, 0.86f to 0.09f)
            spires.forEach { (sx, topFactor) ->
                val bx = sx * w + swayShift
                path.lineTo(bx - 24f, skyBottom + 6f)
                path.lineTo(bx - 12f, h * topFactor)
                path.lineTo(bx + 12f, h * topFactor)
                path.lineTo(bx + 26f, skyBottom + 6f)
            }
        }
        TheaterEnvironment.HYPORI_RUINS -> {
            val peaks = listOf(0.10f to 0.12f, 0.28f to 0.17f, 0.48f to 0.09f, 0.68f to 0.14f, 0.88f to 0.11f)
            peaks.forEach { (sx, topFactor) ->
                val bx = sx * w + swayShift
                path.lineTo(bx - 36f, skyBottom + 6f)
                path.lineTo(bx - 6f, h * topFactor)
                path.lineTo(bx + 28f, skyBottom + 6f)
            }
        }
        TheaterEnvironment.JABIIM_TRENCH, TheaterEnvironment.RHEN_VAR_CITADEL -> {
            val ridges = listOf(0.08f to 0.13f, 0.25f to 0.09f, 0.45f to 0.16f, 0.64f to 0.08f, 0.84f to 0.13f)
            ridges.forEach { (sx, topFactor) ->
                val bx = sx * w + swayShift
                path.lineTo(bx - 42f, skyBottom + 6f)
                path.lineTo(bx, h * topFactor)
                path.lineTo(bx + 42f, skyBottom + 6f)
            }
        }
    }
    path.lineTo(w + 40f, skyBottom + 8f)
    path.close()
    drawPath(path, color = PosterCharcoalInk)
    drawPath(path, color = PosterBurntOrange.copy(alpha = 0.72f), style = Stroke(width = 2.2f))

    // Painted vintage ground plane (Atmospheric Navy horizon into deep charcoal ink foreground)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(PosterPanelNavy, PosterMidnightNavy, PosterCharcoalInk),
            startY = skyBottom,
            endY = h,
        ),
        topLeft = Offset(0f, skyBottom),
        size = Size(w, h - skyBottom),
    )

    // Subtle paper grain across terrain & sky
    drawRect(brush = grainBrush)

    // 3/4 Perspective tactical corridor lines (cream & burnt-orange ink rules)
    val horizonAnchorX = w * 0.58f - cameraSwayX * w * 0.18f + shakeX
    for (i in -4..4) {
        val bottomX = w * 0.42f + i * w * 0.24f - cameraSwayX * w * 0.25f + shakeX
        val topX = horizonAnchorX + i * w * 0.09f
        val isLaneDivider = i == -1 || i == 1
        drawLine(
            color = if (isLaneDivider) PosterCreamRule.copy(alpha = 0.36f) else PosterBurntOrange.copy(alpha = 0.14f),
            start = Offset(topX, skyBottom + shakeY),
            end = Offset(bottomX, h),
            strokeWidth = if (isLaneDivider) 2.0f else 1.4f,
        )
    }

    // Continuously scrolling horizontal depth bands
    val bandOffset = (scrollDistance * 0.55f) % 0.20f
    for (r in 0..4) {
        val t = (r * 0.20f + bandOffset).coerceIn(0f, 1f)
        val lineY = skyBottom + (h - skyBottom) * (t * t * 0.85f + t * 0.15f)
        drawLine(
            color = PosterAgedCream.copy(alpha = 0.05f + t * 0.08f),
            start = Offset(0f, lineY),
            end = Offset(w, lineY),
            strokeWidth = 1.2f + t * 0.9f,
        )
    }

    // Scrolling side corridor markers
    for (m in 0..5) {
        val markerYWorld = 1.05f - ((m * 0.20f + (scrollDistance % 0.20f)) * 1.05f)
        if (markerYWorld in 0.05f..1.05f) {
            val (leftPt, lScale) = projectToScreen(-0.88f, markerYWorld, cameraSwayX, w, h)
            val (rightPt, rScale) = projectToScreen(0.88f, markerYWorld, cameraSwayX, w, h)
            drawCircle(
                color = PosterBurntOrange.copy(alpha = 0.56f),
                radius = 4.2f * lScale,
                center = leftPt + Offset(shakeX, shakeY),
            )
            drawCircle(
                color = PosterAgedCream.copy(alpha = 0.48f),
                radius = 4.2f * rScale,
                center = rightPt + Offset(shakeX, shakeY),
            )
        }
    }
}

private fun DrawScope.drawTinyBackdropFighter(
    center: Offset,
    scale: Float,
    path: Path,
) {
    path.reset()
    path.moveTo(center.x - 10f * scale, center.y - 6f * scale)
    path.lineTo(center.x + 8f * scale, center.y - 9f * scale)
    path.lineTo(center.x + 3f * scale, center.y + 3f * scale)
    path.lineTo(center.x + 10f * scale, center.y + 8f * scale)
    path.lineTo(center.x - 7f * scale, center.y + 5f * scale)
    path.close()
    drawPath(path, color = PosterCharcoalInk)
}

private fun DrawScope.drawRouteSegment(
    seg: RouteSegmentVisual,
    cameraSwayX: Float,
    w: Float,
    h: Float,
    shakeX: Float,
    shakeY: Float,
    path: Path,
    textMeasurer: TextMeasurer,
) {
    val y0 = seg.yStart.coerceIn(0.02f, 1.05f)
    val y1 = seg.yEnd.coerceIn(0.02f, 1.08f)
    if (y1 <= y0 + 0.03f) return

    val lanes = listOf(
        Triple(-0.82f to -0.22f, seg.leftType, seg.leftNote),
        Triple(-0.19f to 0.19f, seg.centerType, seg.centerNote),
        Triple(0.22f to 0.82f, seg.rightType, seg.rightNote),
    )

    for ((bounds, laneType, note) in lanes) {
        val (xL, xR) = bounds
        val laneColor = when (laneType) {
            RouteLaneType.SAFE_CORRIDOR -> PosterSageHighlight
            RouteLaneType.SPECIALIST_BREACH -> PosterSteelBlue
            RouteLaneType.HIGH_RISK_CACHE -> PosterGoldHighlight
            RouteLaneType.EXPOSED_FLANK -> PosterVermilion
        }
        val (bl, _) = projectToScreen(xL, y0, cameraSwayX, w, h)
        val (br, _) = projectToScreen(xR, y0, cameraSwayX, w, h)
        val (tr, _) = projectToScreen(xR, y1, cameraSwayX, w, h)
        val (tl, _) = projectToScreen(xL, y1, cameraSwayX, w, h)

        path.reset()
        path.moveTo(bl.x + shakeX, bl.y + shakeY)
        path.lineTo(br.x + shakeX, br.y + shakeY)
        path.lineTo(tr.x + shakeX, tr.y + shakeY)
        path.lineTo(tl.x + shakeX, tl.y + shakeY)
        path.close()
        drawPath(path, color = laneColor.copy(alpha = 0.11f))
        drawPath(path, color = laneColor.copy(alpha = 0.34f), style = Stroke(width = 1.6f))

        if (y0 in 0.28f..0.96f) {
            val midX = (xL + xR) * 0.5f
            val (labelPos, _) = projectToScreen(midX, y0 + 0.03f, cameraSwayX, w, h)
            drawFloatingLabel(
                textMeasurer = textMeasurer,
                text = note,
                pos = labelPos + Offset(shakeX, shakeY),
                color = laneColor.copy(alpha = 0.92f),
                isCrit = false,
            )
        }
    }
}

private fun DrawScope.drawRewardPickup(
    reward: BattlefieldRewardVisual,
    pos: Offset,
    scale: Float,
    path: Path,
    textMeasurer: TextMeasurer,
) {
    val pulse = 1f + sin(reward.pulsePhase) * 0.12f
    val color = when (reward.kind) {
        RewardKind.ABILITY_CHARGE -> PosterSteelBlue
        RewardKind.FIRE_RATE_BOOST -> PosterGoldHighlight
        RewardKind.DAMAGE_BOOST -> PosterVermilion
        RewardKind.DEFENSIVE_BOOST -> PosterSageHighlight
        RewardKind.COMMAND_RESERVE_BOOST -> PosterBurntOrange
    }
    val tag = when (reward.kind) {
        RewardKind.ABILITY_CHARGE -> "AB+"
        RewardKind.FIRE_RATE_BOOST -> "ROF+"
        RewardKind.DAMAGE_BOOST -> "DMG+"
        RewardKind.DEFENSIVE_BOOST -> "SHD+"
        RewardKind.COMMAND_RESERVE_BOOST -> "CMD+"
    }
    val r = 18f * scale * pulse

    // Vintage halo oval
    drawOval(
        color = color.copy(alpha = 0.28f),
        topLeft = Offset(pos.x - r * 1.3f, pos.y - r * 0.45f),
        size = Size(r * 2.6f, r * 0.9f),
    )
    drawOval(
        color = PosterAgedCream.copy(alpha = 0.80f),
        topLeft = Offset(pos.x - r * 1.3f, pos.y - r * 0.45f),
        size = Size(r * 2.6f, r * 0.9f),
        style = Stroke(width = 1.8f * scale),
    )

    // Floating angular holocron diamond
    val cy = pos.y - 20f * scale
    path.reset()
    path.moveTo(pos.x, cy - r * 0.95f)
    path.lineTo(pos.x + r * 0.85f, cy)
    path.lineTo(pos.x, cy + r * 0.95f)
    path.lineTo(pos.x - r * 0.85f, cy)
    path.close()
    drawPath(path, color = color.copy(alpha = 0.92f))
    drawPath(path, color = PosterAgedCream, style = Stroke(width = 1.8f * scale))

    drawFloatingLabel(
        textMeasurer = textMeasurer,
        text = tag,
        pos = Offset(pos.x, cy - r * 1.4f),
        color = PosterAgedCream,
        isCrit = true,
    )
}

private fun DrawScope.drawObstacleStructure(
    obstacle: BattlefieldObstacleVisual,
    pos: Offset,
    scale: Float,
    w: Float,
    elapsedSec: Float,
    path: Path,
    textMeasurer: TextMeasurer,
) {
    val obsPixelW = obstacle.halfWidth * w * 0.82f * scale
    val obsPixelH = 38f * scale
    val warnPulse = obstacle.wrongUnitWarningTimer > 0f

    // Inked cast shadow
    drawOval(
        color = PosterCharcoalInk.copy(alpha = 0.78f),
        topLeft = Offset(pos.x - obsPixelW * 0.95f, pos.y - 5f * scale),
        size = Size(obsPixelW * 1.9f, 13f * scale),
    )

    when (obstacle.kind) {
        ObstacleKind.REINFORCED_BARRICADE -> {
            path.reset()
            path.moveTo(pos.x - obsPixelW, pos.y)
            path.lineTo(pos.x - obsPixelW * 0.75f, pos.y - obsPixelH)
            path.lineTo(pos.x + obsPixelW * 0.75f, pos.y - obsPixelH)
            path.lineTo(pos.x + obsPixelW, pos.y)
            path.close()
            drawPath(path, color = PosterPanelNavy)
            // Warm burnt-orange right rim facet
            drawLine(
                color = PosterBurntOrange,
                start = Offset(pos.x + obsPixelW * 0.72f, pos.y - obsPixelH),
                end = Offset(pos.x + obsPixelW * 0.96f, pos.y),
                strokeWidth = 4f * scale,
            )
            drawPath(path, color = if (warnPulse) PosterGoldHighlight else PosterCharcoalInk, style = Stroke(width = 2.4f * scale))
            drawLine(
                color = PosterVermilion,
                start = Offset(pos.x - obsPixelW * 0.55f, pos.y - obsPixelH * 0.72f),
                end = Offset(pos.x + obsPixelW * 0.55f, pos.y - obsPixelH * 0.72f),
                strokeWidth = 4.5f * scale,
            )
        }
        ObstacleKind.ENERGY_BARRIER -> {
            val pylonW = 10f * scale
            drawRect(
                color = PosterCharcoalInk,
                topLeft = Offset(pos.x - obsPixelW, pos.y - obsPixelH * 1.1f),
                size = Size(pylonW, obsPixelH * 1.1f),
            )
            drawRect(
                color = PosterCharcoalInk,
                topLeft = Offset(pos.x + obsPixelW - pylonW, pos.y - obsPixelH * 1.1f),
                size = Size(pylonW, obsPixelH * 1.1f),
            )
            val flicker = 0.28f + 0.14f * sin(elapsedSec * 24f)
            drawRect(
                color = PosterSteelBlue.copy(alpha = flicker),
                topLeft = Offset(pos.x - obsPixelW + pylonW, pos.y - obsPixelH * 1.02f),
                size = Size((obsPixelW - pylonW) * 2f, obsPixelH * 0.96f),
            )
            drawRect(
                color = if (warnPulse) PosterGoldHighlight else PosterAgedCream,
                topLeft = Offset(pos.x - obsPixelW + pylonW, pos.y - obsPixelH * 1.02f),
                size = Size((obsPixelW - pylonW) * 2f, obsPixelH * 0.96f),
                style = Stroke(width = 2.2f * scale),
            )
        }
        ObstacleKind.ARMORED_BLOCKADE -> {
            // Split-lit Separatist wedge (atmospheric blue left, ochre right)
            path.reset()
            path.moveTo(pos.x - obsPixelW, pos.y)
            path.lineTo(pos.x - obsPixelW * 0.85f, pos.y - obsPixelH * 0.65f)
            path.lineTo(pos.x, pos.y - obsPixelH * 1.15f)
            path.lineTo(pos.x, pos.y)
            path.close()
            drawPath(path, color = PosterAtmosphericBlue)

            path.reset()
            path.moveTo(pos.x, pos.y - obsPixelH * 1.15f)
            path.lineTo(pos.x + obsPixelW * 0.85f, pos.y - obsPixelH * 0.65f)
            path.lineTo(pos.x + obsPixelW, pos.y)
            path.lineTo(pos.x, pos.y)
            path.close()
            drawPath(path, color = PosterSeparatistOchre)

            drawLine(
                color = PosterGoldHighlight,
                start = Offset(pos.x - obsPixelW * 0.4f, pos.y - obsPixelH * 0.45f),
                end = Offset(pos.x + obsPixelW * 0.4f, pos.y - obsPixelH * 0.45f),
                strokeWidth = 4.2f * scale,
            )
            if (warnPulse) {
                drawLine(PosterGoldHighlight, Offset(pos.x - obsPixelW, pos.y), Offset(pos.x, pos.y - obsPixelH * 1.15f), strokeWidth = 3f)
            }
        }
        ObstacleKind.ELEVATED_EMPLACEMENT -> {
            path.reset()
            path.moveTo(pos.x - obsPixelW * 0.55f, pos.y)
            path.lineTo(pos.x - obsPixelW * 0.35f, pos.y - obsPixelH * 1.25f)
            path.lineTo(pos.x + obsPixelW * 0.35f, pos.y - obsPixelH * 1.25f)
            path.lineTo(pos.x + obsPixelW * 0.55f, pos.y)
            path.close()
            drawPath(path, color = PosterCharcoalInk)
            drawPath(path, color = if (warnPulse) PosterGoldHighlight else PosterBurntOrange, style = Stroke(width = 2.0f * scale))
            drawLine(
                color = PosterSeparatistDanger,
                start = Offset(pos.x, pos.y - obsPixelH * 0.98f),
                end = Offset(pos.x - obsPixelW * 0.35f, pos.y - obsPixelH * 0.40f),
                strokeWidth = 5.0f * scale,
                cap = StrokeCap.Square,
            )
            drawCircle(
                color = PosterSeparatistDanger,
                radius = 5.5f * scale,
                center = Offset(pos.x, pos.y - obsPixelH * 1.04f),
            )
        }
        ObstacleKind.DENSE_DEFENSIVE_NEST -> {
            path.reset()
            path.moveTo(pos.x - obsPixelW * 0.9f, pos.y)
            path.lineTo(pos.x - obsPixelW * 0.8f, pos.y - obsPixelH * 0.9f)
            path.lineTo(pos.x + obsPixelW * 0.8f, pos.y - obsPixelH * 0.9f)
            path.lineTo(pos.x + obsPixelW * 0.9f, pos.y)
            path.close()
            drawPath(path, color = PosterSlateSurface)
            drawPath(path, color = if (warnPulse) PosterGoldHighlight else PosterCharcoalInk, style = Stroke(width = 2.2f * scale))
            drawRect(
                color = PosterCharcoalInk,
                topLeft = Offset(pos.x - obsPixelW * 0.55f, pos.y - obsPixelH * 0.65f),
                size = Size(obsPixelW * 1.1f, obsPixelH * 0.22f),
            )
            drawCircle(
                color = PosterSeparatistDanger,
                radius = 3.2f * scale,
                center = Offset(pos.x, pos.y - obsPixelH * 0.54f),
            )
        }
    }

    val barY = pos.y - obsPixelH * 1.38f
    drawUnitHpBar(
        pos = Offset(pos.x, barY),
        width = obsPixelW * 1.3f,
        hp = obstacle.hpFraction,
        shield = 0f,
        isFriendly = false,
        scale = scale,
    )
    drawFloatingLabel(
        textMeasurer = textMeasurer,
        text = if (warnPulse) obstacle.specialistHint else obstacle.kind.label,
        pos = Offset(pos.x, barY - 12f * scale),
        color = if (warnPulse) PosterGoldHighlight else PosterAgedCream.copy(alpha = 0.92f),
        isCrit = warnPulse,
    )
}

private fun DrawScope.drawFormationIndicator(
    center: Offset,
    scale: Float,
    defensiveWall: Boolean,
    precisionVolley: Boolean,
    path: Path,
) {
    val halfW = 135f * scale
    val halfH = 34f * scale
    val color = when {
        defensiveWall -> PosterSteelBlue
        precisionVolley -> PosterGoldHighlight
        else -> PosterAgedCream.copy(alpha = 0.42f)
    }
    path.reset()
    path.moveTo(center.x - halfW, center.y + halfH * 0.4f)
    path.lineTo(center.x, center.y - halfH)
    path.lineTo(center.x + halfW, center.y + halfH * 0.4f)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = if (defensiveWall || precisionVolley) 4f else 2.2f, cap = StrokeCap.Square),
    )
}

private fun DrawScope.drawFriendlySilhouette(
    unit: CombatUnitVisual,
    pos: Offset,
    scale: Float,
    isSelected: Boolean,
    defensiveWall: Boolean,
    path: Path,
) {
    val h = (if (unit.isLeader) 54f else 42f) * scale
    val w = h * 0.68f
    val stride = sin(unit.stridePhase) * 3.5f * scale
    val flash = unit.flashTimer > 0f

    // Dramatic 1977 inked ground shadow
    drawOval(
        color = PosterCharcoalInk.copy(alpha = 0.72f),
        topLeft = Offset(pos.x - w * 0.55f, pos.y - 4f * scale),
        size = Size(w * 1.2f, 11f * scale),
    )

    if (isSelected || defensiveWall) {
        drawOval(
            color = if (defensiveWall) PosterSteelBlue.copy(alpha = 0.75f) else PosterGoldHighlight.copy(alpha = 0.80f),
            topLeft = Offset(pos.x - w * 0.7f, pos.y - 7f * scale),
            size = Size(w * 1.4f, 14f * scale),
            style = Stroke(width = 2.5f * scale),
        )
    }

    val armorColor = when {
        flash -> Color.White
        unit.silhouette == SilhouetteStyle.JEDI_GENERAL -> Color(0xFF4F3828)
        unit.silhouette == SilhouetteStyle.COMMANDO -> PosterMutedCream
        else -> PosterAgedCream
    }
    val trimColor = when (unit.silhouette) {
        SilhouetteStyle.ARC_TROOPER, SilhouetteStyle.CLONE_COMMANDER, SilhouetteStyle.SHOCK_TROOPER -> PosterVermilion
        SilhouetteStyle.COMMANDO, SilhouetteStyle.SNIPER, SilhouetteStyle.ARF_RECON -> PosterSteelBlue
        SilhouetteStyle.HEAVY_Z6 -> PosterCreamRule
        SilhouetteStyle.ANTI_ARMOR, SilhouetteStyle.AIRBORNE -> PosterGoldHighlight
        SilhouetteStyle.JEDI_GENERAL -> PosterSageHighlight
        else -> PosterBurntOrange
    }

    // Split-lit legs (Atmospheric blue shadow left leg, cream/warm right leg)
    drawLine(
        color = PosterAtmosphericBlue,
        start = Offset(pos.x - w * 0.16f, pos.y - h * 0.36f),
        end = Offset(pos.x - w * 0.22f + stride, pos.y),
        strokeWidth = 5.5f * scale,
        cap = StrokeCap.Square,
    )
    drawLine(
        color = armorColor,
        start = Offset(pos.x + w * 0.16f, pos.y - h * 0.36f),
        end = Offset(pos.x + w * 0.22f - stride, pos.y),
        strokeWidth = 5.5f * scale,
        cap = StrokeCap.Square,
    )

    // Kama / Tunic skirt for ARC, Commander, Jedi
    if (unit.silhouette == SilhouetteStyle.ARC_TROOPER || unit.silhouette == SilhouetteStyle.CLONE_COMMANDER || unit.silhouette == SilhouetteStyle.JEDI_GENERAL) {
        path.reset()
        path.moveTo(pos.x - w * 0.28f, pos.y - h * 0.42f)
        path.lineTo(pos.x + w * 0.28f, pos.y - h * 0.42f)
        path.lineTo(pos.x + w * 0.36f, pos.y - h * 0.12f)
        path.lineTo(pos.x - w * 0.36f, pos.y - h * 0.12f)
        path.close()
        drawPath(path, color = if (unit.silhouette == SilhouetteStyle.JEDI_GENERAL) Color(0xFF5D412E) else PosterCharcoalInk)
    }

    // Torso armor plate
    path.reset()
    path.moveTo(pos.x - w * 0.34f, pos.y - h * 0.72f)
    path.lineTo(pos.x + w * 0.34f, pos.y - h * 0.72f)
    path.lineTo(pos.x + w * 0.24f, pos.y - h * 0.36f)
    path.lineTo(pos.x - w * 0.24f, pos.y - h * 0.36f)
    path.close()
    drawPath(path, color = armorColor)
    // Left torso shadow half in atmospheric blue
    path.reset()
    path.moveTo(pos.x - w * 0.34f, pos.y - h * 0.72f)
    path.lineTo(pos.x, pos.y - h * 0.72f)
    path.lineTo(pos.x, pos.y - h * 0.36f)
    path.lineTo(pos.x - w * 0.24f, pos.y - h * 0.36f)
    path.close()
    drawPath(path, color = PosterAtmosphericBlue.copy(alpha = 0.48f))
    // Right rim warm burnt-orange edge
    drawLine(
        color = PosterBurntOrange,
        start = Offset(pos.x + w * 0.33f, pos.y - h * 0.72f),
        end = Offset(pos.x + w * 0.23f, pos.y - h * 0.36f),
        strokeWidth = 2.6f * scale,
    )
    drawPath(path, color = PosterCharcoalInk, style = Stroke(width = 1.6f * scale))

    // Pauldron stripe
    drawLine(
        color = trimColor,
        start = Offset(pos.x - w * 0.32f, pos.y - h * 0.68f),
        end = Offset(pos.x + w * 0.32f, pos.y - h * 0.68f),
        strokeWidth = 4f * scale,
    )

    if (unit.silhouette == SilhouetteStyle.SHOCK_TROOPER) {
        drawLine(
            color = PosterVermilion,
            start = Offset(pos.x - w * 0.22f, pos.y - h * 0.62f),
            end = Offset(pos.x, pos.y - h * 0.48f),
            strokeWidth = 3.2f * scale,
            cap = StrokeCap.Square,
        )
        drawLine(
            color = PosterVermilion,
            start = Offset(pos.x + w * 0.22f, pos.y - h * 0.62f),
            end = Offset(pos.x, pos.y - h * 0.48f),
            strokeWidth = 3.2f * scale,
            cap = StrokeCap.Square,
        )
    }

    if (unit.silhouette == SilhouetteStyle.JEDI_GENERAL) {
        drawCircle(color = PosterAgedCream.copy(alpha = 0.90f), radius = w * 0.22f, center = Offset(pos.x, pos.y - h * 0.85f))
        val saberBase = Offset(pos.x + w * 0.26f, pos.y - h * 0.56f)
        val saberTip = Offset(pos.x + w * 0.78f, pos.y - h * 1.15f)
        drawLine(color = PosterSteelBlue, start = saberBase, end = saberTip, strokeWidth = 6.5f * scale, cap = StrokeCap.Round)
        drawLine(color = PosterAgedCream, start = saberBase, end = saberTip, strokeWidth = 2.6f * scale, cap = StrokeCap.Round)
    } else {
        // Helmet dome (split-lit left atmospheric shadow / right cream + rim highlight)
        path.reset()
        path.moveTo(pos.x - w * 0.22f, pos.y - h * 0.74f)
        path.lineTo(pos.x - w * 0.24f, pos.y - h * 0.94f)
        path.lineTo(pos.x, pos.y - h * 1.04f)
        path.lineTo(pos.x + w * 0.24f, pos.y - h * 0.94f)
        path.lineTo(pos.x + w * 0.22f, pos.y - h * 0.74f)
        path.close()
        drawPath(path, color = armorColor)
        drawPath(path, color = PosterCharcoalInk, style = Stroke(width = 1.5f * scale))

        val visorColor = if (unit.silhouette == SilhouetteStyle.COMMANDO) PosterSteelBlue else PosterCharcoalInk
        drawLine(
            color = visorColor,
            start = Offset(pos.x - w * 0.16f, pos.y - h * 0.87f),
            end = Offset(pos.x + w * 0.18f, pos.y - h * 0.87f),
            strokeWidth = 3.0f * scale,
        )
        drawLine(
            color = visorColor,
            start = Offset(pos.x + w * 0.02f, pos.y - h * 0.87f),
            end = Offset(pos.x + w * 0.02f, pos.y - h * 0.77f),
            strokeWidth = 2.5f * scale,
        )

        val gunStart = Offset(pos.x + w * 0.15f, pos.y - h * 0.56f)
        val gunLen = when (unit.silhouette) {
            SilhouetteStyle.SNIPER -> w * 1.05f
            SilhouetteStyle.HEAVY_Z6 -> w * 0.85f
            SilhouetteStyle.ANTI_ARMOR -> w * 0.90f
            else -> w * 0.65f
        }
        val gunEnd = Offset(gunStart.x + gunLen, gunStart.y - h * 0.18f)
        val gunThickness = if (unit.silhouette == SilhouetteStyle.HEAVY_Z6 || unit.silhouette == SilhouetteStyle.ANTI_ARMOR) 5.5f * scale else 3.2f * scale
        drawLine(
            color = if (unit.silhouette == SilhouetteStyle.ANTI_ARMOR) PosterGoldHighlight else PosterSlateSurface,
            start = gunStart,
            end = gunEnd,
            strokeWidth = gunThickness,
            cap = StrokeCap.Square,
        )

        if (unit.silhouette == SilhouetteStyle.SHOCK_TROOPER) {
            path.reset()
            path.moveTo(pos.x - w * 0.46f, pos.y - h * 0.70f)
            path.lineTo(pos.x - w * 0.14f, pos.y - h * 0.76f)
            path.lineTo(pos.x - w * 0.10f, pos.y - h * 0.22f)
            path.lineTo(pos.x - w * 0.42f, pos.y - h * 0.16f)
            path.close()
            drawPath(path, color = if (flash) Color.White else PosterPanelNavy)
            drawPath(path, color = PosterCharcoalInk, style = Stroke(width = 1.8f * scale))
            drawLine(
                color = PosterVermilion,
                start = Offset(pos.x - w * 0.28f, pos.y - h * 0.68f),
                end = Offset(pos.x - w * 0.25f, pos.y - h * 0.24f),
                strokeWidth = 3.2f * scale,
                cap = StrokeCap.Square,
            )
        }
    }

    if (unit.shieldFraction > 0f) {
        drawCircle(
            color = PosterSteelBlue.copy(alpha = 0.28f + unit.shieldFraction * 0.25f),
            radius = h * 0.58f,
            center = Offset(pos.x, pos.y - h * 0.52f),
            style = Stroke(width = 2.2f * scale),
        )
    }

    drawUnitHpBar(pos = Offset(pos.x, pos.y - h * 1.15f), width = w * 1.05f, hp = unit.hpFraction, shield = unit.shieldFraction, isFriendly = true, scale = scale)
}

private fun DrawScope.drawEnemySilhouette(
    unit: CombatUnitVisual,
    pos: Offset,
    scale: Float,
    path: Path,
) {
    val type = unit.enemyType ?: EnemyUnitType.B1_DROID
    val h = when (type) {
        EnemyUnitType.SPIDER_WALKER_BOSS -> 74f
        EnemyUnitType.AAT_TANK -> 60f
        EnemyUnitType.COMMANDER_TACTICAL -> 54f
        EnemyUnitType.B2_SUPER, EnemyUnitType.DROIDEKA -> 48f
        else -> 42f
    } * scale
    val w = h * 0.72f
    val stride = sin(unit.stridePhase) * 3.0f * scale
    val flash = unit.flashTimer > 0f

    drawOval(
        color = PosterCharcoalInk.copy(alpha = 0.72f),
        topLeft = Offset(pos.x - w * 0.60f, pos.y - 4f * scale),
        size = Size(w * 1.25f, 12f * scale),
    )

    if (unit.isFocusedTarget) {
        drawCircle(
            color = PosterVermilion,
            radius = h * 0.72f,
            center = Offset(pos.x, pos.y - h * 0.5f),
            style = Stroke(width = 2.5f * scale),
        )
    }

    when (type) {
        EnemyUnitType.SPIDER_WALKER_BOSS -> {
            drawLine(color = PosterCharcoalInk, start = Offset(pos.x - w * 0.25f, pos.y - h * 0.50f), end = Offset(pos.x - w * 0.72f, pos.y), strokeWidth = 5.5f * scale)
            drawLine(color = PosterCharcoalInk, start = Offset(pos.x + w * 0.25f, pos.y - h * 0.50f), end = Offset(pos.x + w * 0.72f, pos.y), strokeWidth = 5.5f * scale)
            drawLine(color = PosterAtmosphericBlue, start = Offset(pos.x - w * 0.15f, pos.y - h * 0.48f), end = Offset(pos.x - w * 0.45f, pos.y + 3f * scale), strokeWidth = 4.5f * scale)
            drawLine(color = PosterSeparatistOchre, start = Offset(pos.x + w * 0.15f, pos.y - h * 0.48f), end = Offset(pos.x + w * 0.45f, pos.y + 3f * scale), strokeWidth = 4.5f * scale)
            drawCircle(
                color = if (flash) Color.White else PosterSlateSurface,
                radius = w * 0.42f,
                center = Offset(pos.x, pos.y - h * 0.60f),
            )
            drawCircle(
                color = PosterBurntOrange,
                radius = w * 0.42f,
                center = Offset(pos.x, pos.y - h * 0.60f),
                style = Stroke(width = 3.0f * scale),
            )
            drawLine(color = PosterSeparatistDanger, start = Offset(pos.x, pos.y - h * 0.90f), end = Offset(pos.x, pos.y - h * 1.08f), strokeWidth = 4f * scale)
            drawCircle(color = PosterSeparatistDanger, radius = 5.5f * scale, center = Offset(pos.x, pos.y - h * 0.62f))
        }
        EnemyUnitType.AAT_TANK -> {
            path.reset()
            path.moveTo(pos.x - w * 0.72f, pos.y - h * 0.18f)
            path.lineTo(pos.x - w * 0.45f, pos.y - h * 0.56f)
            path.lineTo(pos.x + w * 0.45f, pos.y - h * 0.56f)
            path.lineTo(pos.x + w * 0.72f, pos.y - h * 0.18f)
            path.close()
            drawPath(path, color = if (flash) Color.White else PosterSeparatistOchre)
            drawPath(path, color = PosterCharcoalInk, style = Stroke(width = 2.0f * scale))
            drawOval(
                color = if (flash) Color.White else PosterBurntOrange.copy(alpha = 0.85f),
                topLeft = Offset(pos.x - w * 0.30f, pos.y - h * 0.86f),
                size = Size(w * 0.60f, h * 0.34f),
            )
            drawLine(
                color = PosterCharcoalInk,
                start = Offset(pos.x, pos.y - h * 0.72f),
                end = Offset(pos.x - w * 0.78f, pos.y - h * 0.50f),
                strokeWidth = 5.2f * scale,
                cap = StrokeCap.Square,
            )
            drawCircle(color = PosterSeparatistDanger, radius = 3.2f * scale, center = Offset(pos.x - w * 0.20f, pos.y - h * 0.40f))
        }
        EnemyUnitType.DROIDEKA -> {
            drawLine(color = PosterCharcoalInk, start = Offset(pos.x - w * 0.3f, pos.y - h * 0.35f), end = Offset(pos.x - w * 0.42f, pos.y), strokeWidth = 4f * scale)
            drawLine(color = PosterCharcoalInk, start = Offset(pos.x + w * 0.3f, pos.y - h * 0.35f), end = Offset(pos.x + w * 0.42f, pos.y), strokeWidth = 4f * scale)
            path.reset()
            path.moveTo(pos.x - w * 0.40f, pos.y - h * 0.35f)
            path.lineTo(pos.x - w * 0.32f, pos.y - h * 0.88f)
            path.lineTo(pos.x + w * 0.10f, pos.y - h * 0.98f)
            path.lineTo(pos.x + w * 0.36f, pos.y - h * 0.65f)
            path.lineTo(pos.x + w * 0.25f, pos.y - h * 0.35f)
            path.close()
            drawPath(path, color = if (flash) Color.White else PosterSeparatistOchre)
            drawPath(path, color = PosterCharcoalInk, style = Stroke(width = 1.6f * scale))
            drawCircle(color = PosterSeparatistDanger, radius = 3.2f * scale, center = Offset(pos.x - w * 0.12f, pos.y - h * 0.72f))
        }
        EnemyUnitType.B2_SUPER -> {
            drawLine(color = PosterAtmosphericBlue, start = Offset(pos.x - w * 0.20f, pos.y - h * 0.35f), end = Offset(pos.x - w * 0.24f + stride, pos.y), strokeWidth = 6f * scale)
            drawLine(color = PosterSlateSurface, start = Offset(pos.x + w * 0.20f, pos.y - h * 0.35f), end = Offset(pos.x + w * 0.24f - stride, pos.y), strokeWidth = 6f * scale)
            path.reset()
            path.moveTo(pos.x - w * 0.45f, pos.y - h * 0.78f)
            path.lineTo(pos.x, pos.y - h * 0.96f)
            path.lineTo(pos.x + w * 0.45f, pos.y - h * 0.78f)
            path.lineTo(pos.x + w * 0.30f, pos.y - h * 0.34f)
            path.lineTo(pos.x - w * 0.30f, pos.y - h * 0.34f)
            path.close()
            drawPath(path, color = if (flash) Color.White else PosterPanelNavy)
            drawLine(PosterBurntOrange, Offset(pos.x + w * 0.42f, pos.y - h * 0.76f), Offset(pos.x + w * 0.28f, pos.y - h * 0.34f), strokeWidth = 2.6f * scale)
            drawPath(path, color = PosterCharcoalInk, style = Stroke(width = 1.8f * scale))
            drawCircle(color = PosterSeparatistDanger, radius = 3.0f * scale, center = Offset(pos.x, pos.y - h * 0.74f))
        }
        else -> {
            val bodyColor = when {
                flash -> Color.White
                type == EnemyUnitType.COMMANDER_TACTICAL -> PosterGoldHighlight
                type == EnemyUnitType.BX_COMMANDO -> PosterCharcoalInk
                else -> PosterSeparatistOchre
            }
            drawLine(color = bodyColor, start = Offset(pos.x - w * 0.12f, pos.y - h * 0.40f), end = Offset(pos.x - w * 0.18f + stride, pos.y), strokeWidth = 3.8f * scale)
            drawLine(color = bodyColor, start = Offset(pos.x + w * 0.12f, pos.y - h * 0.40f), end = Offset(pos.x + w * 0.18f - stride, pos.y), strokeWidth = 3.8f * scale)
            path.reset()
            path.moveTo(pos.x - w * 0.24f, pos.y - h * 0.72f)
            path.lineTo(pos.x + w * 0.24f, pos.y - h * 0.72f)
            path.lineTo(pos.x + w * 0.16f, pos.y - h * 0.38f)
            path.lineTo(pos.x - w * 0.16f, pos.y - h * 0.38f)
            path.close()
            drawPath(path, color = bodyColor)
            drawPath(path, color = PosterCharcoalInk, style = Stroke(width = 1.5f * scale))
            path.reset()
            path.moveTo(pos.x - w * 0.14f, pos.y - h * 0.76f)
            path.lineTo(pos.x - w * 0.24f, pos.y - h * 0.96f)
            path.lineTo(pos.x + w * 0.16f, pos.y - h * 1.00f)
            path.lineTo(pos.x + w * 0.14f, pos.y - h * 0.76f)
            path.close()
            drawPath(path, color = bodyColor)
            drawPath(path, color = PosterCharcoalInk, style = Stroke(width = 1.4f * scale))
            if (type == EnemyUnitType.COMMANDER_TACTICAL || type == EnemyUnitType.BX_COMMANDO) {
                drawCircle(color = PosterSeparatistDanger, radius = 2.8f * scale, center = Offset(pos.x - w * 0.08f, pos.y - h * 0.87f))
            }
            drawLine(
                color = PosterSlateSurface,
                start = Offset(pos.x - w * 0.14f, pos.y - h * 0.56f),
                end = Offset(pos.x - w * 0.72f, pos.y - h * 0.40f),
                strokeWidth = 3.0f * scale,
            )
        }
    }

    if (unit.shieldFraction > 0f) {
        val shieldRadius = h * 0.66f
        drawCircle(
            color = PosterGoldHighlight.copy(alpha = 0.20f + unit.shieldFraction * 0.18f),
            radius = shieldRadius,
            center = Offset(pos.x, pos.y - h * 0.48f),
        )
        drawCircle(
            color = PosterGoldHighlight.copy(alpha = 0.78f),
            radius = shieldRadius,
            center = Offset(pos.x, pos.y - h * 0.48f),
            style = Stroke(width = 2.4f * scale),
        )
    }

    drawUnitHpBar(
        pos = Offset(pos.x, pos.y - h * 1.12f),
        width = if (unit.isEnemyCommander) w * 1.4f else w * 1.0f,
        hp = unit.hpFraction,
        shield = unit.shieldFraction,
        isFriendly = false,
        scale = scale,
    )
}

private fun DrawScope.drawGunshipSilhouette(
    progress: Float,
    w: Float,
    h: Float,
    path: Path,
) {
    val gx = w * (-0.15f + progress * 1.35f)
    val gy = h * (0.28f + progress * 0.18f)
    path.reset()
    path.moveTo(gx - 55f, gy)
    path.lineTo(gx + 48f, gy - 14f)
    path.lineTo(gx + 78f, gy + 4f)
    path.lineTo(gx - 12f, gy + 18f)
    path.close()
    drawPath(path, color = PosterAgedCream)
    drawPath(path, color = PosterVermilion, style = Stroke(width = 3f))
    drawLine(color = PosterAtmosphericBlue, start = Offset(gx - 10f, gy), end = Offset(gx - 48f, gy - 32f), strokeWidth = 7f)
    drawLine(color = PosterCharcoalInk, start = Offset(gx - 10f, gy + 8f), end = Offset(gx - 38f, gy + 34f), strokeWidth = 7f)
    drawCircle(color = PosterBurntOrange, radius = 6f, center = Offset(gx - 45f, gy + 2f))
}

private fun DrawScope.drawUnitHpBar(
    pos: Offset,
    width: Float,
    hp: Float,
    shield: Float,
    isFriendly: Boolean,
    scale: Float,
) {
    val barH = 3.5f * scale
    val left = pos.x - width * 0.5f
    drawRect(
        color = PosterCharcoalInk.copy(alpha = 0.85f),
        topLeft = Offset(left - 1f, pos.y - 1f),
        size = Size(width + 2f, barH + 2f),
    )
    drawRect(
        color = if (isFriendly) PosterSteelBlue else PosterVermilion,
        topLeft = Offset(left, pos.y),
        size = Size(width * hp.coerceIn(0f, 1f), barH),
    )
    if (shield > 0f) {
        drawRect(
            color = if (isFriendly) PosterAgedCream else PosterGoldHighlight,
            topLeft = Offset(left, pos.y - barH - 1.5f),
            size = Size(width * shield.coerceIn(0f, 1f), barH * 0.75f),
        )
    }
}

private fun DrawScope.drawFloatingLabel(
    textMeasurer: TextMeasurer,
    text: String,
    pos: Offset,
    color: Color,
    isCrit: Boolean,
) {
    val measured = textMeasurer.measure(
        text = text,
        style = TextStyle(
            fontFamily = OswaldFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (isCrit) 13.sp else 11.sp,
            color = color,
        ),
    )
    val topLeft = Offset(pos.x - measured.size.width / 2f, pos.y - measured.size.height / 2f)
    drawText(textLayoutResult = measured, topLeft = topLeft)
}
