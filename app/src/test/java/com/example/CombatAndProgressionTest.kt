package com.example

import com.example.combat.CombatEngine
import com.example.combat.CombatPhase
import com.example.combat.DeployedSquadSpec
import com.example.combat.StrategicCommand
import com.example.combat.TacticalOrder
import com.example.domain.AttributeBlock
import com.example.domain.CampaignCatalog
import com.example.domain.ProgressionRules
import com.example.domain.UnitCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatAndProgressionTest {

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

        // Level 10 earns (10 - 1) * 2 = 18 training points; spent 5 + 3 + 10 + 0 = 18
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
    fun combatEngineSteersFormationExecutesCommandsAndResolvesBattle() {
        val mission = CampaignCatalog.missions.first()
        val squads = listOf("infantry_alpha", "arc_fordo", "commando_delta", "leader_clone_rex")
            .mapIndexed { idx, id ->
                val tpl = UnitCatalog.templateById(id)
                val weapon = UnitCatalog.equipmentById(tpl.defaultWeaponId)
                val armor = UnitCatalog.equipmentById(tpl.defaultArmorId)
                val chip = UnitCatalog.equipmentById(tpl.defaultChipId)
                val passive = tpl.passiveOptions.first()
                val stats = ProgressionRules.computeStatBreakdown(
                    template = tpl,
                    level = 8,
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
                DeployedSquadSpec(
                    unitId = "unit_$id",
                    template = tpl,
                    level = 8,
                    stats = stats,
                    slotIndex = idx,
                    activeId = tpl.activeOptions.first().id,
                    passiveId = passive.id,
                    activeRank = 2,
                    passiveRank = 2,
                    ultimateRank = 2,
                )
            }

        val engine = CombatEngine(
            mission = mission,
            deployedSquads = squads,
            orbitalWingRank = 2,
            intelBonusAccuracy = 0.05f,
        )

        engine.setFormationLateralTarget(0.35f)
        engine.issueOrder(TacticalOrder.FLANK)
        engine.triggerStrategicCommand(StrategicCommand.GUNSHIP_STRIKE)

        var snap = engine.buildSnapshot()
        for (i in 0 until 2400) {
            snap = engine.step(0.03f)
            if (snap.phase != CombatPhase.ACTIVE) break
        }

        assertTrue("Formation should have steered right", snap.formationOffsetX > 0.1f)
        assertTrue("Combat should resolve to Victory or Defeat", snap.phase != CombatPhase.ACTIVE)
        assertNotNull(snap.outcome)
        assertEquals(4, snap.outcome!!.unitContributions.size)
    }

    @Test
    fun shockTrooperVariantIntegratesWithProgressionEquipmentAndCombat() {
        val tpl = UnitCatalog.templateById("shock_coruscant")
        assertEquals("shock_coruscant", tpl.id)
        assertEquals(0L.toInt(), tpl.recruitCostCredits.coerceAtMost(0))
        assertTrue("Shock trooper should have earnable credit cost only", tpl.recruitCostCredits > 0)
        assertTrue("Shock trooper should have shield capability", tpl.hasEnergyShield)

        val weapon = UnitCatalog.equipmentById(tpl.defaultWeaponId)
        val armor = UnitCatalog.equipmentById(tpl.defaultArmorId)
        val chip = UnitCatalog.equipmentById(tpl.defaultChipId)
        val passive = tpl.passiveOptions.first()

        val rank1Stats = ProgressionRules.computeStatBreakdown(
            template = tpl,
            level = 5,
            trained = AttributeBlock(1, 5, 2, 0),
            weaponRank = 1,
            armorRank = 1,
            chipRank = 1,
            weaponDef = weapon,
            armorDef = armor,
            chipDef = chip,
            passiveDef = passive,
            passiveRank = 1,
        )
        val rank5Stats = ProgressionRules.computeStatBreakdown(
            template = tpl,
            level = 5,
            trained = AttributeBlock(1, 5, 2, 0),
            weaponRank = 5,
            armorRank = 5,
            chipRank = 3,
            weaponDef = weapon,
            armorDef = armor,
            chipDef = chip,
            passiveDef = passive,
            passiveRank = 2,
        )
        assertTrue("Upgrading gear should increase maxHp", rank5Stats.maxHp > rank1Stats.maxHp)
        assertTrue("Upgrading gear should increase maxShield", rank5Stats.maxShield > rank1Stats.maxShield)
        assertTrue("Upgrading gear should increase attackDamage", rank5Stats.attackDamage > rank1Stats.attackDamage)

        val engine = CombatEngine(
            mission = CampaignCatalog.missions.first(),
            deployedSquads = listOf(
                DeployedSquadSpec(
                    unitId = "unit_shock_coruscant",
                    template = tpl,
                    level = 5,
                    stats = rank5Stats,
                    slotIndex = 0,
                    activeId = tpl.activeOptions.first().id,
                    passiveId = passive.id,
                    activeRank = 2,
                    passiveRank = 2,
                    ultimateRank = 1,
                ),
            ),
            orbitalWingRank = 1,
            intelBonusAccuracy = 0f,
        )
        val snap = engine.step(0.05f)
        assertEquals(tpl.squadSize, snap.units.count { it.isFriendly })
    }
}
