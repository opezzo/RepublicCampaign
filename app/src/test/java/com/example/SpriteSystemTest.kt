package com.example

import com.example.combat.CombatEngine
import com.example.combat.DeployedSquadSpec
import com.example.combat.sprite.CharacterAnimState
import com.example.combat.sprite.PixelVfxKind
import com.example.combat.sprite.SpriteDirection
import com.example.combat.sprite.SpriteRegistry
import com.example.combat.sprite.UnitAnimationController
import com.example.combat.sprite.WeaponVisualKind
import com.example.domain.AttributeBlock
import com.example.domain.CampaignCatalog
import com.example.domain.EnemyUnitType
import com.example.domain.ProgressionRules
import com.example.domain.UnitCatalog
import com.example.domain.UnitCategory
import com.example.domain.UnitRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SpriteSystemTest {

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
    fun allExistingGroundUnitsAndEnemiesHaveUniqueSpriteProfilesAndAllClips() {
        val groundUnits = UnitCatalog.allTemplates.filter {
            it.category == UnitCategory.SQUAD || it.category == UnitCategory.LEADER
        }
        assertEquals("Expected 12 existing ground/leader templates", 12, groundUnits.size)

        val keysSeen = mutableSetOf<String>()
        for (unit in groundUnits) {
            val profile = SpriteRegistry.profileForUnit(unit)
            assertTrue("Expected unique sprite key for ${unit.id}", keysSeen.add(profile.spriteKey))
            assertTrue("Width must be valid pixel grid", profile.widthPx >= 24)
            assertTrue("Height must be valid pixel grid", profile.heightPx >= 24)
            for (state in CharacterAnimState.entries) {
                val clip = profile.clipFor(state)
                assertTrue("${unit.id} missing frames for $state", clip.frameCount >= 2)
                assertTrue("${unit.id} invalid duration for $state", clip.frameDurationSec > 0f)
            }
        }

        val enemyKeysSeen = mutableSetOf<String>()
        for (enemyType in EnemyUnitType.entries) {
            val profile = SpriteRegistry.profileForEnemy(enemyType)
            assertTrue("Expected unique sprite key for $enemyType", enemyKeysSeen.add(profile.spriteKey))
            for (state in CharacterAnimState.entries) {
                val clip = profile.clipFor(state)
                assertTrue("$enemyType missing frames for $state", clip.frameCount >= 2)
                assertTrue("$enemyType invalid duration for $state", clip.frameDurationSec > 0f)
            }
        }
    }

    @Test
    fun lightsaberSpecsAreStrictlyRestrictedToJediGeneral() {
        for (unit in UnitCatalog.allTemplates) {
            val profile = SpriteRegistry.profileForUnit(unit)
            if (unit.role == UnitRole.JEDI_GENERAL) {
                assertTrue("Jedi General must have lightsaber", profile.hasLightsaber)
                assertEquals(WeaponVisualKind.LIGHTSABER, profile.weaponKind)
                assertNotNull(profile.lightsaberSpec)
            } else {
                assertFalse("${unit.id} must NOT have lightsaber", profile.hasLightsaber)
            }
        }
        for (enemyType in EnemyUnitType.entries) {
            val profile = SpriteRegistry.profileForEnemy(enemyType)
            assertFalse("$enemyType must NOT have lightsaber", profile.hasLightsaber)
        }
    }

    @Test
    fun eightDirectionsMapAccuratelyFromAnglesAndVectors() {
        assertEquals(SpriteDirection.NORTH, SpriteDirection.fromVector(0f, 1f))
        assertEquals(SpriteDirection.NORTHEAST, SpriteDirection.fromVector(1f, 1f))
        assertEquals(SpriteDirection.EAST, SpriteDirection.fromVector(1f, 0f))
        assertEquals(SpriteDirection.SOUTHEAST, SpriteDirection.fromVector(1f, -1f))
        assertEquals(SpriteDirection.SOUTH, SpriteDirection.fromVector(0f, -1f))
        assertEquals(SpriteDirection.SOUTHWEST, SpriteDirection.fromVector(-1f, -1f))
        assertEquals(SpriteDirection.WEST, SpriteDirection.fromVector(-1f, 0f))
        assertEquals(SpriteDirection.NORTHWEST, SpriteDirection.fromVector(-1f, 1f))

        assertEquals(SpriteDirection.NORTH, SpriteDirection.fromFacingAngleDeg(0f))
        assertEquals(SpriteDirection.EAST, SpriteDirection.fromFacingAngleDeg(90f))
        assertEquals(SpriteDirection.SOUTH, SpriteDirection.fromFacingAngleDeg(180f))
        assertEquals(SpriteDirection.WEST, SpriteDirection.fromFacingAngleDeg(270f))
        assertEquals(SpriteDirection.NORTHWEST, SpriteDirection.fromFacingAngleDeg(-45f))
    }

    @Test
    fun animationControllerHandlesTransitionsInterruptionsLightsaberAndDeath() {
        val kenobi = UnitCatalog.templateById("leader_jedi_kenobi")
        val controller = UnitAnimationController(SpriteRegistry.profileForUnit(kenobi))

        // Engage & attack triggers saber ignition + swing arc
        controller.setEngaged(true)
        controller.triggerAttack(withMuzzleFlash = false)
        assertEquals(CharacterAnimState.ATTACK, controller.state)
        assertEquals(0f, controller.muzzleFlashTimer, 0.001f)
        repeat(8) { controller.advance(0.04f, CharacterAnimState.COMBAT_STANCE) }
        assertTrue("Saber must ignite smoothly", controller.saberProgress > 0.9f)
        assertEquals(CharacterAnimState.COMBAT_STANCE, controller.state)

        // Heavy damage interrupts stance
        controller.triggerDamage(heavy = true)
        assertEquals(CharacterAnimState.HIT_REACT, controller.state)

        // Death overrides everything and prevents further transitions
        controller.triggerDeath()
        assertEquals(CharacterAnimState.DEATH, controller.state)
        controller.triggerAttack()
        controller.triggerLocomotion(CharacterAnimState.RUN)
        assertEquals(CharacterAnimState.DEATH, controller.state)
        repeat(10) { controller.advance(0.05f) }
        assertTrue("Saber must retract on death", controller.saberProgress < 0.25f)
    }

    @Test
    fun combatEngineSyncsWeaponVfxDirectionsAndDeathQueueWithoutBreakingLogic() {
        val mission = CampaignCatalog.missions.first()
        val squads = listOf(
            buildSpec("infantry_alpha", 0),
            buildSpec("sniper_crosshair", 1),
            buildSpec("antiarmor_plx", 2),
            buildSpec("arf_recon", 3),
            buildSpec("leader_jedi_kenobi", 4),
        )
        val engine = CombatEngine(mission, squads, orbitalWingRank = 1, intelBonusAccuracy = 0.1f, random = Random(42))
        engine.setDeploymentResourceForTest(100f)
        assertTrue(engine.deploySquadToLane("unit_sniper_crosshair", 2))
        assertTrue(engine.deploySquadToLane("unit_antiarmor_plx", 1))
        assertTrue(engine.deploySquadToLane("unit_leader_jedi_kenobi", 3))

        val spawnedEnemyId = engine.spawnEnemyForTest(EnemyUnitType.B1_DROID, laneIndex = 2, yPos = 0.34f)
        var sawSniperBeam = false
        var sawDyingVisual = false
        var sawImpactVfx = false
        var saberUnitCount = 0

        for (i in 0 until 90) {
            val snap = engine.step(0.05f)
            if (snap.projectiles.any { it.vfxKind == PixelVfxKind.SNIPER_BEAM }) sawSniperBeam = true
            if (snap.dyingUnits.isNotEmpty()) sawDyingVisual = true
            if (snap.impactVfx.isNotEmpty()) sawImpactVfx = true
            saberUnitCount = snap.units.count { it.hasLightsaber }
            assertEquals("Only Kenobi should have lightsaber", 1, saberUnitCount)
            if (snap.units.none { it.id == spawnedEnemyId }) {
                assertFalse("Dead enemy must not stay in living unit list", snap.units.any { it.id == spawnedEnemyId })
            }
        }

        assertTrue("Expected synchronized sniper beam projectile VFX", sawSniperBeam)
        assertTrue("Expected impact/shield/spark VFX during combat", sawImpactVfx)
        assertTrue("Expected dying visual entity while combat removes alive enemy", sawDyingVisual)
    }
}
