package com.example.domain

enum class UnitCategory {
    SQUAD,
    LEADER,
    SHIP,
}

enum class UnitRole(val displayName: String, val shortCode: String) {
    INFANTRY("Standard Clone Infantry", "INF"),
    ARC_TROOPER("ARC Trooper", "ARC"),
    COMMANDO("Clone Commando", "CMD"),
    HEAVY("Heavy Weapons", "HVY"),
    SNIPER("Clone Sniper", "SNP"),
    ANTI_ARMOR("Anti-Armor", "AT"),
    ARF_RECON("ARF & Recon", "ARF"),
    AIRBORNE("Airborne Trooper", "AIR"),
    SHOCK_TROOPER("Clone Shock Trooper", "SHK"),
    JEDI_GENERAL("Jedi Leader", "JEDI"),
    CLONE_COMMANDER("Clone Commander", "LDR"),
    CAPITAL_SHIP("Capital Ship", "CAP"),
    STARFIGHTER("Starfighter", "FTR"),
    BOMBER("Bomber", "BMB"),
    INTERCEPTOR("Interceptor", "INT"),
    RECON_CRAFT("Reconnaissance Craft", "RCN"),
    SUPPORT_VESSEL("Support Vessel", "SUP"),
}

enum class StatFocus {
    WISDOM,
    CONSTITUTION,
    STRENGTH,
    CHARISMA,
}

enum class AbilityType {
    ACTIVE,
    PASSIVE,
    ULTIMATE,
}

enum class AbilityEffectKind {
    RAPID_VOLLEY,
    CONCUSSIVE_BLAST,
    AEGIS_SHIELD,
    PRECISION_PIERCE,
    MISSILE_SALVO,
    RECON_PING,
    FLANK_SURGE,
    SABER_WAVE,
    COMMAND_RALLY,
    ORBITAL_LOCK,
    PASSIVE_BUFF,
}

data class AbilityDef(
    val id: String,
    val name: String,
    val type: AbilityType,
    val statFocus: StatFocus,
    val cooldownSec: Float,
    val baseMultiplier: Float,
    val description: String,
    val effectKind: AbilityEffectKind,
)

enum class EquipSlot {
    WEAPON,
    ARMOR,
    CHIP,
}

data class EquipmentDef(
    val id: String,
    val name: String,
    val slot: EquipSlot,
    val baseBonus: AttributeBlock,
    val perRankBonus: AttributeBlock,
    val description: String,
) {
    fun bonusForRank(rank: Int): AttributeBlock {
        val r = (rank.coerceIn(1, 20) - 1)
        return AttributeBlock(
            wisdom = baseBonus.wisdom + perRankBonus.wisdom * r,
            constitution = baseBonus.constitution + perRankBonus.constitution * r,
            strength = baseBonus.strength + perRankBonus.strength * r,
            charisma = baseBonus.charisma + perRankBonus.charisma * r,
        )
    }
}

enum class FormationLine {
    VANGUARD,
    CENTER,
    FLANK,
    REAR_SUPPORT,
    COMMAND,
}

enum class SilhouetteStyle {
    PHASE1_INFANTRY,
    ARC_TROOPER,
    COMMANDO,
    HEAVY_Z6,
    SNIPER,
    ANTI_ARMOR,
    ARF_RECON,
    AIRBORNE,
    SHOCK_TROOPER,
    JEDI_GENERAL,
    CLONE_COMMANDER,
    FLEET_SHIP,
}

data class UnitTemplate(
    val id: String,
    val name: String,
    val callsign: String,
    val category: UnitCategory,
    val role: UnitRole,
    val silhouette: SilhouetteStyle,
    val squadSize: Int,
    val formationLine: FormationLine,
    val attackRange: Float,
    val attackIntervalSec: Float,
    val projectileSpeed: Float,
    val hasEnergyShield: Boolean,
    val isMeleeCapable: Boolean,
    val recruitCostCredits: Int,
    val growth: GrowthProfile,
    val activeOptions: List<AbilityDef>,
    val passiveOptions: List<AbilityDef>,
    val ultimate: AbilityDef,
    val defaultWeaponId: String,
    val defaultArmorId: String,
    val defaultChipId: String,
    val loreSummary: String,
)
