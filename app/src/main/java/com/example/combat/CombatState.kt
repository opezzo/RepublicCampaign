package com.example.combat

import com.example.domain.EnemyCommanderPersonality
import com.example.domain.EnemyUnitType
import com.example.domain.MissionDef
import com.example.domain.SilhouetteStyle
import com.example.domain.StatBreakdown
import com.example.domain.UnitRole
import com.example.domain.UnitTemplate

enum class TacticalOrder(val label: String) {
    ADVANCE("ADVANCE"),
    HOLD("HOLD"),
    FLANK("FLANK"),
    FOCUS("FOCUS"),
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
)

data class CombatUnitVisual(
    val id: String,
    val squadUnitId: String,
    val isFriendly: Boolean,
    val isLeader: Boolean,
    val isEnemyCommander: Boolean,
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
)

data class CombatProjectileVisual(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val isFriendly: Boolean,
    val isMissile: Boolean,
    val isHeavy: Boolean,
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

data class FloatingTextVisual(
    val text: String,
    val x: Float,
    val y: Float,
    val progress: Float,
    val isCrit: Boolean,
    val isFriendlyHeal: Boolean,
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
    val unitContributions: List<UnitContributionSummary>,
)

data class CombatSnapshot(
    val mission: MissionDef,
    val phase: CombatPhase,
    val elapsedSec: Float,
    val formationOffsetX: Float,
    val cameraSwayX: Float,
    val screenShake: Float,
    val commandReserve: Float,
    val maxCommandReserve: Float,
    val gunshipFlyoverProgress: Float,
    val selectedSquadId: String?,
    val enemyTactic: EnemyTacticMode,
    val enemyCommanderPersonality: EnemyCommanderPersonality,
    val enemyCommanderAlive: Boolean,
    val wavesSpawned: Int,
    val totalWaves: Int,
    val friendlyAliveCount: Int,
    val friendlyTotalCount: Int,
    val enemyAliveCount: Int,
    val enemyTotalCount: Int,
    val defensiveWallActiveSec: Float,
    val precisionVolleyActiveSec: Float,
    val squadHudStates: List<SquadHudState>,
    val units: List<CombatUnitVisual>,
    val projectiles: List<CombatProjectileVisual>,
    val slashes: List<CombatSlashVisual>,
    val explosions: List<CombatExplosionVisual>,
    val floatingTexts: List<FloatingTextVisual>,
    val tacticalAlert: String?,
    val outcome: CombatOutcomeSummary?,
)
