package com.example.combat

import com.example.domain.EnemyCommanderPersonality
import com.example.domain.EnemyUnitType
import com.example.domain.MissionDef
import com.example.domain.ObjectiveType
import com.example.domain.UnitRole
import kotlin.random.Random

/**
 * Intelligent five-lane Separatist Commander AI.
 * Operates with its own regenerating reinforcement budget, evaluates lane threats,
 * counters specialized Republic squads, reacts to Republic lane transfers and objective threats,
 * and delegates ALL spawning through [EnemySpawnCoordinator] so no duplicate commanders
 * or unique bosses can ever occur.
 */
internal class EnemyLaneAI(
    private val mission: MissionDef,
    private val personality: EnemyCommanderPersonality,
    private val coordinator: EnemySpawnCoordinator,
    private val random: Random = Random(mission.id.hashCode()),
) {
    var budget: Float = 38f
    private var decisionCooldown: Float = 2.0f
    private var tacticEvalTimer: Float = 1.5f
    var tacticMode: EnemyTacticMode = EnemyTacticMode.BALANCED_LINE
        private set

    fun update(
        dt: Float,
        isMissionActive: Boolean,
        lanes: List<LaneRuntime>,
        troopers: List<TrooperRuntime>,
        enemies: List<EnemyRuntime>,
        structures: List<StructureRuntime>,
        squads: List<SquadRuntime>,
        elapsedSec: Float,
        spawnUnit: (EnemyUnitType, Int, Float, String?, Boolean, Boolean) -> EnemyRuntime,
    ) {
        if (!isMissionActive || !mission.scenario.aiEnabled) return

        // Difficulty scales through reinforcement cadence & smart picks, never unfair HP inflation.
        val missionFactor = mission.scenario.aiBudgetScale.coerceIn(0.8f, 1.8f)
        val regenPerSec = when (personality) {
            EnemyCommanderPersonality.ATTRITION -> 5.8f
            EnemyCommanderPersonality.COUNTER_STRIKE -> 5.4f
            EnemyCommanderPersonality.FORTIFIED_SIEGE -> 5.0f
            EnemyCommanderPersonality.FLANK_ASSAULT -> 5.2f
        } * missionFactor * if (tacticMode == EnemyTacticMode.SUCCESSION_DISRUPTED) 0.58f else 1f

        budget = (budget + regenPerSec * dt).coerceAtMost(95f)

        tacticEvalTimer -= dt
        if (tacticEvalTimer <= 0f) {
            tacticEvalTimer = 2.2f
            tacticMode = evaluateTacticMode(lanes, enemies, squads)
        }

        decisionCooldown -= dt
        if (decisionCooldown > 0f) return

        val activeCount = enemies.count { it.alive }
        if (activeCount >= mission.scenario.aiMaxActiveEnemies) {
            decisionCooldown = 1.4f
            return
        }

        val targetLane = chooseTargetLane(lanes, structures, troopers)
        val unitChoice = chooseCounterUnit(targetLane, troopers, structures, elapsedSec)
        val cost = enemyRoleCost(unitChoice)
        if (budget >= cost) {
            val spawned = coordinator.trySpawnFromAI(
                type = unitChoice,
                laneIndex = targetLane,
                yPos = 0.90f,
                isMissionActive = isMissionActive,
                activeEnemyCount = activeCount,
                spawnUnit = spawnUnit,
            )
            if (spawned != null) {
                budget -= cost
                // Attrition doctrine pairs a B1 flank escort when budget permits
                if (personality == EnemyCommanderPersonality.ATTRITION && unitChoice != EnemyUnitType.B1_DROID && budget >= 12f) {
                    val flankLane = (targetLane + if (random.nextBoolean()) 1 else -1).coerceIn(0, LANE_COUNT - 1)
                    val escort = coordinator.trySpawnFromAI(
                        type = EnemyUnitType.B1_DROID,
                        laneIndex = flankLane,
                        yPos = 0.91f,
                        isMissionActive = isMissionActive,
                        activeEnemyCount = activeCount + 1,
                        spawnUnit = spawnUnit,
                    )
                    if (escort != null) budget -= 12f
                }
            }
            decisionCooldown = when (personality) {
                EnemyCommanderPersonality.ATTRITION -> 2.1f
                EnemyCommanderPersonality.COUNTER_STRIKE -> 2.4f
                else -> 2.7f
            } / missionFactor.coerceAtMost(1.35f)
        } else {
            decisionCooldown = 0.85f
        }
    }

    private fun evaluateTacticMode(
        lanes: List<LaneRuntime>,
        enemies: List<EnemyRuntime>,
        squads: List<SquadRuntime>,
    ): EnemyTacticMode {
        if (coordinator.commanderSpawned && !coordinator.commanderAlive) {
            return EnemyTacticMode.SUCCESSION_DISRUPTED
        }
        val avgFront = lanes.map { it.frontlineY }.average().toFloat()
        val transferringCount = squads.count { it.status == SquadDeployStatus.TRANSFERRING }
        val holdCount = squads.count { it.order == TacticalOrder.HOLD && it.status == SquadDeployStatus.DEPLOYED }
        val shieldCount = enemies.count { it.alive && it.shield > 10f }

        return when {
            avgFront < 0.40f -> EnemyTacticMode.PRESS_ADVANTAGE
            transferringCount >= 1 && personality == EnemyCommanderPersonality.COUNTER_STRIKE -> EnemyTacticMode.FLANK_PINCER
            holdCount >= 2 && personality == EnemyCommanderPersonality.FLANK_ASSAULT -> EnemyTacticMode.FLANK_PINCER
            shieldCount >= 2 -> EnemyTacticMode.FORTIFIED_PHALANX
            else -> EnemyTacticMode.BALANCED_LINE
        }
    }

    internal fun chooseTargetLane(
        lanes: List<LaneRuntime>,
        structures: List<StructureRuntime>,
        troopers: List<TrooperRuntime>,
    ): Int {
        var bestLane = 2
        var bestScore = Float.NEGATIVE_INFINITY
        for (lane in lanes) {
            val l = lane.laneIndex
            val strengthGap = lane.republicStrength - lane.enemyStrength
            val inboundPressure = lane.transferIncomingCount * 42f
            val vacatedBonus = if (lane.transferOutgoingCount > 0 && lane.republicUnitCount <= 2) 38f else 0f
            val generatorDefense = if (structures.any { it.alive && !it.isFriendly && it.laneIndex == l && it.kind == DefensiveStructureKind.SHIELD_GENERATOR }) 34f else 0f
            val relayContest = if (structures.any { it.laneIndex == l && it.kind == DefensiveStructureKind.CAPTURE_RELAY && it.captureProgress > -0.2f }) 40f else 0f
            val convoyIntercept = if (mission.objective.type == ObjectiveType.ESCORT_CONVOY && structures.any { it.alive && it.kind == DefensiveStructureKind.ESCORT_CONVOY && it.laneIndex == l }) 48f else 0f
            val weakExploit = if (lane.republicUnitCount == 0 && lane.enemyUnitCount == 0) 24f else 0f
            val frontlineUrgency = (lane.frontlineY - 0.50f) * 95f
            val sniperExploit = if (troopers.any { it.alive && it.laneIndex == l && it.squadRuntime.spec.template.role == UnitRole.SNIPER }) 20f else 0f

            val score = when (personality) {
                EnemyCommanderPersonality.FLANK_ASSAULT -> {
                    val edgeBonus = if (l == 0 || l == 4) 22f else 0f
                    weakExploit * 1.4f + vacatedBonus * 1.4f + edgeBonus + sniperExploit + frontlineUrgency * 0.7f + inboundPressure * 0.4f + convoyIntercept * 0.9f
                }
                EnemyCommanderPersonality.FORTIFIED_SIEGE -> {
                    generatorDefense * 1.5f + relayContest * 1.2f + strengthGap * 0.55f + frontlineUrgency * 0.9f + inboundPressure * 0.6f + convoyIntercept
                }
                EnemyCommanderPersonality.ATTRITION -> {
                    strengthGap * 0.45f + frontlineUrgency + weakExploit + inboundPressure * 0.5f + relayContest + convoyIntercept + random.nextFloat() * 14f
                }
                EnemyCommanderPersonality.COUNTER_STRIKE -> {
                    inboundPressure * 1.25f + strengthGap * 0.6f + vacatedBonus + generatorDefense + relayContest + frontlineUrgency + sniperExploit + convoyIntercept
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestLane = l
            }
        }
        return bestLane.coerceIn(0, LANE_COUNT - 1)
    }

    private fun chooseCounterUnit(
        laneIndex: Int,
        troopers: List<TrooperRuntime>,
        structures: List<StructureRuntime>,
        elapsedSec: Float,
    ): EnemyUnitType {
        val laneTroopers = troopers.filter { it.alive && it.laneIndex == laneIndex }
        val hasEmpOrAntiArmor = laneTroopers.any {
            val role = it.squadRuntime.spec.template.role
            role == UnitRole.ARF_RECON || role == UnitRole.ANTI_ARMOR
        }
        val hasHeavyOrShock = laneTroopers.any {
            val role = it.squadRuntime.spec.template.role
            role == UnitRole.HEAVY || role == UnitRole.SHOCK_TROOPER
        }
        val hasSniper = laneTroopers.any { it.squadRuntime.spec.template.role == UnitRole.SNIPER }
        val defendingGen = structures.any { it.alive && !it.isFriendly && it.laneIndex == laneIndex && it.kind == DefensiveStructureKind.SHIELD_GENERATOR }

        return when {
            (hasSniper || laneTroopers.isEmpty()) && budget >= enemyRoleCost(EnemyUnitType.BX_COMMANDO) ->
                EnemyUnitType.BX_COMMANDO
            !hasEmpOrAntiArmor && (defendingGen || personality == EnemyCommanderPersonality.FORTIFIED_SIEGE) && budget >= enemyRoleCost(EnemyUnitType.DROIDEKA) ->
                EnemyUnitType.DROIDEKA
            elapsedSec >= 18f && !hasEmpOrAntiArmor && budget >= enemyRoleCost(EnemyUnitType.AAT_TANK) && mission.orderIndex >= 2 ->
                EnemyUnitType.AAT_TANK
            hasHeavyOrShock && budget >= enemyRoleCost(EnemyUnitType.B2_SUPER) ->
                EnemyUnitType.B2_SUPER
            laneTroopers.size >= 4 && budget >= enemyRoleCost(EnemyUnitType.DROIDEKA) ->
                EnemyUnitType.DROIDEKA
            budget >= enemyRoleCost(EnemyUnitType.B2_SUPER) && random.nextFloat() < 0.55f ->
                EnemyUnitType.B2_SUPER
            else -> EnemyUnitType.B1_DROID
        }
    }
}
