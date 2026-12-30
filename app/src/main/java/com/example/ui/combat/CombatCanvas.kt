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
import com.example.combat.CombatSnapshot
import com.example.combat.CombatUnitVisual
import com.example.domain.EnemyUnitType
import com.example.domain.SilhouetteStyle
import com.example.domain.TheaterEnvironment
import com.example.ui.theme.ArcHighlight
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.CloneArmorMuted
import com.example.ui.theme.CloneArmorWhite
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.JediEmerald
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.RepublicCrimson
import com.example.ui.theme.SeparatistBronze
import com.example.ui.theme.SeparatistDanger
import com.example.ui.theme.TacticalAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Projects world coordinates (x in -1..1, y in 0..1) into a rear-and-side 3/4 perspective
 * where friendly units hold the lower-left foreground and enemies approach from upper-right.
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
    // Non-linear perspective curve for depth readability
    val screenY = groundBottom - (groundBottom - horizonY) * (depthT * 0.88f + depthT * depthT * 0.12f)
    val perspScale = (1.12f - depthT * 0.50f).coerceIn(0.45f, 1.20f)
    // Subtle 3/4 diagonal shift: foreground slightly left, far background slightly right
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
                    // Approximate inverse projection for tap-to-focus enemy target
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
            cameraSwayX = snapshot.cameraSwayX,
            w = w,
            h = h,
            shakeX = shakeX,
            shakeY = shakeY,
            path = reusablePath,
        )

        // Draw formation anchor chevron on ground
        val (anchorPos, anchorScale) = projectToScreen(snapshot.formationOffsetX, 0.24f, snapshot.cameraSwayX, w, h)
        drawFormationIndicator(
            center = anchorPos + Offset(shakeX, shakeY),
            scale = anchorScale,
            defensiveWall = snapshot.defensiveWallActiveSec > 0f,
            precisionVolley = snapshot.precisionVolleyActiveSec > 0f,
            path = reusablePath,
        )

        // Sort all units back-to-front (highest y first) for crisp 3/4 overlap
        val sortedUnits = snapshot.units.sortedByDescending { it.y }
        for (unit in sortedUnits) {
            val (pos, scale) = projectToScreen(unit.x, unit.y, snapshot.cameraSwayX, w, h)
            val drawPos = pos + Offset(shakeX, shakeY)
            if (unit.isFriendly) {
                drawFriendlySilhouette(
                    unit = unit,
                    pos = drawPos,
                    scale = scale,
                    isSelected = snapshot.selectedSquadId == unit.squadUnitId,
                    defensiveWall = snapshot.defensiveWallActiveSec > 0f,
                    path = reusablePath,
                )
            } else {
                drawEnemySilhouette(
                    unit = unit,
                    pos = drawPos,
                    scale = scale,
                    path = reusablePath,
                )
            }
        }

        // Draw blaster bolts & missiles
        for (proj in snapshot.projectiles) {
            val (pos, scale) = projectToScreen(proj.x, proj.y, snapshot.cameraSwayX, w, h)
            val tailWorldX = proj.x - proj.vx * 0.038f
            val tailWorldY = proj.y - proj.vy * 0.038f
            val (tailPos, _) = projectToScreen(tailWorldX, tailWorldY, snapshot.cameraSwayX, w, h)
            val p1 = pos + Offset(shakeX, shakeY)
            val p2 = tailPos + Offset(shakeX, shakeY)
            val outerColor = when {
                proj.isMissile -> TacticalAmber
                proj.isFriendly -> HoloCyan
                else -> SeparatistDanger
            }
            val strokeW = (if (proj.isHeavy || proj.isMissile) 6.5f else 4.2f) * scale
            drawLine(
                color = outerColor.copy(alpha = 0.75f),
                start = p2,
                end = p1,
                strokeWidth = strokeW * 1.6f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White,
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
                // Sweeping twin green/cyan orbital strafe beams
                drawLine(
                    color = HoloCyan.copy(alpha = alpha * 0.9f),
                    start = Offset(0f, drawPos.y - 38f),
                    end = Offset(w, drawPos.y + 22f),
                    strokeWidth = 14f * alpha + 4f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(0f, drawPos.y - 38f),
                    end = Offset(w, drawPos.y + 22f),
                    strokeWidth = 5f * alpha + 1.5f,
                    cap = StrokeCap.Round,
                )
            } else {
                val color = if (slash.isJedi) HoloCyan else ArcHighlight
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

        // Draw explosions & EMP waves
        for (exp in snapshot.explosions) {
            val (pos, scale) = projectToScreen(exp.x, exp.y, snapshot.cameraSwayX, w, h)
            val drawPos = pos + Offset(shakeX, shakeY)
            val maxR = exp.radius * w * 0.42f * scale
            val curR = maxR * (0.25f + exp.progress * 0.85f)
            val alpha = (1f - exp.progress).coerceIn(0f, 1f)
            val ringColor = if (exp.isEmp) HoloCyan else TacticalAmber
            drawCircle(
                color = ringColor.copy(alpha = alpha * 0.35f),
                radius = curR,
                center = drawPos,
            )
            drawCircle(
                color = if (exp.isEmp) Color.White.copy(alpha = alpha) else RepublicCrimson.copy(alpha = alpha),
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
                ft.isFriendlyHeal -> JediEmerald
                ft.isCrit -> TacticalAmber
                else -> CloneArmorWhite
            }.copy(alpha = alpha)
            drawFloatingLabel(
                textMeasurer = textMeasurer,
                text = ft.text,
                pos = pos + Offset(shakeX, shakeY - 28f - ft.progress * 26f),
                color = color,
                isCrit = ft.isCrit,
            )
        }
    }
}

private fun DrawScope.drawBattlefieldBackdrop(
    theater: TheaterEnvironment,
    cameraSwayX: Float,
    w: Float,
    h: Float,
    shakeX: Float,
    shakeY: Float,
    path: Path,
) {
    val skyBottom = h * 0.24f
    val accentColor = Color(theater.accentHex)

    // Stark 2003 Clone Wars gradient sky
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(ObsidianNight, accentColor.copy(alpha = 0.28f), ObsidianNight),
            startY = 0f,
            endY = skyBottom + 40f,
        ),
        size = Size(w, skyBottom + 40f),
    )

    // Angular skyline / canyon silhouettes with parallax sway
    val swayShift = -cameraSwayX * w * 0.09f + shakeX * 0.4f
    path.reset()
    path.moveTo(-40f, skyBottom + 8f)
    when (theater) {
        TheaterEnvironment.MUUNILINST_SPIRE -> {
            // Jagged financial spire towers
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
            // Angular foundry monoliths & broken struts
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
    drawPath(path, color = Color(0xFF070A0F))
    drawPath(path, color = accentColor.copy(alpha = 0.45f), style = Stroke(width = 2f))

    // Perspective battlefield terrain plane
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF151C28), Color(0xFF0E131C), Color(0xFF090C12)),
            startY = skyBottom,
            endY = h,
        ),
        topLeft = Offset(0f, skyBottom),
        size = Size(w, h - skyBottom),
    )

    // 3/4 Perspective tactical terrain lines (converging toward horizon right)
    val horizonAnchorX = w * 0.58f - cameraSwayX * w * 0.18f + shakeX
    for (i in -4..4) {
        val bottomX = w * 0.42f + i * w * 0.24f - cameraSwayX * w * 0.25f + shakeX
        val topX = horizonAnchorX + i * w * 0.09f
        drawLine(
            color = accentColor.copy(alpha = 0.13f),
            start = Offset(topX, skyBottom + shakeY),
            end = Offset(bottomX, h),
            strokeWidth = 1.6f,
        )
    }
    // Horizontal depth range bands
    for (r in 1..4) {
        val t = r / 5f
        val lineY = skyBottom + (h - skyBottom) * (t * t * 0.85f + t * 0.15f)
        drawLine(
            color = Color.White.copy(alpha = 0.06f),
            start = Offset(0f, lineY),
            end = Offset(w, lineY),
            strokeWidth = 1.2f,
        )
    }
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
        defensiveWall -> HoloCyan
        precisionVolley -> TacticalAmber
        else -> HoloCyan.copy(alpha = 0.42f)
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

    // Dramatic stark 2003 ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.65f),
        topLeft = Offset(pos.x - w * 0.55f, pos.y - 4f * scale),
        size = Size(w * 1.2f, 11f * scale),
    )

    // Selection or Defensive Wall aura ring
    if (isSelected || defensiveWall) {
        drawOval(
            color = if (defensiveWall) HoloCyan.copy(alpha = 0.65f) else TacticalAmber.copy(alpha = 0.7f),
            topLeft = Offset(pos.x - w * 0.7f, pos.y - 7f * scale),
            size = Size(w * 1.4f, 14f * scale),
            style = Stroke(width = 2.5f * scale),
        )
    }

    val armorColor = when {
        flash -> Color.White
        unit.silhouette == SilhouetteStyle.JEDI_GENERAL -> Color(0xFF473729)
        unit.silhouette == SilhouetteStyle.COMMANDO -> Color(0xFFCBD5E1)
        else -> CloneArmorWhite
    }
    val trimColor = when (unit.silhouette) {
        SilhouetteStyle.ARC_TROOPER, SilhouetteStyle.CLONE_COMMANDER -> RepublicCrimson
        SilhouetteStyle.COMMANDO -> HoloCyan
        SilhouetteStyle.HEAVY_Z6 -> CloneArmorMuted
        SilhouetteStyle.SNIPER -> Color(0xFF38BDF8)
        SilhouetteStyle.ANTI_ARMOR -> TacticalAmber
        SilhouetteStyle.SHOCK_TROOPER -> RepublicCrimson
        SilhouetteStyle.JEDI_GENERAL -> JediEmerald
        else -> RepublicCrimson
    }

    // Angular legs with animated stride
    drawLine(
        color = Color(0xFF1E293B),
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

    // ARC / Commander Kama waist skirt
    if (unit.silhouette == SilhouetteStyle.ARC_TROOPER || unit.silhouette == SilhouetteStyle.CLONE_COMMANDER || unit.silhouette == SilhouetteStyle.JEDI_GENERAL) {
        path.reset()
        path.moveTo(pos.x - w * 0.28f, pos.y - h * 0.42f)
        path.lineTo(pos.x + w * 0.28f, pos.y - h * 0.42f)
        path.lineTo(pos.x + w * 0.36f, pos.y - h * 0.12f)
        path.lineTo(pos.x - w * 0.36f, pos.y - h * 0.12f)
        path.close()
        drawPath(path, color = if (unit.silhouette == SilhouetteStyle.JEDI_GENERAL) Color(0xFF6B4F35) else Color(0xFF1E293B))
    }

    // Angular torso & shoulder pauldrons
    path.reset()
    path.moveTo(pos.x - w * 0.34f, pos.y - h * 0.72f)
    path.lineTo(pos.x + w * 0.34f, pos.y - h * 0.72f)
    path.lineTo(pos.x + w * 0.24f, pos.y - h * 0.36f)
    path.lineTo(pos.x - w * 0.24f, pos.y - h * 0.36f)
    path.close()
    drawPath(path, color = armorColor)
    drawPath(path, color = Color.Black, style = Stroke(width = 1.6f * scale))

    // Crimson/Accent Pauldron Stripe
    drawLine(
        color = trimColor,
        start = Offset(pos.x - w * 0.32f, pos.y - h * 0.68f),
        end = Offset(pos.x + w * 0.32f, pos.y - h * 0.68f),
        strokeWidth = 4f * scale,
    )

    // Shock Trooper angular chest V-chevron & squared heavy pauldrons
    if (unit.silhouette == SilhouetteStyle.SHOCK_TROOPER) {
        drawLine(
            color = RepublicCrimson,
            start = Offset(pos.x - w * 0.22f, pos.y - h * 0.62f),
            end = Offset(pos.x, pos.y - h * 0.48f),
            strokeWidth = 3.2f * scale,
            cap = StrokeCap.Square,
        )
        drawLine(
            color = RepublicCrimson,
            start = Offset(pos.x + w * 0.22f, pos.y - h * 0.62f),
            end = Offset(pos.x, pos.y - h * 0.48f),
            strokeWidth = 3.2f * scale,
            cap = StrokeCap.Square,
        )
    }

    // Helmet / Head Silhouette
    if (unit.silhouette == SilhouetteStyle.JEDI_GENERAL) {
        // Stylized angular Jedi head & hair
        drawCircle(color = Color(0xFFE2B49A), radius = w * 0.22f, center = Offset(pos.x, pos.y - h * 0.85f))
        // Glowing Lightsaber blade angled upward-right toward enemies!
        val saberBase = Offset(pos.x + w * 0.26f, pos.y - h * 0.56f)
        val saberTip = Offset(pos.x + w * 0.78f, pos.y - h * 1.15f)
        drawLine(color = HoloCyan, start = saberBase, end = saberTip, strokeWidth = 6.5f * scale, cap = StrokeCap.Round)
        drawLine(color = Color.White, start = saberBase, end = saberTip, strokeWidth = 2.6f * scale, cap = StrokeCap.Round)
    } else {
        // Angular Phase I Helmet + Fin + T-Visor
        path.reset()
        path.moveTo(pos.x - w * 0.22f, pos.y - h * 0.74f)
        path.lineTo(pos.x - w * 0.24f, pos.y - h * 0.94f)
        path.lineTo(pos.x, pos.y - h * 1.04f) // Helmet fin crest
        path.lineTo(pos.x + w * 0.24f, pos.y - h * 0.94f)
        path.lineTo(pos.x + w * 0.22f, pos.y - h * 0.74f)
        path.close()
        drawPath(path, color = armorColor)
        drawPath(path, color = Color.Black, style = Stroke(width = 1.5f * scale))

        // Iconic T-Visor
        val visorColor = if (unit.silhouette == SilhouetteStyle.COMMANDO) HoloCyan else Color.Black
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

        // Specialization weapon silhouette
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
            color = if (unit.silhouette == SilhouetteStyle.ANTI_ARMOR) TacticalAmber else Color(0xFF334155),
            start = gunStart,
            end = gunEnd,
            strokeWidth = gunThickness,
            cap = StrokeCap.Square,
        )

        // Angular 2003 Clone Wars Riot Blast Shield for Shock Troopers
        if (unit.silhouette == SilhouetteStyle.SHOCK_TROOPER) {
            path.reset()
            path.moveTo(pos.x - w * 0.46f, pos.y - h * 0.70f)
            path.lineTo(pos.x - w * 0.14f, pos.y - h * 0.76f)
            path.lineTo(pos.x - w * 0.10f, pos.y - h * 0.22f)
            path.lineTo(pos.x - w * 0.42f, pos.y - h * 0.16f)
            path.close()
            drawPath(path, color = if (flash) Color.White else Color(0xFF334155))
            drawPath(path, color = Color.Black, style = Stroke(width = 1.8f * scale))
            drawLine(
                color = RepublicCrimson,
                start = Offset(pos.x - w * 0.28f, pos.y - h * 0.68f),
                end = Offset(pos.x - w * 0.25f, pos.y - h * 0.24f),
                strokeWidth = 3.2f * scale,
                cap = StrokeCap.Square,
            )
        }
    }

    // Commando / Jedi Shield shimmer
    if (unit.shieldFraction > 0f) {
        drawCircle(
            color = HoloCyan.copy(alpha = 0.25f + unit.shieldFraction * 0.25f),
            radius = h * 0.58f,
            center = Offset(pos.x, pos.y - h * 0.52f),
            style = Stroke(width = 2.2f * scale),
        )
    }

    // Compact HP Bar above unit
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
        EnemyUnitType.COMMANDER_TACTICAL -> 54f
        EnemyUnitType.B2_SUPER, EnemyUnitType.DROIDEKA -> 48f
        else -> 42f
    } * scale
    val w = h * 0.70f
    val stride = sin(unit.stridePhase) * 3.0f * scale
    val flash = unit.flashTimer > 0f

    // Ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.65f),
        topLeft = Offset(pos.x - w * 0.55f, pos.y - 4f * scale),
        size = Size(w * 1.15f, 11f * scale),
    )

    if (unit.isFocusedTarget) {
        drawCircle(
            color = RepublicCrimson,
            radius = h * 0.70f,
            center = Offset(pos.x, pos.y - h * 0.5f),
            style = Stroke(width = 2.5f * scale),
        )
    }

    when (type) {
        EnemyUnitType.DROIDEKA -> {
            // Iconic curved bronze-brown shell & tripod legs
            drawLine(color = Color(0xFF473729), start = Offset(pos.x - w * 0.3f, pos.y - h * 0.35f), end = Offset(pos.x - w * 0.42f, pos.y), strokeWidth = 4f * scale)
            drawLine(color = Color(0xFF473729), start = Offset(pos.x + w * 0.3f, pos.y - h * 0.35f), end = Offset(pos.x + w * 0.42f, pos.y), strokeWidth = 4f * scale)
            path.reset()
            path.moveTo(pos.x - w * 0.40f, pos.y - h * 0.35f)
            path.lineTo(pos.x - w * 0.32f, pos.y - h * 0.88f)
            path.lineTo(pos.x + w * 0.10f, pos.y - h * 0.98f)
            path.lineTo(pos.x + w * 0.36f, pos.y - h * 0.65f)
            path.lineTo(pos.x + w * 0.25f, pos.y - h * 0.35f)
            path.close()
            drawPath(path, color = if (flash) Color.White else SeparatistBronze)
            drawPath(path, color = Color.Black, style = Stroke(width = 1.6f * scale))
            // Glowing red sensor eyes
            drawCircle(color = SeparatistDanger, radius = 3.2f * scale, center = Offset(pos.x - w * 0.12f, pos.y - h * 0.72f))
        }
        EnemyUnitType.B2_SUPER -> {
            // Broad hunched steel carapace
            drawLine(color = Color(0xFF334155), start = Offset(pos.x - w * 0.20f, pos.y - h * 0.35f), end = Offset(pos.x - w * 0.24f + stride, pos.y), strokeWidth = 6f * scale)
            drawLine(color = Color(0xFF334155), start = Offset(pos.x + w * 0.20f, pos.y - h * 0.35f), end = Offset(pos.x + w * 0.24f - stride, pos.y), strokeWidth = 6f * scale)
            path.reset()
            path.moveTo(pos.x - w * 0.45f, pos.y - h * 0.78f)
            path.lineTo(pos.x, pos.y - h * 0.96f)
            path.lineTo(pos.x + w * 0.45f, pos.y - h * 0.78f)
            path.lineTo(pos.x + w * 0.30f, pos.y - h * 0.34f)
            path.lineTo(pos.x - w * 0.30f, pos.y - h * 0.34f)
            path.close()
            drawPath(path, color = if (flash) Color.White else Color(0xFF475569))
            drawPath(path, color = Color.Black, style = Stroke(width = 1.8f * scale))
            drawCircle(color = SeparatistDanger, radius = 3.0f * scale, center = Offset(pos.x, pos.y - h * 0.74f))
        }
        else -> {
            // B1 / BX Commando / Tactical Commander angular silhouette
            val bodyColor = when {
                flash -> Color.White
                type == EnemyUnitType.COMMANDER_TACTICAL -> TacticalAmber
                type == EnemyUnitType.BX_COMMANDO -> Color(0xFF27272A)
                else -> SeparatistBronze
            }
            drawLine(color = bodyColor, start = Offset(pos.x - w * 0.12f, pos.y - h * 0.40f), end = Offset(pos.x - w * 0.18f + stride, pos.y), strokeWidth = 3.8f * scale)
            drawLine(color = bodyColor, start = Offset(pos.x + w * 0.12f, pos.y - h * 0.40f), end = Offset(pos.x + w * 0.18f - stride, pos.y), strokeWidth = 3.8f * scale)
            // Torso
            path.reset()
            path.moveTo(pos.x - w * 0.24f, pos.y - h * 0.72f)
            path.lineTo(pos.x + w * 0.24f, pos.y - h * 0.72f)
            path.lineTo(pos.x + w * 0.16f, pos.y - h * 0.38f)
            path.lineTo(pos.x - w * 0.16f, pos.y - h * 0.38f)
            path.close()
            drawPath(path, color = bodyColor)
            drawPath(path, color = Color.Black, style = Stroke(width = 1.5f * scale))
            // Elongated angular droid head
            path.reset()
            path.moveTo(pos.x - w * 0.14f, pos.y - h * 0.76f)
            path.lineTo(pos.x - w * 0.24f, pos.y - h * 0.96f)
            path.lineTo(pos.x + w * 0.16f, pos.y - h * 1.00f)
            path.lineTo(pos.x + w * 0.14f, pos.y - h * 0.76f)
            path.close()
            drawPath(path, color = bodyColor)
            drawPath(path, color = Color.Black, style = Stroke(width = 1.4f * scale))
            if (type == EnemyUnitType.COMMANDER_TACTICAL || type == EnemyUnitType.BX_COMMANDO) {
                drawCircle(color = SeparatistDanger, radius = 2.8f * scale, center = Offset(pos.x - w * 0.08f, pos.y - h * 0.87f))
            }
            // E-5 blaster aimed downward-left toward clones
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(pos.x - w * 0.14f, pos.y - h * 0.56f),
                end = Offset(pos.x - w * 0.72f, pos.y - h * 0.40f),
                strokeWidth = 3.0f * scale,
            )
        }
    }

    // Droideka / Commander deflector shield dome
    if (unit.shieldFraction > 0f) {
        val shieldRadius = h * 0.66f
        drawCircle(
            color = TacticalAmber.copy(alpha = 0.18f + unit.shieldFraction * 0.18f),
            radius = shieldRadius,
            center = Offset(pos.x, pos.y - h * 0.48f),
        )
        drawCircle(
            color = TacticalAmber.copy(alpha = 0.75f),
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
    drawPath(path, color = CloneArmorWhite)
    drawPath(path, color = RepublicCrimson, style = Stroke(width = 3f))
    // Swept wings
    drawLine(color = CloneArmorMuted, start = Offset(gx - 10f, gy), end = Offset(gx - 48f, gy - 32f), strokeWidth = 7f)
    drawLine(color = CloneArmorMuted, start = Offset(gx - 10f, gy + 8f), end = Offset(gx - 38f, gy + 34f), strokeWidth = 7f)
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
        color = Color.Black.copy(alpha = 0.7f),
        topLeft = Offset(left - 1f, pos.y - 1f),
        size = Size(width + 2f, barH + 2f),
    )
    drawRect(
        color = if (isFriendly) HoloCyan else SeparatistDanger,
        topLeft = Offset(left, pos.y),
        size = Size(width * hp.coerceIn(0f, 1f), barH),
    )
    if (shield > 0f) {
        drawRect(
            color = if (isFriendly) Color.White else TacticalAmber,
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
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (isCrit) 13.sp else 11.sp,
            color = color,
        ),
    )
    val topLeft = Offset(pos.x - measured.size.width / 2f, pos.y - measured.size.height / 2f)
    drawText(textLayoutResult = measured, topLeft = topLeft)
}
