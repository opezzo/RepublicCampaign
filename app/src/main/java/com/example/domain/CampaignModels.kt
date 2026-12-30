package com.example.domain

enum class MissionType(val label: String) {
    ASSAULT("Assault Operation"),
    DEFENSE("Defensive Holdout"),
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
)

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
            objectiveSummary = "Break the outer droid picket and defeat Tactical Officer TX-44's vanguard.",
            rewardCredits = 160,
            rewardSalvage = 35,
            baseXpReward = 140,
            initialEnemies = mapOf(EnemyUnitType.B1_DROID to 6, EnemyUnitType.B2_SUPER to 2),
            waves = listOf(
                EnemyWaveDef(14f, mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.BX_COMMANDO to 2)),
                EnemyWaveDef(28f, mapOf(EnemyUnitType.B2_SUPER to 2, EnemyUnitType.COMMANDER_TACTICAL to 1)),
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
            objectiveSummary = "Hold the Republic forward line against flanking BX Commandos and AAT armor.",
            rewardCredits = 210,
            rewardSalvage = 45,
            baseXpReward = 190,
            initialEnemies = mapOf(EnemyUnitType.B1_DROID to 5, EnemyUnitType.BX_COMMANDO to 3),
            waves = listOf(
                EnemyWaveDef(12f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.DROIDEKA to 1)),
                EnemyWaveDef(26f, mapOf(EnemyUnitType.BX_COMMANDO to 2, EnemyUnitType.AAT_TANK to 1, EnemyUnitType.COMMANDER_TACTICAL to 1)),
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
            objectiveSummary = "Shatter shielded Droideka emplacements and AAT armor guarding the Hypori foundry.",
            rewardCredits = 270,
            rewardSalvage = 65,
            baseXpReward = 250,
            initialEnemies = mapOf(EnemyUnitType.B2_SUPER to 4, EnemyUnitType.DROIDEKA to 2),
            waves = listOf(
                EnemyWaveDef(15f, mapOf(EnemyUnitType.B1_DROID to 4, EnemyUnitType.DROIDEKA to 2, EnemyUnitType.AAT_TANK to 1)),
                EnemyWaveDef(30f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.COMMANDER_TACTICAL to 1)),
            ),
        ),
        MissionDef(
            id = "m_jabiim_1",
            orderIndex = 4,
            title = "Cobalt Trench Relief",
            theater = TheaterEnvironment.JABIIM_TRENCH,
            missionType = MissionType.EXTRACTION,
            prerequisiteMissionId = "m_hypori_1",
            commanderId = "cmd_swarmlord_v7",
            recommendedLevel = 8,
            durationGoalSec = 105,
            objectiveSummary = "Break ST-77's armored stormfront columns and destroy the Siege Spider vanguard.",
            rewardCredits = 340,
            rewardSalvage = 85,
            baseXpReward = 320,
            initialEnemies = mapOf(EnemyUnitType.B1_DROID to 6, EnemyUnitType.B2_SUPER to 3, EnemyUnitType.BX_COMMANDO to 2),
            waves = listOf(
                EnemyWaveDef(14f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.DROIDEKA to 2, EnemyUnitType.AAT_TANK to 1)),
                EnemyWaveDef(28f, mapOf(EnemyUnitType.BX_COMMANDO to 3, EnemyUnitType.SPIDER_WALKER_BOSS to 1, EnemyUnitType.COMMANDER_TACTICAL to 1)),
            ),
        ),
        MissionDef(
            id = "m_rhenvar_1",
            orderIndex = 5,
            title = "Rhen Var Citadel Assault",
            theater = TheaterEnvironment.RHEN_VAR_CITADEL,
            missionType = MissionType.ELIMINATION,
            prerequisiteMissionId = "m_jabiim_1",
            commanderId = "cmd_citadel_alpha",
            recommendedLevel = 12,
            durationGoalSec = 120,
            objectiveSummary = "Outmaneuver Super Tactical Kalani-X and topple the Citadel Siege Spider.",
            rewardCredits = 450,
            rewardSalvage = 120,
            baseXpReward = 440,
            initialEnemies = mapOf(EnemyUnitType.B2_SUPER to 4, EnemyUnitType.DROIDEKA to 3, EnemyUnitType.BX_COMMANDO to 3),
            waves = listOf(
                EnemyWaveDef(15f, mapOf(EnemyUnitType.B2_SUPER to 3, EnemyUnitType.BX_COMMANDO to 3, EnemyUnitType.AAT_TANK to 1)),
                EnemyWaveDef(30f, mapOf(EnemyUnitType.DROIDEKA to 2, EnemyUnitType.SPIDER_WALKER_BOSS to 1, EnemyUnitType.COMMANDER_TACTICAL to 1)),
            ),
        ),
    )

    fun missionById(id: String): MissionDef =
        missions.firstOrNull { it.id == id } ?: missions.first()

    fun commanderById(id: String): EnemyCommanderDef =
        commanders.firstOrNull { it.id == id } ?: commanders.first()
}
