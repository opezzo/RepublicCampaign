package com.example.combat

import com.example.domain.MissionObjective
import com.example.domain.ObjectiveCheckResult
import com.example.domain.ObjectiveProgressState
import com.example.domain.ObjectiveType
import kotlin.math.roundToInt

/**
 * Evaluates all seven Republic Commander mission objectives against real battlefield state.
 * Enforces explicit victory and defeat conditions without forcing irrelevant bases or
 * generic timer wins.
 */
internal object CombatObjectiveEvaluator {

    fun evaluate(
        objective: MissionObjective,
        elapsedSec: Float,
        holdProgressSec: Float,
        structures: List<StructureRuntime>,
        republicBase: StructureRuntime?,
        convoyUnit: StructureRuntime?,
        squadRuntimes: List<SquadRuntime>,
        enemies: List<EnemyRuntime>,
        spawnCoordinator: EnemySpawnCoordinator,
    ): Pair<ObjectiveCheckResult, ObjectiveProgressState> {
        var failed = false
        var failureReason: String? = null

        if (objective.failIfRepublicBaseDestroyed && republicBase != null && !republicBase.alive) {
            failed = true
            failureReason = "Republic Command Base destroyed."
        } else if (objective.failIfConvoyDestroyed && convoyUnit != null && !convoyUnit.alive) {
            failed = true
            failureReason = "Republic evacuation convoy destroyed."
        } else if (objective.failIfAllSquadsWiped && squadRuntimes.isNotEmpty() && squadRuntimes.all { it.status == SquadDeployStatus.COOLDOWN }) {
            failed = true
            failureReason = "All deployed Republic units lost."
        } else if (objective.maxMissionTimeSec != null && elapsedSec >= objective.maxMissionTimeSec) {
            failed = true
            failureReason = objective.defeatCondition
        }

        val completed: Boolean
        val progress: Float
        val secondary: String
        var timeRem: Float? = null

        when (objective.type) {
            ObjectiveType.DESTROY_COMMAND_BASE -> {
                val targets = structures.filter {
                    if (objective.targetStructureIds.isNotEmpty()) it.id in objective.targetStructureIds
                    else it.kind == DefensiveStructureKind.COMMAND_BASE
                }
                completed = targets.isNotEmpty() && targets.none { it.alive }
                val totalMax = targets.sumOf { it.maxHp.toDouble() }.toFloat().coerceAtLeast(1f)
                val totalCur = targets.sumOf { it.hp.coerceAtLeast(0f).toDouble() }.toFloat()
                progress = if (targets.isEmpty()) 0f else (1f - totalCur / totalMax).coerceIn(0f, 1f)
                val gensLeft = structures.count { it.kind == DefensiveStructureKind.SHIELD_GENERATOR && it.alive }
                secondary = if (gensLeft > 0) "SHIELDED ($gensLeft GEN)" else "BASE EXPOSED"
            }

            ObjectiveType.DEFEND_POSITION -> {
                val targetDur = objective.targetDurationSec.coerceAtLeast(1f)
                val positionAlive = republicBase?.alive ?: true
                completed = positionAlive && elapsedSec >= targetDur
                progress = (elapsedSec / targetDur).coerceIn(0f, 1f)
                timeRem = (targetDur - elapsedSec).coerceAtLeast(0f)
                secondary = if (positionAlive) "HOLD • ${timeRem.roundToInt()}s" else "LINE BREACHED"
            }

            ObjectiveType.DESTROY_GENERATORS -> {
                val targets = structures.filter {
                    it.kind == DefensiveStructureKind.SHIELD_GENERATOR &&
                        (objective.targetStructureIds.isEmpty() || it.id in objective.targetStructureIds)
                }
                val total = targets.size.coerceAtLeast(1)
                val destroyed = targets.count { !it.alive }
                completed = targets.isNotEmpty() && destroyed == targets.size
                progress = destroyed.toFloat() / total.toFloat()
                secondary = "$destroyed/$total GENERATORS DOWN"
                timeRem = objective.maxMissionTimeSec?.let { (it - elapsedSec).coerceAtLeast(0f) }
            }

            ObjectiveType.ELIMINATE_COMMANDER -> {
                val designatedId = objective.designatedCommanderId
                val matchesDesignated = designatedId == null || spawnCoordinator.commanderUniqueId == designatedId
                completed = spawnCoordinator.commanderSpawned && matchesDesignated && spawnCoordinator.commanderDefeated
                val cmdEntity = enemies.firstOrNull {
                    it.id == spawnCoordinator.commanderEntityId ||
                        (it.isNamedCommander && (designatedId == null || it.uniqueTag == designatedId))
                }
                progress = when {
                    completed -> 1f
                    cmdEntity != null -> (1f - cmdEntity.hp / cmdEntity.maxHp).coerceIn(0f, 1f)
                    else -> 0f
                }
                secondary = when {
                    completed -> "ELIMINATED"
                    cmdEntity != null -> "TARGET L${cmdEntity.laneIndex + 1}"
                    else -> "AWAITING COMMANDER"
                }
                timeRem = objective.maxMissionTimeSec?.let { (it - elapsedSec).coerceAtLeast(0f) }
            }

            ObjectiveType.CAPTURE_AND_HOLD, ObjectiveType.CAPTURE_MULTIPLE_POSITIONS -> {
                val relays = structures.filter {
                    it.kind == DefensiveStructureKind.CAPTURE_RELAY &&
                        (objective.targetStructureIds.isEmpty() || it.id in objective.targetStructureIds)
                }
                val held = relays.count { it.captureProgress >= 0.85f }
                val required = objective.requiredCaptures.coerceAtLeast(1)
                val targetHold = objective.targetDurationSec.coerceAtLeast(1f)
                completed = held >= required && holdProgressSec >= targetHold
                progress = (holdProgressSec / targetHold).coerceIn(0f, 1f)
                secondary = "$held/$required HELD • ${(targetHold - holdProgressSec).coerceAtLeast(0f).roundToInt()}s"
                timeRem = objective.maxMissionTimeSec?.let { (it - elapsedSec).coerceAtLeast(0f) }
            }

            ObjectiveType.ESCORT_CONVOY -> {
                val c = convoyUnit
                val goalY = objective.escortGoalY.coerceIn(0.50f, 0.94f)
                val span = (goalY - 0.14f).coerceAtLeast(0.1f)
                completed = c != null && c.alive && c.y >= goalY
                progress = c?.let { ((it.y - 0.14f) / span).coerceIn(0f, 1f) } ?: 0f
                secondary = c?.takeIf { it.alive }?.let { "CONVOY ${(it.hp / it.maxHp * 100).roundToInt()}%" } ?: "LOST"
            }
        }

        val check = ObjectiveCheckResult(
            completed = completed,
            failed = failed,
            failureReason = failureReason,
        )
        val state = ObjectiveProgressState(
            type = objective.type,
            label = objective.label,
            victoryCondition = objective.victoryCondition,
            defeatCondition = objective.defeatCondition,
            progressFraction = progress,
            secondaryStatus = secondary,
            timeRemainingSec = timeRem,
            completed = completed && !failed,
            failed = failed,
            failureReason = failureReason,
        )
        return check to state
    }
}
