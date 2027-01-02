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
import com.example.domain.DeploymentConfig
import com.example.domain.EnemyUnitType
import com.example.domain.ProgressionRules
import com.example.domain.UnitCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * End-to-end gameplay integration tests covering the critical five-lane deployment bug fix,
 * 4+1 roster enforcement, retreat/redeployment, timed transfers, tactical orders, ultimates,
 * strategic commands, mission resolution, and XP/reward calculation.
 */
class GameplayIntegrationTest {

    private fun buildSpec(templateId: String, slotIndex: Int, level: Int = 10): DeployedSquadSpec {
        val tpl = UnitCatalog.templateById(templateId)
        val weapon = UnitCatalog.equipmentById(tpl.defaultWeaponId)
        val armor = UnitCatalog.equipmentById(tpl.defaultArmorId)
        val chip = UnitCatalog.equipmentById(tpl.defaultChipId)
        val passive = tpl.passiveOptions.first()
        val stats = ProgressionRules.computeStatBreakdown(
            template = tpl,
            level = level,
            trained = AttributeBlock(3, 3, 4, 3),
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
    fun selectingReadySquadAndTappingEveryOneOfFiveLanesDeploysReliably() {
        val mission = CampaignCatalog.missions.first()
        val squads = listOf(
            buildSpec("infantry_alpha", 0),
            buildSpec("arc_fordo", 1),
            buildSpec("commando_delta", 2),
            buildSpec("heavy_z6", 3),
            buildSpec("leader_jedi_kenobi", 4),
        )
        val engine = CombatEngine(mission, squads, orbitalWingRank = 1, intelBonusAccuracy = 0.08f, random = Random(101))
        val ids = squads.map { it.unitId }

        for (lane in 0 until LANE_COUNT) {
            engine.setDeploymentResourceForTest(100f)
            val squadId = ids[lane]
            engine.selectSquad(squadId)
            val deployed = engine.onLaneTapped(lane)
            assertTrue("Expected tap on lane $lane to deploy $squadId", deployed)

            val snap = engine.buildSnapshot()
            val hud = snap.squadHudStates.first { it.unitId == squadId }
            assertEquals(SquadDeployStatus.DEPLOYED, hud.deployStatus)
            assertEquals(lane, hud.assignedLane)
            assertTrue("Lane $lane republicUnitCount must update immediately on deploy", snap.lanes[lane].republicUnitCount > 0)
            assertTrue("Lane $lane republicStrength must be > 0 immediately on deploy", snap.lanes[lane].republicStrength > 0f)

            // Duplicate deployment attempt into same or another lane must be rejected cleanly
            assertFalse(engine.deploySquadToLane(squadId, (lane + 1) % LANE_COUNT))
        }

        val finalSnap = engine.buildSnapshot()
        assertEquals(DeploymentConfig.MAX_DEPLOYED_SQUADS, finalSnap.activeSquadSlotCount)
        assertEquals(DeploymentConfig.MAX_DEPLOYED_LEADERS, finalSnap.activeLeaderSlotCount)
        assertEquals(5, finalSnap.squadHudStates.count { it.deployStatus == SquadDeployStatus.DEPLOYED })
    }

    @Test
    fun retreatRecallAndRedeployCycleWorksCleanly() {
        val mission = CampaignCatalog.missions.first()
        val squads = listOf(
            buildSpec("infantry_alpha", 0),
            buildSpec("leader_clone_rex", 4),
        )
        val engine = CombatEngine(mission, squads, orbitalWingRank = 1, intelBonusAccuracy = 0f, random = Random(7))
        engine.setDeploymentResourceForTest(100f)
        assertTrue(engine.deploySquadToLane("unit_infantry_alpha", 1))
        assertTrue(engine.recallSquad("unit_infantry_alpha"))

        var snap = engine.buildSnapshot()
        val retreatingHud = snap.squadHudStates.first { it.unitId == "unit_infantry_alpha" }
        assertEquals(SquadDeployStatus.COOLDOWN, retreatingHud.deployStatus)
        assertTrue("Healthy retreat cooldown should be short (<= 5s)", retreatingHud.redeployCooldownSec <= 5.0f)
        assertEquals(0, snap.lanes[1].republicUnitCount)

        // Advance time until cooldown finishes and redeploy into a different lane (L4)
        for (i in 0 until 130) {
            snap = engine.step(0.05f)
        }
        val readyHud = snap.squadHudStates.first { it.unitId == "unit_infantry_alpha" }
        assertEquals(SquadDeployStatus.READY, readyHud.deployStatus)
        engine.setDeploymentResourceForTest(100f)
        assertTrue(engine.deploySquadToLane("unit_infantry_alpha", 4))
        assertEquals(4, engine.buildSnapshot().squadHudStates.first { it.unitId == "unit_infantry_alpha" }.assignedLane)
    }

    @Test
    fun tacticalOrdersUltimatesAndFullMissionLoopProduceRewardsAndXp() {
        val mission = CampaignCatalog.missions.first()
        val squads = listOf(
            buildSpec("infantry_alpha", 0),
            buildSpec("arc_fordo", 1),
            buildSpec("arf_recon", 2),
            buildSpec("shock_coruscant", 3),
            buildSpec("leader_jedi_kenobi", 4),
        )
        val engine = CombatEngine(mission, squads, orbitalWingRank = 2, intelBonusAccuracy = 0.1f, random = Random(19))
        engine.setDeploymentResourceForTest(100f)
        engine.setCommandReserveForTest(100f)

        assertTrue(engine.deploySquadToLane("unit_infantry_alpha", 0))
        assertTrue(engine.deploySquadToLane("unit_leader_jedi_kenobi", 2))
        engine.spawnEnemyForTest(EnemyUnitType.B2_SUPER, laneIndex = 2, yPos = 0.45f)

        // Tactical orders produce real state changes
        engine.selectSquad("unit_infantry_alpha")
        engine.issueOrder(TacticalOrder.HOLD)
        assertEquals(TacticalOrder.HOLD, engine.buildSnapshot().squadHudStates.first { it.unitId == "unit_infantry_alpha" }.currentOrder)
        engine.issueOrder(TacticalOrder.FLANK)
        assertEquals(SquadDeployStatus.TRANSFERRING, engine.buildSnapshot().squadHudStates.first { it.unitId == "unit_infantry_alpha" }.deployStatus)

        engine.selectSquad("unit_leader_jedi_kenobi")
        engine.issueOrder(TacticalOrder.FOCUS)
        assertNotNull("FOCUS should lock a priority target", engine.buildSnapshot().focusedTargetId)

        // Ultimate ability blocked below 100%, succeeds at 100%
        assertFalse(engine.triggerSquadUltimate("unit_leader_jedi_kenobi"))
        engine.setUltimateChargeForTest("unit_leader_jedi_kenobi", 100f)
        assertTrue(engine.triggerSquadUltimate("unit_leader_jedi_kenobi"))
        assertEquals(0f, engine.buildSnapshot().squadHudStates.first { it.unitId == "unit_leader_jedi_kenobi" }.ultimateCharge, 0.01f)

        // Strategic command consumes Command Reserve
        val beforeReserve = engine.buildSnapshot().commandReserve
        assertTrue(engine.triggerStrategicCommand(StrategicCommand.GUNSHIP_STRIKE, 2))
        assertTrue(engine.buildSnapshot().commandReserve < beforeReserve)

        // Complete mission objective and verify rewards + hybrid XP breakdown
        engine.buildSnapshot().structures.filter { !it.isFriendly }.forEach {
            engine.destroyStructureForTest(it.id)
        }
        val finalSnap = engine.step(0.05f)
        assertEquals(CombatPhase.VICTORY, finalSnap.phase)
        val outcome = finalSnap.outcome
        assertNotNull(outcome)
        assertTrue(outcome!!.victory)
        assertTrue(outcome.creditsEarned > 0)
        assertTrue(outcome.salvageEarned > 0)
        assertEquals(5, outcome.unitContributions.size)
        assertTrue(outcome.unitContributions.all { it.totalXp > 0 })
    }
}
