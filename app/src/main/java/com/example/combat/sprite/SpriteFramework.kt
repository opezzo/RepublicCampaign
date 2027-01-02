package com.example.combat.sprite

import com.example.domain.EnemyUnitType
import com.example.domain.SilhouetteStyle
import com.example.domain.UnitTemplate
import kotlin.math.PI
import kotlin.math.atan2

/**
 * Eight cardinal and diagonal facing directions for the HD-2D pixel-art sprite system.
 * Coordinates follow the battlefield world convention: +Y is North (upward), +X is East (right).
 */
enum class SpriteDirection(val degrees: Float, val shortLabel: String) {
    NORTH(0f, "N"),
    NORTHEAST(45f, "NE"),
    EAST(90f, "E"),
    SOUTHEAST(135f, "SE"),
    SOUTH(180f, "S"),
    SOUTHWEST(225f, "SW"),
    WEST(270f, "W"),
    NORTHWEST(315f, "NW");

    fun toAngleRad(): Float = (degrees * (PI / 180.0)).toFloat()

    /** True when the character is primarily viewed from the back (showing packs/backs of helmets). */
    val isRearFacing: Boolean
        get() = this == NORTH || this == NORTHEAST || this == NORTHWEST

    /** True when the character faces toward the viewer (front face/visor/chest visible). */
    val isFrontFacing: Boolean
        get() = this == SOUTH || this == SOUTHEAST || this == SOUTHWEST

    /** Horizontal component (-1 west, 0 neutral, +1 east). */
    val xSign: Int
        get() = when (this) {
            NORTHEAST, EAST, SOUTHEAST -> 1
            NORTHWEST, WEST, SOUTHWEST -> -1
            else -> 0
        }

    /** Vertical world component (+1 north/up, 0 neutral, -1 south/down). */
    val ySign: Int
        get() = when (this) {
            NORTH, NORTHEAST, NORTHWEST -> 1
            SOUTH, SOUTHEAST, SOUTHWEST -> -1
            else -> 0
        }

    companion object {
        /** Converts a world-space facing angle (0° = North/+Y, 90° = East/+X, 180° = South/-Y). */
        fun fromFacingAngleDeg(angleDeg: Float): SpriteDirection {
            val normalized = ((angleDeg % 360f) + 360f) % 360f
            val sector = (((normalized + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
            return entries[sector]
        }

        /** Converts a world-space direction vector (dx right, dy up) into the nearest 8-way direction. */
        fun fromVector(dx: Float, dy: Float, fallback: SpriteDirection = NORTH): SpriteDirection {
            if (dx * dx + dy * dy < 0.000025f) return fallback
            val angleDeg = (atan2(dx.toDouble(), dy.toDouble()) * (180.0 / PI)).toFloat()
            return fromFacingAngleDeg(angleDeg)
        }
    }
}

/**
 * Full animation state vocabulary for Republic Commander HD-2D characters.
 */
enum class CharacterAnimState(val priority: Int, val isInterruptible: Boolean) {
    IDLE(priority = 10, isInterruptible = true),
    COMBAT_STANCE(priority = 15, isInterruptible = true),
    WALK(priority = 20, isInterruptible = true),
    ADVANCE(priority = 22, isInterruptible = true),
    RETREAT(priority = 22, isInterruptible = true),
    RUN(priority = 26, isInterruptible = true),
    ATTACK(priority = 45, isInterruptible = true),
    BLOCK(priority = 55, isInterruptible = true),
    TAKE_DAMAGE(priority = 65, isInterruptible = false),
    HIT_REACT(priority = 68, isInterruptible = false),
    SPECIAL_ABILITY(priority = 75, isInterruptible = false),
    ULTIMATE_ABILITY(priority = 85, isInterruptible = false),
    DEATH(priority = 100, isInterruptible = false),
}

/**
 * Weapon archetypes tied directly to individual attack animations, muzzle flashes, and projectiles.
 */
enum class WeaponVisualKind {
    DC15S_CARBINE,
    DUAL_DC17,
    DC17M_MODULAR,
    Z6_ROTARY,
    DC15X_SNIPER,
    PLX1_LAUNCHER,
    DC15_RIOT_SHIELD,
    LIGHTSABER,
    DROID_BLASTER,
    B2_WRIST_BLASTER,
    DROIDEKA_TWIN,
    VIBRO_BLADE,
    AAT_CANNON,
    SPIDER_LASER,
}

/**
 * Pixel-art VFX categories rendered across the five-lane battlefield.
 */
enum class PixelVfxKind {
    BLASTER_BOLT,
    HEAVY_BOLT,
    SNIPER_BEAM,
    ROCKET_MISSILE,
    EMP_ARC,
    TANK_SHELL,
    SPIDER_LASER_BOLT,
    MUZZLE_FLASH,
    IMPACT_SPARK,
    EXPLOSION,
    SMOKE_DEBRIS,
    SHIELD_IMPACT,
    MISS_PUFF,
    DEFLECT_CLASH,
    SABER_WAVE,
    GUNSHIP_BARRAGE,
}

/**
 * Visual specification for lightsaber-wielding units ONLY (strictly Kenobi / JEDI_GENERAL).
 */
data class LightsaberSpec(
    val coreColorHex: Long,
    val glowColorHex: Long,
    val ignitionDurationSec: Float = 0.24f,
    val retractionDurationSec: Float = 0.30f,
    val swingArcDegrees: Float = 126f,
    val bladeLengthPx: Float = 14f,
)

/**
 * Frame timing and playback contract for a single animation clip.
 */
data class AnimationClipSpec(
    val state: CharacterAnimState,
    val frameCount: Int,
    val frameDurationSec: Float,
    val loop: Boolean,
) {
    val totalDurationSec: Float
        get() = (frameCount * frameDurationSec).coerceAtLeast(frameDurationSec)
}

/**
 * Reusable sprite profile linking an existing game character/enemy to its pixel resolution,
 * weapon visual, optional lightsaber spec, and animation clip timings.
 */
data class CharacterSpriteProfile(
    val spriteKey: String,
    val widthPx: Int,
    val heightPx: Int,
    val weaponKind: WeaponVisualKind,
    val lightsaberSpec: LightsaberSpec? = null,
    val isHeavyUnit: Boolean = false,
    val displayScale: Float = 1.0f,
    val clips: Map<CharacterAnimState, AnimationClipSpec>,
) {
    val hasLightsaber: Boolean
        get() = lightsaberSpec != null && weaponKind == WeaponVisualKind.LIGHTSABER

    fun clipFor(state: CharacterAnimState): AnimationClipSpec =
        clips[state] ?: clips[CharacterAnimState.IDLE]!!
}

/**
 * Central registry mapping every existing Republic squad, leader, and Separatist enemy
 * in the project to a dedicated HD-2D pixel-art sprite profile.
 */
object SpriteRegistry {

    const val KEY_INFANTRY = "rep_infantry_alpha"
    const val KEY_ARC = "rep_arc_fordo"
    const val KEY_COMMANDO = "rep_commando_delta"
    const val KEY_HEAVY = "rep_heavy_z6"
    const val KEY_SNIPER = "rep_sniper_crosshair"
    const val KEY_ANTI_ARMOR = "rep_antiarmor_plx"
    const val KEY_ARF = "rep_arf_recon"
    const val KEY_AIRBORNE = "rep_airborne_212"
    const val KEY_SHOCK = "rep_shock_coruscant"
    const val KEY_REX = "rep_leader_rex"
    const val KEY_CODY = "rep_leader_cody"
    const val KEY_KENOBI = "rep_leader_kenobi"

    const val KEY_B1 = "cis_b1_droid"
    const val KEY_B2 = "cis_b2_super"
    const val KEY_DROIDEKA = "cis_droideka"
    const val KEY_BX = "cis_bx_commando"
    const val KEY_TACTICAL_CMD = "cis_commander_tactical"
    const val KEY_AAT = "cis_aat_tank"
    const val KEY_SPIDER_BOSS = "cis_spider_walker_boss"

    private val kenobiSaberSpec = LightsaberSpec(
        coreColorHex = 0xFFF3F6FB, // Crisp white-hot Silver Screen core
        glowColorHex = 0xFF4CA8FF, // Signature cobalt-cerulean saber glow
        ignitionDurationSec = 0.22f,
        retractionDurationSec = 0.30f,
        swingArcDegrees = 132f,
        bladeLengthPx = 14f,
    )

    private fun standardClips(
        attackFrames: Int = 3,
        attackFrameDur: Float = 0.085f,
        walkFrameDur: Float = 0.14f,
        runFrameDur: Float = 0.095f,
        specialFrames: Int = 4,
        ultimateFrames: Int = 4,
    ): Map<CharacterAnimState, AnimationClipSpec> = mapOf(
        CharacterAnimState.IDLE to AnimationClipSpec(CharacterAnimState.IDLE, 2, 0.48f, loop = true),
        CharacterAnimState.COMBAT_STANCE to AnimationClipSpec(CharacterAnimState.COMBAT_STANCE, 2, 0.32f, loop = true),
        CharacterAnimState.WALK to AnimationClipSpec(CharacterAnimState.WALK, 4, walkFrameDur, loop = true),
        CharacterAnimState.ADVANCE to AnimationClipSpec(CharacterAnimState.ADVANCE, 4, walkFrameDur * 0.9f, loop = true),
        CharacterAnimState.RETREAT to AnimationClipSpec(CharacterAnimState.RETREAT, 4, walkFrameDur * 0.95f, loop = true),
        CharacterAnimState.RUN to AnimationClipSpec(CharacterAnimState.RUN, 4, runFrameDur, loop = true),
        CharacterAnimState.ATTACK to AnimationClipSpec(CharacterAnimState.ATTACK, attackFrames, attackFrameDur, loop = false),
        CharacterAnimState.BLOCK to AnimationClipSpec(CharacterAnimState.BLOCK, 2, 0.14f, loop = false),
        CharacterAnimState.TAKE_DAMAGE to AnimationClipSpec(CharacterAnimState.TAKE_DAMAGE, 2, 0.09f, loop = false),
        CharacterAnimState.HIT_REACT to AnimationClipSpec(CharacterAnimState.HIT_REACT, 2, 0.12f, loop = false),
        CharacterAnimState.SPECIAL_ABILITY to AnimationClipSpec(CharacterAnimState.SPECIAL_ABILITY, specialFrames, 0.095f, loop = false),
        CharacterAnimState.ULTIMATE_ABILITY to AnimationClipSpec(CharacterAnimState.ULTIMATE_ABILITY, ultimateFrames, 0.11f, loop = false),
        CharacterAnimState.DEATH to AnimationClipSpec(CharacterAnimState.DEATH, 4, 0.14f, loop = false),
    )

    private val friendlyProfiles: Map<String, CharacterSpriteProfile> = mapOf(
        KEY_INFANTRY to CharacterSpriteProfile(
            spriteKey = KEY_INFANTRY, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DC15S_CARBINE,
            displayScale = 1.0f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.08f),
        ),
        KEY_ARC to CharacterSpriteProfile(
            spriteKey = KEY_ARC, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DUAL_DC17,
            displayScale = 1.06f,
            clips = standardClips(attackFrames = 4, attackFrameDur = 0.065f),
        ),
        KEY_COMMANDO to CharacterSpriteProfile(
            spriteKey = KEY_COMMANDO, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DC17M_MODULAR,
            isHeavyUnit = true, displayScale = 1.08f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.08f),
        ),
        KEY_HEAVY to CharacterSpriteProfile(
            spriteKey = KEY_HEAVY, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.Z6_ROTARY,
            isHeavyUnit = true, displayScale = 1.08f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.055f, walkFrameDur = 0.16f),
        ),
        KEY_SNIPER to CharacterSpriteProfile(
            spriteKey = KEY_SNIPER, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DC15X_SNIPER,
            displayScale = 1.02f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.11f),
        ),
        KEY_ANTI_ARMOR to CharacterSpriteProfile(
            spriteKey = KEY_ANTI_ARMOR, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.PLX1_LAUNCHER,
            isHeavyUnit = true, displayScale = 1.06f,
            clips = standardClips(attackFrames = 4, attackFrameDur = 0.10f, walkFrameDur = 0.17f),
        ),
        KEY_ARF to CharacterSpriteProfile(
            spriteKey = KEY_ARF, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DC15S_CARBINE,
            displayScale = 0.98f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.075f, runFrameDur = 0.085f),
        ),
        KEY_AIRBORNE to CharacterSpriteProfile(
            spriteKey = KEY_AIRBORNE, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DC15S_CARBINE,
            displayScale = 1.02f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.075f, runFrameDur = 0.08f),
        ),
        KEY_SHOCK to CharacterSpriteProfile(
            spriteKey = KEY_SHOCK, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DC15_RIOT_SHIELD,
            isHeavyUnit = true, displayScale = 1.06f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.09f),
        ),
        KEY_REX to CharacterSpriteProfile(
            spriteKey = KEY_REX, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DUAL_DC17,
            displayScale = 1.24f,
            clips = standardClips(attackFrames = 4, attackFrameDur = 0.065f),
        ),
        KEY_CODY to CharacterSpriteProfile(
            spriteKey = KEY_CODY, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DC15S_CARBINE,
            displayScale = 1.24f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.08f),
        ),
        KEY_KENOBI to CharacterSpriteProfile(
            spriteKey = KEY_KENOBI, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.LIGHTSABER,
            lightsaberSpec = kenobiSaberSpec,
            displayScale = 1.28f,
            clips = standardClips(
                attackFrames = 4,
                attackFrameDur = 0.07f,
                runFrameDur = 0.08f,
                specialFrames = 4,
                ultimateFrames = 4,
            ),
        ),
    )

    private val enemyProfiles: Map<EnemyUnitType, CharacterSpriteProfile> = mapOf(
        EnemyUnitType.B1_DROID to CharacterSpriteProfile(
            spriteKey = KEY_B1, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DROID_BLASTER,
            displayScale = 0.98f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.085f),
        ),
        EnemyUnitType.B2_SUPER to CharacterSpriteProfile(
            spriteKey = KEY_B2, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.B2_WRIST_BLASTER,
            isHeavyUnit = true, displayScale = 1.08f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.095f, walkFrameDur = 0.16f),
        ),
        EnemyUnitType.DROIDEKA to CharacterSpriteProfile(
            spriteKey = KEY_DROIDEKA, widthPx = 26, heightPx = 28,
            weaponKind = WeaponVisualKind.DROIDEKA_TWIN,
            isHeavyUnit = true, displayScale = 1.16f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.065f),
        ),
        EnemyUnitType.BX_COMMANDO to CharacterSpriteProfile(
            spriteKey = KEY_BX, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.VIBRO_BLADE,
            displayScale = 1.04f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.07f, runFrameDur = 0.08f),
        ),
        EnemyUnitType.COMMANDER_TACTICAL to CharacterSpriteProfile(
            spriteKey = KEY_TACTICAL_CMD, widthPx = 24, heightPx = 28,
            weaponKind = WeaponVisualKind.DROID_BLASTER,
            isHeavyUnit = true, displayScale = 1.32f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.085f),
        ),
        EnemyUnitType.AAT_TANK to CharacterSpriteProfile(
            spriteKey = KEY_AAT, widthPx = 32, heightPx = 32,
            weaponKind = WeaponVisualKind.AAT_CANNON,
            isHeavyUnit = true, displayScale = 1.48f,
            clips = standardClips(attackFrames = 3, attackFrameDur = 0.13f, walkFrameDur = 0.22f),
        ),
        EnemyUnitType.SPIDER_WALKER_BOSS to CharacterSpriteProfile(
            spriteKey = KEY_SPIDER_BOSS, widthPx = 36, heightPx = 36,
            weaponKind = WeaponVisualKind.SPIDER_LASER,
            isHeavyUnit = true, displayScale = 1.68f,
            clips = standardClips(attackFrames = 4, attackFrameDur = 0.12f, walkFrameDur = 0.20f),
        ),
    )

    fun allFriendlyProfiles(): Collection<CharacterSpriteProfile> = friendlyProfiles.values
    fun allEnemyProfiles(): Collection<CharacterSpriteProfile> = enemyProfiles.values

    fun profileByKey(key: String): CharacterSpriteProfile =
        friendlyProfiles[key]
            ?: enemyProfiles.values.firstOrNull { it.spriteKey == key }
            ?: friendlyProfiles.getValue(KEY_INFANTRY)

    fun profileForUnit(template: UnitTemplate): CharacterSpriteProfile = when (template.id) {
        "leader_clone_rex" -> friendlyProfiles.getValue(KEY_REX)
        "leader_clone_cody" -> friendlyProfiles.getValue(KEY_CODY)
        "leader_jedi_kenobi" -> friendlyProfiles.getValue(KEY_KENOBI)
        else -> profileForSilhouette(template.silhouette)
    }

    fun profileForSilhouette(silhouette: SilhouetteStyle): CharacterSpriteProfile = when (silhouette) {
        SilhouetteStyle.PHASE1_INFANTRY -> friendlyProfiles.getValue(KEY_INFANTRY)
        SilhouetteStyle.ARC_TROOPER -> friendlyProfiles.getValue(KEY_ARC)
        SilhouetteStyle.COMMANDO -> friendlyProfiles.getValue(KEY_COMMANDO)
        SilhouetteStyle.HEAVY_Z6 -> friendlyProfiles.getValue(KEY_HEAVY)
        SilhouetteStyle.SNIPER -> friendlyProfiles.getValue(KEY_SNIPER)
        SilhouetteStyle.ANTI_ARMOR -> friendlyProfiles.getValue(KEY_ANTI_ARMOR)
        SilhouetteStyle.ARF_RECON -> friendlyProfiles.getValue(KEY_ARF)
        SilhouetteStyle.AIRBORNE -> friendlyProfiles.getValue(KEY_AIRBORNE)
        SilhouetteStyle.SHOCK_TROOPER -> friendlyProfiles.getValue(KEY_SHOCK)
        SilhouetteStyle.CLONE_COMMANDER -> friendlyProfiles.getValue(KEY_REX)
        SilhouetteStyle.JEDI_GENERAL -> friendlyProfiles.getValue(KEY_KENOBI)
        SilhouetteStyle.FLEET_SHIP -> friendlyProfiles.getValue(KEY_INFANTRY)
    }

    fun profileForEnemy(type: EnemyUnitType): CharacterSpriteProfile =
        enemyProfiles.getValue(type)
}
