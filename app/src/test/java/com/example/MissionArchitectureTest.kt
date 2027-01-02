package com.example

import com.example.combat.CombatEngine
import com.example.combat.CombatPhase
import com.example.combat.DeployedSquadSpec
import com.example.combat.LANE_COUNT
import com.example.combat.SquadDeployStatus
import com.example.domain.AttributeBlock
import com.example.domain.CampaignCatalog
import com.example.domain.DeploymentConfig
import com.example.domain.EnemyUnitType
import com.example.domain.MissionObjectiveConfig
import com.example.domain.MissionResolver
import com.example.domain.MissionType
import com.example.domain.ObjectiveCheckResult
import com.example.domain.ObjectiveType
import com.example.domain.ProgressionRules
import com.example.domain.UnitCatalog
import com.example.domain.UnitCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionArchitectureTest {

    private fun buildSpec(templateId: String, slotIndex: Int, level: Int = 10): DeployedSquadSpec {
        val tpl = UnitCatalog.templateById(templateId)
        val stats = ProgressionRules.computeStatBreakdown(
            template = tpl,
            level = level,
            trained = AttributeBlock(2, 2, 3, 2),
            weaponRank = 3,
            armorRank = 3,
            chipRank = 2,
            weaponDef = UnitCatalog.equipmentById(tpl.defaultWeaponId),
            armorDef = UnitCatalog.equipmentById(tpl.defaultArmorId),
            chipDef = UnitCatalog.equipmentById(tpl.defaultChipId),
            passiveDef = tpl.passiveOptions.first(),
            passiveRank = 2,
        )
        return DeployedSquadSpec(
            unitId = "unit_$templateId",
            template = tpl,
            level = level,
            stats = stats,
            slotIndex = slotIndex,
            activeId = tpl.activeOptions.first().id,
            passiveId = tpl.passiveOptions.first().id,
            activeRank = 2,
            passiveRank = 2,
            ultimateRank = 2,
        )
    }

    // ──────────────────────── DEPLOYMENT LIMITS & MIGRATION ────────────────────────

    @Test
    fun combatEngineEnforcesFourSquadsAndOneLeaderHardCap() {
        val oversizedRoster = listOf(
            buildSpec("infantry_alpha", 0),
            buildSpec("arc_fordo", 1),
            buildSpec("commando_delta", 2),
            buildSpec("heavy_z6", 3),
            buildSpec("anti_armor_plx", 4),
            buildSpec("shock_coruscant", 5),
            buildSpec("leader_clone_rex", 6),
            buildSpec("leader_jedi_kenobi", 7),
        )
        val engine = CombatEngine(CampaignCatalog.missions.first(), oversizedRoster, 1, 0f)
        val snap = engine.buildSnapshot()

        assertEquals(DeploymentConfig.MAX_DEPLOYED_SQUADS, snap.activeSquadSlotCount)
        assertEquals(DeploymentConfig.MAX_DEPLOYED_LEADERS, snap.activeLeaderSlotCount)
        assertEquals(DeploymentConfig.TOTAL_ACTIVE_SLOTS, snap.squadHudStates.size)

        // All 4 allowed squads can deploy when resources permit
        engine.setDeploymentResourceForTest(100f)
        assertTrue(engine.deploySquadToLane("unit_infantry_alpha", 0))
        engine.setDeploymentResourceForTest(100f)
        assertTrue(engine.deploySquadToLane("unit_arc_fordo", 1))
        engine.setDeploymentResourceForTest(100f)
        assertTrue(engine.deploySquadToLane("unit_commando_delta", 2))
        engine.setDeploymentResourceForTest(100f)
        assertTrue(engine.deploySquadToLane("unit_heavy_z6", 3))

        // 5th squad must be rejected by the engine
        engine.setDeploymentResourceForTest(100f)
        assertFalse(engine.deploySquadToLane("unit_anti_armor_plx", 4))

        // Single allowed leader deploys; second leader is rejected by the engine
        engine.setDeploymentResourceForTest(100f)
        assertTrue(engine.deploySquadToLane("unit_leader_clone_rex", 4))
        engine.setDeploymentResourceForTest(100f)
        assertFalse(engine.deploySquadToLane("unit_leader_jedi_kenobi", 2))
    }

    @Test
    fun legacySixTwoSaveMigratesSafelyWithoutDeletingAnyUnit() {
        val legacyRecords = listOf(
            DeploymentConfig.UnitSlotRecord("u_s0", UnitCategory.SQUAD, 0),
            DeploymentConfig.UnitSlotRecord("u_s1", UnitCategory.SQUAD, 1),
            DeploymentConfig.UnitSlotRecord("u_s2", UnitCategory.SQUAD, 2),
            DeploymentConfig.UnitSlotRecord("u_s3", UnitCategory.SQUAD, 3),
            DeploymentConfig.UnitSlotRecord("u_s4", UnitCategory.SQUAD, 4),
            DeploymentConfig.UnitSlotRecord("u_s5", UnitCategory.SQUAD, 5),
            DeploymentConfig.UnitSlotRecord("u_l0", UnitCategory.LEADER, 6),
            DeploymentConfig.UnitSlotRecord("u_l1", UnitCategory.LEADER, 7),
            DeploymentConfig.UnitSlotRecord("u_ship", UnitCategory.SHIP, 0),
        )

        val updates = DeploymentConfig.computeSlotMigration(legacyRecords)
        val finalSlots = legacyRecords.associate { it.id to (updates[it.id] ?: it.currentSlot) }

        // All 9 owned records remain present
        assertEquals(legacyRecords.size, finalSlots.size)
        // First 4 squads stay active in slots 0..3; extra 2 move to reserve (-1)
        assertEquals(0, finalSlots["u_s0"])
        assertEquals(3, finalSlots["u_s3"])
        assertEquals(DeploymentConfig.UNASSIGNED_SLOT, finalSlots["u_s4"])
        assertEquals(DeploymentConfig.UNASSIGNED_SLOT, finalSlots["u_s5"])
        // First leader moves cleanly to canonical slot 4; extra leader moves to reserve (-1)
        assertEquals(DeploymentConfig.LEADER_SLOT, finalSlots["u_l0"])
        assertEquals(DeploymentConfig.UNASSIGNED_SLOT, finalSlots["u_l1"])
        // Ship kept unassigned
        assertEquals(DeploymentConfig.UNASSIGNED_SLOT, finalSlots["u_ship"])
    }

    // ──────────────────────── ALL SEVEN OBJECTIVES & STRUCTURES ────────────────────────

    @Test
    fun catalogCoversAllSevenObjectivesAndCobaltTrenchMatchesClassification() {
        val presentTypes = CampaignCatalog.missions.map { it.objective.type }.toSet()
        assertEquals(ObjectiveType.entries.toSet(), presentTypes)

        val cobalt = CampaignCatalog.missionById("m_jabiim_1")
        assertEquals(MissionType.CONTROL, cobalt.missionType)
        assertEquals(ObjectiveType.CAPTURE_MULTIPLE_POSITIONS, cobalt.objective.type)
    }

    @Test
    fun objective1DestroyCommandBaseResolvesAndHasBothBases() {
        val mission = CampaignCatalog.missionById("m_muunilinst_1")
        val engine = CombatEngine(mission, listOf(buildSpec("infantry_alpha", 0)), 1, 0f)
        val snap = engine.buildSnapshot()
        assertTrue(snap.hasEnemyBase)
        assertTrue(snap.hasRepublicBase)

        engine.destroyStructureForTest("struct_gen_l2")
        engine.damageEnemyBaseForTest(9999f)
        assertEquals(CombatPhase.VICTORY, engine.step(0.05f).phase)
    }

    @Test
    fun objective2CaptureAndHoldRequiresSustainedControlAndHasNoIrrelevantBases() {
        val mission = CampaignCatalog.missionById("m_hypori_2")
        val engine = CombatEngine(mission, listOf(buildSpec("arc_fordo", 0)), 1, 0f)
        val initSnap = engine.buildSnapshot()
        assertFalse("CAPTURE_AND_HOLD must not force an irrelevant enemy base", initSnap.hasEnemyBase)
        assertFalse("CAPTURE_AND_HOLD must not force an irrelevant Republic base", initSnap.hasRepublicBase)
        assertNull(initSnap.objective.enemyBaseHpFraction)
        assertNull(initSnap.objective.republicBaseHpFraction)

        // Capturing briefly must NOT instantly win
        engine.setRelayCaptureForTest("struct_relay_l2", 1.0f)
        val brief = engine.step(1.0f)
        assertEquals(CombatPhase.ACTIVE, brief.phase)

        // Holding continuously for target duration wins
        for (i in 0 until 320) {
            engine.setRelayCaptureForTest("struct_relay_l2", 1.0f)
            if (engine.step(0.05f).phase != CombatPhase.ACTIVE) break
        }
        assertEquals(CombatPhase.VICTORY, engine.buildSnapshot().phase)
    }

    @Test
    fun objective3DefendPositionHasNoEnemyBaseAndRespectsBreachDefeat() {
        val mission = CampaignCatalog.missionById("m_muunilinst_2")
        val engine = CombatEngine(mission, listOf(buildSpec("shock_coruscant", 0)), 1, 0f)
        assertFalse(engine.buildSnapshot().hasEnemyBase)
        assertTrue(engine.buildSnapshot().hasRepublicBase)

        // Destroying Republic line defeats even if timer nearly complete
        engine.advanceElapsedForTest(59.98f)
        engine.damageRepublicBaseForTest(9999f)
        val lost = engine.step(0.05f)
        assertEquals(CombatPhase.DEFEAT, lost.phase)

        // Surviving the full duration wins
        val holdEngine = CombatEngine(mission, listOf(buildSpec("shock_coruscant", 0)), 1, 0f)
        holdEngine.advanceElapsedForTest(60.1f)
        assertEquals(CombatPhase.VICTORY, holdEngine.step(0.05f).phase)
    }

    @Test
    fun objective4DestroyGeneratorsOnlyTargetsDesignatedGenerators() {
        val mission = CampaignCatalog.missionById("m_hypori_1")
        val engine = CombatEngine(mission, listOf(buildSpec("anti_armor_plx", 0)), 1, 0f)
        val ids = engine.structureIdsForTest()
        assertTrue("struct_gen_l1" in ids)
        assertTrue("struct_gen_l3" in ids)
        assertFalse("struct_enemy_base" in ids)
        assertFalse("struct_republic_base" in ids)

        engine.destroyStructureForTest("struct_gen_l1")
        assertEquals(CombatPhase.ACTIVE, engine.step(0.05f).phase)
        engine.destroyStructureForTest("struct_gen_l3")
        assertEquals(CombatPhase.VICTORY, engine.step(0.05f).phase)
    }

    @Test
    fun objective5EliminateCommanderTargetsDesignatedCommanderOnly() {
        val mission = CampaignCatalog.missionById("m_rhenvar_1")
        val engine = CombatEngine(mission, listOf(buildSpec("commando_delta", 0)), 1, 0f)
        assertFalse(engine.buildSnapshot().hasEnemyBase)
        assertFalse(engine.buildSnapshot().hasRepublicBase)
        assertEquals(1, engine.activeCommanderCountForTest())

        // Eliminating an unrelated enemy must not win
        val dummyId = engine.spawnEnemyForTest(EnemyUnitType.B1_DROID, 1, 0.5f)
        engine.setFocusTarget(dummyId)
        assertEquals(CombatPhase.ACTIVE, engine.step(0.05f).phase)

        assertTrue(engine.eliminateCommanderForTest())
        assertEquals(CombatPhase.VICTORY, engine.step(0.05f).phase)
        assertTrue(engine.buildSnapshot().outcome!!.commanderDefeated)
    }

    @Test
    fun objective6EscortConvoySupportsGoalVictoryAndDestructionDefeat() {
        val mission = CampaignCatalog.missionById("m_jabiim_2")
        val winEngine = CombatEngine(mission, listOf(buildSpec("infantry_alpha", 0)), 1, 0f)
        assertFalse(winEngine.buildSnapshot().hasEnemyBase)
        assertFalse(winEngine.buildSnapshot().hasRepublicBase)

        winEngine.moveConvoyForTest(0.87f)
        assertEquals(CombatPhase.VICTORY, winEngine.step(0.05f).phase)

        val loseEngine = CombatEngine(mission, listOf(buildSpec("infantry_alpha", 0)), 1, 0f)
        loseEngine.damageConvoyForTest(9999f)
        assertEquals(CombatPhase.DEFEAT, loseEngine.step(0.05f).phase)
    }

    @Test
    fun objective7CaptureMultiplePositionsRequiresAllThreeRelaysHeld() {
        val mission = CampaignCatalog.missionById("m_jabiim_1")
        val engine = CombatEngine(mission, listOf(buildSpec("arc_fordo", 0)), 1, 0f)
        assertFalse(engine.buildSnapshot().hasEnemyBase)
        assertFalse(engine.buildSnapshot().hasRepublicBase)

        // Holding only 2 of 3 relays must NOT progress victory
        engine.setRelayCaptureForTest("struct_relay_l0", 1.0f)
        engine.setRelayCaptureForTest("struct_relay_l2", 1.0f)
        for (i in 0 until 240) {
            engine.setRelayCaptureForTest("struct_relay_l0", 1.0f)
            engine.setRelayCaptureForTest("struct_relay_l2", 1.0f)
            engine.step(0.05f)
        }
        assertEquals(CombatPhase.ACTIVE, engine.buildSnapshot().phase)

        // Holding all 3 relays continuously secures victory
        for (i in 0 until 260) {
            engine.setRelayCaptureForTest("struct_relay_l0", 1.0f)
            engine.setRelayCaptureForTest("struct_relay_l2", 1.0f)
            engine.setRelayCaptureForTest("struct_relay_l4", 1.0f)
            if (engine.step(0.05f).phase != CombatPhase.ACTIVE) break
        }
        assertEquals(CombatPhase.VICTORY, engine.buildSnapshot().phase)
    }

    @Test
    fun simultaneousCompletionAndFailureResolvesDeterministicallyToDefeat() {
        val mission = CampaignCatalog.missionById("m_muunilinst_2")
        val resolution = MissionResolver.resolveOutcome(
            mission = mission,
            check = ObjectiveCheckResult(completed = true, failed = true, failureReason = "Simultaneous breach"),
            integrityFraction = 0.0f,
            durationSec = 60f,
        )
        assertFalse(resolution.victory)
        assertEquals(0, resolution.stars)
    }

    // ──────────────────────── SPAWN COORDINATION & AI ────────────────────────

    @Test
    fun noDuplicateUniqueCommanderOrSiegeSpiderBossSpawnsOccur() {
        val mission = CampaignCatalog.missionById("m_jabiim_1")
        val squads = listOf(
            buildSpec("infantry_alpha", 0),
            buildSpec("arc_fordo", 1),
            buildSpec("heavy_z6", 2),
            buildSpec("anti_armor_plx", 3),
            buildSpec("leader_clone_rex", 4),
        )
        val engine = CombatEngine(mission, squads, 2, 0.05f)
        // Advance well past commander (26s) and Siege Spider boss (34s) spawn timestamps
        for (i in 0 until 900) {
            val snap = engine.step(0.05f)
            if (snap.phase != CombatPhase.ACTIVE) break
            assertTrue("All enemy units must occupy valid lanes 0..4", snap.units.all { it.laneIndex in 0 until LANE_COUNT })
            assertTrue("At most 1 named commander may exist", engine.activeCommanderCountForTest() <= 1)
            assertTrue("At most 1 unique Siege Spider boss may exist", engine.activeBossCountForTest() <= 1)
        }
    }

    @Test
    fun campaignPrerequisitesAndRewardsWorkConsistently() {
        val m1 = CampaignCatalog.missionById("m_muunilinst_1")
        val m2 = CampaignCatalog.missionById("m_muunilinst_2")
        val m3b = CampaignCatalog.missionById("m_hypori_2")
        val m4 = CampaignCatalog.missionById("m_jabiim_1")
        val m4b = CampaignCatalog.missionById("m_jabiim_2")
        val m5 = CampaignCatalog.missionById("m_rhenvar_1")

        assertTrue(MissionResolver.isMissionUnlocked(m1, emptySet()))
        assertFalse(MissionResolver.isMissionUnlocked(m2, emptySet()))
        assertTrue(MissionResolver.isMissionUnlocked(m2, setOf("m_muunilinst_1")))
        // Existing prerequisite path stays unlocked even with added Capture & Hold / Escort operations
        assertTrue(MissionResolver.isMissionUnlocked(m3b, setOf("m_hypori_1")))
        assertTrue(MissionResolver.isMissionUnlocked(m4, setOf("m_hypori_1")))
        assertTrue(MissionResolver.isMissionUnlocked(m4b, setOf("m_jabiim_1")))
        assertTrue(MissionResolver.isMissionUnlocked(m5, setOf("m_jabiim_1")))

        val rewardRes = MissionResolver.resolveOutcome(
            mission = m1,
            check = ObjectiveCheckResult(completed = true, failed = false),
            integrityFraction = 0.90f,
            durationSec = 50f,
        )
        assertTrue(rewardRes.victory)
        assertEquals(3, rewardRes.stars)
        assertEquals(m1.rewardCredits + 90, rewardRes.creditsEarned)
        assertEquals(m1.rewardSalvage + 24, rewardRes.salvageEarned)
    }

    @Test
    fun laneTransfersRemainFunctionalWithFourSquadOneLeaderLimits() {
        val engine = CombatEngine(
            CampaignCatalog.missionById("m_muunilinst_1"),
            listOf(buildSpec("arc_fordo", 0), buildSpec("leader_clone_rex", 4)),
            orbitalWingRank = 1,
            intelBonusAccuracy = 0f,
        )
        assertTrue(engine.deploySquadToLane("unit_arc_fordo", 0))
        assertTrue(engine.transferSquadToLane("unit_arc_fordo", 4))
        assertEquals(SquadDeployStatus.TRANSFERRING, engine.step(0.15f).squadHudStates.first().deployStatus)
    }
}
