package com.example.domain

enum class MissionType(val label: String) {
    ASSAULT("Assault Operation"),
    DEFENSE("Defensive Holdout"),
    CONTROL("Relay Control"),
    ELIMINATION("Command Elimination"),
    SIEGE("Siege Warfare"),
    INFILTRATION("Recon Infiltration"),
    EXTRACTION("Extraction Op"),
}

enum class TheaterEnvironment(val label: String, val accentHex: Long) {
    MUUNILINST_SPIRE("Muunilinst Spire", 0xFFC8321F),
    HYPORI_RUINS("Hypori Wastes", 0xFFD65F1E),
    JABIIM_TRENCH("Jabiim Mudflats", 0xFF56769B),
    RHEN_VAR_CITADEL("Rhen Var Citadel", 0xFFB7AC90),
}

enum class EnemyUnitType(
    val displayName: String,
    val baseHp: Float,
    val baseShield: Float,
    val baseDamage: Float,
    val attackInterval: Float,
    val range: Float,
    val speed: Float,
    val threatScore: Int,
) {
    B1_DROID("B1 Battle Droid", 62f, 0f, 8.5f, 1.15f, 0.52f, 0.085f, 1),
    B2_SUPER("B2 Super Battle Droid", 145f, 0f, 15.5f, 1.35f, 0.48f, 0.068f, 2),
    DROIDEKA("Droideka Destroyer", 110f, 140f, 18.0f, 0.72f, 0.56f, 0.075f, 4),
    BX_COMMANDO("BX Commando Droid", 125f, 0f, 19.5f, 0.85f, 0.50f, 0.115f, 3),
    COMMANDER_TACTICAL("Tactical Droid Commander", 340f, 95f, 22.0f, 1.25f, 0.62f, 0.055f, 6),
    AAT_TANK("AAT Assault Tank", 390f, 0f, 26.0f, 1.65f, 0.68f, 0.045f, 5),
    SPIDER_WALKER_BOSS("OG-9 Siege Spider Boss", 580f, 160f, 28.0f, 1.35f, 0.72f, 0.038f, 8),
}

enum class EnemyCommanderPersonality(val label: String, val description: String) {
    FLANK_ASSAULT("Flank Stalker", "Exploits exposed formation edges with fast BX Commando pincers."),
    FORTIFIED_SIEGE("Siege Bulwark", "Protects shielded Droidekas behind heavy B2 Super Droid phalanxes."),
    ATTRITION("Swarm Attrition", "Overwhelms lines with relentless B1 & B2 reinforcement waves."),
    COUNTER_STRIKE("Adaptive Counter", "Monitors Republic command usage and shifts targets dynamically."),
}

data class EnemyCommanderDef(
    val id: String,
    val name: String,
    val title: String,
    val theater: TheaterEnvironment,
    val personality: EnemyCommanderPersonality,
    val intelBranch: String,
    val counterIntelHint: String,
)

data class EnemyWaveDef(
    val triggerTimeSec: Float,
    val units: Map<EnemyUnitType, Int>,
)

enum class ObjectiveType(val label: String) {
    DESTROY_COMMAND_BASE("Destroy Command Base"),
    CAPTURE_AND_HOLD("Capture & Hold Installation"),
    DEFEND_POSITION("Defend Republic Line"),
    DESTROY_GENERATORS("Destroy Shield Generators"),
    ELIMINATE_COMMANDER("Eliminate Commander"),
    ESCORT_CONVOY("Escort Republic Convoy"),
    CAPTURE_MULTIPLE_POSITIONS("Capture Strategic Relays"),
}

data class MissionObjectiveConfig(
    val type: ObjectiveType,
    val label: String,
    val enemyBaseHp: Float = 950f,
    val republicBaseHp: Float = 900f,
    val targetDurationSec: Float = 60f,
    val requiredCaptures: Int = 1,
    val generatorLanes: List<Int> = emptyList(),
    val relayLanes: List<Int> = emptyList(),
    val escortLane: Int = 2,
    val maxMissionTimeSec: Float? = null,
)

/**
 * Reusable Mission Definition separating campaign metadata from battlefield scenario
 * configuration and objective win/loss contracts.
 */
data class MissionDef(
    val id: String,
    val orderIndex: Int,
    val title: String,
    val theater: TheaterEnvironment,
    val missionType: MissionType,
    val prerequisiteMissionId: String?,
    val commanderId: String,
    val recommendedLevel: Int,
    val durationGoalSec: Int,
    val objectiveSummary: String,
    val rewardCredits: Int,
    val rewardSalvage: Int,
    val baseXpReward: Int,
    val initialEnemies: Map<EnemyUnitType, Int>,
    val waves: List<EnemyWaveDef>,
    val objectiveConfig: MissionObjectiveConfig = MissionObjectiveConfig(
        type = ObjectiveType.DESTROY_COMMAND_BASE,
        label = "Destroy Command Base",
    ),
    val scenario: MissionScenario = defaultScenarioFor(
        missionId = id,
        orderIndex = orderIndex,
        recommendedLevel = recommendedLevel,
        commanderId = commanderId,
        initialEnemies = initialEnemies,
        waves = waves,
        objectiveConfig = objectiveConfig,
    ),
    val objective: MissionObjective = defaultObjectiveFor(
        commanderId = commanderId,
        objectiveConfig = objectiveConfig,
        scenario = scenario,
    ),
)

private fun distributeAcrossLanes(units: Map<EnemyUnitType, Int>, baseY: Float, startLane: Int = 0): List<LaneEnemySpawn> {
    val result = mutableListOf<LaneEnemySpawn>()
    var cursor = startLane
    for ((type, rawCount) in units) {
        if (type == EnemyUnitType.COMMANDER_TACTICAL || type == EnemyUnitType.SPIDER_WALKER_BOSS) {
            continue // Unique commanders/bosses are routed strictly through UniqueUnitSpawn.
        }
        val capped = rawCount.coerceAtLeast(1)
        repeat(capped) {
            val lane = cursor % DeploymentConfig.BATTLEFIELD_LANE_COUNT
            result.add(
                LaneEnemySpawn(
                    type = type,
                    count = 1,
                    laneIndex = lane,
                    yPos = (baseY + (lane % 2) * 0.04f).coerceIn(0.65f, 0.92f),
                )
            )
            cursor++
        }
    }
    return result
}

private fun defaultScenarioFor(
    missionId: String,
    orderIndex: Int,
    recommendedLevel: Int,
    commanderId: String,
    initialEnemies: Map<EnemyUnitType, Int>,
    waves: List<EnemyWaveDef>,
    objectiveConfig: MissionObjectiveConfig,
): MissionScenario {
    val structures = mutableListOf<StructureBlueprint>()
    when (objectiveConfig.type) {
        ObjectiveType.DESTROY_COMMAND_BASE -> {
            structures.add(
                StructureBlueprint(
                    id = "struct_enemy_base",
                    kind = ScenarioStructureKind.COMMAND_BASE,
                    laneIndex = 2,
                    isFriendly = false,
                    y = 0.94f,
                    maxHp = objectiveConfig.enemyBaseHp,
                    isObjectiveTarget = true,
                )
            )
            structures.add(
                StructureBlueprint(
                    id = "struct_republic_base",
                    kind = ScenarioStructureKind.REPUBLIC_BASE,
                    laneIndex = 2,
                    isFriendly = true,
                    y = 0.06f,
                    maxHp = objectiveConfig.republicBaseHp,
                )
            )
            objectiveConfig.generatorLanes.forEach { rawLane ->
                val lane = rawLane.coerceIn(0, DeploymentConfig.BATTLEFIELD_LANE_COUNT - 1)
                structures.add(
                    StructureBlueprint(
                        id = "struct_gen_l$lane",
                        kind = ScenarioStructureKind.SHIELD_GENERATOR,
                        laneIndex = lane,
                        isFriendly = false,
                        y = 0.80f,
                        maxHp = 260f + orderIndex * 40f,
                        maxShield = 120f,
                        isObjectiveTarget = false,
                    )
                )
            }
        }
        ObjectiveType.DEFEND_POSITION -> {
            structures.add(
                StructureBlueprint(
                    id = "struct_republic_base",
                    kind = ScenarioStructureKind.REPUBLIC_BASE,
                    laneIndex = 2,
                    isFriendly = true,
                    y = 0.06f,
                    maxHp = objectiveConfig.republicBaseHp,
                    isObjectiveTarget = true,
                )
            )
        }
        ObjectiveType.DESTROY_GENERATORS -> {
            val genLanes = objectiveConfig.generatorLanes.ifEmpty { listOf(1, 3) }
            genLanes.forEach { rawLane ->
                val lane = rawLane.coerceIn(0, DeploymentConfig.BATTLEFIELD_LANE_COUNT - 1)
                structures.add(
                    StructureBlueprint(
                        id = "struct_gen_l$lane",
                        kind = ScenarioStructureKind.SHIELD_GENERATOR,
                        laneIndex = lane,
                        isFriendly = false,
                        y = 0.78f,
                        maxHp = 260f + orderIndex * 40f,
                        maxShield = 120f,
                        isObjectiveTarget = true,
                    )
                )
            }
            listOf(0, 4).filter { it !in genLanes }.forEach { lane ->
                structures.add(
                    StructureBlueprint(
                        id = "struct_turret_l$lane",
                        kind = ScenarioStructureKind.TURRET_NEST,
                        laneIndex = lane,
                        isFriendly = false,
                        y = 0.70f,
                        maxHp = 190f + orderIndex * 28f,
                    )
                )
            }
        }
        ObjectiveType.CAPTURE_AND_HOLD -> {
            val relayLanes = objectiveConfig.relayLanes.ifEmpty { listOf(2) }
            relayLanes.forEach { rawLane ->
                val lane = rawLane.coerceIn(0, DeploymentConfig.BATTLEFIELD_LANE_COUNT - 1)
                structures.add(
                    StructureBlueprint(
                        id = "struct_relay_l$lane",
                        kind = ScenarioStructureKind.CAPTURE_RELAY,
                        laneIndex = lane,
                        isFriendly = false,
                        y = 0.54f,
                        maxHp = 400f,
                        isObjectiveTarget = true,
                    )
                )
            }
        }
        ObjectiveType.CAPTURE_MULTIPLE_POSITIONS -> {
            val relayLanes = objectiveConfig.relayLanes.ifEmpty { listOf(0, 2, 4) }
            relayLanes.forEach { rawLane ->
                val lane = rawLane.coerceIn(0, DeploymentConfig.BATTLEFIELD_LANE_COUNT - 1)
                structures.add(
                    StructureBlueprint(
                        id = "struct_relay_l$lane",
                        kind = ScenarioStructureKind.CAPTURE_RELAY,
                        laneIndex = lane,
                        isFriendly = false,
                        y = 0.54f,
                        maxHp = 400f,
                        isObjectiveTarget = true,
                    )
                )
            }
        }
        ObjectiveType.ESCORT_CONVOY -> {
            val escortLane = objectiveConfig.escortLane.coerceIn(0, DeploymentConfig.BATTLEFIELD_LANE_COUNT - 1)
            structures.add(
                StructureBlueprint(
                    id = "struct_escort_convoy",
                    kind = ScenarioStructureKind.ESCORT_CONVOY,
                    laneIndex = escortLane,
                    isFriendly = true,
                    y = 0.14f,
                    maxHp = 520f + recommendedLevel * 22f,
                    maxShield = 120f,
                    isObjectiveTarget = true,
                )
            )
            listOf(1, 3).forEach { lane ->
                structures.add(
                    StructureBlueprint(
                        id = "struct_turret_l$lane",
                        kind = ScenarioStructureKind.TURRET_NEST,
                        laneIndex = lane,
                        isFriendly = false,
                        y = 0.68f,
                        maxHp = 180f + orderIndex * 24f,
                    )
                )
            }
        }
        ObjectiveType.ELIMINATE_COMMANDER -> {
            objectiveConfig.generatorLanes.forEach { rawLane ->
                val lane = rawLane.coerceIn(0, DeploymentConfig.BATTLEFIELD_LANE_COUNT - 1)
                structures.add(
                    StructureBlueprint(
                        id = "struct_gen_l$lane",
                        kind = ScenarioStructureKind.SHIELD_GENERATOR,
                        laneIndex = lane,
                        isFriendly = false,
                        y = 0.78f,
                        maxHp = 240f + orderIndex * 30f,
                        maxShield = 120f,
                        isObjectiveTarget = false,
                    )
                )
            }
            listOf(0, 4).forEach { lane ->
                structures.add(
                    StructureBlueprint(
                        id = "struct_turret_l$lane",
                        kind = ScenarioStructureKind.TURRET_NEST,
                        laneIndex = lane,
                        isFriendly = false,
                        y = 0.72f,
                        maxHp = 190f + orderIndex * 26f,
                    )
                )
            }
        }
    }

    val waveEvents = waves.mapIndexed { idx, wave ->
        ScriptedWaveEvent(
            id = "${missionId}_wave_${idx + 1}",
            triggerTimeSec = wave.triggerTimeSec,
            spawns = distributeAcrossLanes(wave.units, baseY = 0.89f, startLane = (idx * 2 + 1) % 5),
        )
    }

    val hasCommanderInWaves = waves.any { it.units.containsKey(EnemyUnitType.COMMANDER_TACTICAL) }
    val hasBossInWaves = waves.any { it.units.containsKey(EnemyUnitType.SPIDER_WALKER_BOSS) }

    val uniqueCommander = if (objectiveConfig.type == ObjectiveType.ELIMINATE_COMMANDER || hasCommanderInWaves) {
        val cmdWaveTime = if (objectiveConfig.type == ObjectiveType.ELIMINATE_COMMANDER) {
            0f
        } else {
            waves.firstOrNull { it.units.containsKey(EnemyUnitType.COMMANDER_TACTICAL) }?.triggerTimeSec ?: 24f
        }
        UniqueUnitSpawn(
            uniqueId = commanderId,
            type = EnemyUnitType.COMMANDER_TACTICAL,
            displayName = commanderId,
            laneIndex = 2,
            yPos = if (cmdWaveTime <= 0f) 0.80f else 0.88f,
            triggerTimeSec = cmdWaveTime,
            isCommander = true,
        )
    } else {
        null
    }

    val uniqueBoss = if (hasBossInWaves || orderIndex >= 4) {
        val bossTime = waves.firstOrNull { it.units.containsKey(EnemyUnitType.SPIDER_WALKER_BOSS) }?.triggerTimeSec ?: 34f
        UniqueUnitSpawn(
            uniqueId = "boss_spider_$missionId",
            type = EnemyUnitType.SPIDER_WALKER_BOSS,
            displayName = EnemyUnitType.SPIDER_WALKER_BOSS.displayName,
            laneIndex = 2,
            yPos = 0.88f,
            triggerTimeSec = bossTime,
            isBoss = true,
        )
    } else {
        null
    }

    return MissionScenario(
        laneCount = DeploymentConfig.BATTLEFIELD_LANE_COUNT,
        structures = structures,
        initialEnemies = distributeAcrossLanes(initialEnemies, baseY = 0.72f),
        reinforcementSchedule = waveEvents,
        uniqueCommanderSpawn = uniqueCommander,
        uniqueBossSpawn = uniqueBoss,
        aiBudgetScale = 1f + (orderIndex - 1) * 0.08f,
    )
}

private fun defaultObjectiveFor(
    commanderId: String,
    objectiveConfig: MissionObjectiveConfig,
    scenario: MissionScenario,
): MissionObjective = when (objectiveConfig.type) {
    ObjectiveType.DESTROY_COMMAND_BASE -> MissionObjective(
        type = ObjectiveType.DESTROY_COMMAND_BASE,
        label = objectiveConfig.label,
        victoryCondition = "Destroy the Separatist Command Base.",
        defeatCondition = "Republic Command Base destroyed.",
        targetStructureIds = listOf("struct_enemy_base"),
        failIfRepublicBaseDestroyed = scenario.hasRepublicBase,
    )
    ObjectiveType.DEFEND_POSITION -> MissionObjective(
        type = ObjectiveType.DEFEND_POSITION,
        label = objectiveConfig.label,
        victoryCondition = "Hold the Republic forward line for ${objectiveConfig.targetDurationSec.toInt()}s.",
        defeatCondition = "Republic defensive line destroyed.",
        targetDurationSec = objectiveConfig.targetDurationSec,
        failIfRepublicBaseDestroyed = scenario.hasRepublicBase,
    )
    ObjectiveType.DESTROY_GENERATORS -> MissionObjective(
        type = ObjectiveType.DESTROY_GENERATORS,
        label = objectiveConfig.label,
        victoryCondition = "Destroy every designated Shield Generator.",
        defeatCondition = "Assault window expired before generators fell.",
        targetStructureIds = scenario.objectiveGeneratorIds,
        failIfRepublicBaseDestroyed = scenario.hasRepublicBase,
        maxMissionTimeSec = objectiveConfig.maxMissionTimeSec ?: 150f,
    )
    ObjectiveType.CAPTURE_AND_HOLD -> MissionObjective(
        type = ObjectiveType.CAPTURE_AND_HOLD,
        label = objectiveConfig.label,
        victoryCondition = "Capture and hold the designated relay for ${objectiveConfig.targetDurationSec.toInt()}s.",
        defeatCondition = "Operation timer expired before relay secured.",
        targetStructureIds = scenario.objectiveRelayIds,
        requiredCaptures = 1,
        targetDurationSec = objectiveConfig.targetDurationSec.coerceAtLeast(6f),
        failIfRepublicBaseDestroyed = scenario.hasRepublicBase,
        maxMissionTimeSec = objectiveConfig.maxMissionTimeSec ?: 140f,
    )
    ObjectiveType.CAPTURE_MULTIPLE_POSITIONS -> MissionObjective(
        type = ObjectiveType.CAPTURE_MULTIPLE_POSITIONS,
        label = objectiveConfig.label,
        victoryCondition = "Capture and hold ${objectiveConfig.requiredCaptures} strategic relays for ${objectiveConfig.targetDurationSec.toInt()}s.",
        defeatCondition = "Operation timer expired before relays secured.",
        targetStructureIds = scenario.objectiveRelayIds,
        requiredCaptures = objectiveConfig.requiredCaptures.coerceAtLeast(1),
        targetDurationSec = objectiveConfig.targetDurationSec.coerceAtLeast(6f),
        failIfRepublicBaseDestroyed = scenario.hasRepublicBase,
        maxMissionTimeSec = objectiveConfig.maxMissionTimeSec ?: 160f,
    )
    ObjectiveType.ELIMINATE_COMMANDER -> MissionObjective(
        type = ObjectiveType.ELIMINATE_COMMANDER,
        label = objectiveConfig.label,
        victoryCondition = "Locate and defeat the designated enemy commander.",
        defeatCondition = "Operation window expired before commander eliminated.",
        designatedCommanderId = commanderId,
        failIfRepublicBaseDestroyed = scenario.hasRepublicBase,
        maxMissionTimeSec = objectiveConfig.maxMissionTimeSec ?: 165f,
    )
    ObjectiveType.ESCORT_CONVOY -> MissionObjective(
        type = ObjectiveType.ESCORT_CONVOY,
        label = objectiveConfig.label,
        victoryCondition = "Escort the Republic convoy safely to the northern extraction zone.",
        defeatCondition = "Republic convoy destroyed.",
        escortTargetId = "struct_escort_convoy",
        escortGoalY = 0.86f,
        failIfConvoyDestroyed = true,
        failIfRepublicBaseDestroyed = scenario.hasRepublicBase,
    )
}

object CampaignCatalog {
    val commanders: List<EnemyCommanderDef> = listOf(
        EnemyCommanderDef(
            id = "cmd_tactical_k2",
            name = "TX-44 'Vektor'",
            title = "Muunilinst Tactical Officer",
            theater = TheaterEnvironment.MUUNILINST_SPIRE,
            personality = EnemyCommanderPersonality.FLANK_ASSAULT,
            intelBranch = "Coreward Financial Sector HQ",
            counterIntelHint = "Sends BX Commandos to whichever flank you leave exposed.",
        ),
        EnemyCommanderDef(
            id = "cmd_siege_krath",
            name = "General Krath-9",
            title = "Hypori Foundry Warden",
            theater = TheaterEnvironment.HYPORI_RUINS,
            personality = EnemyCommanderPersonality.FORTIFIED_SIEGE,
            intelBranch = "Outer Rim Salvage Desk",
            counterIntelHint = "Deploys Droideka shields ahead of B2 columns; Anti-Armor & EMP break his line.",
        ),
        EnemyCommanderDef(
            id = "cmd_swarmlord_v7",
            name = "ST-77 'Mire'",
            title = "Jabiim Attrition Strategist",
            theater = TheaterEnvironment.JABIIM_TRENCH,
            personality = EnemyCommanderPersonality.ATTRITION,
            intelBranch = "Mid-Rim Stormfront Branch",
            counterIntelHint = "Escalates reinforcement waves until the tactical commander is eliminated.",
        ),
        EnemyCommanderDef(
            id = "cmd_citadel_alpha",
            name = "Super Tactical Kalani-X",
            title = "Rhen Var Citadel Overseer",
            theater = TheaterEnvironment.RHEN_VAR_CITADEL,
            personality = EnemyCommanderPersonality.COUNTER_STRIKE,
            intelBranch = "Northern Rim Intercept Bureau",
            counterIntelHint = "Adapts rapidly to Focus Fire; rotate squads and interrupt with Ultimates.",
        ),
    )

    private val mission1Config = MissionObjectiveConfig(
        type = ObjectiveType.DESTROY_COMMAND_BASE,
        label = "Destroy Separatist Command Base",
        enemyBaseHp = 780f,
        republicBaseHp = 850f,
        generatorLanes = listOf(2),
    )

    private val mission2Config = MissionObjectiveConfig(
        type = ObjectiveType.DEFEND_POSITION,
        label = "Hold Forward Line (60s)",
        republicBaseHp = 900f,
        targetDurationSec = 60f,
    )

    private val mission3Config = MissionObjectiveConfig(
        type = ObjectiveType.DESTROY_GENERATORS,
        label = "Destroy 2 Shield Generators",
        generatorLanes = listOf(1, 3),
        maxMissionTimeSec = 150f,
    )

    private val mission3bConfig = MissionObjectiveConfig(
        type = ObjectiveType.CAPTURE_AND_HOLD,
        label = "Capture & Hold Foundry Relay",
        relayLanes = listOf(2),
        requiredCaptures = 1,
        targetDurationSec = 14f,
        maxMissionTimeSec = 140f,
    )

    private val mission4Config = MissionObjectiveConfig(
        type = ObjectiveType.CAPTURE_MULTIPLE_POSITIONS,
        label = "Capture 3 Trench Relays",
        relayLanes = listOf(0, 2, 4),
        requiredCaptures = 3,
        targetDurationSec = 10f,
        maxMissionTimeSec = 160f,
    )

    private val mission4bConfig = MissionObjectiveConfig(
        type = ObjectiveType.ESCORT_CONVOY,
        label = "Escort Evacuation Convoy",
        escortLane = 2,
    )

    private val mission5Config = MissionObjectiveConfig(
        type = ObjectiveType.ELIMINATE_COMMANDER,
        label = "Eliminate Kalani-X",
        generatorLanes = listOf(2),
        maxMissionTimeSec = 165f,
    )

    val missions: List<MissionDef> = listOf(
        MissionDef(
            id = "m_muunilinst_1",
            orderIndex = 1,
            title = "Harnaidan Outer Breach",
            theater = TheaterEnvironment.MUUNILINST_SPIRE,
            missionType = MissionType.ASSAULT,
            prerequisiteMissionId = null,
            commanderId = "cmd_tactical_k2",
            recommendedLevel = 1,
            durationGoalSec = 75,
            objectiveSummary = "Break the outer droid picket, disable the shield generator in Lane 3, and destroy the Separatist Command Base.",
            rewardCredits = 160,
            rewardSalvage = 35,
            baseXpReward = 140,
            initialEnemies = mapOf(EnemyUnitType.B1_DROID to 5, EnemyUnitType.B2_SUPER to 2),
            waves = listOf(
                EnemyWaveDef(14f, mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.BX_COMMANDO to 2)),
                EnemyWaveDef(28f, mapOf(EnemyUnitType.B2_SUPER to 2)),
            ),
            objectiveConfig = mission1Config,
            scenario = defaultScenarioFor(
                missionId = "m_muunilinst_1",
                orderIndex = 1,
                recommendedLevel = 1,
                commanderId = "cmd_tactical_k2",
                initialEnemies = mapOf(EnemyUnitType.B1_DROID to 5, EnemyUnitType.B2_SUPER to 2),
                waves = listOf(
                    EnemyWaveDef(14f, mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.BX_COMMANDO to 2)),
                    EnemyWaveDef(28f, mapOf(EnemyUnitType.B2_SUPER to 2)),
                ),
                objectiveConfig = mission1Config,
            ).copy(
                uniqueCommanderSpawn = UniqueUnitSpawn(
                    uniqueId = "cmd_tactical_k2",
                    type = EnemyUnitType.COMMANDER_TACTICAL,
                    displayName = "TX-44 'Vektor'",
                    laneIndex = 2,
                    yPos = 0.86f,
                    triggerTimeSec = 26f,
                    isCommander = true,
                ),
                modifiers = listOf(MissionModifier(MissionModifierKind.FLANK_EXPOSURE)),
            ),
        ),
        MissionDef(
            id = "m_muunilinst_2",
            orderIndex = 2,
            title = "Spire Approach Holdout",
            theater = TheaterEnvironment.MUUNILINST_SPIRE,
            missionType = MissionType.DEFENSE,
            prerequisiteMissionId = "m_muunilinst_1",
            commanderId = "cmd_tactical_k2",
            recommendedLevel = 3,
            durationGoalSec = 85,
            objectiveSummary = "Defend the Republic forward line for 60 seconds against flanking BX Commandos and AAT armor.",
            rewardCredits = 210,
            rewardSalvage = 45,
            baseXpReward = 190,
            initialEnemies = mapOf(EnemyUnitType.B1_DROID to 5, EnemyUnitType.BX_COMMANDO to 3),
            waves = listOf(
                EnemyWaveDef(12f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.DROIDEKA to 1)),
                EnemyWaveDef(26f, mapOf(EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1)),
            ),
            objectiveConfig = mission2Config,
            scenario = defaultScenarioFor(
                missionId = "m_muunilinst_2",
                orderIndex = 2,
                recommendedLevel = 3,
                commanderId = "cmd_tactical_k2",
                initialEnemies = mapOf(EnemyUnitType.B1_DROID to 5, EnemyUnitType.BX_COMMANDO to 3),
                waves = listOf(
                    EnemyWaveDef(12f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.DROIDEKA to 1)),
                    EnemyWaveDef(26f, mapOf(EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1)),
                ),
                objectiveConfig = mission2Config,
            ).copy(
                uniqueCommanderSpawn = UniqueUnitSpawn(
                    uniqueId = "cmd_tactical_k2",
                    type = EnemyUnitType.COMMANDER_TACTICAL,
                    displayName = "TX-44 'Vektor'",
                    laneIndex = 4,
                    yPos = 0.88f,
                    triggerTimeSec = 26f,
                    isCommander = true,
                ),
                modifiers = listOf(MissionModifier(MissionModifierKind.FLANK_EXPOSURE)),
            ),
        ),
        MissionDef(
            id = "m_hypori_1",
            orderIndex = 3,
            title = "Hypori Foundry Perimeter",
            theater = TheaterEnvironment.HYPORI_RUINS,
            missionType = MissionType.SIEGE,
            prerequisiteMissionId = "m_muunilinst_2",
            commanderId = "cmd_siege_krath",
            recommendedLevel = 5,
            durationGoalSec = 95,
            objectiveSummary = "Shatter the two designated Shield Generators in Lanes 2 and 4 guarded by General Krath-9's Droideka lines.",
            rewardCredits = 270,
            rewardSalvage = 65,
            baseXpReward = 250,
            initialEnemies = mapOf(EnemyUnitType.B2_SUPER to 4, EnemyUnitType.DROIDEKA to 2),
            waves = listOf(
                EnemyWaveDef(15f, mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.DROIDEKA to 2, EnemyUnitType.AAT_TANK to 1)),
                EnemyWaveDef(30f, mapOf(EnemyUnitType.B2_SUPER to 3)),
            ),
            objectiveConfig = mission3Config,
            scenario = defaultScenarioFor(
                missionId = "m_hypori_1",
                orderIndex = 3,
                recommendedLevel = 5,
                commanderId = "cmd_siege_krath",
                initialEnemies = mapOf(EnemyUnitType.B2_SUPER to 4, EnemyUnitType.DROIDEKA to 2),
                waves = listOf(
                    EnemyWaveDef(15f, mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.DROIDEKA to 2, EnemyUnitType.AAT_TANK to 1)),
                    EnemyWaveDef(30f, mapOf(EnemyUnitType.B2_SUPER to 3)),
                ),
                objectiveConfig = mission3Config,
            ).copy(
                uniqueCommanderSpawn = UniqueUnitSpawn(
                    uniqueId = "cmd_siege_krath",
                    type = EnemyUnitType.COMMANDER_TACTICAL,
                    displayName = "General Krath-9",
                    laneIndex = 1,
                    yPos = 0.86f,
                    triggerTimeSec = 28f,
                    isCommander = true,
                ),
                modifiers = listOf(MissionModifier(MissionModifierKind.FORTIFIED_SHIELDS)),
            ),
        ),
        MissionDef(
            id = "m_hypori_2",
            orderIndex = 4,
            title = "Foundry Relay Lock",
            theater = TheaterEnvironment.HYPORI_RUINS,
            missionType = MissionType.CONTROL,
            prerequisiteMissionId = "m_hypori_1",
            commanderId = "cmd_siege_krath",
            recommendedLevel = 6,
            durationGoalSec = 85,
            objectiveSummary = "Capture and maintain sustained control over the central Foundry Relay installation until Republic uplinks lock.",
            rewardCredits = 290,
            rewardSalvage = 70,
            baseXpReward = 270,
            initialEnemies = mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.B2_SUPER to 2, EnemyUnitType.DROIDEKA to 1),
            waves = listOf(
                EnemyWaveDef(14f, mapOf(EnemyUnitType.B2_SUPER to 2, EnemyUnitType.DROIDEKA to 1)),
                EnemyWaveDef(28f, mapOf(EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1)),
            ),
            objectiveConfig = mission3bConfig,
            scenario = defaultScenarioFor(
                missionId = "m_hypori_2",
                orderIndex = 4,
                recommendedLevel = 6,
                commanderId = "cmd_siege_krath",
                initialEnemies = mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.B2_SUPER to 2, EnemyUnitType.DROIDEKA to 1),
                waves = listOf(
                    EnemyWaveDef(14f, mapOf(EnemyUnitType.B2_SUPER to 2, EnemyUnitType.DROIDEKA to 1)),
                    EnemyWaveDef(28f, mapOf(EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1)),
                ),
                objectiveConfig = mission3bConfig,
            ).copy(
                uniqueCommanderSpawn = UniqueUnitSpawn(
                    uniqueId = "cmd_siege_krath",
                    type = EnemyUnitType.COMMANDER_TACTICAL,
                    displayName = "General Krath-9",
                    laneIndex = 2,
                    yPos = 0.86f,
                    triggerTimeSec = 26f,
                    isCommander = true,
                ),
                modifiers = listOf(MissionModifier(MissionModifierKind.FORTIFIED_SHIELDS)),
            ),
        ),
        MissionDef(
            id = "m_jabiim_1",
            orderIndex = 5,
            title = "Cobalt Trench Relief",
            theater = TheaterEnvironment.JABIIM_TRENCH,
            missionType = MissionType.CONTROL,
            prerequisiteMissionId = "m_hypori_1",
            commanderId = "cmd_swarmlord_v7",
            recommendedLevel = 8,
            durationGoalSec = 105,
            objectiveSummary = "Capture and hold all three tactical trench relays across ST-77's stormfront lines while containing the Siege Spider vanguard.",
            rewardCredits = 340,
            rewardSalvage = 85,
            baseXpReward = 320,
            initialEnemies = mapOf(EnemyUnitType.B1_DROID to 5, EnemyUnitType.B2_SUPER to 3, EnemyUnitType.BX_COMMANDO to 2),
            waves = listOf(
                EnemyWaveDef(14f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.DROIDEKA to 2, EnemyUnitType.AAT_TANK to 1)),
                EnemyWaveDef(28f, mapOf(EnemyUnitType.BX_COMMANDO to 3)),
            ),
            objectiveConfig = mission4Config,
            scenario = defaultScenarioFor(
                missionId = "m_jabiim_1",
                orderIndex = 5,
                recommendedLevel = 8,
                commanderId = "cmd_swarmlord_v7",
                initialEnemies = mapOf(EnemyUnitType.B1_DROID to 5, EnemyUnitType.B2_SUPER to 3, EnemyUnitType.BX_COMMANDO to 2),
                waves = listOf(
                    EnemyWaveDef(14f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.DROIDEKA to 2, EnemyUnitType.AAT_TANK to 1)),
                    EnemyWaveDef(28f, mapOf(EnemyUnitType.BX_COMMANDO to 3)),
                ),
                objectiveConfig = mission4Config,
            ).copy(
                uniqueCommanderSpawn = UniqueUnitSpawn(
                    uniqueId = "cmd_swarmlord_v7",
                    type = EnemyUnitType.COMMANDER_TACTICAL,
                    displayName = "ST-77 'Mire'",
                    laneIndex = 2,
                    yPos = 0.88f,
                    triggerTimeSec = 26f,
                    isCommander = true,
                ),
                uniqueBossSpawn = UniqueUnitSpawn(
                    uniqueId = "boss_spider_jabiim_1",
                    type = EnemyUnitType.SPIDER_WALKER_BOSS,
                    displayName = EnemyUnitType.SPIDER_WALKER_BOSS.displayName,
                    laneIndex = 0,
                    yPos = 0.88f,
                    triggerTimeSec = 34f,
                    isBoss = true,
                ),
                modifiers = listOf(
                    MissionModifier(MissionModifierKind.STORMFRONT),
                    MissionModifier(MissionModifierKind.COMMAND_NEXUS),
                ),
            ),
        ),
        MissionDef(
            id = "m_jabiim_2",
            orderIndex = 6,
            title = "Trench Evac Convoy",
            theater = TheaterEnvironment.JABIIM_TRENCH,
            missionType = MissionType.EXTRACTION,
            prerequisiteMissionId = "m_jabiim_1",
            commanderId = "cmd_swarmlord_v7",
            recommendedLevel = 9,
            durationGoalSec = 95,
            objectiveSummary = "Clear hostiles from Lane 3 and escort the Republic evacuation convoy safely to the northern extraction zone.",
            rewardCredits = 370,
            rewardSalvage = 95,
            baseXpReward = 350,
            initialEnemies = mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.B2_SUPER to 2, EnemyUnitType.BX_COMMANDO to 2),
            waves = listOf(
                EnemyWaveDef(14f, mapOf(EnemyUnitType.B2_SUPER to 2, EnemyUnitType.DROIDEKA to 1)),
                EnemyWaveDef(26f, mapOf(EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1)),
            ),
            objectiveConfig = mission4bConfig,
            scenario = defaultScenarioFor(
                missionId = "m_jabiim_2",
                orderIndex = 6,
                recommendedLevel = 9,
                commanderId = "cmd_swarmlord_v7",
                initialEnemies = mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.B2_SUPER to 2, EnemyUnitType.BX_COMMANDO to 2),
                waves = listOf(
                    EnemyWaveDef(14f, mapOf(EnemyUnitType.B2_SUPER to 2, EnemyUnitType.DROIDEKA to 1)),
                    EnemyWaveDef(26f, mapOf(EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1)),
                ),
                objectiveConfig = mission4bConfig,
            ).copy(
                uniqueCommanderSpawn = null,
                uniqueBossSpawn = null,
                modifiers = listOf(
                    MissionModifier(MissionModifierKind.STORMFRONT),
                    MissionModifier(MissionModifierKind.CONVOY_CORRIDOR),
                ),
            ),
        ),
        MissionDef(
            id = "m_rhenvar_1",
            orderIndex = 7,
            title = "Rhen Var Citadel Assault",
            theater = TheaterEnvironment.RHEN_VAR_CITADEL,
            missionType = MissionType.ELIMINATION,
            prerequisiteMissionId = "m_jabiim_1",
            commanderId = "cmd_citadel_alpha",
            recommendedLevel = 12,
            durationGoalSec = 120,
            objectiveSummary = "Outmaneuver and eliminate Super Tactical Kalani-X while surviving the Citadel Siege Spider defense.",
            rewardCredits = 450,
            rewardSalvage = 120,
            baseXpReward = 440,
            initialEnemies = mapOf(EnemyUnitType.B2_SUPER to 4, EnemyUnitType.DROIDEKA to 3, EnemyUnitType.BX_COMMANDO to 2),
            waves = listOf(
                EnemyWaveDef(15f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1)),
                EnemyWaveDef(30f, mapOf(EnemyUnitType.DROIDEKA to 2)),
            ),
            objectiveConfig = mission5Config,
            scenario = defaultScenarioFor(
                missionId = "m_rhenvar_1",
                orderIndex = 7,
                recommendedLevel = 12,
                commanderId = "cmd_citadel_alpha",
                initialEnemies = mapOf(EnemyUnitType.B2_SUPER to 4, EnemyUnitType.DROIDEKA to 3, EnemyUnitType.BX_COMMANDO to 2),
                waves = listOf(
                    EnemyWaveDef(15f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1)),
                    EnemyWaveDef(30f, mapOf(EnemyUnitType.DROIDEKA to 2)),
                ),
                objectiveConfig = mission5Config,
            ).copy(
                uniqueCommanderSpawn = UniqueUnitSpawn(
                    uniqueId = "cmd_citadel_alpha",
                    type = EnemyUnitType.COMMANDER_TACTICAL,
                    displayName = "Super Tactical Kalani-X",
                    laneIndex = 2,
                    yPos = 0.80f,
                    triggerTimeSec = 0f,
                    isCommander = true,
                ),
                uniqueBossSpawn = UniqueUnitSpawn(
                    uniqueId = "boss_spider_rhenvar_1",
                    type = EnemyUnitType.SPIDER_WALKER_BOSS,
                    displayName = EnemyUnitType.SPIDER_WALKER_BOSS.displayName,
                    laneIndex = 3,
                    yPos = 0.88f,
                    triggerTimeSec = 32f,
                    isBoss = true,
                ),
                modifiers = listOf(
                    MissionModifier(MissionModifierKind.FORTIFIED_SHIELDS),
                    MissionModifier(MissionModifierKind.COMMAND_NEXUS),
                ),
            ),
        ),
    )

    fun missionById(id: String): MissionDef =
        missions.firstOrNull { it.id == id } ?: missions.first()

    fun commanderById(id: String): EnemyCommanderDef =
        commanders.firstOrNull { it.id == id } ?: commanders.first()
}
