package com.example.domain

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Four universal attributes shared by all characters, squads, leaders, and fleet ships.
 */
data class AttributeBlock(
    val wisdom: Int,
    val constitution: Int,
    val strength: Int,
    val charisma: Int,
) {
    operator fun plus(other: AttributeBlock) = AttributeBlock(
        wisdom = wisdom + other.wisdom,
        constitution = constitution + other.constitution,
        strength = strength + other.strength,
        charisma = charisma + other.charisma,
    )
}

data class GrowthProfile(
    val base: AttributeBlock,
    val wisdomPerLevel: Float,
    val constitutionPerLevel: Float,
    val strengthPerLevel: Float,
    val charismaPerLevel: Float,
    val ceiling: AttributeBlock,
)

/**
 * Cleanly separated attribute & combat stat layers to prevent duplicate stat application.
 */
data class StatBreakdown(
    val naturalAttributes: AttributeBlock,
    val trainedAttributes: AttributeBlock,
    val equipmentAttributes: AttributeBlock,
    val passiveAttributes: AttributeBlock,
    val totalAttributes: AttributeBlock,
    val unspentTrainingPoints: Int,
    val maxHp: Float,
    val maxShield: Float,
    val attackDamage: Float,
    val armorPenetration: Float,
    val accuracy: Float,
    val critChance: Float,
    val cooldownReduction: Float,
    val commandAuraBonus: Float,
    val powerRating: Int,
)

object ProgressionRules {
    const val MAX_LEVEL = 100
    const val TRAINING_POINTS_PER_LEVEL = 2
    const val RESPEC_COST_CREDITS = 60

    fun xpRequiredForLevel(level: Int): Int {
        val clamped = level.coerceIn(1, MAX_LEVEL)
        return 120 + (clamped - 1) * 85 + (clamped - 1) * (clamped - 1) * 4
    }

    fun totalTrainingPointsEarned(level: Int): Int {
        return ((level.coerceIn(1, MAX_LEVEL) - 1) * TRAINING_POINTS_PER_LEVEL).coerceAtLeast(0)
    }

    fun computeNaturalAttributes(growth: GrowthProfile, level: Int): AttributeBlock {
        val lvGain = (level.coerceIn(1, MAX_LEVEL) - 1).coerceAtLeast(0)
        return AttributeBlock(
            wisdom = min(growth.ceiling.wisdom, growth.base.wisdom + (lvGain * growth.wisdomPerLevel).roundToInt()),
            constitution = min(growth.ceiling.constitution, growth.base.constitution + (lvGain * growth.constitutionPerLevel).roundToInt()),
            strength = min(growth.ceiling.strength, growth.base.strength + (lvGain * growth.strengthPerLevel).roundToInt()),
            charisma = min(growth.ceiling.charisma, growth.base.charisma + (lvGain * growth.charismaPerLevel).roundToInt()),
        )
    }

    fun computeStatBreakdown(
        template: UnitTemplate,
        level: Int,
        trained: AttributeBlock,
        weaponRank: Int,
        armorRank: Int,
        chipRank: Int,
        weaponDef: EquipmentDef,
        armorDef: EquipmentDef,
        chipDef: EquipmentDef,
        passiveDef: AbilityDef,
        passiveRank: Int,
    ): StatBreakdown {
        val natural = computeNaturalAttributes(template.growth, level)

        // Clamp training points so total (natural + trained) respects permanent attribute ceilings
        val clampedTrained = AttributeBlock(
            wisdom = trained.wisdom.coerceIn(0, (template.growth.ceiling.wisdom - natural.wisdom).coerceAtLeast(0)),
            constitution = trained.constitution.coerceIn(0, (template.growth.ceiling.constitution - natural.constitution).coerceAtLeast(0)),
            strength = trained.strength.coerceIn(0, (template.growth.ceiling.strength - natural.strength).coerceAtLeast(0)),
            charisma = trained.charisma.coerceIn(0, (template.growth.ceiling.charisma - natural.charisma).coerceAtLeast(0)),
        )

        val spentTraining = clampedTrained.wisdom + clampedTrained.constitution + clampedTrained.strength + clampedTrained.charisma
        val unspent = (totalTrainingPointsEarned(level) - spentTraining).coerceAtLeast(0)

        val equipBonus = weaponDef.bonusForRank(weaponRank) + armorDef.bonusForRank(armorRank) + chipDef.bonusForRank(chipRank)
        val passiveBonus = AttributeBlock(
            wisdom = if (passiveDef.statFocus == StatFocus.WISDOM) 2 + passiveRank else 0,
            constitution = if (passiveDef.statFocus == StatFocus.CONSTITUTION) 2 + passiveRank else 0,
            strength = if (passiveDef.statFocus == StatFocus.STRENGTH) 2 + passiveRank else 0,
            charisma = if (passiveDef.statFocus == StatFocus.CHARISMA) 2 + passiveRank else 0,
        )

        val total = natural + clampedTrained + equipBonus + passiveBonus

        // Derived combat metrics by unit role
        val roleHpScale = when (template.role) {
            UnitRole.COMMANDO, UnitRole.JEDI_GENERAL -> 1.35f
            UnitRole.HEAVY, UnitRole.CLONE_COMMANDER, UnitRole.CAPITAL_SHIP -> 1.25f
            UnitRole.SHOCK_TROOPER -> 1.22f
            UnitRole.SNIPER, UnitRole.ARF_RECON -> 0.85f
            else -> 1.0f
        }
        val roleDmgScale = when (template.role) {
            UnitRole.SNIPER, UnitRole.ARC_TROOPER, UnitRole.JEDI_GENERAL -> 1.28f
            UnitRole.ANTI_ARMOR, UnitRole.HEAVY, UnitRole.BOMBER -> 1.22f
            UnitRole.ARF_RECON, UnitRole.SUPPORT_VESSEL -> 0.90f
            else -> 1.0f
        }

        val maxHp = (110f + total.constitution * 8.5f + level * 6f) * roleHpScale
        val maxShield = if (template.hasEnergyShield) (45f + total.constitution * 3.5f + total.wisdom * 2.0f) else 0f
        val attackDamage = (16f + total.strength * 1.45f + total.wisdom * 0.45f + level * 0.9f) * roleDmgScale
        val armorPenetration = (0.08f + total.strength * 0.004f + if (template.role == UnitRole.ANTI_ARMOR || template.role == UnitRole.SNIPER) 0.22f else 0f).coerceAtMost(0.75f)
        val accuracy = (0.74f + total.wisdom * 0.0035f).coerceAtMost(0.98f)
        val critChance = (0.08f + total.wisdom * 0.003f).coerceAtMost(0.55f)
        val cooldownReduction = (total.wisdom * 0.0035f).coerceAtMost(0.35f)
        val commandAuraBonus = 0.04f + total.charisma * 0.0038f
        val power = (maxHp * 0.35f + maxShield * 0.4f + attackDamage * 4.5f + total.charisma * 3f).roundToInt()

        return StatBreakdown(
            naturalAttributes = natural,
            trainedAttributes = clampedTrained,
            equipmentAttributes = equipBonus,
            passiveAttributes = passiveBonus,
            totalAttributes = total,
            unspentTrainingPoints = unspent,
            maxHp = maxHp,
            maxShield = maxShield,
            attackDamage = attackDamage,
            armorPenetration = armorPenetration,
            accuracy = accuracy,
            critChance = critChance,
            cooldownReduction = cooldownReduction,
            commandAuraBonus = commandAuraBonus,
            powerRating = power,
        )
    }
}
