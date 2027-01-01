package com.example.combat

import com.example.domain.EnemyCommanderPersonality
import com.example.domain.EnemyUnitType
import com.example.domain.MissionDef
import com.example.domain.UnitRole
import kotlin.random.Random

/**
 * Intelligent five-lane Separatist Commander AI.
 * Operates with its own regenerating reinforcement budget, evaluates lane threats,
 * counters specialized Republic squads, reacts to Republic lane transfers, and
 * coordinates pressure across multiple lanes without unfair stat inflation.
 */
internal class EnemyLaneAI(
    private val mission: MissionDef,
    private val personality: EnemyCommanderPersonality,
    private val random: Random = Random(mission.id.hashCode()),
) {
    var budget: Float = 38f
    private var decisionCooldown: Float = 2.0f
    private var tacticEvalTimer: Float = 1.5f
    var tacticMode: EnemyTacticMode = EnemyTacticMode.BALANCED_LINE
        private set
    private var commanderSpawned: Boolean = false
    private var bossSpawned: Boolean = false

    fun update(
        dt: Float,
        elapsedSec: Float,
        lanes: List<LaneRuntime>,
        troopers: List<TrooperRuntime>,
        enemies: List<EnemyRuntime>,
        structures: List<StructureRuntime>,
        squads: List<SquadRuntime>,
        commanderAlive: Boolean,
        spawnUnit: (EnemyUnitType, Int, Float) -> Unit,
    ) {
        // Difficulty scales through reinforcement cadence & smart picks, never unfair HP inflation.
        val missionFactor = 1f + (mission.orderIndex - 1) * 0.10f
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
            tacticMode = evaluateTacticMode(lanes, enemies, squads, commanderAlive)
        }

        decisionCooldown -= dt
        if (decisionCooldown > 0f) return
        if (enemies.count { it.alive } >= 26) {
            decisionCooldown = 1.5f
            return
        }

        // Priority boss/commander spawns governed by mission timeline
        if (!commanderSpawned && elapsedSec >= 24f) {
            val safestLane = pickLaneForObjectiveDefense(lanes, structures)
            commanderSpawned = true
            spawnUnit(EnemyUnitType.COMMANDER_TACTICAL, safestLane, 0.88f)
            decisionCooldown = 3.2f
            return
        }
        if (!bossSpawned && mission.orderIndex >= 4 && elapsedSec >= 34f) {
            val pressuredLane = pickMostThreatenedLane(lanes)
            bossSpawned = true
            spawnUnit(EnemyUnitType.SPIDER_WALKER_BOSS, pressuredLane, 0.88f)
            decisionCooldown = 4.0f
            return
        }

        val targetLane = chooseTargetLane(lanes, structures, troopers)
        val unitChoice = chooseCounterUnit(targetLane, troopers, structures, elapsedSec)
        val cost = enemyRoleCost(unitChoice)
        if (budget >= cost) {
            budget -= cost
            spawnUnit(unitChoice, targetLane, 0.90f)
            // Occasionally pair a B1 escort for swarm/attrition doctrines when budget allows
            if (personality == EnemyCommanderPersonality.ATTRITION && unitChoice != EnemyUnitType.B1_DROID && budget >= 12f) {
                budget -= 12f
                val flankLane = (targetLane + if (random.nextBoolean()) 1 else -1).coerceIn(0, LANE_COUNT - 1)
                spawnUnit(EnemyUnitType.B1_DROID, flankLane, 0.91f)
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
        commanderAlive: Boolean,
    ): EnemyTacticMode {
        if (!commanderAlive && commanderSpawned) return EnemyTacticMode.SUCCESSION_DISRUPTED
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

    private fun chooseTargetLane(
        lanes: List<LaneRuntime>,
        structures: List<StructureRuntime>,
        troopers: List<TrooperRuntime>,
    ): Int {
        // React immediately to high frontline pushes threatening structures/base
        var bestLane = 2
        var bestScore = Float.NEGATIVE_INFINITY
        for (lane in lanes) {
            val l = lane.laneIndex
            val strengthGap = lane.republicStrength - lane.enemyStrength
            val inboundPressure = lane.transferIncomingCount * 42f
            val vacatedBonus = if (lane.transferOutgoingCount > 0 && lane.republicUnitCount <= 2) 38f else 0f
            val generatorDefense = if (structures.any { it.alive && !it.isFriendly && it.laneIndex == l && it.kind == DefensiveStructureKind.SHIELD_GENERATOR }) 32f else 0f
            val weakExploit = if (lane.republicUnitCount == 0 && lane.enemyUnitCount == 0) 24f else 0f
            val frontlineUrgency = (lane.frontlineY - 0.50f) * 95f
            val sniperExploit = if (troopers.any { it.alive && it.laneIndex == l && it.squadRuntime.spec.template.role == UnitRole.SNIPER }) 20f else 0f

            val score = when (personality) {
                EnemyCommanderPersonality.FLANK_ASSAULT -> {
                    val edgeBonus = if (l == 0 || l == 4) 22f else 0f
                    weakExploit * 1.4f + vacatedBonus * 1.4f + edgeBonus + sniperExploit + frontlineUrgency * 0.7f + inboundPressure * 0.4f
                }
                EnemyCommanderPersonality.FORTIFIED_SIEGE -> {
                    generatorDefense * 1.5f + strengthGap * 0.55f + frontlineUrgency * 0.9f + inboundPressure * 0.6f
                }
                EnemyCommanderPersonality.ATTRITION -> {
                    strengthGap * 0.45f + frontlineUrgency + weakExploit + inboundPressure * 0.5f + random.nextFloat() * 14f
                }
                EnemyCommanderPersonality.COUNTER_STRIKE -> {
                    inboundPressure * 1.25f + strengthGap * 0.6f + vacatedBonus + generatorDefense + frontlineUrgency + sniperExploit
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestLane = l
            }
        }
        return bestLane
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

        // Counter logic: react to specialized Republic squads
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

    private fun pickMostThreatenedLane(lanes: List<LaneRuntime>): Int =
        lanes.maxByOrNull { it.frontlineY * 100f + it.republicStrength - it.enemyStrength }?.laneIndex ?: 2

    private fun pickLaneForObjectiveDefense(lanes: List<LaneRuntime>, structures: List<StructureRuntime>): Int {
        val genLane = structures.firstOrNull { it.alive && !it.isFriendly && it.kind == DefensiveStructureKind.SHIELD_GENERATOR }?.laneIndex
        return genLane ?: pickMostThreatenedLane(lanes)
    }
}
