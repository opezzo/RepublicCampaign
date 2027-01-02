package com.example.combat

import com.example.combat.sprite.CharacterAnimState
import com.example.combat.sprite.PixelVfxKind
import com.example.combat.sprite.SpriteDirection
import com.example.combat.sprite.WeaponVisualKind
import com.example.domain.DeploymentConfig
import com.example.domain.EnemyCommanderPersonality
import com.example.domain.EnemyUnitType
import com.example.domain.MissionDef
import com.example.domain.ObjectiveType
import com.example.domain.ScenarioStructureKind
import com.example.domain.SilhouetteStyle
import com.example.domain.StatBreakdown
import com.example.domain.UnitRole
import com.example.domain.UnitTemplate

const val LANE_COUNT = DeploymentConfig.BATTLEFIELD_LANE_COUNT

fun laneCenterX(laneIndex: Int): Float {
    val clamped = laneIndex.coerceIn(0, LANE_COUNT - 1)
    return (clamped + 0.5f) / LANE_COUNT.toFloat()
}

enum class TacticalOrder(val label: String, val shortCode: String) {
    ADVANCE("ADVANCE", "ADV"),
    HOLD("HOLD", "HLD"),
    FLANK("FLANK", "FLK"),
    FOCUS("FOCUS", "FOC"),
}

enum class StrategicCommand(val label: String, val cost: Float) {
    DEFENSIVE_WALL("SHIELD WALL", 25f),
    PRECISION_VOLLEY("VOLLEY SURGE", 30f),
    GUNSHIP_STRIKE("LAAT STRIKE", 45f),
}

enum class EnemyTacticMode(val label: String) {
    BALANCED_LINE("LINE ENGAGEMENT"),
    FLANK_PINCER("FLANK PINCER"),
    FORTIFIED_PHALANX("SHIELD PHALANX"),
    PRESS_ADVANTAGE("PRESS ASSAULT"),
    SUCCESSION_DISRUPTED("COMMAND DISRUPTED"),
}

enum class CombatPhase {
    ACTIVE,
    VICTORY,
    DEFEAT,
}

enum class SquadDeployStatus {
    READY,
    DEPLOYED,
    TRANSFERRING,
    COOLDOWN,
}

enum class DefensiveStructureKind(val label: String) {
    COMMAND_BASE("ENEMY BASE"),
    REPUBLIC_BASE("REP BASE"),
    SHIELD_GENERATOR("SHIELD GEN"),
    TURRET_NEST("TURRET"),
    FORWARD_BUNKER("BUNKER"),
    CAPTURE_RELAY("RELAY"),
    ESCORT_CONVOY("CONVOY");

    companion object {
        fun fromScenarioKind(kind: ScenarioStructureKind): DefensiveStructureKind = when (kind) {
            ScenarioStructureKind.COMMAND_BASE -> COMMAND_BASE
            ScenarioStructureKind.REPUBLIC_BASE -> REPUBLIC_BASE
            ScenarioStructureKind.SHIELD_GENERATOR -> SHIELD_GENERATOR
            ScenarioStructureKind.TURRET_NEST -> TURRET_NEST
            ScenarioStructureKind.FORWARD_BUNKER -> FORWARD_BUNKER
            ScenarioStructureKind.CAPTURE_RELAY -> CAPTURE_RELAY
            ScenarioStructureKind.ESCORT_CONVOY -> ESCORT_CONVOY
        }
    }
}

data class DeployedSquadSpec(
    val unitId: String,
    val template: UnitTemplate,
    val level: Int,
    val stats: StatBreakdown,
    val slotIndex: Int,
    val activeId: String,
    val passiveId: String,
    val activeRank: Int,
    val passiveRank: Int,
    val ultimateRank: Int,
)

data class SquadHudState(
    val unitId: String,
    val label: String,
    val roleCode: String,
    val isLeader: Boolean,
    val deployCost: Int,
    val deployStatus: SquadDeployStatus,
    val assignedLane: Int?,
    val transferringToLane: Int?,
    val transferProgress: Float,
    val redeployCooldownSec: Float,
    val aliveCount: Int,
    val totalCount: Int,
    val hpFraction: Float,
    val shieldFraction: Float,
    val currentOrder: TacticalOrder,
    val activeName: String,
    val activeCooldown: Float,
    val activeMaxCooldown: Float,
    val ultimateName: String,
    val ultimateCharge: Float,
    val roleSpecialty: String,
)

data class LaneSnapshot(
    val laneIndex: Int,
    val frontlineY: Float,
    val republicStrength: Float,
    val enemyStrength: Float,
    val republicUnitCount: Int,
    val enemyUnitCount: Int,
    val activeOrder: TacticalOrder,
    val isUnderAttack: Boolean,
    val transferIncomingCount: Int,
    val transferOutgoingCount: Int,
    val hasEnemyStructure: Boolean,
    val hasShieldGenerator: Boolean,
    val hasRelay: Boolean,
    val relayOwner: Float, // -1f enemy, 0f neutral, +1f republic
    val strategicTag: String,
)

data class StructureVisual(
    val id: String,
    val kind: DefensiveStructureKind,
    val laneIndex: Int,
    val isFriendly: Boolean,
    val x: Float,
    val y: Float,
    val hpFraction: Float,
    val shieldFraction: Float,
    val isDisabled: Boolean,
    val isFocusedTarget: Boolean,
    val captureProgress: Float, // -1 enemy .. +1 republic
    val label: String,
)

data class TransferIndicatorVisual(
    val squadUnitId: String,
    val label: String,
    val fromLane: Int,
    val toLane: Int,
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val progress: Float,
)

data class CombatUnitVisual(
    val id: String,
    val squadUnitId: String,
    val isFriendly: Boolean,
    val isLeader: Boolean,
    val isEnemyCommander: Boolean,
    val isTransferring: Boolean,
    val laneIndex: Int,
    val silhouette: SilhouetteStyle,
    val enemyType: EnemyUnitType?,
    val role: UnitRole?,
    val x: Float,
    val y: Float,
    val hpFraction: Float,
    val shieldFraction: Float,
    val facingAngle: Float,
    val stridePhase: Float,
    val flashTimer: Float,
    val isFocusedTarget: Boolean,
    val spriteKey: String = "",
    val direction: SpriteDirection = if (isFriendly) SpriteDirection.NORTH else SpriteDirection.SOUTH,
    val animState: CharacterAnimState = CharacterAnimState.IDLE,
    val animFrame: Int = 0,
    val weaponKind: WeaponVisualKind = if (isFriendly) WeaponVisualKind.DC15S_CARBINE else WeaponVisualKind.DROID_BLASTER,
    val hasLightsaber: Boolean = false,
    val saberProgress: Float = 0f,
    val saberSwingProgress: Float = 0f,
    val isBlocking: Boolean = false,
    val muzzleFlash: Float = 0f,
)

data class CombatProjectileVisual(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val isFriendly: Boolean,
    val isMissile: Boolean,
    val isHeavy: Boolean,
    val vfxKind: PixelVfxKind = when {
        isMissile -> PixelVfxKind.ROCKET_MISSILE
        isHeavy -> PixelVfxKind.HEAVY_BOLT
        else -> PixelVfxKind.BLASTER_BOLT
    },
)

data class CombatSlashVisual(
    val x: Float,
    val y: Float,
    val radius: Float,
    val progress: Float,
    val isJedi: Boolean,
    val isGunship: Boolean,
)

data class CombatExplosionVisual(
    val x: Float,
    val y: Float,
    val radius: Float,
    val progress: Float,
    val isEmp: Boolean,
)

data class ImpactVfxVisual(
    val x: Float,
    val y: Float,
    val progress: Float,
    val kind: PixelVfxKind,
    val isFriendly: Boolean,
)

data class FloatingTextVisual(
    val text: String,
    val x: Float,
    val y: Float,
    val progress: Float,
    val isCrit: Boolean,
    val isFriendlyHeal: Boolean,
)

data class ObjectiveHudState(
    val type: ObjectiveType,
    val label: String,
    val victoryCondition: String,
    val defeatCondition: String,
    val progressFraction: Float,
    val secondaryStatus: String,
    val timeRemainingSec: Float?,
    val republicBaseHpFraction: Float?,
    val enemyBaseHpFraction: Float?,
)

data class UnitContributionSummary(
    val unitId: String,
    val unitName: String,
    val role: UnitRole,
    val damageDealt: Int,
    val damageBlocked: Int,
    val supportAndReconScore: Int,
    val kills: Int,
    val participationXp: Int,
    val contributionXp: Int,
    val totalXp: Int,
)

data class CombatOutcomeSummary(
    val victory: Boolean,
    val stars: Int,
    val durationSec: Int,
    val creditsEarned: Int,
    val salvageEarned: Int,
    val commanderDefeated: Boolean,
    val finalEnemyTactic: EnemyTacticMode,
    val resolutionReason: String,
    val unitContributions: List<UnitContributionSummary>,
)

data class CombatSnapshot(
    val mission: MissionDef,
    val phase: CombatPhase,
    val elapsedSec: Float,
    val deploymentResource: Float,
    val maxDeploymentResource: Float,
    val deploymentRegenPerSec: Float,
    val commandReserve: Float,
    val maxCommandReserve: Float,
    val screenShake: Float,
    val gunshipFlyoverProgress: Float,
    val selectedSquadId: String?,
    val selectedLaneIndex: Int,
    val focusedTargetId: String?,
    val enemyTactic: EnemyTacticMode,
    val enemyCommanderPersonality: EnemyCommanderPersonality,
    val enemyCommanderAlive: Boolean,
    val activeSquadSlotCount: Int,
    val maxSquadSlotCount: Int,
    val activeLeaderSlotCount: Int,
    val maxLeaderSlotCount: Int,
    val hasRepublicBase: Boolean,
    val hasEnemyBase: Boolean,
    val wavesSpawned: Int,
    val totalWaves: Int,
    val friendlyAliveCount: Int,
    val friendlyTotalCount: Int,
    val enemyAliveCount: Int,
    val enemyTotalCount: Int,
    val defensiveWallActiveSec: Float,
    val precisionVolleyActiveSec: Float,
    val objective: ObjectiveHudState,
    val lanes: List<LaneSnapshot>,
    val structures: List<StructureVisual>,
    val transfers: List<TransferIndicatorVisual>,
    val squadHudStates: List<SquadHudState>,
    val units: List<CombatUnitVisual>,
    val dyingUnits: List<CombatUnitVisual> = emptyList(),
    val projectiles: List<CombatProjectileVisual>,
    val slashes: List<CombatSlashVisual>,
    val explosions: List<CombatExplosionVisual>,
    val impactVfx: List<ImpactVfxVisual> = emptyList(),
    val floatingTexts: List<FloatingTextVisual>,
    val tacticalAlert: String?,
    val outcome: CombatOutcomeSummary?,
)
