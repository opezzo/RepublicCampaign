package com.example.ui.combat.sprite

import com.example.combat.sprite.SpriteDirection
import com.example.combat.sprite.SpriteRegistry
import com.example.combat.sprite.WeaponVisualKind
import com.example.ui.combat.sprite.PixelSpritePalette as P

/**
 * Compact cached pose category mapped from the 13 CharacterAnimStates.
 */
internal enum class SpritePose {
    IDLE,
    STRIDE_A,
    STRIDE_B,
    ATTACK_A,
    ATTACK_B,
    BLOCK,
    HIT,
    DEATH_FALL,
    DEATH_DOWN,
}

/**
 * Non-mirrored 8-direction HD-2D pixel-art sprite painter for all existing Republic Clone
 * squads, Clone Commanders (Rex vs Cody), and Jedi General Obi-Wan Kenobi.
 *
 * Every asymmetric detail (left pauldron, right rangefinder, left riot shield, left satchel,
 * right saber hilt, dorsal pack, Z-6 rotary, PLX-1 tube) is placed in true 3D facing space
 * rather than naively horizontally mirrored.
 */
internal object CloneSpritePainter {

    private data class CloneStyle(
        val armorHi: Int = P.ARMOR_HI,
        val armorMid: Int = P.ARMOR_MID,
        val armorShade: Int = P.ARMOR_SHADE,
        val trimHi: Int = P.COBALT_HI,
        val trimMid: Int = P.COBALT_MID,
        val trimDeep: Int = P.COBALT_DEEP,
        val visorColor: Int = P.INK,
        val hasFin: Boolean = true,
        val hasRangefinderRight: Boolean = false,
        val hasLeftAntenna: Boolean = false,
        val hasLeftPauldron: Boolean = false,
        val hasKama: Boolean = false,
        val hasBackpack: Boolean = false,
        val isHeavyArmor: Boolean = false,
        val isSniper: Boolean = false,
        val isAirborneHelmet: Boolean = false,
        val isArfHelmet: Boolean = false,
        val isCommandoHelmet: Boolean = false,
        val hasRiotShieldLeft: Boolean = false,
        val isJedi: Boolean = false,
        val hasSunVisor: Boolean = false,
        val hasJaigEyes: Boolean = false,
        val weapon: WeaponVisualKind = WeaponVisualKind.DC15S_CARBINE,
    )

    private fun styleFor(spriteKey: String): CloneStyle = when (spriteKey) {
        SpriteRegistry.KEY_INFANTRY -> CloneStyle(
            trimHi = P.COBALT_HI, trimMid = P.COBALT_MID, trimDeep = P.COBALT_DEEP,
            weapon = WeaponVisualKind.DC15S_CARBINE,
        )
        SpriteRegistry.KEY_ARC -> CloneStyle(
            trimHi = P.VERMILION_HI, trimMid = P.VERMILION_MID, trimDeep = P.VERMILION_DEEP,
            hasRangefinderRight = true, hasLeftPauldron = true, hasKama = true, hasBackpack = true,
            weapon = WeaponVisualKind.DUAL_DC17,
        )
        SpriteRegistry.KEY_COMMANDO -> CloneStyle(
            armorHi = P.ARMOR_MID, armorMid = P.ARMOR_SHADE, armorShade = P.ARMOR_DEEP,
            trimHi = P.COBALT_HI, trimMid = P.COBALT_MID, trimDeep = P.COBALT_DEEP,
            visorColor = P.VISOR_GLOW_BLUE,
            hasFin = false, isHeavyArmor = true, isCommandoHelmet = true, hasBackpack = true,
            weapon = WeaponVisualKind.DC17M_MODULAR,
        )
        SpriteRegistry.KEY_HEAVY -> CloneStyle(
            trimHi = P.GOLD_HI, trimMid = P.GOLD_MID, trimDeep = P.GOLD_DEEP,
            isHeavyArmor = true, hasBackpack = true, hasLeftPauldron = true,
            weapon = WeaponVisualKind.Z6_ROTARY,
        )
        SpriteRegistry.KEY_SNIPER -> CloneStyle(
            armorHi = P.GUNMETAL_LIGHT, armorMid = P.GUNMETAL, armorShade = P.GUNMETAL_DARK,
            trimHi = P.COBALT_HI, trimMid = P.COBALT_MID, trimDeep = P.COBALT_DEEP,
            visorColor = P.VISOR_GLOW_RED,
            hasFin = false, isSniper = true, hasRangefinderRight = true,
            weapon = WeaponVisualKind.DC15X_SNIPER,
        )
        SpriteRegistry.KEY_ANTI_ARMOR -> CloneStyle(
            trimHi = P.ORANGE_HI, trimMid = P.ORANGE_MID, trimDeep = P.ORANGE_DEEP,
            isHeavyArmor = true, hasBackpack = true, hasLeftPauldron = true,
            weapon = WeaponVisualKind.PLX1_LAUNCHER,
        )
        SpriteRegistry.KEY_ARF -> CloneStyle(
            armorHi = P.ARMOR_MID, armorMid = P.ARMOR_SHADE, armorShade = P.ARMOR_DEEP,
            trimHi = P.SAGE_HI, trimMid = P.SAGE_MID, trimDeep = P.SAGE_DEEP,
            hasFin = false, isArfHelmet = true, hasLeftAntenna = true, hasBackpack = true,
            weapon = WeaponVisualKind.DC15S_CARBINE,
        )
        SpriteRegistry.KEY_AIRBORNE -> CloneStyle(
            trimHi = P.ORANGE_HI, trimMid = P.ORANGE_MID, trimDeep = P.ORANGE_DEEP,
            hasFin = false, isAirborneHelmet = true, hasKama = true, hasLeftPauldron = true,
            weapon = WeaponVisualKind.DC15S_CARBINE,
        )
        SpriteRegistry.KEY_SHOCK -> CloneStyle(
            trimHi = P.VERMILION_HI, trimMid = P.VERMILION_MID, trimDeep = P.VERMILION_DEEP,
            isHeavyArmor = true, hasRiotShieldLeft = true, hasKama = true,
            weapon = WeaponVisualKind.DC15_RIOT_SHIELD,
        )
        SpriteRegistry.KEY_REX -> CloneStyle(
            trimHi = P.COBALT_HI, trimMid = P.COBALT_MID, trimDeep = P.COBALT_DEEP,
            hasRangefinderRight = true, hasLeftPauldron = true, hasKama = true, hasJaigEyes = true,
            weapon = WeaponVisualKind.DUAL_DC17,
        )
        SpriteRegistry.KEY_CODY -> CloneStyle(
            trimHi = P.ORANGE_HI, trimMid = P.ORANGE_MID, trimDeep = P.ORANGE_DEEP,
            hasLeftAntenna = true, hasSunVisor = true, hasLeftPauldron = true, hasBackpack = true,
            weapon = WeaponVisualKind.DC15S_CARBINE,
        )
        SpriteRegistry.KEY_KENOBI -> CloneStyle(
            armorHi = P.TUNIC_HI, armorMid = P.TUNIC_MID, armorShade = P.TUNIC_SHADE,
            trimHi = P.ROBE_HI, trimMid = P.ROBE_MID, trimDeep = P.ROBE_DEEP,
            hasFin = false, isJedi = true,
            weapon = WeaponVisualKind.LIGHTSABER,
        )
        else -> CloneStyle()
    }

    fun paint(
        buf: PixelGridBuffer,
        spriteKey: String,
        dir: SpriteDirection,
        pose: SpritePose,
    ) {
        buf.clear()
        val st = styleFor(spriteKey)

        if (pose == SpritePose.DEATH_FALL || pose == SpritePose.DEATH_DOWN) {
            paintCollapsed(buf, st, fullDown = pose == SpritePose.DEATH_DOWN)
            buf.applyOutline(P.INK)
            if (pose == SpritePose.DEATH_DOWN) buf.applyAlpha(0.72f)
            return
        }

        val cx = buf.width / 2 // 12
        val bobY = when (pose) {
            SpritePose.STRIDE_A, SpritePose.STRIDE_B -> -1
            SpritePose.HIT -> 1
            else -> 0
        }
        val hitShiftX = if (pose == SpritePose.HIT) -dir.xSign else 0
        val baseX = cx + hitShiftX
        val baseY = 1 + bobY

        val isRear = dir.isRearFacing
        val isSide = dir == SpriteDirection.EAST || dir == SpriteDirection.WEST
        val recoil = if (pose == SpritePose.ATTACK_A) -1 else 0

        // Screen-space horizontal offsets for anatomical RIGHT/LEFT of the character
        // When facing NORTH (away from camera), character's right hand is on +X (screen right).
        // When facing SOUTH (toward camera), character's right hand is on -X (screen left).
        val rightScreenSign = when (dir) {
            SpriteDirection.NORTH, SpriteDirection.NORTHEAST, SpriteDirection.NORTHWEST -> 1
            SpriteDirection.SOUTH, SpriteDirection.SOUTHEAST, SpriteDirection.SOUTHWEST -> -1
            SpriteDirection.EAST -> 0
            SpriteDirection.WEST -> 0
        }

        // Ground shadow disc (painted after outline? No, painted faintly inside buffer bottom)
        // Draw back-layer gear first (weapon behind body when facing away, pack when front-facing)
        if (!isRear && st.hasBackpack) {
            val packX = if (isSide) baseX - dir.xSign * 4 else baseX - 3
            buf.shadedRect(packX, baseY + 10, 6, 7, P.GUNMETAL_LIGHT, P.GUNMETAL, P.GUNMETAL_DARK)
        }
        if (st.isSniper && !isRear) {
            buf.rect(baseX - 5, baseY + 10, 10, 6, P.GUNMETAL_DARK)
        }

        // 1. Legs & boots (animated stride)
        paintLegs(buf, baseX, baseY, dir, pose, st)

        // 2. Kama waist skirt / Jedi flowing cloak lower skirt
        if (st.isJedi) {
            paintJediLowerRobe(buf, baseX, baseY, dir, pose, st)
        } else if (st.hasKama) {
            val kamaW = if (isSide) 7 else 10
            buf.shadedRect(baseX - kamaW / 2, baseY + 16, kamaW, 6, st.trimMid, st.trimDeep, P.SHADOW_INK)
            buf.hLine(baseX - kamaW / 2, baseX + kamaW / 2 - 1, baseY + 21, st.trimHi)
        }

        // 3. Draw rear-facing right-side / left-side weapon BEFORE torso when facing NORTH
        if (isRear) {
            paintWeapon(buf, baseX, baseY, dir, pose, st, rightScreenSign, recoil)
        }

        // 4. Torso / armor chest / Jedi robe upper
        paintTorso(buf, baseX, baseY, dir, st, rightScreenSign)

        // 5. Rear backpack / sniper pack / Jedi hooded mantle ON TOP when facing away
        if (isRear) {
            if (st.hasBackpack) {
                val packW = if (st.isHeavyArmor) 8 else 6
                val packX = baseX - packW / 2
                buf.shadedRect(packX, baseY + 10, packW, 7, P.GUNMETAL_LIGHT, P.GUNMETAL, P.GUNMETAL_DARK)
                buf.px(baseX, baseY + 12, st.trimHi)
                buf.px(baseX, baseY + 14, st.trimMid)
                if (st.hasLeftAntenna) {
                    val antX = baseX - packW / 2 - 1
                    buf.vLine(antX, baseY + 3, baseY + 12, P.GUNMETAL_LIGHT)
                    buf.px(antX, baseY + 3, P.SAGE_HI)
                }
            } else if (st.isJedi) {
                // Layered brown Jedi cloak across shoulders and back
                buf.shadedRect(baseX - 5, baseY + 9, 10, 10, P.ROBE_HI, P.ROBE_MID, P.ROBE_DEEP)
                buf.hLine(baseX - 4, baseX + 4, baseY + 10, P.ROBE_HI)
            }
        }

        // 6. Asymmetric left-shoulder pauldron (true 3D side placement)
        if (st.hasLeftPauldron) {
            val leftScreenX = when {
                dir == SpriteDirection.EAST -> baseX - 2 // facing right: left shoulder is farther back
                dir == SpriteDirection.WEST -> baseX - 1 // facing left: left shoulder is foreground
                else -> baseX - rightScreenSign * 4
            }
            buf.rect(leftScreenX - 2, baseY + 9, 5, 3, st.trimMid)
            buf.hLine(leftScreenX - 2, leftScreenX + 2, baseY + 9, st.trimHi)
            buf.px(leftScreenX + 1, baseY + 11, st.trimDeep)
        }

        // 7. Helmet / Jedi head
        paintHead(buf, baseX, baseY, dir, st, rightScreenSign)

        // 8. Foreground weapon & riot shield when facing front/side
        if (!isRear) {
            paintWeapon(buf, baseX, baseY, dir, pose, st, rightScreenSign, recoil)
        }
        if (st.hasRiotShieldLeft && pose != SpritePose.HIT) {
            paintRiotShield(buf, baseX, baseY, dir, pose, rightScreenSign)
        }

        // 9. Crisp 1px Silver Screen ink outline
        buf.applyOutline(P.INK)

        // 10. Optional crisp highlight tint on hit frame
        if (pose == SpritePose.HIT) {
            buf.applyTint(P.HIT_FLASH, 0.42f)
        }
    }

    private fun paintLegs(
        buf: PixelGridBuffer,
        cx: Int,
        by: Int,
        dir: SpriteDirection,
        pose: SpritePose,
        st: CloneStyle,
    ) {
        val leftStride = when (pose) {
            SpritePose.STRIDE_A -> -2
            SpritePose.STRIDE_B -> 2
            else -> 0
        }
        val rightStride = -leftStride
        val isSide = dir == SpriteDirection.EAST || dir == SpriteDirection.WEST
        val legColor = if (st.isJedi) P.ROBE_MID else st.armorMid
        val bootColor = if (st.isJedi) P.ROBE_DEEP else st.armorShade
        val kneeColor = if (st.isJedi) P.ROBE_DEEP else st.trimMid

        if (isSide) {
            // Back leg slightly darker
            val bx = cx - dir.xSign
            buf.rect(bx - 1, by + 18, 3, 6 + rightStride / 2, P.ARMOR_DEEP)
            buf.rect(bx - 1, by + 23 + rightStride / 2, 4, 2, P.CHARCOAL)
            // Front leg brighter
            val fx = cx + dir.xSign
            buf.rect(fx - 1, by + 18, 3, 6 + leftStride / 2, legColor)
            buf.px(fx + dir.xSign, by + 20, kneeColor)
            buf.rect(fx - 1, by + 23 + leftStride / 2, 4, 2, bootColor)
        } else {
            val lSpread = if (pose == SpritePose.ATTACK_A || pose == SpritePose.BLOCK) 4 else 3
            // Left leg
            buf.rect(cx - lSpread, by + 18 + (if (leftStride < 0) -1 else 0), 3, 6, legColor)
            buf.hLine(cx - lSpread, cx - lSpread + 2, by + 20, kneeColor)
            buf.rect(cx - lSpread, by + 23 + (if (leftStride < 0) -1 else 0), 3, 2, bootColor)
            // Right leg
            buf.rect(cx + lSpread - 2, by + 18 + (if (rightStride < 0) -1 else 0), 3, 6, st.armorShade)
            buf.hLine(cx + lSpread - 2, cx + lSpread, by + 20, kneeColor)
            buf.rect(cx + lSpread - 2, by + 23 + (if (rightStride < 0) -1 else 0), 3, 2, bootColor)
        }
    }

    private fun paintJediLowerRobe(
        buf: PixelGridBuffer,
        cx: Int,
        by: Int,
        dir: SpriteDirection,
        pose: SpritePose,
        st: CloneStyle,
    ) {
        val flare = if (pose == SpritePose.STRIDE_A || pose == SpritePose.ATTACK_A) 1 else 0
        val w = if (dir == SpriteDirection.EAST || dir == SpriteDirection.WEST) 7 else 9 + flare
        buf.shadedRect(cx - w / 2, by + 16, w, 6, P.TUNIC_HI, P.TUNIC_MID, P.TUNIC_SHADE)
        // Dark brown outer cloak edges framing the cream tunic
        buf.vLine(cx - w / 2, by + 16, by + 22, P.ROBE_MID)
        buf.vLine(cx + w / 2, by + 16, by + 22, P.ROBE_DEEP)
        buf.hLine(cx - w / 2, cx + w / 2, by + 16, P.ROBE_DEEP) // utility belt
    }

    private fun paintTorso(
        buf: PixelGridBuffer,
        cx: Int,
        by: Int,
        dir: SpriteDirection,
        st: CloneStyle,
        rightScreenSign: Int,
    ) {
        val isSide = dir == SpriteDirection.EAST || dir == SpriteDirection.WEST
        val bodyW = when {
            isSide && st.isHeavyArmor -> 8
            isSide -> 6
            st.isHeavyArmor -> 12
            else -> 10
        }
        val left = cx - bodyW / 2
        if (st.isJedi) {
            buf.shadedRect(left, by + 9, bodyW, 8, P.TUNIC_HI, P.TUNIC_MID, P.TUNIC_SHADE)
            // Outer Jedi brown robe shoulders & tabards
            buf.vLine(left, by + 9, by + 17, P.ROBE_HI)
            buf.vLine(left + 1, by + 9, by + 17, P.ROBE_MID)
            buf.vLine(left + bodyW - 1, by + 9, by + 17, P.ROBE_DEEP)
            buf.vLine(left + bodyW - 2, by + 9, by + 17, P.ROBE_MID)
            buf.hLine(left, left + bodyW - 1, by + 16, P.ROBE_DEEP)
            buf.px(cx, by + 16, P.GOLD_MID) // belt buckle
        } else {
            buf.shadedRect(left, by + 9, bodyW, 8, st.armorHi, st.armorMid, st.armorShade)
            // Shoulder armor trim strips
            buf.rect(left, by + 9, 2, 3, st.trimMid)
            buf.rect(left + bodyW - 2, by + 9, 2, 3, st.trimMid)
            buf.px(left, by + 9, st.trimHi)
            buf.px(left + bodyW - 1, by + 9, st.trimHi)
            // Undersuit dark waist & neck seal
            buf.hLine(left + 1, left + bodyW - 2, by + 16, P.CHARCOAL)
            buf.hLine(cx - 1, cx + 1, by + 9, P.CHARCOAL)
            // Front chestplate marking stripe
            if (!dir.isRearFacing) {
                buf.rect(cx - 2, by + 11, 4, 2, st.armorHi)
                buf.hLine(cx - 2, cx + 1, by + 13, st.trimMid)
                if (st.hasJaigEyes || st.spriteMatchesLeader()) {
                    buf.px(cx - 1, by + 11, st.trimHi)
                    buf.px(cx + 1, by + 11, st.trimHi)
                }
            }
            // Left shoulder radio antenna for ARF/Cody
            if (st.hasLeftAntenna && !dir.isRearFacing) {
                val antX = cx - rightScreenSign * (bodyW / 2)
                buf.vLine(antX, by + 2, by + 10, P.GUNMETAL_LIGHT)
                buf.px(antX, by + 2, st.trimHi)
            }
        }
    }

    private fun CloneStyle.spriteMatchesLeader(): Boolean = hasJaigEyes || hasSunVisor

    private fun paintHead(
        buf: PixelGridBuffer,
        cx: Int,
        by: Int,
        dir: SpriteDirection,
        st: CloneStyle,
        rightScreenSign: Int,
    ) {
        val hy = by + 2
        if (st.isJedi) {
            // Obi-Wan head: auburn hair, beard, calm face
            buf.shadedRect(cx - 3, hy, 6, 7, P.SKIN_HI, P.SKIN_MID, P.ROBE_MID)
            if (dir.isRearFacing) {
                buf.rect(cx - 3, hy, 6, 6, P.HAIR_MID)
                buf.hLine(cx - 2, cx + 2, hy, P.ROBE_HI)
            } else {
                // Hair cap + beard
                buf.hLine(cx - 3, cx + 3, hy, P.HAIR_MID)
                buf.hLine(cx - 3, cx + 2, hy + 1, P.HAIR_MID)
                if (dir == SpriteDirection.EAST) {
                    buf.vLine(cx - 3, hy, hy + 5, P.HAIR_MID)
                    buf.px(cx + 1, hy + 3, P.INK) // eye
                    buf.rect(cx, hy + 5, 3, 2, P.HAIR_MID) // beard
                } else if (dir == SpriteDirection.WEST) {
                    buf.vLine(cx + 2, hy, hy + 5, P.HAIR_MID)
                    buf.px(cx - 2, hy + 3, P.INK)
                    buf.rect(cx - 3, hy + 5, 3, 2, P.HAIR_MID)
                } else {
                    buf.px(cx - 1, hy + 3, P.INK)
                    buf.px(cx + 1, hy + 3, P.INK)
                    buf.rect(cx - 2, hy + 5, 4, 2, P.HAIR_MID) // beard
                    buf.px(cx, hy + 5, P.SKIN_MID)
                }
            }
            return
        }

        // Standard / specialized Clone helmets (7x7 px centered on cx)
        val helmW = when {
            st.isAirborneHelmet -> 8
            st.isArfHelmet -> 7
            st.isCommandoHelmet -> 8
            else -> 7
        }
        val lx = cx - helmW / 2
        buf.shadedRect(lx, hy, helmW, 7, st.armorHi, st.armorMid, st.armorShade)

        // Phase I fin crest
        if (st.hasFin) {
            buf.vLine(cx, hy - 1, hy + 2, st.trimMid)
            buf.px(cx, hy - 1, st.trimHi)
        }
        // Colored helmet brow/stripe
        buf.hLine(lx + 1, lx + helmW - 2, hy + 1, st.trimMid)
        if (st.hasJaigEyes && !dir.isRearFacing) {
            buf.px(cx - 2, hy + 1, P.COBALT_HI)
            buf.px(cx + 2, hy + 1, P.COBALT_HI)
        }

        if (dir.isRearFacing) {
            buf.hLine(lx + 1, lx + helmW - 2, hy + 5, P.GUNMETAL_DARK)
        } else {
            // Iconic T-visor / Airborne slit / ARF visor / Commando glowing visor
            val visorY = hy + 3
            when {
                dir == SpriteDirection.EAST -> {
                    buf.hLine(cx, lx + helmW - 1, visorY, st.visorColor)
                    buf.vLine(cx + 2, visorY, hy + 6, st.visorColor)
                }
                dir == SpriteDirection.WEST -> {
                    buf.hLine(lx, cx, visorY, st.visorColor)
                    buf.vLine(cx - 2, visorY, hy + 6, st.visorColor)
                }
                st.isAirborneHelmet -> {
                    buf.hLine(cx - 2, cx + 2, visorY, P.INK)
                    buf.px(cx, visorY + 1, P.GUNMETAL_DARK)
                    buf.hLine(cx - 1, cx + 1, hy + 5, st.trimMid)
                }
                st.isCommandoHelmet -> {
                    buf.hLine(cx - 2, cx + 2, visorY, P.VISOR_GLOW_BLUE)
                    buf.px(cx, visorY + 1, P.COBALT_HI)
                    buf.hLine(cx - 1, cx + 1, hy + 5, P.GUNMETAL_DARK)
                }
                st.isArfHelmet -> {
                    buf.hLine(cx - 2, cx + 2, visorY, P.INK)
                    buf.px(cx - 1, visorY, P.SAGE_HI)
                    buf.px(cx + 1, visorY, P.SAGE_HI)
                }
                st.isSniper -> {
                    buf.hLine(cx - 2, cx + 2, visorY, P.INK)
                    val eyeX = cx + rightScreenSign
                    buf.px(eyeX, visorY, P.VISOR_GLOW_RED)
                }
                else -> {
                    // Classic Clone T-visor
                    buf.hLine(cx - 2, cx + 2, visorY, st.visorColor)
                    buf.vLine(cx, visorY, hy + 6, st.visorColor)
                    if (st.hasSunVisor) {
                        buf.hLine(cx - 3, cx + 3, visorY - 1, st.trimHi)
                    }
                }
            }
        }

        // Right-side helmet rangefinder (ARC Fordo, Rex, Sniper) placed on true anatomical RIGHT
        if (st.hasRangefinderRight) {
            val rfX = when (dir) {
                SpriteDirection.EAST -> cx - 1
                SpriteDirection.WEST -> cx + 2
                else -> cx + rightScreenSign * (helmW / 2 + 1)
            }
            buf.vLine(rfX, hy - 1, hy + 3, P.GUNMETAL_LIGHT)
            buf.px(rfX, hy - 1, P.GOLD_HI)
        }
    }

    private fun paintWeapon(
        buf: PixelGridBuffer,
        cx: Int,
        by: Int,
        dir: SpriteDirection,
        pose: SpritePose,
        st: CloneStyle,
        rightScreenSign: Int,
        recoil: Int,
    ) {
        val handX = when (dir) {
            SpriteDirection.EAST -> cx + 3
            SpriteDirection.WEST -> cx - 3
            else -> cx + rightScreenSign * 5
        }
        val handY = by + 13 + recoil
        val dx = when (dir) {
            SpriteDirection.EAST, SpriteDirection.NORTHEAST, SpriteDirection.SOUTHEAST -> 1
            SpriteDirection.WEST, SpriteDirection.NORTHWEST, SpriteDirection.SOUTHWEST -> -1
            else -> 0
        }
        val dy = when (dir) {
            SpriteDirection.NORTH, SpriteDirection.NORTHEAST, SpriteDirection.NORTHWEST -> -1
            SpriteDirection.SOUTH, SpriteDirection.SOUTHEAST, SpriteDirection.SOUTHWEST -> 1
            else -> 0
        }

        when (st.weapon) {
            WeaponVisualKind.LIGHTSABER -> {
                // Hilt ONLY — blade ignition/glow/swing arc is rendered dynamically by PixelVfxRenderer
                val hx = if (pose == SpritePose.ATTACK_A) handX + dx * 2 else handX
                val hy = if (pose == SpritePose.BLOCK) by + 11 else by + 13
                buf.line(hx, hy, hx + (if (dx == 0) 1 else dx), hy - 2, P.GUNMETAL_LIGHT)
                buf.px(hx, hy, P.GOLD_MID)
            }
            WeaponVisualKind.DC15X_SNIPER -> {
                val endX = handX + dx * 7
                val endY = handY + dy * 7
                buf.line(handX - dx, handY - dy, endX, endY, P.GUNMETAL_DARK, thickness = 1)
                buf.px(handX + dx * 2, handY + dy * 2 - 1, P.GUNMETAL_LIGHT) // scope
                buf.px(endX, endY, P.COBALT_HI)
            }
            WeaponVisualKind.Z6_ROTARY -> {
                val barrelX = handX + dx * 5
                val barrelY = handY + dy * 5
                buf.line(handX - dx * 2, handY, barrelX, barrelY, P.GUNMETAL, thickness = 2)
                buf.px(barrelX, barrelY, if (pose == SpritePose.ATTACK_A) P.GOLD_HI else P.GUNMETAL_LIGHT)
                buf.rect(handX - 1, handY, 3, 2, P.CHARCOAL)
            }
            WeaponVisualKind.PLX1_LAUNCHER -> {
                val shY = by + 9 + recoil
                val sx = if (dir == SpriteDirection.EAST) cx - 2 else if (dir == SpriteDirection.WEST) cx - 4 else handX - 1
                buf.rect(sx, shY - 1, 4, 3, P.ORANGE_DEEP)
                buf.line(sx + 1, shY, sx + 1 + dx * 6, shY + dy * 5, P.GUNMETAL_LIGHT, thickness = 2)
                buf.px(sx + 1 + dx * 6, shY + dy * 5, P.GOLD_HI)
            }
            WeaponVisualKind.DUAL_DC17 -> {
                val offX = if (dir == SpriteDirection.EAST || dir == SpriteDirection.WEST) 2 else 5
                val altA = if (pose == SpritePose.ATTACK_A) -1 else 0
                val altB = if (pose == SpritePose.ATTACK_B) -1 else 0
                buf.line(cx - offX, by + 13 + altA, cx - offX + dx * 3, by + 13 + dy * 3 + altA, P.GUNMETAL_LIGHT)
                buf.line(cx + offX, by + 13 + altB, cx + offX + dx * 3, by + 13 + dy * 3 + altB, P.GUNMETAL_LIGHT)
            }
            WeaponVisualKind.DC17M_MODULAR -> {
                buf.line(handX, handY, handX + dx * 4, handY + dy * 4, P.GUNMETAL, thickness = 2)
                buf.px(handX + dx * 3, handY + dy * 3, P.VISOR_GLOW_BLUE)
            }
            else -> {
                // DC-15S carbine / riot carbine
                buf.line(handX - dx, handY - dy, handX + dx * 4, handY + dy * 4, P.GUNMETAL_DARK, thickness = 1)
                buf.px(handX + dx * 3, handY + dy * 3, P.GUNMETAL_LIGHT)
            }
        }
    }

    private fun paintRiotShield(
        buf: PixelGridBuffer,
        cx: Int,
        by: Int,
        dir: SpriteDirection,
        pose: SpritePose,
        rightScreenSign: Int,
    ) {
        val sx = when (dir) {
            SpriteDirection.EAST -> cx + 2
            SpriteDirection.WEST -> cx - 6
            else -> cx - rightScreenSign * 6 - 1
        }
        val sy = if (pose == SpritePose.BLOCK) by + 8 else by + 10
        buf.shadedRect(sx, sy, 5, 10, P.ARMOR_HI, P.VERMILION_MID, P.VERMILION_DEEP)
        buf.hLine(sx + 1, sx + 3, sy + 2, P.COBALT_HI) // viewport slit
        buf.vLine(sx + 2, sy + 4, sy + 8, P.ARMOR_MID)
    }

    private fun paintCollapsed(buf: PixelGridBuffer, st: CloneStyle, fullDown: Boolean) {
        val yOff = if (fullDown) 20 else 16
        buf.shadedRect(5, yOff, 14, 5, st.armorHi, st.armorMid, st.armorShade)
        buf.rect(6, yOff, 4, 4, st.trimMid) // helmet/shoulders resting
        if (!fullDown) {
            buf.px(7, yOff + 1, P.INK)
        }
        buf.rect(14, yOff + 2, 4, 2, P.GUNMETAL_DARK)
    }
}
