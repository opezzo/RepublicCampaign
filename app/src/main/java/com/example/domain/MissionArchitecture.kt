package com.example.domain

import kotlin.math.roundToInt

/**
 * Battlefield defensive and strategic asset kinds instantiated exclusively from
 * each mission's scenario and objective configuration.
 */
enum class ScenarioStructureKind(val label: String) {
    COMMAND_BASE("ENEMY BASE"),
    REPUBLIC_BASE("REP BASE"),
    SHIELD_GENERATOR("SHIELD GEN"),
    TURRET_NEST("TURRET"),
    FORWARD_BUNKER("BUNKER"),
    CAPTURE_RELAY("RELAY"),
    ESCORT_CONVOY("CONVOY"),
}

enum class MissionModifierKind(val label: String, val description: String) {
    FLANK_EXPOSURE("Exposed Flanks", "Fast outer lanes reward cross-lane transfers and flanking fire."),
    FORTIFIED_SHIELDS("Shield Grid", "Enemy generators project extra shielding across linked defenses."),
    STORMFRONT("Jabiim Stormfront", "Heavy mud and rain slightly reduce cross-lane transfer speed."),
    COMMAND_NEXUS("Tactical Nexus", "Defeating the enemy commander severely disrupts reinforcement pacing."),
    CONVOY_CORRIDOR("Escort Corridor", "Clear hostiles inside the convoy lane to keep the transport moving."),
}

data class MissionModifier(
    val kind: MissionModifierKind,
    val intensity: Float = 1.0f,
)

data class StructureBlueprint(
    val id: String,
    val kind: ScenarioStructureKind,
    val laneIndex: Int,
    val isFriendly: Boolean,
    val y: Float,
    val maxHp: Float,
    val maxShield: Float = 0f,
    val isObjectiveTarget: Boolean = false,
)

data class LaneEnemySpawn(
    val type: EnemyUnitType,
    val count: Int,
    val laneIndex: Int,
    val yPos: Float = 0.88f,
    val uniqueTag: String? = null,
)

data class ScriptedWaveEvent(
    val id: String,
    val triggerTimeSec: Float,
    val spawns: List<LaneEnemySpawn>,
    val conditionalOnCommanderAlive: Boolean = false,
)

data class UniqueUnitSpawn(
    val uniqueId: String,
    val type: EnemyUnitType,
    val displayName: String,
    val laneIndex: Int,
    val yPos: Float = 0.84f,
    val triggerTimeSec: Float = 0f,
    val isCommander: Boolean = false,
    val isBoss: Boolean = false,
)

/**
 * Reusable five-lane battlefield scenario definition decoupled from campaign identity and combat engine code.
 */
data class MissionScenario(
    val laneCount: Int = DeploymentConfig.BATTLEFIELD_LANE_COUNT,
    val structures: List<StructureBlueprint>,
    val initialEnemies: List<LaneEnemySpawn>,
    val reinforcementSchedule: List<ScriptedWaveEvent>,
    val uniqueCommanderSpawn: UniqueUnitSpawn? = null,
    val uniqueBossSpawn: UniqueUnitSpawn? = null,
    val modifiers: List<MissionModifier> = emptyList(),
    val aiEnabled: Boolean = true,
    val aiBudgetScale: Float = 1.0f,
    val aiMaxActiveEnemies: Int = 24,
) {
    val hasRepublicBase: Boolean
        get() = structures.any { it.kind == ScenarioStructureKind.REPUBLIC_BASE }

    val hasEnemyBase: Boolean
        get() = structures.any { it.kind == ScenarioStructureKind.COMMAND_BASE }

    val hasConvoy: Boolean
        get() = structures.any { it.kind == ScenarioStructureKind.ESCORT_CONVOY }

    val objectiveGeneratorIds: List<String>
        get() = structures.filter { it.kind == ScenarioStructureKind.SHIELD_GENERATOR && it.isObjectiveTarget }.map { it.id }

    val objectiveRelayIds: List<String>
        get() = structures.filter { it.kind == ScenarioStructureKind.CAPTURE_RELAY && it.isObjectiveTarget }.map { it.id }
}

/**
 * Explicit mission objective contract describing victory conditions, defeat conditions,
 * and concrete battlefield target bindings.
 */
data class MissionObjective(
    val type: ObjectiveType,
    val label: String,
    val victoryCondition: String,
    val defeatCondition: String,
    val targetStructureIds: List<String> = emptyList(),
    val requiredCaptures: Int = 1,
    val targetDurationSec: Float = 0f,
    val escortTargetId: String? = null,
    val escortGoalY: Float = 0.86f,
    val designatedCommanderId: String? = null,
    val failIfRepublicBaseDestroyed: Boolean = false,
    val failIfConvoyDestroyed: Boolean = false,
    val failIfAllSquadsWiped: Boolean = false,
    val maxMissionTimeSec: Float? = null,
)

data class ObjectiveProgressState(
    val type: ObjectiveType,
    val label: String,
    val victoryCondition: String,
    val defeatCondition: String,
    val progressFraction: Float,
    val secondaryStatus: String,
    val timeRemainingSec: Float?,
    val completed: Boolean,
    val failed: Boolean,
    val failureReason: String? = null,
)

data class ObjectiveCheckResult(
    val completed: Boolean,
    val failed: Boolean,
    val failureReason: String? = null,
)

data class MissionResolution(
    val victory: Boolean,
    val stars: Int,
    val creditsEarned: Int,
    val salvageEarned: Int,
    val reason: String,
    val bonusXpMultiplier: Float,
)

/**
 * Deterministic objective and outcome resolver.
 * Simultaneous completion and failure ALWAYS resolves deterministically in favor of DEFEAT
 * so losing a critical Republic position or convoy at the last instant cannot award a false win.
 */
object MissionResolver {
    fun resolveOutcome(
        mission: MissionDef,
        check: ObjectiveCheckResult,
        integrityFraction: Float,
        durationSec: Float,
    ): MissionResolution {
        if (check.failed) {
            return MissionResolution(
                victory = false,
                stars = 0,
                creditsEarned = (mission.rewardCredits / 4).coerceAtLeast(10),
                salvageEarned = (mission.rewardSalvage / 4).coerceAtLeast(5),
                reason = check.failureReason ?: mission.objective.defeatCondition,
                bonusXpMultiplier = 0.25f,
            )
        }
        val clampedIntegrity = integrityFraction.coerceIn(0f, 1f)
        val fastClear = durationSec <= mission.durationGoalSec
        val stars = when {
            clampedIntegrity >= 0.72f && fastClear -> 3
            clampedIntegrity >= 0.72f -> 3
            clampedIntegrity >= 0.42f -> 2
            else -> 1
        }
        return MissionResolution(
            victory = true,
            stars = stars,
            creditsEarned = mission.rewardCredits + stars * 30,
            salvageEarned = mission.rewardSalvage + stars * 8,
            reason = mission.objective.victoryCondition,
            bonusXpMultiplier = 1f + (stars - 1) * 0.1f,
        )
    }

    fun isMissionUnlocked(mission: MissionDef, completedMissionIds: Set<String>): Boolean {
        val prereq = mission.prerequisiteMissionId ?: return true
        return prereq in completedMissionIds
    }
}
