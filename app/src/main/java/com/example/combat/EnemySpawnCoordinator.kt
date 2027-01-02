package com.example.combat

import com.example.domain.EnemyUnitType
import com.example.domain.MissionScenario
import com.example.domain.UniqueUnitSpawn

/**
 * Single authoritative spawn coordinator shared by initial mission setup,
 * scripted scenario reinforcement waves, unique commander/boss spawning, and EnemyLaneAI.
 * Guarantees no duplicate named commanders, no duplicate Siege Spider bosses,
 * valid lane assignments, and zero spawns after mission resolution.
 */
internal class EnemySpawnCoordinator(
    private val scenario: MissionScenario,
) {
    private val triggeredWaveIds = mutableSetOf<String>()
    private val spawnedUniqueIds = mutableSetOf<String>()

    var commanderSpawned: Boolean = false
        private set
    var commanderAlive: Boolean = false
        private set
    var commanderDefeated: Boolean = false
        private set
    var commanderEntityId: String? = null
        private set
    var commanderUniqueId: String? = null
        private set

    var bossSpawned: Boolean = false
        private set
    var bossAlive: Boolean = false
        private set
    var bossDefeated: Boolean = false
        private set
    var bossEntityId: String? = null
        private set

    val wavesTriggeredCount: Int
        get() = triggeredWaveIds.size

    val totalWavesCount: Int
        get() = scenario.reinforcementSchedule.size

    val spawnedUniqueCount: Int
        get() = spawnedUniqueIds.size

    fun spawnInitialForces(
        spawnUnit: (type: EnemyUnitType, laneIndex: Int, yPos: Float, uniqueTag: String?, isCommander: Boolean, isBoss: Boolean) -> EnemyRuntime,
    ): List<EnemyRuntime> {
        val created = mutableListOf<EnemyRuntime>()
        for (entry in scenario.initialEnemies) {
            if (isUniqueType(entry.type)) {
                val safeTag = entry.uniqueTag ?: "${entry.type.name}_initial"
                trySpawnUnique(
                    uniqueId = safeTag,
                    type = entry.type,
                    laneIndex = entry.laneIndex,
                    yPos = entry.yPos,
                    isCommander = entry.type == EnemyUnitType.COMMANDER_TACTICAL,
                    isBoss = entry.type == EnemyUnitType.SPIDER_WALKER_BOSS,
                    spawnUnit = spawnUnit,
                )?.let(created::add)
            } else {
                repeat(entry.count.coerceAtLeast(1)) {
                    created.add(
                        spawnUnit(
                            entry.type,
                            clampLane(entry.laneIndex),
                            entry.yPos.coerceIn(0.60f, 0.92f),
                            entry.uniqueTag,
                            false,
                            false,
                        )
                    )
                }
            }
        }

        // Spawn immediate unique commander / boss if scheduled at t <= 0
        scenario.uniqueCommanderSpawn?.takeIf { it.triggerTimeSec <= 0f }?.let { spec ->
            trySpawnUniqueSpec(spec, spawnUnit)?.let(created::add)
        }
        scenario.uniqueBossSpawn?.takeIf { it.triggerTimeSec <= 0f }?.let { spec ->
            trySpawnUniqueSpec(spec, spawnUnit)?.let(created::add)
        }

        return created
    }

    fun processScheduledSpawns(
        elapsedSec: Float,
        isMissionActive: Boolean,
        spawnUnit: (type: EnemyUnitType, laneIndex: Int, yPos: Float, uniqueTag: String?, isCommander: Boolean, isBoss: Boolean) -> EnemyRuntime,
    ) {
        if (!isMissionActive) return

        // 1. Scheduled unique commander (authoritative, never duplicated)
        scenario.uniqueCommanderSpawn?.let { spec ->
            if (!commanderSpawned && elapsedSec >= spec.triggerTimeSec) {
                trySpawnUniqueSpec(spec, spawnUnit)
            }
        }

        // 2. Scheduled unique boss (authoritative, never duplicated)
        scenario.uniqueBossSpawn?.let { spec ->
            if (!bossSpawned && elapsedSec >= spec.triggerTimeSec) {
                trySpawnUniqueSpec(spec, spawnUnit)
            }
        }

        // 3. Scripted reinforcement waves (each wave executes at most once)
        for (wave in scenario.reinforcementSchedule) {
            if (wave.id in triggeredWaveIds) continue
            if (elapsedSec < wave.triggerTimeSec) continue
            if (wave.conditionalOnCommanderAlive && commanderSpawned && !commanderAlive) {
                triggeredWaveIds.add(wave.id)
                continue
            }
            triggeredWaveIds.add(wave.id)
            for (entry in wave.spawns) {
                if (isUniqueType(entry.type)) {
                    // Reject duplicate unique units inside wave schedules safely
                    continue
                }
                repeat(entry.count.coerceAtLeast(1)) {
                    spawnUnit(
                        entry.type,
                        clampLane(entry.laneIndex),
                        entry.yPos.coerceIn(0.75f, 0.92f),
                        entry.uniqueTag,
                        false,
                        false,
                    )
                }
            }
        }
    }

    fun trySpawnFromAI(
        type: EnemyUnitType,
        laneIndex: Int,
        yPos: Float,
        isMissionActive: Boolean,
        activeEnemyCount: Int,
        spawnUnit: (type: EnemyUnitType, laneIndex: Int, yPos: Float, uniqueTag: String?, isCommander: Boolean, isBoss: Boolean) -> EnemyRuntime,
    ): EnemyRuntime? {
        if (!isMissionActive) return null
        if (activeEnemyCount >= scenario.aiMaxActiveEnemies) return null
        // AI cannot independently spawn unique commanders or bosses; those belong strictly to scenario schedules.
        if (isUniqueType(type)) return null
        return spawnUnit(type, clampLane(laneIndex), yPos.coerceIn(0.80f, 0.92f), null, false, false)
    }

    fun onEnemyDefeated(enemy: EnemyRuntime) {
        if (enemy.id == commanderEntityId || (enemy.isNamedCommander && enemy.uniqueTag == commanderUniqueId)) {
            commanderAlive = false
            commanderDefeated = true
        }
        if (enemy.id == bossEntityId || enemy.isUniqueBoss) {
            bossAlive = false
            bossDefeated = true
        }
    }

    fun canSpawnUnique(uniqueId: String): Boolean = uniqueId !in spawnedUniqueIds

    fun trySpawnUniqueSpec(
        spec: UniqueUnitSpawn,
        spawnUnit: (type: EnemyUnitType, laneIndex: Int, yPos: Float, uniqueTag: String?, isCommander: Boolean, isBoss: Boolean) -> EnemyRuntime,
    ): EnemyRuntime? = trySpawnUnique(
        uniqueId = spec.uniqueId,
        type = spec.type,
        laneIndex = spec.laneIndex,
        yPos = spec.yPos,
        isCommander = spec.isCommander,
        isBoss = spec.isBoss,
        spawnUnit = spawnUnit,
    )

    private fun trySpawnUnique(
        uniqueId: String,
        type: EnemyUnitType,
        laneIndex: Int,
        yPos: Float,
        isCommander: Boolean,
        isBoss: Boolean,
        spawnUnit: (type: EnemyUnitType, laneIndex: Int, yPos: Float, uniqueTag: String?, isCommander: Boolean, isBoss: Boolean) -> EnemyRuntime,
    ): EnemyRuntime? {
        if (uniqueId in spawnedUniqueIds) return null
        if (isCommander && commanderSpawned) return null
        if (isBoss && bossSpawned) return null

        val entity = spawnUnit(type, clampLane(laneIndex), yPos.coerceIn(0.65f, 0.92f), uniqueId, isCommander, isBoss)
        spawnedUniqueIds.add(uniqueId)
        if (isCommander) {
            commanderSpawned = true
            commanderAlive = true
            commanderEntityId = entity.id
            commanderUniqueId = uniqueId
        }
        if (isBoss) {
            bossSpawned = true
            bossAlive = true
            bossEntityId = entity.id
        }
        return entity
    }

    private fun clampLane(laneIndex: Int): Int =
        laneIndex.coerceIn(0, scenario.laneCount.coerceAtLeast(1) - 1)

    private fun isUniqueType(type: EnemyUnitType): Boolean =
        type == EnemyUnitType.COMMANDER_TACTICAL || type == EnemyUnitType.SPIDER_WALKER_BOSS
}
