package com.example.combat

import com.example.combat.sprite.PixelVfxKind
import com.example.combat.sprite.SpriteDirection
import com.example.combat.sprite.SpriteRegistry
import com.example.combat.sprite.UnitAnimationController
import com.example.domain.EnemyUnitType
import com.example.domain.UnitCategory
import com.example.domain.UnitRole

internal class SquadRuntime(
    val spec: DeployedSquadSpec,
    var order: TacticalOrder = TacticalOrder.ADVANCE,
    var status: SquadDeployStatus = SquadDeployStatus.READY,
    var assignedLane: Int? = null,
    var transferringFromLane: Int? = null,
    var transferringToLane: Int? = null,
    var transferStartY: Float = 0.25f,
    var transferTargetY: Float = 0.25f,
    var transferElapsedSec: Float = 0f,
    var transferDurationSec: Float = 2.8f,
    var redeployCooldownSec: Float = 0f,
    var activeCooldown: Float = 0f,
    var activeMaxCooldown: Float = 10f,
    var ultimateCharge: Float = 25f,
    var buffRapidFireSec: Float = 0f,
    var buffShieldSec: Float = 0f,
    var buffCritSec: Float = 0f,
    var damageDealt: Float = 0f,
    var damageBlocked: Float = 0f,
    var supportScore: Float = 0f,
    var kills: Int = 0,
    var activeCount: Int = 0,
) {
    val deployCost: Int = deployCostFor(spec)
    val roleSpecialty: String = roleSpecialtyFor(spec.template.role)
    val transferSpeedFactor: Float = transferSpeedFor(spec.template.role)
}

internal class TrooperRuntime(
    val id: String,
    val squadRuntime: SquadRuntime,
    val memberIndex: Int,
    var laneIndex: Int,
    var x: Float,
    var y: Float,
    var maxHp: Float,
    var hp: Float,
    var maxShield: Float,
    var shield: Float,
    var attackCooldown: Float = 0f,
    var facingAngle: Float = 0f,
    var stridePhase: Float = 0f,
    var flashTimer: Float = 0f,
    var isTransferring: Boolean = false,
    var alive: Boolean = true,
    val anim: UnitAnimationController = UnitAnimationController(
        profile = SpriteRegistry.profileForUnit(squadRuntime.spec.template),
        initialDirection = SpriteDirection.NORTH,
    ),
)

internal class EnemyRuntime(
    val id: String,
    val type: EnemyUnitType,
    var laneIndex: Int,
    var x: Float,
    var y: Float,
    var maxHp: Float,
    var hp: Float,
    var maxShield: Float,
    var shield: Float,
    val uniqueTag: String? = null,
    val isNamedCommander: Boolean = false,
    val isUniqueBoss: Boolean = false,
    var attackCooldown: Float = 0f,
    var empStunSec: Float = 0f,
    var facingAngle: Float = 180f,
    var stridePhase: Float = 0f,
    var flashTimer: Float = 0f,
    var alive: Boolean = true,
    val anim: UnitAnimationController = UnitAnimationController(
        profile = SpriteRegistry.profileForEnemy(type),
        initialDirection = SpriteDirection.SOUTH,
    ),
)

internal class StructureRuntime(
    val id: String,
    val kind: DefensiveStructureKind,
    val laneIndex: Int,
    val isFriendly: Boolean,
    var x: Float,
    var y: Float,
    var maxHp: Float,
    var hp: Float,
    var maxShield: Float = 0f,
    var shield: Float = 0f,
    val isObjectiveTarget: Boolean = false,
    var disabledSec: Float = 0f,
    var attackCooldown: Float = 0f,
    var captureProgress: Float = if (kind == DefensiveStructureKind.CAPTURE_RELAY) -1f else 0f,
    var alive: Boolean = true,
)

internal class LaneRuntime(
    val laneIndex: Int,
    var frontlineY: Float = 0.50f,
    var republicStrength: Float = 0f,
    var enemyStrength: Float = 0f,
    var republicUnitCount: Int = 0,
    var enemyUnitCount: Int = 0,
    var activeOrder: TacticalOrder = TacticalOrder.ADVANCE,
    var underAttackTimer: Float = 0f,
    var transferIncomingCount: Int = 0,
    var transferOutgoingCount: Int = 0,
    var strategicTag: String = "OPEN",
)

internal class ProjectileRuntime(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val targetId: String?,
    val isFriendly: Boolean,
    val sourceSquad: SquadRuntime?,
    val damage: Float,
    val armorPen: Float,
    val isMissile: Boolean,
    val isHeavy: Boolean,
    val isEmp: Boolean = false,
    val vfxKind: PixelVfxKind = when {
        isEmp -> PixelVfxKind.EMP_ARC
        isMissile -> PixelVfxKind.ROCKET_MISSILE
        isHeavy -> PixelVfxKind.HEAVY_BOLT
        else -> PixelVfxKind.BLASTER_BOLT
    },
    var life: Float = 1.6f,
)

internal class SlashRuntime(
    val x: Float,
    val y: Float,
    val radius: Float,
    val isJedi: Boolean,
    val isGunship: Boolean,
    var age: Float = 0f,
    val duration: Float = 0.36f,
)

internal class ExplosionRuntime(
    val x: Float,
    val y: Float,
    val radius: Float,
    val isEmp: Boolean,
    var age: Float = 0f,
    val duration: Float = 0.42f,
)

internal class ImpactVfxRuntime(
    val x: Float,
    val y: Float,
    val kind: PixelVfxKind,
    val isFriendly: Boolean,
    var age: Float = 0f,
    val duration: Float = when (kind) {
        PixelVfxKind.DEFLECT_CLASH -> 0.24f
        PixelVfxKind.SHIELD_IMPACT -> 0.28f
        PixelVfxKind.MISS_PUFF -> 0.32f
        PixelVfxKind.SMOKE_DEBRIS -> 0.50f
        else -> 0.22f
    },
)

/**
 * Purely-visual record for a defeated unit so its DEATH animation plays smoothly
 * without interfering with targeting, frontline calculations, or objective evaluation.
 */
internal class DyingUnitRuntime(
    val visual: CombatUnitVisual,
    val anim: UnitAnimationController,
    var age: Float = 0f,
    val duration: Float = 0.65f,
)

internal class FloatingTextRuntime(
    val text: String,
    var x: Float,
    var y: Float,
    val isCrit: Boolean,
    val isFriendlyHeal: Boolean,
    var age: Float = 0f,
    val duration: Float = 0.85f,
)

/**
 * Computes Deployment Resource cost based on unit category, role, and specialization so
 * players cannot dump their whole army instantly and must time deployments thoughtfully.
 */
internal fun deployCostFor(spec: DeployedSquadSpec): Int {
    if (spec.template.category == UnitCategory.LEADER) {
        return when (spec.template.role) {
            UnitRole.JEDI_GENERAL -> 38
            UnitRole.CLONE_COMMANDER -> 32
            else -> 34
        }
    }
    return when (spec.template.role) {
        UnitRole.INFANTRY -> 18
        UnitRole.ARF_RECON -> 20
        UnitRole.AIRBORNE -> 22
        UnitRole.SHOCK_TROOPER -> 24
        UnitRole.SNIPER -> 24
        UnitRole.HEAVY -> 28
        UnitRole.ANTI_ARMOR -> 30
        UnitRole.ARC_TROOPER -> 30
        UnitRole.COMMANDO -> 34
        else -> 22
    }
}

internal fun roleSpecialtyFor(role: UnitRole): String = when (role) {
    UnitRole.INFANTRY -> "LINE"
    UnitRole.HEAVY -> "SUPPRESS"
    UnitRole.ANTI_ARMOR -> "VS ARMOR"
    UnitRole.SNIPER -> "LONG RNG"
    UnitRole.ARF_RECON -> "EMP/INTEL"
    UnitRole.AIRBORNE -> "FAST FLK"
    UnitRole.SHOCK_TROOPER -> "SHIELD"
    UnitRole.ARC_TROOPER -> "ELITE FLK"
    UnitRole.COMMANDO -> "ASSAULT"
    UnitRole.JEDI_GENERAL -> "LEADER"
    UnitRole.CLONE_COMMANDER -> "AURA"
    else -> "SUPPORT"
}

internal fun transferSpeedFor(role: UnitRole): Float = when (role) {
    UnitRole.AIRBORNE, UnitRole.ARC_TROOPER -> 1.32f
    UnitRole.ARF_RECON, UnitRole.JEDI_GENERAL -> 1.24f
    UnitRole.INFANTRY, UnitRole.CLONE_COMMANDER -> 1.05f
    UnitRole.SHOCK_TROOPER, UnitRole.COMMANDO, UnitRole.SNIPER -> 0.94f
    UnitRole.HEAVY, UnitRole.ANTI_ARMOR -> 0.78f
    else -> 1.0f
}

internal fun squadFormationOffset(memberIndex: Int, totalMembers: Int): Pair<Float, Float> {
    if (totalMembers <= 1) return 0f to 0f
    val cols = if (totalMembers >= 4) 2 else totalMembers.coerceAtMost(3)
    val col = memberIndex % cols
    val row = memberIndex / cols
    val colSpread = 0.048f
    val rowSpread = 0.036f
    val dx = (col - (cols - 1) * 0.5f) * colSpread
    val dy = -row * rowSpread
    return dx to dy
}

internal fun enemyRoleCost(type: EnemyUnitType): Float = when (type) {
    EnemyUnitType.B1_DROID -> 12f
    EnemyUnitType.B2_SUPER -> 20f
    EnemyUnitType.BX_COMMANDO -> 24f
    EnemyUnitType.DROIDEKA -> 28f
    EnemyUnitType.AAT_TANK -> 36f
    EnemyUnitType.COMMANDER_TACTICAL -> 42f
    EnemyUnitType.SPIDER_WALKER_BOSS -> 56f
}
