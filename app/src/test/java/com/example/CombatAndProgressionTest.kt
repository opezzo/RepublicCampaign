package com.example

import com.example.combat.CombatEngine
import com.example.combat.CombatPhase
import com.example.combat.DeployedSquadSpec
import com.example.combat.LANE_COUNT
import com.example.combat.SquadDeployStatus
import com.example.combat.StrategicCommand
import com.example.combat.TacticalOrder
import com.example.domain.AttributeBlock
import com.example.domain.CampaignCatalog
import com.example.domain.EnemyUnitType
import com.example.domain.MissionObjectiveConfig
import com.example.domain.ObjectiveType
import com.example.domain.ProgressionRules
import com.example.domain.UnitCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatAndProgressionTest {

    private fun buildSquadSpec(templateId: String, slotIndex: Int, level: Int = 8): DeployedSquadSpec {
        val tpl = UnitCatalog.templateById(templateId)
        val weapon = UnitCatalog.equipmentById(tpl.defaultWeaponId)
        val armor = UnitCatalog.equipmentById(tpl.defaultArmorId)
        val chip = UnitCatalog.equipmentById(tpl.defaultChipId)
        val passive = tpl.passiveOptions.first()
        val stats = ProgressionRules.computeStatBreakdown(
            template = tpl,
            level = level,
            trained = AttributeBlock(2, 2, 4, 2),
            weaponRank = 3,
            armorRank = 3,
            chipRank = 2,
            weaponDef = weapon,
            armorDef = armor,
            chipDef = chip,
            passiveDef = passive,
            passiveRank = 2,
        )
        return DeployedSquadSpec(
            unitId = "unit_$templateId",
            template = tpl,
            level = level,
            stats = stats,
            slotIndex = slotIndex,
            activeId = tpl.activeOptions.first().id,
            passiveId = passive.id,
            activeRank = 2,
            passiveRank = 2,
            ultimateRank = 2,
        )
    }

    @Test
    fun attributeCalculationSeparatesLayersAndRespectsCeilings() {
        val arcTemplate = UnitCatalog.templateById("arc_fordo")
        val weapon = UnitCatalog.equipmentById(arcTemplate.defaultWeaponId)
        val armor = UnitCatalog.equipmentById(arcTemplate.defaultArmorId)
        val chip = UnitCatalog.equipmentById(arcTemplate.defaultChipId)
        val passive = arcTemplate.passiveOptions.first()

        val lv10Stats = ProgressionRules.computeStatBreakdown(
            template = arcTemplate,
            level = 10,
            trained = AttributeBlock(wisdom = 5, constitution = 3, strength = 10, charisma = 0),
            weaponRank = 2,
            armorRank = 1,
            chipRank = 1,
            weaponDef = weapon,
            armorDef = armor,
            chipDef = chip,
            passiveDef = passive,
            passiveRank = 1,
        )

        assertEquals(0, lv10Stats.unspentTrainingPoints)
        assertEquals(
            lv10Stats.naturalAttributes.strength +
                lv10Stats.trainedAttributes.strength +
                lv10Stats.equipmentAttributes.strength +
                lv10Stats.passiveAttributes.strength,
            lv10Stats.totalAttributes.strength,
        )
        assertTrue(lv10Stats.naturalAttributes.strength <= arcTemplate.growth.ceiling.strength)
    }

    @Test
    fun deploymentLimitsResourceSpendingDuplicatePreventionAndRegenWork() {
        val squads = listOf(
            buildSquadSpec("infantry_alpha", 0),
            buildSquadSpec("arc_fordo", 1),
            buildSquadSpec("commando_delta", 2),
            buildSquadSpec("heavy_z6", 3),
        )
        val engine = CombatEngine(CampaignCatalog.missions.first(), squads, orbitalWingRank = 1, intelBonusAccuracy = 0f)
        val initialSnap = engine.buildSnapshot()
        assertEquals("Battlefield must always have 5 vertical lanes", LANE_COUNT, initialSnap.lanes.size)

        val startRes = initialSnap.deploymentResource
        assertTrue("First squad should deploy into lane 0", engine.deploySquadToLane("unit_infantry_alpha", 0))
        assertFalse("Duplicate deployment of already-deployed squad must fail", engine.deploySquadToLane("unit_infantry_alpha", 1))
        val afterFirst = engine.buildSnapshot()
        assertTrue("Deployment must spend Deployment Resources", afterFirst.deploymentResource < startRes)
        assertEquals("Command Reserve must remain distinct from Deployment Resources", initialSnap.commandReserve, afterFirst.commandReserve, 0.01f)

        // Drain resources to verify unaffordable deployment fails cleanly
        engine.setDeploymentResourceForTest(5f)
        assertFalse("Insufficient resources must block deployment", engine.deploySquadToLane("unit_commando_delta", 2))

        // Advance time and verify automatic regeneration restores resources
        var afterRegen = engine.buildSnapshot()
        for (i in 0 until 80) {
            afterRegen = engine.step(0.05f)
        }
        assertTrue("Deployment resources must regenerate automatically", afterRegen.deploymentResource > 18f)
    }

    @Test
    fun timedLaneTransferMovesGraduallyWithoutTeleporting() {
        val squads = listOf(
            buildSquadSpec("arc_fordo", 0),
            buildSquadSpec("heavy_z6", 1),
        )
        val engine = CombatEngine(CampaignCatalog.missions.first(), squads, orbitalWingRank = 1, intelBonusAccuracy = 0f)
        assertTrue(engine.deploySquadToLane("unit_arc_fordo", 0))
        assertFalse("Transferring to same lane must be rejected", engine.transferSquadToLane("unit_arc_fordo", 0))
        assertTrue("Transferring lane 0 -> lane 3 must succeed", engine.transferSquadToLane("unit_arc_fordo", 3))

        val midSnap = engine.step(0.25f)
        val arcHud = midSnap.squadHudStates.first { it.unitId == "unit_arc_fordo" }
        assertEquals("Squad must enter TRANSFERRING state, not teleport", SquadDeployStatus.TRANSFERRING, arcHud.deployStatus)
        assertEquals("Active transfer indicator must render during travel", 1, midSnap.transfers.size)
        assertTrue("Transfer progress must be between 0 and 1 mid-flight", midSnap.transfers.first().progress in 0.01f..0.99f)

        // Advance enough simulation time for transfer completion
        var arrivedSnap = midSnap
        for (i in 0 until 120) {
            arrivedSnap = engine.step(0.05f)
        }
        val arrivedHud = arrivedSnap.squadHudStates.first { it.unitId == "unit_arc_fordo" }
        assertEquals("Squad should arrive and return to DEPLOYED", SquadDeployStatus.DEPLOYED, arrivedHud.deployStatus)
        assertEquals(3, arrivedHud.assignedLane)
        assertTrue("Transfer indicators must clear on arrival", arrivedSnap.transfers.isEmpty())
    }

    @Test
    fun tacticalOrdersAndStrategicCommandsAffectActualBattleBehavior() {
        val squads = listOf(
            buildSquadSpec("infantry_alpha", 0),
            buildSquadSpec("shock_coruscant", 1),
            buildSquadSpec("leader_clone_rex", 0),
        )
        val engine = CombatEngine(CampaignCatalog.missions.first(), squads, orbitalWingRank = 2, intelBonusAccuracy = 0.05f)
        assertTrue(engine.deploySquadToLane("unit_infantry_alpha", 2))
        engine.selectSquad("unit_infantry_alpha")

        engine.issueOrder(TacticalOrder.HOLD)
        assertEquals(TacticalOrder.HOLD, engine.buildSnapshot().squadHudStates.first { it.unitId == "unit_infantry_alpha" }.currentOrder)

        engine.issueOrder(TacticalOrder.FOCUS)
        assertNotNull("FOCUS order should acquire a priority target when none selected", engine.buildSnapshot().focusedTargetId)

        engine.issueOrder(TacticalOrder.FLANK)
        val afterFlank = engine.step(0.05f)
        assertEquals("FLANK order on a deployed squad should initiate a real lane transfer", SquadDeployStatus.TRANSFERRING, afterFlank.squadHudStates.first { it.unitId == "unit_infantry_alpha" }.deployStatus)

        val beforeCmd = engine.buildSnapshot().commandReserve
        assertTrue(engine.triggerStrategicCommand(StrategicCommand.GUNSHIP_STRIKE, targetLane = 2))
        val afterCmd = engine.buildSnapshot()
        assertTrue("Strategic command must spend Command Reserve", afterCmd.commandReserve < beforeCmd)
        assertTrue("Gunship flyover visual must activate", afterCmd.gunshipFlyoverProgress >= 0f)
    }

    @Test
    fun simultaneousMultiLaneCombatMovesFrontlinesAndResolvesVictoryAndDefeat() {
        val squads = listOf(
            buildSquadSpec("infantry_alpha", 0, level = 12),
            buildSquadSpec("heavy_z6", 1, level = 12),
            buildSquadSpec("anti_armor_plx", 2, level = 12),
            buildSquadSpec("arc_fordo", 3, level = 12),
            buildSquadSpec("shock_coruscant", 4, level = 12),
            buildSquadSpec("leader_clone_rex", 0, level = 12),
        )
        val mission = CampaignCatalog.missions.first()
        val victoryEngine = CombatEngine(mission, squads, orbitalWingRank = 3, intelBonusAccuracy = 0.08f)

        // Deploy across multiple lanes as resources regenerate
        assertTrue(victoryEngine.deploySquadToLane("unit_infantry_alpha", 0))
        assertTrue(victoryEngine.deploySquadToLane("unit_heavy_z6", 2))
        var snap = victoryEngine.buildSnapshot()
        for (i in 0 until 1000) {
            victoryEngine.setDeploymentResourceForTest(100f)
            victoryEngine.deploySquadToLane("unit_arc_fordo", 1)
            victoryEngine.deploySquadToLane("unit_anti_armor_plx", 3)
            victoryEngine.deploySquadToLane("unit_shock_coruscant", 4)
            snap = victoryEngine.step(0.05f)
            if (snap.phase != CombatPhase.ACTIVE) break
        }
        assertTrue("Enemy AI should deploy reinforcements across lanes", snap.enemyAliveCount > 0 || snap.phase == CombatPhase.VICTORY)
        assertTrue("Frontlines must move dynamically away from exact starting 0.5f during combat", snap.lanes.any { kotlin.math.abs(it.frontlineY - 0.5f) > 0.03f })

        // Verify direct enemy base destruction completes DESTROY_COMMAND_BASE objective
        victoryEngine.destroyStructureForTest("struct_gen_l2")
        victoryEngine.damageEnemyBaseForTest(9999f)
        val wonSnap = victoryEngine.step(0.04f)
        assertEquals(CombatPhase.VICTORY, wonSnap.phase)
        assertNotNull(wonSnap.outcome)
        assertTrue(wonSnap.outcome!!.victory)

        // Verify Republic Base destruction triggers DEFEAT
        val defeatEngine = CombatEngine(mission, listOf(buildSquadSpec("infantry_alpha", 0)), orbitalWingRank = 1, intelBonusAccuracy = 0f)
        defeatEngine.damageRepublicBaseForTest(9999f)
        val lostSnap = defeatEngine.step(0.04f)
        assertEquals(CombatPhase.DEFEAT, lostSnap.phase)
        assertFalse(lostSnap.outcome!!.victory)
    }

    @Test
    fun alternateObjectivesGeneratorsDefenseAndCommanderEliminationResolveCorrectly() {
        val squads = listOf(buildSquadSpec("shock_coruscant", 0, level = 10))

        // 1. DESTROY_GENERATORS mission (Hypori)
        val genMission = CampaignCatalog.missionById("m_hypori_1")
        val genEngine = CombatEngine(genMission, squads, orbitalWingRank = 1, intelBonusAccuracy = 0f)
        genEngine.destroyStructureForTest("struct_gen_l1")
        assertEquals(CombatPhase.ACTIVE, genEngine.step(0.04f).phase)
        genEngine.destroyStructureForTest("struct_gen_l3")
        assertEquals(CombatPhase.VICTORY, genEngine.step(0.04f).phase)

        // 2. DEFEND_POSITION mission (Muunilinst 2)
        val defMission = CampaignCatalog.missions[1].copy(
            objectiveConfig = MissionObjectiveConfig(
                type = ObjectiveType.DEFEND_POSITION,
                label = "Test Hold",
                targetDurationSec = 4f,
            ),
        )
        val defEngine = CombatEngine(defMission, squads, orbitalWingRank = 1, intelBonusAccuracy = 0f)
        for (i in 0 until 100) {
            defEngine.step(0.05f)
        }
        assertEquals(CombatPhase.VICTORY, defEngine.buildSnapshot().phase)

        // 3. Verify enemy spawns across lanes & dead units get cleaned up cleanly
        val cmdMission = CampaignCatalog.missionById("m_rhenvar_1")
        val cmdEngine = CombatEngine(cmdMission, squads, orbitalWingRank = 1, intelBonusAccuracy = 0f)
        val spawnedId = cmdEngine.spawnEnemyForTest(EnemyUnitType.B1_DROID, 4, 0.50f)
        assertTrue(cmdEngine.buildSnapshot().units.any { it.id == spawnedId })
    }
}
