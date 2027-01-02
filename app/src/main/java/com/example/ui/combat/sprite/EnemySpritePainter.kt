package com.example.ui.combat.sprite

import com.example.combat.sprite.SpriteDirection
import com.example.combat.sprite.SpriteRegistry
import com.example.ui.combat.sprite.PixelSpritePalette as P

/**
 * Non-mirrored 8-direction HD-2D pixel-art sprite painter for all 7 existing Separatist enemies:
 * B1 Battle Droid, B2 Super Battle Droid, Droideka Destroyer, BX Commando Droid,
 * Tactical Commander, AAT Battle Tank, and Spider Walker Boss.
 */
internal object EnemySpritePainter {

    fun paint(
        buf: PixelGridBuffer,
        spriteKey: String,
        dir: SpriteDirection,
        pose: SpritePose,
    ) {
        buf.clear()
        when (spriteKey) {
            SpriteRegistry.KEY_B1 -> paintB1(buf, dir, pose)
            SpriteRegistry.KEY_B2 -> paintB2(buf, dir, pose)
            SpriteRegistry.KEY_DROIDEKA -> paintDroideka(buf, dir, pose)
            SpriteRegistry.KEY_BX -> paintBX(buf, dir, pose)
            SpriteRegistry.KEY_TACTICAL_CMD -> paintTacticalCommander(buf, dir, pose)
            SpriteRegistry.KEY_AAT -> paintAAT(buf, dir, pose)
            SpriteRegistry.KEY_SPIDER_BOSS -> paintSpiderWalker(buf, dir, pose)
            else -> paintB1(buf, dir, pose)
        }
        buf.applyOutline(P.INK)
        if (pose == SpritePose.HIT) {
            buf.applyTint(P.HIT_FLASH, 0.45f)
        } else if (pose == SpritePose.DEATH_DOWN) {
            buf.applyAlpha(0.68f)
        }
    }

    private fun dirDx(dir: SpriteDirection): Int = when (dir) {
        SpriteDirection.EAST, SpriteDirection.NORTHEAST, SpriteDirection.SOUTHEAST -> 1
        SpriteDirection.WEST, SpriteDirection.NORTHWEST, SpriteDirection.SOUTHWEST -> -1
        else -> 0
    }

    private fun dirDy(dir: SpriteDirection): Int = when (dir) {
        SpriteDirection.NORTH, SpriteDirection.NORTHEAST, SpriteDirection.NORTHWEST -> -1
        SpriteDirection.SOUTH, SpriteDirection.SOUTHEAST, SpriteDirection.SOUTHWEST -> 1
        else -> 0
    }

    private fun paintB1(buf: PixelGridBuffer, dir: SpriteDirection, pose: SpritePose) {
        if (pose == SpritePose.DEATH_FALL || pose == SpritePose.DEATH_DOWN) {
            buf.rect(6, 20, 12, 3, P.B1_MID)
            buf.rect(4, 19, 4, 3, P.B1_HI)
            buf.px(16, 21, P.GUNMETAL_DARK)
            return
        }
        val cx = buf.width / 2
        val bob = if (pose == SpritePose.STRIDE_A || pose == SpritePose.STRIDE_B) -1 else 0
        val stride = if (pose == SpritePose.STRIDE_A) -1 else if (pose == SpritePose.STRIDE_B) 1 else 0
        val dx = dirDx(dir)
        val dy = dirDy(dir)

        // Thin skeletal legs
        buf.vLine(cx - 2, 17 + bob, 24 + stride, P.B1_SHADE)
        buf.vLine(cx + 2, 17 + bob, 24 - stride, P.B1_MID)
        buf.hLine(cx - 3, cx - 1, 24 + stride, P.B1_SHADE)
        buf.hLine(cx + 1, cx + 3, 24 - stride, P.B1_MID)

        // Slender waist & chest plate
        buf.vLine(cx, 14 + bob, 17 + bob, P.B1_SHADE)
        buf.shadedRect(cx - 3, 10 + bob, 6, 5, P.B1_HI, P.B1_MID, P.B1_SHADE)

        // Comlink backpack + twin antennae
        if (dir.isRearFacing) {
            buf.shadedRect(cx - 2, 10 + bob, 4, 5, P.B1_MID, P.B1_SHADE, P.CHARCOAL)
            buf.vLine(cx - 1, 4 + bob, 10 + bob, P.GUNMETAL_LIGHT)
            buf.vLine(cx + 2, 6 + bob, 10 + bob, P.GUNMETAL)
        } else {
            buf.vLine(cx - 2, 5 + bob, 10 + bob, P.GUNMETAL)
        }

        // Elongated B1 head
        val headShift = dx * 1
        buf.shadedRect(cx - 2 + headShift, 4 + bob, 4, 5, P.B1_HI, P.B1_MID, P.B1_SHADE)
        if (!dir.isRearFacing) {
            buf.rect(cx - 1 + headShift, 8 + bob, 2, 2, P.B1_MID) // snout
            buf.px(cx - 1 + headShift, 6 + bob, P.INK)
            buf.px(cx + 1 + headShift, 6 + bob, P.INK)
        }

        // E-5 blaster carbine (right hand side)
        val wx = if (dir.isRearFacing) cx + 3 else cx - 3 + dx * 2
        val wy = 13 + bob + (if (pose == SpritePose.ATTACK_A) -1 else 0)
        buf.line(wx, wy, wx + dx * 4, wy + dy * 4, P.GUNMETAL_DARK)
        buf.px(wx + dx * 4, wy + dy * 4, P.VISOR_GLOW_RED)
    }

    private fun paintB2(buf: PixelGridBuffer, dir: SpriteDirection, pose: SpritePose) {
        if (pose == SpritePose.DEATH_FALL || pose == SpritePose.DEATH_DOWN) {
            buf.shadedRect(5, 19, 14, 6, P.B2_HI, P.B2_MID, P.B2_SHADE)
            buf.px(10, 21, P.VERMILION_MID)
            return
        }
        val cx = buf.width / 2
        val bob = if (pose == SpritePose.STRIDE_A || pose == SpritePose.STRIDE_B) -1 else 0
        val stride = if (pose == SpritePose.STRIDE_A) -1 else if (pose == SpritePose.STRIDE_B) 1 else 0
        val dx = dirDx(dir)
        val dy = dirDy(dir)

        // Heavy armored legs
        buf.shadedRect(cx - 4, 18 + bob + stride / 2, 3, 7, P.B2_MID, P.B2_SHADE, P.CHARCOAL)
        buf.shadedRect(cx + 1, 18 + bob - stride / 2, 3, 7, P.B2_HI, P.B2_MID, P.B2_SHADE)

        // Bulky hunched upper carapace & recessed head
        val bodyW = if (dir == SpriteDirection.EAST || dir == SpriteDirection.WEST) 9 else 12
        buf.shadedRect(cx - bodyW / 2, 6 + bob, bodyW, 12, P.B2_HI, P.B2_MID, P.B2_SHADE)
        buf.hLine(cx - 3, cx + 3, 5 + bob, P.B2_HI)
        if (!dir.isRearFacing) {
            // Chest armor crease & glowing crimson chest indicator
            buf.hLine(cx - 3, cx + 3, 9 + bob, P.B2_SHADE)
            buf.px(cx + 2, 11 + bob, P.VISOR_GLOW_RED)
            buf.px(cx + dx, 8 + bob, P.VISOR_GLOW_RED) // recessed eye
        }

        // Right-arm twin wrist blaster (asymmetric!)
        val rightScreenSign = if (dir.isRearFacing) 1 else -1
        val armX = when (dir) {
            SpriteDirection.EAST -> cx + 4
            SpriteDirection.WEST -> cx - 5
            else -> cx + rightScreenSign * (bodyW / 2)
        }
        buf.rect(armX - 1, 12 + bob, 3, 4, P.GUNMETAL)
        buf.line(armX, 13 + bob, armX + dx * 4, 13 + bob + dy * 4, P.GUNMETAL_DARK, thickness = 2)
        buf.px(armX + dx * 4, 13 + bob + dy * 4, if (pose == SpritePose.ATTACK_A) P.VERMILION_HI else P.GUNMETAL_LIGHT)
    }

    private fun paintDroideka(buf: PixelGridBuffer, dir: SpriteDirection, pose: SpritePose) {
        if (pose == SpritePose.DEATH_FALL || pose == SpritePose.DEATH_DOWN) {
            // Folded bronzed wheel shell
            buf.fillOval(buf.width * 0.5f, 20f, 7f, 5f, P.BRONZE_MID)
            buf.fillOval(buf.width * 0.5f, 19f, 5f, 3f, P.BRONZE_SHADE)
            return
        }
        val cx = buf.width / 2
        val bob = if (pose == SpritePose.STRIDE_A || pose == SpritePose.STRIDE_B) -1 else 0
        val dx = dirDx(dir)
        val dy = dirDy(dir)

        // Three splayed bronze tripod legs
        buf.line(cx - 2, 18 + bob, cx - 8, 25, P.BRONZE_SHADE, thickness = 2)
        buf.line(cx + 2, 18 + bob, cx + 8, 25, P.BRONZE_MID, thickness = 2)
        buf.line(cx, 18 + bob, cx + dx * 2, 26, P.BRONZE_HI)

        // Curved dorsal bronze carapace spines
        buf.fillOval(cx.toFloat() - dx, (11 + bob).toFloat(), 6f, 6.5f, P.BRONZE_MID)
        buf.hLine(cx - 4, cx + 4, 6 + bob, P.BRONZE_HI)
        buf.hLine(cx - 5, cx + 5, 9 + bob, P.BRONZE_SHADE)
        buf.shadedRect(cx - 3, 12 + bob, 6, 7, P.BRONZE_HI, P.BRONZE_MID, P.BRONZE_SHADE)

        // Stalk head & trio of glowing crimson sensor eyes
        if (!dir.isRearFacing) {
            buf.px(cx + dx * 2, 9 + bob, P.VISOR_GLOW_RED)
            buf.px(cx + dx * 2 - 2, 10 + bob, P.VISOR_GLOW_RED)
            buf.px(cx + dx * 2 + 2, 10 + bob, P.VISOR_GLOW_RED)
        }

        // Dual wing-mounted twin blasters
        val recoil = if (pose == SpritePose.ATTACK_A) -1 else 0
        buf.line(cx - 6, 15 + bob + recoil, cx - 7 + dx * 4, 15 + bob + dy * 4 + recoil, P.GUNMETAL_LIGHT)
        buf.line(cx + 6, 15 + bob + recoil, cx + 7 + dx * 4, 15 + bob + dy * 4 + recoil, P.GUNMETAL_LIGHT)
        buf.px(cx - 7 + dx * 4, 15 + bob + dy * 4 + recoil, P.VISOR_GLOW_RED)
        buf.px(cx + 7 + dx * 4, 15 + bob + dy * 4 + recoil, P.VISOR_GLOW_RED)
    }

    private fun paintBX(buf: PixelGridBuffer, dir: SpriteDirection, pose: SpritePose) {
        if (pose == SpritePose.DEATH_FALL || pose == SpritePose.DEATH_DOWN) {
            buf.rect(5, 20, 14, 4, P.BX_MID)
            buf.px(7, 20, P.ARMOR_MID)
            return
        }
        val cx = buf.width / 2
        val bob = if (pose == SpritePose.STRIDE_A || pose == SpritePose.STRIDE_B) -1 else 0
        val stride = if (pose == SpritePose.STRIDE_A) -2 else if (pose == SpritePose.STRIDE_B) 2 else 0
        val dx = dirDx(dir)
        val dy = dirDy(dir)

        // Agile dark commando legs
        buf.line(cx - 2, 17 + bob, cx - 3 + stride, 25, P.BX_SHADE, thickness = 2)
        buf.line(cx + 2, 17 + bob, cx + 3 - stride, 25, P.BX_MID, thickness = 2)

        // Sleek obsidian torso with subtle white warpaint stripes
        buf.shadedRect(cx - 4, 10 + bob, 8, 7, P.BX_HI, P.BX_MID, P.BX_SHADE)
        if (!dir.isRearFacing) {
            buf.px(cx - 2, 12 + bob, P.ARMOR_MID)
            buf.px(cx + 2, 12 + bob, P.ARMOR_MID)
        }

        // Angled BX skull faceplate with piercing white eyes
        buf.shadedRect(cx - 3, 4 + bob, 6, 5, P.BX_HI, P.BX_MID, P.BX_SHADE)
        if (!dir.isRearFacing) {
            buf.hLine(cx - 2, cx + 2, 6 + bob, P.ARMOR_HI)
            buf.px(cx - 1 + dx, 6 + bob, P.INK)
            buf.px(cx + 1 + dx, 6 + bob, P.INK)
        }

        // Left-hip glowing vibroblade (asymmetric!)
        val bladeX = if (dir.isRearFacing) cx - 5 else cx + 5
        buf.line(bladeX, 16 + bob, bladeX - dx * 2, 11 + bob, P.ARMOR_HI)
        // Right-hand blaster / forward lunge on attack
        val gunX = if (dir.isRearFacing) cx + 4 else cx - 4
        buf.line(gunX, 13 + bob, gunX + dx * 4, 13 + bob + dy * 4, P.GUNMETAL_LIGHT)
    }

    private fun paintTacticalCommander(buf: PixelGridBuffer, dir: SpriteDirection, pose: SpritePose) {
        if (pose == SpritePose.DEATH_FALL || pose == SpritePose.DEATH_DOWN) {
            buf.shadedRect(5, 19, 14, 5, P.VERMILION_HI, P.VERMILION_MID, P.VERMILION_DEEP)
            buf.px(10, 20, P.GOLD_HI)
            return
        }
        val cx = buf.width / 2
        val bob = if (pose == SpritePose.STRIDE_A || pose == SpritePose.STRIDE_B) -1 else 0
        val dx = dirDx(dir)
        val dy = dirDy(dir)

        // Flowing command cape / skirt
        buf.shadedRect(cx - 5, 16 + bob, 10, 8, P.VERMILION_MID, P.VERMILION_DEEP, P.SHADOW_INK)
        buf.hLine(cx - 5, cx + 5, 23 + bob, P.GOLD_MID)

        // Armored torso with gold rank trim
        buf.shadedRect(cx - 5, 9 + bob, 10, 8, P.VERMILION_HI, P.VERMILION_MID, P.VERMILION_DEEP)
        buf.hLine(cx - 3, cx + 3, 11 + bob, P.GOLD_HI)
        buf.vLine(cx, 11 + bob, 16 + bob, P.GOLD_MID)

        // Crested tactical helm
        buf.shadedRect(cx - 3, 3 + bob, 6, 6, P.ARMOR_MID, P.VERMILION_MID, P.VERMILION_DEEP)
        buf.vLine(cx, 1 + bob, 4 + bob, P.GOLD_HI) // command fin
        if (!dir.isRearFacing) {
            buf.hLine(cx - 2, cx + 2, 6 + bob, P.VISOR_GLOW_RED)
        }

        // Left-shoulder command pauldron & right-hand heavy carbine
        val rightSign = if (dir.isRearFacing) 1 else -1
        buf.rect(cx - rightSign * 5 - 1, 9 + bob, 4, 3, P.GOLD_MID)
        val wx = cx + rightSign * 5
        buf.line(wx, 13 + bob, wx + dx * 5, 13 + bob + dy * 4, P.GUNMETAL_LIGHT, thickness = 2)
    }

    private fun paintAAT(buf: PixelGridBuffer, dir: SpriteDirection, pose: SpritePose) {
        val cx = buf.width / 2 // 16
        val cy = buf.height / 2 + 1 // 17
        if (pose == SpritePose.DEATH_FALL || pose == SpritePose.DEATH_DOWN) {
            buf.fillOval(cx.toFloat(), cy + 2f, 12f, 8f, P.CHARCOAL)
            buf.fillOval(cx.toFloat() - 2f, cy + 1f, 8f, 5f, P.AAT_SHADE)
            buf.px(cx + 2, cy, P.ORANGE_HI)
            return
        }
        val hoverBob = if (pose == SpritePose.STRIDE_A) -1 else 0
        val dx = dirDx(dir)
        val dy = dirDy(dir)

        // Ground hover repulsor shadow / cobalt shimmer rim
        buf.fillOval(cx.toFloat(), (cy + 9).toFloat(), 12f, 3.5f, P.SHADOW_INK)
        buf.hLine(cx - 8, cx + 8, cy + 9, P.COBALT_DEEP)

        // Wide curved Separatist ochre hover hull (forward shovel facing direction)
        buf.fillOval(cx.toFloat(), (cy + 2 + hoverBob).toFloat(), 12f, 8f, P.AAT_MID)
        buf.fillOval(cx.toFloat(), (cy + hoverBob).toFloat(), 10f, 6.5f, P.AAT_HI)
        buf.hLine(cx - 10, cx + 10, cy + 4 + hoverBob, P.AAT_SHADE)

        // Heavy side anti-personnel pods
        buf.rect(cx - 12, cy - 1 + hoverBob, 3, 6, P.GUNMETAL_DARK)
        buf.rect(cx + 10, cy - 1 + hoverBob, 3, 6, P.GUNMETAL_DARK)
        buf.px(cx - 11, cy + 1 + hoverBob, P.VISOR_GLOW_RED)
        buf.px(cx + 11, cy + 1 + hoverBob, P.VISOR_GLOW_RED)

        // Domed turret + long heavy cannon aligned to all 8 directions
        buf.fillOval(cx.toFloat(), (cy - 4 + hoverBob).toFloat(), 6f, 5f, P.AAT_MID)
        buf.fillOval(cx.toFloat() - 1f, (cy - 5 + hoverBob).toFloat(), 4f, 3f, P.AAT_HI)
        val recoil = if (pose == SpritePose.ATTACK_A) -2 else 0
        val bx0 = cx + dx * 2
        val by0 = cy - 4 + hoverBob + dy * 2
        val bx1 = cx + dx * (11 + recoil)
        val by1 = cy - 4 + hoverBob + dy * (11 + recoil)
        buf.line(bx0, by0, bx1, by1, P.GUNMETAL_DARK, thickness = 2)
        buf.px(bx1, by1, if (pose == SpritePose.ATTACK_A) P.GOLD_HI else P.GUNMETAL_LIGHT)
    }

    private fun paintSpiderWalker(buf: PixelGridBuffer, dir: SpriteDirection, pose: SpritePose) {
        val cx = buf.width / 2 // 18
        val cy = buf.height / 2 // 18
        if (pose == SpritePose.DEATH_FALL || pose == SpritePose.DEATH_DOWN) {
            buf.fillOval(cx.toFloat(), cy + 5f, 12f, 7f, P.CHARCOAL)
            buf.fillOval(cx.toFloat(), cy + 3f, 8f, 5f, P.VERMILION_DEEP)
            buf.px(cx, cy + 2, P.ORANGE_HI)
            return
        }
        val bob = if (pose == SpritePose.STRIDE_A) -1 else if (pose == SpritePose.STRIDE_B) 1 else 0
        val legShift = if (pose == SpritePose.STRIDE_A) 2 else if (pose == SpritePose.STRIDE_B) -2 else 0
        val dx = dirDx(dir)
        val dy = dirDy(dir)

        // Four articulated crimson-iron spider legs stepping asynchronously
        buf.line(cx - 7, cy + bob, cx - 15, cy + 12 + legShift, P.GUNMETAL_DARK, thickness = 2)
        buf.line(cx + 7, cy + bob, cx + 15, cy + 12 - legShift, P.GUNMETAL_DARK, thickness = 2)
        buf.line(cx - 6, cy - 3 + bob, cx - 14, cy - 11 - legShift, P.GUNMETAL, thickness = 2)
        buf.line(cx + 6, cy - 3 + bob, cx + 14, cy - 11 + legShift, P.GUNMETAL, thickness = 2)
        // Red joint highlights
        buf.px(cx - 11, cy + 5 + legShift / 2, P.VERMILION_MID)
        buf.px(cx + 11, cy + 5 - legShift / 2, P.VERMILION_MID)

        // Spherical armored boss chassis
        buf.fillOval(cx.toFloat(), (cy + bob).toFloat(), 9.5f, 8.5f, P.VERMILION_DEEP)
        buf.fillOval(cx.toFloat() - 1f, (cy - 1 + bob).toFloat(), 7.5f, 6.5f, P.VERMILION_MID)
        buf.hLine(cx - 5, cx + 5, cy - 4 + bob, P.VERMILION_HI)

        // Dorsal sensor dish antenna
        buf.vLine(cx, cy - 11 + bob, cy - 7 + bob, P.GUNMETAL_LIGHT)
        buf.hLine(cx - 3, cx + 3, cy - 12 + bob, P.GOLD_MID)

        // Central menacing crimson optic & heavy ventral laser cannon
        val eyeX = cx + dx * 4
        val eyeY = cy + bob + dy * 3
        buf.rect(eyeX - 2, eyeY - 2, 4, 4, P.INK)
        buf.rect(eyeX - 1, eyeY - 1, 2, 2, P.VISOR_GLOW_RED)
        buf.px(eyeX, eyeY, P.GOLD_HI)
        buf.line(eyeX, eyeY + 3, eyeX + dx * 6, eyeY + 3 + dy * 5, P.GUNMETAL_LIGHT, thickness = 2)
    }
}
