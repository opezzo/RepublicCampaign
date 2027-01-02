package com.example.ui.combat.sprite

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.combat.CombatExplosionVisual
import com.example.combat.CombatProjectileVisual
import com.example.combat.CombatSlashVisual
import com.example.combat.CombatUnitVisual
import com.example.combat.ImpactVfxVisual
import com.example.combat.sprite.PixelVfxKind
import com.example.combat.sprite.SpriteDirection
import com.example.combat.sprite.WeaponVisualKind
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterDeepCrimson
import com.example.ui.theme.PosterElectricCobalt
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterIceFlare
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterSageHighlight
import com.example.ui.theme.PosterStarburstCore
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Crisp nearest-neighbor / pixel-stepped VFX and dedicated lightsaber renderer aligned to the
 * 1977 Silver Screen theatrical-poster palette.
 */
internal object PixelVfxRenderer {

    private fun DrawScope.pxRect(cx: Float, cy: Float, w: Float, h: Float, color: Color) {
        drawRect(
            color = color,
            topLeft = Offset((cx - w * 0.5f).roundToInt().toFloat(), (cy - h * 0.5f).roundToInt().toFloat()),
            size = Size(w.roundToInt().coerceAtLeast(1).toFloat(), h.roundToInt().coerceAtLeast(1).toFloat()),
        )
    }

    /**
     * Computes weapon muzzle screen offset aligned to the unit's 8-way facing direction.
     */
    fun muzzleOffset(unit: CombatUnitVisual, spriteDrawW: Float, spriteDrawH: Float): Offset {
        val dir = unit.direction
        val rad = dir.toAngleRad()
        val dx = sin(rad)
        val dy = -cos(rad)
        val reachX = spriteDrawW * when (unit.weaponKind) {
            WeaponVisualKind.DC15X_SNIPER -> 0.52f
            WeaponVisualKind.PLX1_LAUNCHER, WeaponVisualKind.AAT_CANNON, WeaponVisualKind.SPIDER_LASER -> 0.44f
            else -> 0.34f
        }
        val reachY = spriteDrawH * 0.34f
        return Offset(dx * reachX, dy * reachY - spriteDrawH * 0.04f)
    }

    /**
     * Renders crisp pixel-stepped muzzle flash bursts when a ranged unit fires.
     */
    fun drawMuzzleFlash(
        scope: DrawScope,
        unit: CombatUnitVisual,
        center: Offset,
        spriteDrawW: Float,
        spriteDrawH: Float,
    ) = with(scope) {
        if (unit.hasLightsaber || unit.muzzleFlash <= 0f) return
        val intensity = unit.muzzleFlash.coerceIn(0f, 1f)
        val offset = muzzleOffset(unit, spriteDrawW, spriteDrawH)
        val mx = center.x + offset.x
        val my = center.y + offset.y
        val cell = (if (unit.weaponKind == WeaponVisualKind.PLX1_LAUNCHER || unit.weaponKind == WeaponVisualKind.AAT_CANNON || unit.weaponKind == WeaponVisualKind.SPIDER_LASER) 3.4f else 2.2f) * density
        val outerColor = when {
            unit.weaponKind == WeaponVisualKind.PLX1_LAUNCHER -> PosterBurntOrange
            unit.weaponKind == WeaponVisualKind.DC15X_SNIPER -> PosterElectricCobalt
            unit.isFriendly -> PosterSteelBlue
            else -> PosterVermilion
        }.copy(alpha = intensity)
        val coreColor = PosterStarburstCore.copy(alpha = intensity)

        // 4-point pixel starburst flare
        pxRect(mx, my, cell * 3.2f, cell * 1.1f, outerColor)
        pxRect(mx, my, cell * 1.1f, cell * 3.2f, outerColor)
        pxRect(mx, my, cell * 1.5f, cell * 1.5f, coreColor)
    }

    /**
     * Dedicated lightsaber rendering strictly for saber-wielding units (Kenobi / JEDI_GENERAL).
     * Supports blade ignition/retraction, white-hot core + cobalt glow, directional Soresu
     * swing arcs, and defensive block guard flare.
     */
    fun drawLightsaber(
        scope: DrawScope,
        unit: CombatUnitVisual,
        center: Offset,
        spriteDrawW: Float,
        spriteDrawH: Float,
    ) = with(scope) {
        if (!unit.hasLightsaber || unit.saberProgress <= 0.02f) return
        val p = unit.saberProgress.coerceIn(0f, 1f)
        val pixel = (spriteDrawW / 24f).coerceAtLeast(1.2f)
        val baseAngleDeg = unit.direction.degrees
        val swingOffsetDeg = when {
            unit.saberSwingProgress > 0f -> {
                val eased = sin(unit.saberSwingProgress * PI.toFloat())
                -68f + 136f * unit.saberSwingProgress + eased * 12f
            }
            unit.isBlocking -> -35f
            else -> 28f
        }
        val rad = ((baseAngleDeg + swingOffsetDeg) * PI / 180.0).toFloat()
        val dirX = sin(rad)
        val dirY = -cos(rad)

        val hiltX = center.x + (if (unit.direction == SpriteDirection.WEST) -3f else 3f) * pixel
        val hiltY = center.y + 1f * pixel
        val bladeLen = 14.5f * pixel * p
        val tipX = hiltX + dirX * bladeLen
        val tipY = hiltY + dirY * bladeLen

        // Soft outer cobalt atmospheric bloom
        drawLine(
            color = PosterElectricCobalt.copy(alpha = 0.34f * p),
            start = Offset(hiltX, hiltY),
            end = Offset(tipX, tipY),
            strokeWidth = 5.6f * pixel,
            cap = StrokeCap.Round,
        )
        // Bright cerulean lightsaber aura
        drawLine(
            color = PosterSteelBlue.copy(alpha = 0.88f * p),
            start = Offset(hiltX, hiltY),
            end = Offset(tipX, tipY),
            strokeWidth = 2.9f * pixel,
            cap = StrokeCap.Round,
        )
        // White-hot Silver Screen core
        drawLine(
            color = PosterAgedCream.copy(alpha = 0.98f * p),
            start = Offset(hiltX, hiltY),
            end = Offset(tipX, tipY),
            strokeWidth = 1.25f * pixel,
            cap = StrokeCap.Round,
        )

        // Ignition flash flare at hilt emitter
        if (p in 0.05f..0.75f) {
            pxRect(hiltX, hiltY, 3.5f * pixel, 3.5f * pixel, PosterStarburstCore.copy(alpha = 1f - p))
        }

        // Directional pixel swing arc ribbon
        if (unit.saberSwingProgress > 0.02f) {
            val sp = unit.saberSwingProgress.coerceIn(0f, 1f)
            val arcAlpha = (1f - sp) * 0.85f
            val arcRadius = bladeLen * 0.92f
            val startDeg = baseAngleDeg - 90f - 62f
            val sweepDeg = 124f * sp.coerceAtLeast(0.2f)
            drawArc(
                color = PosterSteelBlue.copy(alpha = arcAlpha * 0.72f),
                startAngle = startDeg,
                sweepAngle = sweepDeg,
                useCenter = false,
                topLeft = Offset(hiltX - arcRadius, hiltY - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 3.2f * pixel, cap = StrokeCap.Round),
            )
            drawArc(
                color = PosterIceFlare.copy(alpha = arcAlpha),
                startAngle = startDeg + sweepDeg * 0.45f,
                sweepAngle = sweepDeg * 0.55f,
                useCenter = false,
                topLeft = Offset(hiltX - arcRadius, hiltY - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 1.4f * pixel, cap = StrokeCap.Round),
            )
        }

        // Defensive Soresu block shimmer flare
        if (unit.isBlocking) {
            val bx = hiltX + dirX * (bladeLen * 0.55f)
            val by = hiltY + dirY * (bladeLen * 0.55f)
            pxRect(bx, by, 4.2f * pixel, 4.2f * pixel, PosterIceFlare.copy(alpha = 0.82f))
        }
    }

    /**
     * Renders directional pixel-art projectiles for every weapon category.
     */
    fun drawProjectile(
        scope: DrawScope,
        proj: CombatProjectileVisual,
        head: Offset,
        shakeOffset: Offset,
    ) = with(scope) {
        val len = hypot(proj.vx, proj.vy).coerceAtLeast(0.01f)
        val nx = proj.vx / len
        val ny = -proj.vy / len // screen Y is inverted relative to world Y
        val hx = head.x + shakeOffset.x
        val hy = head.y + shakeOffset.y
        val cell = 2.2f * density

        when (proj.vfxKind) {
            PixelVfxKind.ROCKET_MISSILE, PixelVfxKind.TANK_SHELL -> {
                val tailLen = if (proj.vfxKind == PixelVfxKind.ROCKET_MISSILE) 16f * density else 13f * density
                // Smoke pixel trail
                for (step in 1..4) {
                    val f = step / 4f
                    val sx = hx - nx * tailLen * f
                    val sy = hy - ny * tailLen * f
                    pxRect(sx, sy, cell * (1.2f + f * 0.9f), cell * (1.2f + f * 0.9f), PosterMutedCream.copy(alpha = 0.45f * (1f - f * 0.6f)))
                }
                // Orange rocket plume & metallic warhead
                pxRect(hx - nx * 4f * density, hy - ny * 4f * density, cell * 1.9f, cell * 1.9f, PosterBurntOrange)
                pxRect(hx, hy, cell * 2.1f, cell * 2.1f, PosterGoldHighlight)
                pxRect(hx + nx * 1.5f * density, hy + ny * 1.5f * density, cell * 1.1f, cell * 1.1f, PosterStarburstCore)
            }
            PixelVfxKind.EMP_ARC -> {
                val tailLen = 14f * density
                val tx = hx - nx * tailLen
                val ty = hy - ny * tailLen
                drawLine(PosterElectricCobalt.copy(alpha = 0.6f), Offset(tx, ty), Offset(hx, hy), strokeWidth = cell * 1.8f, cap = StrokeCap.Square)
                // Jagged pixel EMP crackle
                val mx = (tx + hx) * 0.5f - ny * 3f * density
                val my = (ty + hy) * 0.5f + nx * 3f * density
                pxRect(mx, my, cell * 1.5f, cell * 1.5f, PosterIceFlare)
                pxRect(hx, hy, cell * 1.9f, cell * 1.9f, PosterSageHighlight)
            }
            PixelVfxKind.SNIPER_BEAM -> {
                val tailLen = 28f * density
                val tx = hx - nx * tailLen
                val ty = hy - ny * tailLen
                drawLine(PosterElectricCobalt.copy(alpha = 0.55f), Offset(tx, ty), Offset(hx, hy), strokeWidth = cell * 2.0f)
                drawLine(PosterIceFlare, Offset(tx, ty), Offset(hx, hy), strokeWidth = cell * 0.9f)
                pxRect(hx, hy, cell * 1.8f, cell * 1.8f, PosterStarburstCore)
            }
            PixelVfxKind.HEAVY_BOLT, PixelVfxKind.SPIDER_LASER_BOLT -> {
                val tailLen = 14f * density
                val tx = hx - nx * tailLen
                val ty = hy - ny * tailLen
                val outer = if (proj.isFriendly) PosterSteelBlue else PosterVermilion
                val core = if (proj.isFriendly) PosterIceFlare else PosterGoldHighlight
                drawLine(outer.copy(alpha = 0.72f), Offset(tx, ty), Offset(hx, hy), strokeWidth = cell * 2.2f, cap = StrokeCap.Square)
                drawLine(core, Offset(tx * 0.35f + hx * 0.65f, ty * 0.35f + hy * 0.65f), Offset(hx, hy), strokeWidth = cell * 1.0f)
                pxRect(hx, hy, cell * 1.7f, cell * 1.7f, PosterStarburstCore)
            }
            else -> {
                // Classic Star Wars blaster bolt (pixel-crisp outer glow + white core)
                val tailLen = 10.5f * density
                val tx = hx - nx * tailLen
                val ty = hy - ny * tailLen
                val outer = if (proj.isFriendly) PosterSteelBlue else PosterVermilion
                val core = if (proj.isFriendly) PosterIceFlare else PosterBurntOrange
                drawLine(outer.copy(alpha = 0.78f), Offset(tx, ty), Offset(hx, hy), strokeWidth = cell * 1.45f, cap = StrokeCap.Square)
                drawLine(core, Offset(tx * 0.25f + hx * 0.75f, ty * 0.25f + hy * 0.75f), Offset(hx, hy), strokeWidth = cell * 0.72f)
            }
        }
    }

    /**
     * Renders pixel-art lightsaber slash waves and gunship bombardment arcs.
     */
    fun drawSlash(
        scope: DrawScope,
        slash: CombatSlashVisual,
        center: Offset,
        canvasWidth: Float,
    ) = with(scope) {
        val r = slash.radius * canvasWidth * (0.38f + slash.progress * 0.92f)
        val alpha = (1f - slash.progress).coerceIn(0f, 1f)
        val cell = 2.6f * density
        if (slash.isJedi) {
            // Sweeping crescent Force/Saber Wave
            drawArc(
                color = PosterElectricCobalt.copy(alpha = alpha * 0.55f),
                startAngle = -155f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r * 0.7f),
                size = Size(r * 2f, r * 1.4f),
                style = Stroke(width = 4.6f * density, cap = StrokeCap.Round),
            )
            drawArc(
                color = PosterIceFlare.copy(alpha = alpha),
                startAngle = -148f,
                sweepAngle = 116f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r * 0.7f),
                size = Size(r * 2f, r * 1.4f),
                style = Stroke(width = 2.0f * density, cap = StrokeCap.Round),
            )
        } else if (slash.isGunship) {
            // High-intensity LAAT/i orbital barrage ring + scorched sparks
            drawCircle(
                color = PosterBurntOrange.copy(alpha = alpha * 0.5f),
                radius = r,
                center = center,
                style = Stroke(width = 5f * density),
            )
            drawCircle(
                color = PosterGoldHighlight.copy(alpha = alpha),
                radius = r * 0.78f,
                center = center,
                style = Stroke(width = 2f * density),
            )
            for (i in 0 until 8) {
                val a = (i * 45f + slash.progress * 25f) * (PI / 180.0)
                val sx = center.x + cos(a).toFloat() * r * 0.85f
                val sy = center.y + sin(a).toFloat() * r * 0.85f
                pxRect(sx, sy, cell * 1.8f, cell * 1.8f, PosterStarburstCore.copy(alpha = alpha))
            }
        } else {
            drawCircle(
                color = PosterGoldHighlight.copy(alpha = alpha * 0.85f),
                radius = r,
                center = center,
                style = Stroke(width = 2.2f * density),
            )
        }
    }

    /**
     * Renders pixel-art explosions with layered fire, core flash, smoke puffs, and flying debris chunks.
     */
    fun drawExplosion(
        scope: DrawScope,
        exp: CombatExplosionVisual,
        center: Offset,
        canvasWidth: Float,
    ) = with(scope) {
        val p = exp.progress.coerceIn(0f, 1f)
        val r = exp.radius * canvasWidth * (0.35f + p * 0.95f)
        val alpha = (1f - p).coerceIn(0f, 1f)
        val cell = (2.8f * density).coerceAtLeast(3f)

        val outerCol = if (exp.isEmp) PosterElectricCobalt else PosterBurntOrange
        val midCol = if (exp.isEmp) PosterSteelBlue else PosterGoldHighlight
        val coreCol = if (exp.isEmp) PosterIceFlare else PosterStarburstCore

        // Stepped pixel ring + expanding smoke clouds
        val puffCount = 8
        for (i in 0 until puffCount) {
            val ang = (i * (360f / puffCount) + p * 18f) * (PI / 180.0)
            val dist = r * (0.45f + p * 0.48f)
            val px = center.x + cos(ang).toFloat() * dist
            val py = center.y + sin(ang).toFloat() * dist
            val debrisSize = cell * (2.2f - p * 0.9f).coerceAtLeast(0.8f)
            pxRect(px, py, debrisSize, debrisSize, if (p > 0.55f && !exp.isEmp) PosterCharcoalInk.copy(alpha = alpha * 0.7f) else outerCol.copy(alpha = alpha * 0.8f))
            if (p < 0.7f && i % 2 == 0) {
                pxRect(px * 0.98f + center.x * 0.02f, py * 0.98f + center.y * 0.02f, cell * 1.1f, cell * 1.1f, PosterDeepCrimson.copy(alpha = alpha * 0.65f))
            }
        }

        // Core blast body
        val coreSize = r * 1.15f * (1f - p * 0.35f)
        pxRect(center.x, center.y, coreSize, coreSize, outerCol.copy(alpha = alpha * 0.62f))
        pxRect(center.x, center.y, coreSize * 0.68f, coreSize * 0.68f, midCol.copy(alpha = alpha * 0.86f))
        if (p < 0.48f) {
            pxRect(center.x, center.y, coreSize * 0.38f, coreSize * 0.38f, coreCol.copy(alpha = (1f - p * 2f).coerceIn(0f, 1f)))
        }
    }

    /**
     * Renders crisp transient impact sparks, shield ripples, lightsaber deflection clashes,
     * miss dust puffs, and smoke/debris bursts.
     */
    fun drawImpactVfx(
        scope: DrawScope,
        fx: ImpactVfxVisual,
        center: Offset,
    ) = with(scope) {
        val p = fx.progress.coerceIn(0f, 1f)
        val alpha = (1f - p).coerceIn(0f, 1f)
        val cell = 2.4f * density
        val spread = (5f + p * 18f) * density

        when (fx.kind) {
            PixelVfxKind.SHIELD_IMPACT -> {
                val r = (8f + p * 16f) * density
                val col = if (fx.isFriendly) PosterSteelBlue else PosterGoldHighlight
                drawCircle(col.copy(alpha = alpha * 0.32f), radius = r, center = center)
                drawCircle(col.copy(alpha = alpha * 0.95f), radius = r, center = center, style = Stroke(width = 1.8f * density))
                pxRect(center.x, center.y - r * 0.6f, cell * 1.5f, cell * 1.5f, PosterIceFlare.copy(alpha = alpha))
            }
            PixelVfxKind.DEFLECT_CLASH -> {
                // High-contrast Starburst clash when Obi-Wan deflects incoming fire!
                val len = (10f + p * 10f) * density
                pxRect(center.x, center.y, len * 1.6f, cell * 0.9f, PosterSteelBlue.copy(alpha = alpha))
                pxRect(center.x, center.y, cell * 0.9f, len * 1.6f, PosterSteelBlue.copy(alpha = alpha))
                pxRect(center.x, center.y, cell * 2.1f, cell * 2.1f, PosterStarburstCore.copy(alpha = alpha))
                for (i in 0 until 4) {
                    val a = (45f + i * 90f) * (PI / 180.0)
                    pxRect(center.x + cos(a).toFloat() * spread, center.y + sin(a).toFloat() * spread, cell, cell, PosterGoldHighlight.copy(alpha = alpha))
                }
            }
            PixelVfxKind.MISS_PUFF -> {
                // Subtle sand/smoke puff for missed shots
                val r = cell * (1.2f + p * 1.4f)
                pxRect(center.x - p * 4f * density, center.y - p * 3f * density, r, r, PosterMutedCream.copy(alpha = alpha * 0.55f))
                pxRect(center.x + p * 3f * density, center.y - p * 2f * density, r * 0.8f, r * 0.8f, PosterAgedCream.copy(alpha = alpha * 0.4f))
            }
            PixelVfxKind.SMOKE_DEBRIS -> {
                for (i in 0 until 4) {
                    val a = (i * 90f + 22f) * (PI / 180.0)
                    val sx = center.x + cos(a).toFloat() * spread * 0.7f
                    val sy = center.y + sin(a).toFloat() * spread * 0.7f - p * 5f * density
                    pxRect(sx, sy, cell * 1.4f, cell * 1.4f, if (i % 2 == 0) PosterCharcoalInk.copy(alpha = alpha * 0.7f) else PosterBurntOrange.copy(alpha = alpha * 0.7f))
                }
            }
            else -> {
                // IMPACT_SPARK
                val sparkCol = if (fx.isFriendly) PosterIceFlare else PosterGoldHighlight
                for (i in 0 until 4) {
                    val a = (i * 90f + 35f) * (PI / 180.0)
                    pxRect(center.x + cos(a).toFloat() * spread * 0.65f, center.y + sin(a).toFloat() * spread * 0.65f, cell * 0.9f, cell * 0.9f, sparkCol.copy(alpha = alpha))
                }
                pxRect(center.x, center.y, cell * 1.3f, cell * 1.3f, PosterStarburstCore.copy(alpha = alpha))
            }
        }
    }
}
