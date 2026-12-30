package com.example.combat

import com.example.domain.AbilityDef
import com.example.domain.AbilityEffectKind
import com.example.domain.CampaignCatalog
import com.example.domain.EnemyCommanderPersonality
import com.example.domain.EnemyUnitType
import com.example.domain.FormationLine
import com.example.domain.MissionDef
import com.example.domain.SilhouetteStyle
import com.example.domain.StatFocus
import com.example.domain.UnitCategory
import com.example.domain.UnitRole
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private class MutableSquadRuntime(
    val spec: DeployedSquadSpec,
    var order: TacticalOrder = TacticalOrder.ADVANCE,
    var activeCooldown: Float = 0f,
    var ultimateCharge: Float = 15f,
    var flankBuffSec: Float = 0f,
    var damageDealt: Float = 0f,
    var damageBlocked: Float = 0f,
    var supportScore: Float = 0f,
    var kills: Int = 0,
) {
    val activeDef: AbilityDef =
        spec.template.activeOptions.firstOrNull { it.id == spec.activeId }
            ?: spec.template.activeOptions.first()
}

private class MutableTrooper(
    val id: String,
    val squadRuntime: MutableSquadRuntime,
    val relX: Float,
    val relY: Float,
    var x: Float,
    var y: Float,
    var hp: Float,
    val maxHp: Float,
    var shield: Float,
    val maxShield: Float,
    var attackTimer: Float,
    var stridePhase: Float = 0f,
    var flashTimer: Float = 0f,
    var facingAngle: Float = -PI.toFloat() / 2f,
) {
    val alive: Boolean get() = hp > 0f
}

private class MutableEnemy(
    val id: String,
    val type: EnemyUnitType,
    var x: Float,
    var y: Float,
    var hp: Float,
    val maxHp: Float,
    var shield: Float,
    val maxShield: Float,
    val damage: Float,
    val attackInterval: Float,
    val range: Float,
    val speed: Float,
    var attackTimer: Float,
    var slowTimer: Float = 0f,
    var markedTimer: Float = 0f,
    var stridePhase: Float = 0f,
    var flashTimer: Float = 0f,
    var flankSide: Float = 0f,
    var facingAngle: Float = PI.toFloat() / 2f,
) {
    val alive: Boolean get() = hp > 0f
}

private class MutableProjectile(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val damage: Float,
    val armorPen: Float,
    val isFriendly: Boolean,
    val isMissile: Boolean,
    val isHeavy: Boolean,
    val splashRadius: Float,
    val sourceSquad: MutableSquadRuntime?,
    var lifeSec: Float = 1.6f,
)

private class MutableSlash(
    val x: Float,
    val y: Float,
    val radius: Float,
    val duration: Float,
    var elapsed: Float = 0f,
    val isJedi: Boolean,
    val isGunship: Boolean,
)

private class MutableExplosion(
    val x: Float,
    val y: Float,
    val radius: Float,
    val duration: Float,
    var elapsed: Float = 0f,
    val isEmp: Boolean,
)

private class MutableFloatingText(
    val text: String,
    var x: Float,
    var y: Float,
    val duration: Float = 0.85f,
    var elapsed: Float = 0f,
    val isCrit: Boolean = false,
    val isFriendlyHeal: Boolean = false,
)

class CombatEngine(
    private val mission: MissionDef,
    private val deployedSquads: List<DeployedSquadSpec>,
    private val orbitalWingRank: Int,
    private val intelBonusAccuracy: Float,
) {
    private val commanderDef = CampaignCatalog.commanderById(mission.commanderId)
    private val squadRuntimes = deployedSquads.map { MutableSquadRuntime(it) }
    private val friendlies = mutableListOf<MutableTrooper>()
    private val enemies = mutableListOf<MutableEnemy>()
    private val projectiles = mutableListOf<MutableProjectile>()
    private val slashes = mutableListOf<MutableSlash>()
    private val explosions = mutableListOf<MutableExplosion>()
    private val floatingTexts = mutableListOf<MutableFloatingText>()

    private val rng = Random(mission.id.hashCode() + System.currentTimeMillis().toInt())

    private var phase = CombatPhase.ACTIVE
    private var elapsedSec = 0f
    private var targetFormationOffsetX = 0f
    private var currentFormationOffsetX = 0f
    private var cameraSwayX = 0f
    private var screenShake = 0f

    private var commandReserve = 50f
    private val maxCommandReserve = 100f
    private var selectedSquadId: String? = null
    private var priorityEnemyId: String? = null

    private var defensiveWallSec = 0f
    private var precisionVolleySec = 0f
    private var gunshipFlyoverSec = -1f

    private var enemyTactic = EnemyTacticMode.BALANCED_LINE
    private var tacticEvalTimer = 1.5f
    private var successionDisruptSec = 0f
    private var commanderWasSpawned = false
    private var commanderDefeated = false

    private var nextWaveIdx = 0
    private var totalEnemyCount = 0
    private var entitySeq = 0
    private var tacticalAlert: String? = "ENGAGING ${commanderDef.name.uppercase()}"
    private var alertTimer = 3.5f
    private var outcome: CombatOutcomeSummary? = null

    // Army-wide leadership aura calculated cleanly from deployed leaders' Charisma
    private val leadershipDamageMult: Float
    private val leadershipReserveRegenBonus: Float

    init {
        val leaders = squadRuntimes.filter { it.spec.template.category == UnitCategory.LEADER }
        val totalLeaderAura = leaders.sumOf { it.spec.stats.commandAuraBonus.toDouble() }.toFloat()
        leadershipDamageMult = 1f + totalLeaderAura.coerceAtMost(0.45f)
        leadershipReserveRegenBonus = (leaders.size * 0.85f) + (totalLeaderAura * 2.5f)

        spawnFriendlyFormation()
        spawnEnemyGroup(mission.initialEnemies, initial = true)
        totalEnemyCount += mission.waves.sumOf { wave -> wave.units.values.sum() }
    }

    private fun spawnFriendlyFormation() {
        val squadsOnly = squadRuntimes.filter { it.spec.template.category == UnitCategory.SQUAD }
        val leadersOnly = squadRuntimes.filter { it.spec.template.category == UnitCategory.LEADER }

        squadsOnly.forEachIndexed { idx, runtime ->
            val count = runtime.spec.template.squadSize
            val baseLineY = when (runtime.spec.template.formationLine) {
                FormationLine.VANGUARD -> 0.30f
                FormationLine.CENTER -> 0.23f
                FormationLine.FLANK -> 0.27f
                FormationLine.REAR_SUPPORT -> 0.14f
                FormationLine.COMMAND -> 0.18f
            }
            val laneCenter = when (squadsOnly.size) {
                1 -> 0f
                else -> {
                    val t = idx.toFloat() / (squadsOnly.size - 1).coerceAtLeast(1)
                    -0.58f + t * 1.16f
                }
            }
            for (m in 0 until count) {
                val spreadX = if (count == 1) 0f else (-0.075f + (m.toFloat() / (count - 1)) * 0.15f)
                val spreadY = (m % 2) * 0.035f
                val rx = laneCenter + spreadX
                val ry = baseLineY + spreadY
                friendlies += MutableTrooper(
                    id = "f_${runtime.spec.unitId}_$m",
                    squadRuntime = runtime,
                    relX = rx,
                    relY = ry,
                    x = rx,
                    y = ry,
                    hp = runtime.spec.stats.maxHp,
                    maxHp = runtime.spec.stats.maxHp,
                    shield = runtime.spec.stats.maxShield,
                    maxShield = runtime.spec.stats.maxShield,
                    attackTimer = rng.nextFloat() * 0.4f,
                    stridePhase = rng.nextFloat() * 6.28f,
                )
            }
        }

        leadersOnly.forEachIndexed { idx, runtime ->
            val rx = if (leadersOnly.size == 1) 0f else if (idx == 0) -0.18f else 0.18f
            val ry = if (runtime.spec.template.isMeleeCapable) 0.34f else 0.20f
            friendlies += MutableTrooper(
                id = "l_${runtime.spec.unitId}",
                squadRuntime = runtime,
                relX = rx,
                relY = ry,
                x = rx,
                y = ry,
                hp = runtime.spec.stats.maxHp,
                maxHp = runtime.spec.stats.maxHp,
                shield = runtime.spec.stats.maxShield,
                maxShield = runtime.spec.stats.maxShield,
                attackTimer = 0.2f,
            )
        }
    }

    private fun spawnEnemyGroup(counts: Map<EnemyUnitType, Int>, initial: Boolean) {
        val levelScale = 1f + (mission.recommendedLevel - 1) * 0.13f
        val list = counts.entries.flatMap { (type, n) -> List(n) { type } }
        totalEnemyCount += list.size

        list.forEachIndexed { idx, type ->
            val row = idx / 5
            val col = idx % 5
            val spreadX = -0.62f + col * 0.31f + (rng.nextFloat() - 0.5f) * 0.08f
            val baseY = if (initial) 0.72f + row * 0.09f else 0.96f + row * 0.06f
            val hp = type.baseHp * levelScale
            val shield = type.baseShield * levelScale
            val dmg = type.baseDamage * (1f + (mission.recommendedLevel - 1) * 0.09f)
            if (type == EnemyUnitType.COMMANDER_TACTICAL) {
                commanderWasSpawned = true
            }
            enemies += MutableEnemy(
                id = "e_${entitySeq++}",
                type = type,
                x = spreadX.coerceIn(-0.88f, 0.88f),
                y = baseY,
                hp = hp,
                maxHp = hp,
                shield = shield,
                maxShield = shield,
                damage = dmg,
                attackInterval = type.attackInterval,
                range = type.range,
                speed = type.speed,
                attackTimer = 0.5f + rng.nextFloat() * 0.7f,
                flankSide = if (col < 2) -1f else 1f,
            )
        }
    }

    fun setFormationLateralTarget(deltaXNormalized: Float) {
        targetFormationOffsetX = (targetFormationOffsetX + deltaXNormalized).coerceIn(-0.55f, 0.55f)
    }

    fun setAbsoluteFormationTarget(x: Float) {
        targetFormationOffsetX = x.coerceIn(-0.55f, 0.55f)
    }

    fun selectSquad(unitId: String?) {
        selectedSquadId = unitId
    }

    fun focusEnemyNear(worldX: Float, worldY: Float) {
        val nearest = enemies.filter { it.alive }
            .minByOrNull { hypot(it.x - worldX, it.y - worldY) }
        if (nearest != null && hypot(nearest.x - worldX, nearest.y - worldY) < 0.22f) {
            priorityEnemyId = nearest.id
            setAlert("FOCUS TARGET: ${nearest.type.displayName.uppercase()}")
        }
    }

    fun issueOrder(order: TacticalOrder) {
        if (phase != CombatPhase.ACTIVE) return
        val targets = if (selectedSquadId == null) {
            squadRuntimes
        } else {
            squadRuntimes.filter { it.spec.unitId == selectedSquadId }
        }
        targets.forEach { runtime ->
            if (runtime.order != order) {
                runtime.order = order
                if (order == TacticalOrder.FLANK) {
                    runtime.supportScore += 4f
                }
            }
        }
        val scopeLabel = selectedSquadId?.let { id ->
            squadRuntimes.firstOrNull { it.spec.unitId == id }?.spec?.template?.name ?: "SQUAD"
        } ?: "ALL SQUADS"
        setAlert("$scopeLabel: ${order.label}")
    }

    fun triggerStrategicCommand(command: StrategicCommand) {
        if (phase != CombatPhase.ACTIVE) return
        if (commandReserve < command.cost) {
            setAlert("INSUFFICIENT COMMAND RESERVE")
            return
        }
        commandReserve -= command.cost
        when (command) {
            StrategicCommand.DEFENSIVE_WALL -> {
                defensiveWallSec = 5.5f
                friendlies.filter { it.alive }.forEach { trooper ->
                    if (trooper.maxShield > 0f) {
                        trooper.shield = (trooper.shield + trooper.maxShield * 0.35f).coerceAtMost(trooper.maxShield)
                    }
                    trooper.squadRuntime.supportScore += 6f
                    trooper.squadRuntime.ultimateCharge = (trooper.squadRuntime.ultimateCharge + 8f).coerceAtMost(100f)
                }
                setAlert("DEFENSIVE WALL ACTIVE (-40% DMG)")
            }
            StrategicCommand.PRECISION_VOLLEY -> {
                precisionVolleySec = 5.5f
                squadRuntimes.forEach {
                    it.supportScore += 5f
                    it.ultimateCharge = (it.ultimateCharge + 8f).coerceAtMost(100f)
                }
                setAlert("PRECISION VOLLEY SURGE")
            }
            StrategicCommand.GUNSHIP_STRIKE -> {
                gunshipFlyoverSec = 0f
                screenShake = 0.65f
                val strikeDmg = 68f + orbitalWingRank * 18f
                val aliveEnemies = enemies.filter { it.alive }
                val targetY = aliveEnemies.minOfOrNull { it.y } ?: 0.58f
                slashes += MutableSlash(x = 0f, y = targetY, radius = 0.9f, duration = 0.65f, isJedi = false, isGunship = true)
                aliveEnemies.forEach { enemy ->
                    if (abs(enemy.y - targetY) < 0.25f) {
                        applyDamageToEnemy(enemy, strikeDmg, armorPen = 0.45f, sourceSquad = squadRuntimes.firstOrNull(), isCrit = true)
                    }
                }
                setAlert("LAAT/i GUNSHIP STRAFE!")
            }
        }
    }

    fun triggerSquadActive(unitId: String) {
        if (phase != CombatPhase.ACTIVE) return
        val runtime = squadRuntimes.firstOrNull { it.spec.unitId == unitId } ?: return
        if (runtime.activeCooldown > 0f) return
        val aliveMembers = friendlies.filter { it.alive && it.squadRuntime == runtime }
        if (aliveMembers.isEmpty()) return

        val cdr = runtime.spec.stats.cooldownReduction
        runtime.activeCooldown = (runtime.activeDef.cooldownSec * (1f - cdr)).coerceAtLeast(2.5f)
        executeAbilityEffect(runtime, aliveMembers, runtime.activeDef, isUltimate = false)
        // Team ability synergy grants small ult charge to allies
        squadRuntimes.forEach { ally ->
            val bonus = if (ally == runtime) 10f else (3f + ally.spec.stats.totalAttributes.charisma * 0.04f)
            ally.ultimateCharge = (ally.ultimateCharge + bonus).coerceAtMost(100f)
        }
    }

    fun triggerSquadUltimate(unitId: String) {
        if (phase != CombatPhase.ACTIVE) return
        val runtime = squadRuntimes.firstOrNull { it.spec.unitId == unitId } ?: return
        if (runtime.ultimateCharge < 100f) return
        val aliveMembers = friendlies.filter { it.alive && it.squadRuntime == runtime }
        if (aliveMembers.isEmpty()) return

        runtime.ultimateCharge = 0f
        screenShake = 0.45f
        executeAbilityEffect(runtime, aliveMembers, runtime.spec.template.ultimate, isUltimate = true)
        setAlert("${runtime.spec.template.name.uppercase()}: ${runtime.spec.template.ultimate.name.uppercase()}!")
    }

    private fun executeAbilityEffect(
        runtime: MutableSquadRuntime,
        members: List<MutableTrooper>,
        ability: AbilityDef,
        isUltimate: Boolean,
    ) {
        val rank = if (isUltimate) runtime.spec.ultimateRank else runtime.spec.activeRank
        val statScale = when (ability.statFocus) {
            StatFocus.WISDOM -> runtime.spec.stats.totalAttributes.wisdom
            StatFocus.CONSTITUTION -> runtime.spec.stats.totalAttributes.constitution
            StatFocus.STRENGTH -> runtime.spec.stats.totalAttributes.strength
            StatFocus.CHARISMA -> runtime.spec.stats.totalAttributes.charisma
        }
        val baseDmg = runtime.spec.stats.attackDamage * ability.baseMultiplier * (1f + (rank - 1) * 0.12f) * (1f + statScale * 0.004f)
        val anchor = members.first()

        when (ability.effectKind) {
            AbilityEffectKind.RAPID_VOLLEY -> {
                val shots = if (isUltimate) 4 else 2
                members.forEach { trooper ->
                    val target = findTargetFor(trooper) ?: return@forEach
                    for (s in 0 until shots) {
                        val spread = (s - shots / 2f) * 0.04f
                        fireProjectile(trooper, target, baseDmg / shots * 1.35f, isMissile = false, isHeavy = true, spreadAngle = spread)
                    }
                }
            }
            AbilityEffectKind.CONCUSSIVE_BLAST -> {
                val target = findTargetFor(anchor)
                if (target != null) {
                    explosions += MutableExplosion(target.x, target.y, radius = if (isUltimate) 0.28f else 0.20f, duration = 0.55f, isEmp = true)
                    enemies.filter { it.alive && hypot(it.x - target.x, it.y - target.y) <= (if (isUltimate) 0.30f else 0.22f) }
                        .forEach { enemy ->
                            if (enemy.shield > 0f) {
                                enemy.shield = (enemy.shield - baseDmg * 1.6f).coerceAtLeast(0f)
                            }
                            enemy.slowTimer = 3.5f
                            applyDamageToEnemy(enemy, baseDmg * 0.9f, armorPen = 0.35f, sourceSquad = runtime, isCrit = isUltimate)
                        }
                    runtime.supportScore += 12f
                }
            }
            AbilityEffectKind.AEGIS_SHIELD -> {
                val healAmt = baseDmg * 0.65f
                friendlies.filter { it.alive }.forEach { ally ->
                    if (ally.squadRuntime == runtime || hypot(ally.x - anchor.x, ally.y - anchor.y) < 0.38f) {
                        ally.hp = (ally.hp + healAmt * 0.45f).coerceAtMost(ally.maxHp)
                        if (ally.maxShield > 0f) {
                            ally.shield = (ally.shield + healAmt).coerceAtMost(ally.maxShield)
                        }
                        floatingTexts += MutableFloatingText("+SHIELD", ally.x, ally.y + 0.04f, isFriendlyHeal = true)
                    }
                }
                runtime.damageBlocked += healAmt
                runtime.supportScore += 16f
            }
            AbilityEffectKind.PRECISION_PIERCE -> {
                val target = enemies.filter { it.alive }
                    .maxByOrNull { it.type.threatScore * 100f + it.shield }
                if (target != null) {
                    val hits = if (isUltimate) 2 else 1
                    repeat(hits) {
                        applyDamageToEnemy(target, baseDmg * 1.25f, armorPen = 0.75f, sourceSquad = runtime, isCrit = true)
                        slashes += MutableSlash(target.x, target.y, radius = 0.14f, duration = 0.3f, isJedi = false, isGunship = false)
                    }
                }
            }
            AbilityEffectKind.MISSILE_SALVO -> {
                val salvoCount = if (isUltimate) 4 else 2
                val aliveTargets = enemies.filter { it.alive }.sortedByDescending { it.type.threatScore }
                repeat(salvoCount) { idx ->
                    val target = aliveTargets.getOrNull(idx % aliveTargets.size.coerceAtLeast(1)) ?: return@repeat
                    fireProjectile(anchor, target, baseDmg * 0.85f, isMissile = true, isHeavy = true, spreadAngle = (idx - 1) * 0.05f)
                }
            }
            AbilityEffectKind.RECON_PING, AbilityEffectKind.ORBITAL_LOCK -> {
                enemies.filter { it.alive }.sortedBy { it.y }.take(if (isUltimate) 6 else 4).forEach { enemy ->
                    enemy.markedTimer = 6f
                    if (ability.effectKind == AbilityEffectKind.ORBITAL_LOCK) {
                        explosions += MutableExplosion(enemy.x, enemy.y, radius = 0.18f, duration = 0.5f, isEmp = false)
                        applyDamageToEnemy(enemy, baseDmg * 1.15f, armorPen = 0.45f, sourceSquad = runtime, isCrit = true)
                    }
                }
                commandReserve = (commandReserve + if (isUltimate) 24f else 14f).coerceAtMost(maxCommandReserve)
                runtime.supportScore += 18f
            }
            AbilityEffectKind.FLANK_SURGE -> {
                runtime.flankBuffSec = 5.5f
                runtime.supportScore += 12f
                floatingTexts += MutableFloatingText("FLANK SURGE", anchor.x, anchor.y + 0.05f, isCrit = true)
            }
            AbilityEffectKind.SABER_WAVE -> {
                slashes += MutableSlash(anchor.x, anchor.y + 0.16f, radius = if (isUltimate) 0.45f else 0.30f, duration = 0.45f, isJedi = true, isGunship = false)
                enemies.filter { it.alive && hypot(it.x - anchor.x, it.y - anchor.y) < (if (isUltimate) 0.55f else 0.40f) }
                    .forEach { enemy ->
                        enemy.y = (enemy.y + 0.12f).coerceAtMost(0.92f)
                        applyDamageToEnemy(enemy, baseDmg, armorPen = 0.55f, sourceSquad = runtime, isCrit = isUltimate)
                    }
            }
            AbilityEffectKind.COMMAND_RALLY -> {
                commandReserve = (commandReserve + if (isUltimate) 32f else 18f).coerceAtMost(maxCommandReserve)
                squadRuntimes.forEach { it.flankBuffSec = maxOf(it.flankBuffSec, 4.5f) }
                friendlies.filter { it.alive }.forEach { ally ->
                    ally.hp = (ally.hp + 18f).coerceAtMost(ally.maxHp)
                }
                runtime.supportScore += 22f
                floatingTexts += MutableFloatingText("RALLY!", anchor.x, anchor.y + 0.05f, isFriendlyHeal = true)
            }
            AbilityEffectKind.PASSIVE_BUFF -> Unit
        }
    }

    fun step(rawDt: Float): CombatSnapshot {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        if (phase != CombatPhase.ACTIVE) {
            return buildSnapshot()
        }

        elapsedSec += dt
        if (alertTimer > 0f) {
            alertTimer -= dt
            if (alertTimer <= 0f) tacticalAlert = null
        }

        // Camera & formation smoothing
        val prevX = currentFormationOffsetX
        currentFormationOffsetX += (targetFormationOffsetX - currentFormationOffsetX) * (dt * 7.5f).coerceAtMost(1f)
        val velX = (currentFormationOffsetX - prevX) / dt
        cameraSwayX += (currentFormationOffsetX * 0.35f - cameraSwayX) * (dt * 5f).coerceAtMost(1f)
        screenShake = (screenShake - dt * 2.2f).coerceAtLeast(0f)

        // Timers & Reserve regeneration
        if (defensiveWallSec > 0f) defensiveWallSec = (defensiveWallSec - dt).coerceAtLeast(0f)
        if (precisionVolleySec > 0f) precisionVolleySec = (precisionVolleySec - dt).coerceAtLeast(0f)
        if (successionDisruptSec > 0f) successionDisruptSec = (successionDisruptSec - dt).coerceAtLeast(0f)
        if (gunshipFlyoverSec >= 0f) {
            gunshipFlyoverSec += dt * 1.2f
            if (gunshipFlyoverSec > 1.2f) gunshipFlyoverSec = -1f
        }

        val reconBonus = squadRuntimes.count {
            it.spec.template.role == UnitRole.ARF_RECON && friendlies.any { f -> f.alive && f.squadRuntime == it }
        } * 0.9f
        commandReserve = (commandReserve + (5.2f + leadershipReserveRegenBonus + reconBonus) * dt).coerceAtMost(maxCommandReserve)

        squadRuntimes.forEach { runtime ->
            if (runtime.activeCooldown > 0f) runtime.activeCooldown = (runtime.activeCooldown - dt).coerceAtLeast(0f)
            if (runtime.flankBuffSec > 0f) runtime.flankBuffSec = (runtime.flankBuffSec - dt).coerceAtLeast(0f)
        }

        // Spawn scheduled waves
        while (nextWaveIdx < mission.waves.size && elapsedSec >= mission.waves[nextWaveIdx].triggerTimeSec) {
            spawnEnemyGroup(mission.waves[nextWaveIdx].units, initial = false)
            setAlert("INCOMING ENEMY WAVE ${nextWaveIdx + 1}!")
            nextWaveIdx++
        }

        // Adaptive Enemy AI evaluation
        tacticEvalTimer -= dt
        if (tacticEvalTimer <= 0f) {
            tacticEvalTimer = 2.5f
            evaluateEnemyAi()
        }

        // Update Friendlies
        updateFriendlies(dt, velX)

        // Update Enemies
        updateEnemies(dt)

        // Update Projectiles & Visuals
        updateProjectiles(dt)
        updateEffects(dt)

        // Check Victory / Defeat
        val aliveFriendlies = friendlies.count { it.alive }
        val aliveEnemies = enemies.count { it.alive }
        if (aliveFriendlies == 0) {
            finishBattle(victory = false)
        } else if (aliveEnemies == 0 && nextWaveIdx >= mission.waves.size) {
            finishBattle(victory = true)
        }

        return buildSnapshot()
    }

    private fun evaluateEnemyAi() {
        val cmdAlive = enemies.any { it.alive && it.type == EnemyUnitType.COMMANDER_TACTICAL }
        if (successionDisruptSec > 0f) {
            enemyTactic = EnemyTacticMode.SUCCESSION_DISRUPTED
            return
        }
        if (commanderWasSpawned && !cmdAlive && !commanderDefeated) {
            commanderDefeated = true
            successionDisruptSec = 4.5f
            enemyTactic = EnemyTacticMode.SUCCESSION_DISRUPTED
            setAlert("ENEMY COMMANDER DOWN! DROID COORDINATION DISRUPTED")
            return
        }

        enemyTactic = when {
            abs(currentFormationOffsetX) > 0.25f && commanderDef.personality == EnemyCommanderPersonality.FLANK_ASSAULT ->
                EnemyTacticMode.FLANK_PINCER
            enemies.any { it.alive && it.type == EnemyUnitType.DROIDEKA && it.shield > 0f } ->
                EnemyTacticMode.FORTIFIED_PHALANX
            squadRuntimes.count { it.order == TacticalOrder.HOLD } >= 3 ->
                EnemyTacticMode.PRESS_ADVANTAGE
            else -> when (commanderDef.personality) {
                EnemyCommanderPersonality.FLANK_ASSAULT -> EnemyTacticMode.FLANK_PINCER
                EnemyCommanderPersonality.FORTIFIED_SIEGE -> EnemyTacticMode.FORTIFIED_PHALANX
                EnemyCommanderPersonality.ATTRITION -> EnemyTacticMode.PRESS_ADVANTAGE
                EnemyCommanderPersonality.COUNTER_STRIKE ->
                    if (precisionVolleySec > 0f) EnemyTacticMode.FORTIFIED_PHALANX else EnemyTacticMode.FLANK_PINCER
            }
        }
    }

    private fun updateFriendlies(dt: Float, lateralVel: Float) {
        val movingSpeed = abs(lateralVel)
        friendlies.forEach { trooper ->
            if (!trooper.alive) return@forEach
            if (trooper.flashTimer > 0f) trooper.flashTimer = (trooper.flashTimer - dt).coerceAtLeast(0f)

            val runtime = trooper.squadRuntime
            val orderYOffset = when (runtime.order) {
                TacticalOrder.ADVANCE -> 0.10f
                TacticalOrder.HOLD -> -0.05f
                TacticalOrder.FLANK -> 0.05f
                TacticalOrder.FOCUS -> 0.02f
            }
            val flankSpread = if (runtime.order == TacticalOrder.FLANK) {
                if (trooper.relX >= 0f) 0.14f else -0.14f
            } else 0f

            val targetX = (trooper.relX + currentFormationOffsetX + flankSpread).coerceIn(-0.92f, 0.92f)
            val targetY = (trooper.relY + orderYOffset).coerceIn(0.08f, 0.48f)
            val dx = targetX - trooper.x
            val dy = targetY - trooper.y
            trooper.x += dx * (dt * 6.0f).coerceAtMost(1f)
            trooper.y += dy * (dt * 4.5f).coerceAtMost(1f)

            if (movingSpeed > 0.05f || hypot(dx, dy) > 0.01f) {
                trooper.stridePhase += dt * 11f
            }

            // Passive shield regeneration for shielded units (Commandos / Jedi)
            if (trooper.maxShield > 0f && trooper.shield < trooper.maxShield) {
                trooper.shield = (trooper.shield + dt * 4.5f).coerceAtMost(trooper.maxShield)
            }

            // Combat engagement
            trooper.attackTimer -= dt
            val target = findTargetFor(trooper)
            if (target != null) {
                trooper.facingAngle = atan2(target.y - trooper.y, target.x - trooper.x)
                val dist = hypot(target.x - trooper.x, target.y - trooper.y)
                val effectiveRange = runtime.spec.template.attackRange + if (runtime.order == TacticalOrder.HOLD) 0.06f else 0f
                if (trooper.attackTimer <= 0f && dist <= effectiveRange + 0.25f) {
                    val fireRateMult = (if (precisionVolleySec > 0f) 1.45f else 1f) *
                        (if (runtime.flankBuffSec > 0f) 1.25f else 1f) *
                        (if (runtime.order == TacticalOrder.ADVANCE) 1.12f else 1f)
                    trooper.attackTimer = (runtime.spec.template.attackIntervalSec / fireRateMult).coerceAtLeast(0.25f)

                    if (runtime.spec.template.isMeleeCapable && dist < 0.34f) {
                        // Jedi melee saber strike
                        slashes += MutableSlash(
                            x = (trooper.x + target.x) * 0.5f,
                            y = (trooper.y + target.y) * 0.5f,
                            radius = 0.14f,
                            duration = 0.26f,
                            isJedi = true,
                            isGunship = false,
                        )
                        val dmg = runtime.spec.stats.attackDamage * leadershipDamageMult
                        applyDamageToEnemy(target, dmg, runtime.spec.stats.armorPenetration, runtime, isCrit = rng.nextFloat() < runtime.spec.stats.critChance)
                    } else {
                        val isMissile = runtime.spec.template.role == UnitRole.ANTI_ARMOR
                        val isHeavy = runtime.spec.template.role == UnitRole.HEAVY || runtime.spec.template.role == UnitRole.ARC_TROOPER
                        val dmg = runtime.spec.stats.attackDamage * leadershipDamageMult *
                            (if (runtime.order == TacticalOrder.FLANK && abs(target.x - trooper.x) > 0.12f) 1.18f else 1f)
                        fireProjectile(trooper, target, dmg, isMissile = isMissile, isHeavy = isHeavy)
                    }
                    // Role-based Ult charge generation
                    val roleCharge = when (runtime.spec.template.role) {
                        UnitRole.ARF_RECON, UnitRole.CLONE_COMMANDER, UnitRole.JEDI_GENERAL -> 5.5f
                        else -> 4.2f
                    }
                    runtime.ultimateCharge = (runtime.ultimateCharge + roleCharge).coerceAtMost(100f)
                }
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val aliveFriendlies = friendlies.filter { it.alive }
        if (aliveFriendlies.isEmpty()) return

        val disruptionFireMult = if (successionDisruptSec > 0f) 0.68f else 1f
        val formationCenterX = aliveFriendlies.map { it.x }.average().toFloat()

        enemies.forEach { enemy ->
            if (!enemy.alive) return@forEach
            if (enemy.flashTimer > 0f) enemy.flashTimer = (enemy.flashTimer - dt).coerceAtLeast(0f)
            if (enemy.slowTimer > 0f) enemy.slowTimer = (enemy.slowTimer - dt).coerceAtLeast(0f)
            if (enemy.markedTimer > 0f) enemy.markedTimer = (enemy.markedTimer - dt).coerceAtLeast(0f)

            val moveMult = if (enemy.slowTimer > 0f) 0.45f else 1f

            // Adaptive AI positioning by tactic
            val desiredX = when (enemyTactic) {
                EnemyTacticMode.FLANK_PINCER -> {
                    // Exploit the exposed side opposite to player's offset
                    val openFlank = if (formationCenterX > 0f) -0.58f else 0.58f
                    if (enemy.type == EnemyUnitType.BX_COMMANDO || enemy.flankSide * openFlank > 0f) openFlank else enemy.x
                }
                EnemyTacticMode.FORTIFIED_PHALANX -> {
                    if (enemy.type == EnemyUnitType.COMMANDER_TACTICAL) formationCenterX * 0.5f else enemy.x
                }
                else -> enemy.x
            }
            val desiredY = when {
                enemy.type == EnemyUnitType.COMMANDER_TACTICAL -> 0.72f
                enemyTactic == EnemyTacticMode.PRESS_ADVANTAGE -> 0.44f
                enemyTactic == EnemyTacticMode.FORTIFIED_PHALANX && enemy.type == EnemyUnitType.DROIDEKA -> 0.58f
                else -> 0.52f
            }

            if (enemy.y > desiredY) {
                enemy.y = (enemy.y - enemy.speed * moveMult * dt).coerceAtLeast(desiredY)
                enemy.stridePhase += dt * 8f
            }
            val dx = desiredX - enemy.x
            if (abs(dx) > 0.03f) {
                enemy.x += (if (dx > 0f) 1f else -1f) * enemy.speed * 0.85f * moveMult * dt
                enemy.stridePhase += dt * 8f
            }

            // Shield recharge for Droideka
            if (enemy.type == EnemyUnitType.DROIDEKA && enemy.shield > 0f && enemy.shield < enemy.maxShield) {
                enemy.shield = (enemy.shield + dt * 3.0f).coerceAtMost(enemy.maxShield)
            }

            val nearestFriendly = aliveFriendlies.minByOrNull { hypot(it.x - enemy.x, it.y - enemy.y) } ?: return@forEach
            enemy.facingAngle = atan2(nearestFriendly.y - enemy.y, nearestFriendly.x - enemy.x)
            val dist = hypot(nearestFriendly.x - enemy.x, nearestFriendly.y - enemy.y)

            enemy.attackTimer -= dt * disruptionFireMult
            if (enemy.attackTimer <= 0f && dist <= enemy.range + 0.22f) {
                enemy.attackTimer = enemy.attackInterval
                val vx = (nearestFriendly.x - enemy.x) / dist.coerceAtLeast(0.01f) * 0.95f
                val vy = (nearestFriendly.y - enemy.y) / dist.coerceAtLeast(0.01f) * 0.95f
                projectiles += MutableProjectile(
                    x = enemy.x,
                    y = enemy.y,
                    vx = vx,
                    vy = vy,
                    damage = enemy.damage,
                    armorPen = 0.05f,
                    isFriendly = false,
                    isMissile = false,
                    isHeavy = enemy.type == EnemyUnitType.B2_SUPER || enemy.type == EnemyUnitType.DROIDEKA,
                    splashRadius = 0f,
                    sourceSquad = null,
                )
            }
        }
    }

    private fun findTargetFor(trooper: MutableTrooper): MutableEnemy? {
        val alive = enemies.filter { it.alive }
        if (alive.isEmpty()) return null
        val priority = priorityEnemyId?.let { id -> alive.firstOrNull { it.id == id } }
        if (priority != null && trooper.squadRuntime.order == TacticalOrder.FOCUS) return priority

        return when (trooper.squadRuntime.spec.template.role) {
            UnitRole.SNIPER, UnitRole.ANTI_ARMOR ->
                alive.maxByOrNull { it.type.threatScore * 10f - hypot(it.x - trooper.x, it.y - trooper.y) }
            else ->
                alive.minByOrNull { hypot(it.x - trooper.x, it.y - trooper.y) }
        }
    }

    private fun fireProjectile(
        trooper: MutableTrooper,
        target: MutableEnemy,
        damage: Float,
        isMissile: Boolean,
        isHeavy: Boolean,
        spreadAngle: Float = 0f,
    ) {
        val baseAngle = atan2(target.y - trooper.y, target.x - trooper.x) + spreadAngle
        val speed = trooper.squadRuntime.spec.template.projectileSpeed
        projectiles += MutableProjectile(
            x = trooper.x,
            y = trooper.y,
            vx = cos(baseAngle) * speed,
            vy = sin(baseAngle) * speed,
            damage = damage,
            armorPen = trooper.squadRuntime.spec.stats.armorPenetration,
            isFriendly = true,
            isMissile = isMissile,
            isHeavy = isHeavy,
            splashRadius = if (isMissile) 0.14f else 0f,
            sourceSquad = trooper.squadRuntime,
        )
    }

    private fun updateProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.lifeSec -= dt
            if (p.lifeSec <= 0f || p.x < -1.2f || p.x > 1.2f || p.y < -0.1f || p.y > 1.2f) {
                iter.remove()
                continue
            }

            if (p.isFriendly) {
                val hit = enemies.firstOrNull { it.alive && hypot(it.x - p.x, it.y - p.y) < 0.065f }
                if (hit != null) {
                    val src = p.sourceSquad
                    val critChance = ((src?.spec?.stats?.critChance ?: 0.1f) +
                        intelBonusAccuracy +
                        (if (precisionVolleySec > 0f) 0.25f else 0f) +
                        (if (hit.markedTimer > 0f) 0.20f else 0f)).coerceAtMost(0.85f)
                    val isCrit = rng.nextFloat() < critChance
                    if (p.splashRadius > 0f) {
                        explosions += MutableExplosion(hit.x, hit.y, p.splashRadius, duration = 0.42f, isEmp = false)
                        enemies.filter { it.alive && hypot(it.x - hit.x, it.y - hit.y) <= p.splashRadius }
                            .forEach { splashTarget ->
                                applyDamageToEnemy(splashTarget, p.damage, p.armorPen, src, isCrit)
                            }
                    } else {
                        applyDamageToEnemy(hit, p.damage, p.armorPen, src, isCrit)
                    }
                    iter.remove()
                }
            } else {
                val hit = friendlies.firstOrNull { it.alive && hypot(it.x - p.x, it.y - p.y) < 0.06f }
                if (hit != null) {
                    applyDamageToFriendly(hit, p.damage)
                    iter.remove()
                }
            }
        }
    }

    private fun applyDamageToEnemy(
        enemy: MutableEnemy,
        rawDamage: Float,
        armorPen: Float,
        sourceSquad: MutableSquadRuntime?,
        isCrit: Boolean,
    ) {
        if (!enemy.alive) return
        val finalDmg = rawDamage * (if (isCrit) 1.55f else 1f) * (if (enemy.markedTimer > 0f) 1.18f else 1f)
        var remaining = finalDmg
        if (enemy.shield > 0f) {
            val shieldBypass = remaining * (armorPen * 0.4f)
            val absorbed = (remaining - shieldBypass).coerceAtMost(enemy.shield)
            enemy.shield -= absorbed
            remaining = (remaining - absorbed).coerceAtLeast(shieldBypass)
        }
        enemy.hp = (enemy.hp - remaining).coerceAtLeast(0f)
        enemy.flashTimer = 0.12f

        if (sourceSquad != null) {
            sourceSquad.damageDealt += finalDmg
            if (!enemy.alive) {
                sourceSquad.kills += 1
                sourceSquad.ultimateCharge = (sourceSquad.ultimateCharge + 10f).coerceAtMost(100f)
            }
        }
        floatingTexts += MutableFloatingText(
            text = if (isCrit) "${finalDmg.toInt()}!" else "${finalDmg.toInt()}",
            x = enemy.x + (rng.nextFloat() - 0.5f) * 0.04f,
            y = enemy.y + 0.03f,
            isCrit = isCrit,
        )
    }

    private fun applyDamageToFriendly(trooper: MutableTrooper, rawDamage: Float) {
        if (!trooper.alive) return
        // Jedi deflection chance
        if (trooper.squadRuntime.spec.template.isMeleeCapable && rng.nextFloat() < 0.35f) {
            trooper.squadRuntime.damageBlocked += rawDamage
            trooper.squadRuntime.ultimateCharge = (trooper.squadRuntime.ultimateCharge + 5f).coerceAtMost(100f)
            floatingTexts += MutableFloatingText("DEFLECT", trooper.x, trooper.y + 0.04f, isFriendlyHeal = true)
            return
        }
        var dmg = rawDamage
        if (defensiveWallSec > 0f) {
            val mitigated = dmg * 0.40f
            dmg -= mitigated
            trooper.squadRuntime.damageBlocked += mitigated
        }
        if (trooper.squadRuntime.order == TacticalOrder.HOLD) {
            val mitigated = dmg * 0.20f
            dmg -= mitigated
            trooper.squadRuntime.damageBlocked += mitigated
        }
        if (trooper.shield > 0f) {
            val absorbed = dmg.coerceAtMost(trooper.shield)
            trooper.shield -= absorbed
            dmg -= absorbed
            trooper.squadRuntime.damageBlocked += absorbed
        }
        trooper.hp = (trooper.hp - dmg).coerceAtLeast(0f)
        trooper.flashTimer = 0.14f
        trooper.squadRuntime.ultimateCharge = (trooper.squadRuntime.ultimateCharge + 3.5f).coerceAtMost(100f)
    }

    private fun updateEffects(dt: Float) {
        slashes.removeAll { s ->
            s.elapsed += dt
            s.elapsed >= s.duration
        }
        explosions.removeAll { e ->
            e.elapsed += dt
            e.elapsed >= e.duration
        }
        floatingTexts.removeAll { t ->
            t.elapsed += dt
            t.y += dt * 0.08f
            t.elapsed >= t.duration
        }
    }

    private fun finishBattle(victory: Boolean) {
        phase = if (victory) CombatPhase.VICTORY else CombatPhase.DEFEAT
        val aliveRatio = friendlies.count { it.alive }.toFloat() / friendlies.size.coerceAtLeast(1)
        val stars = when {
            !victory -> 0
            aliveRatio >= 0.80f && elapsedSec <= mission.durationGoalSec -> 3
            aliveRatio >= 0.50f -> 2
            else -> 1
        }
        val credits = if (victory) mission.rewardCredits + stars * 25 else (mission.rewardCredits * 0.35f).toInt()
        val salvage = if (victory) mission.rewardSalvage + stars * 8 else (mission.rewardSalvage * 0.30f).toInt()

        // Hybrid XP Distribution: Shared participation + Individual role contribution
        val participationXp = if (victory) (mission.baseXpReward * 0.55f).toInt() else (mission.baseXpReward * 0.25f).toInt()
        val contributionPool = if (victory) (mission.baseXpReward * 0.45f) else (mission.baseXpReward * 0.15f)
        val scores = squadRuntimes.map { runtime ->
            val rawScore = runtime.damageDealt * 0.25f +
                runtime.damageBlocked * 0.45f +
                runtime.supportScore * 3.5f +
                runtime.kills * 14f +
                10f
            runtime to rawScore
        }
        val totalScore = scores.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(1f)
        val contributions = scores.map { (runtime, score) ->
            val bonusXp = ((score / totalScore) * contributionPool * squadRuntimes.size * 0.45f).toInt()
            UnitContributionSummary(
                unitId = runtime.spec.unitId,
                unitName = runtime.spec.template.name,
                role = runtime.spec.template.role,
                damageDealt = runtime.damageDealt.toInt(),
                damageBlocked = runtime.damageBlocked.toInt(),
                supportAndReconScore = runtime.supportScore.toInt(),
                kills = runtime.kills,
                participationXp = participationXp,
                contributionXp = bonusXp,
                totalXp = participationXp + bonusXp,
            )
        }

        outcome = CombatOutcomeSummary(
            victory = victory,
            stars = stars,
            durationSec = elapsedSec.toInt().coerceAtLeast(1),
            creditsEarned = credits,
            salvageEarned = salvage,
            commanderDefeated = commanderDefeated || victory,
            finalEnemyTactic = enemyTactic,
            unitContributions = contributions,
        )
    }

    private fun setAlert(message: String) {
        tacticalAlert = message
        alertTimer = 2.6f
    }

    fun buildSnapshot(): CombatSnapshot {
        val squadHuds = squadRuntimes.map { runtime ->
            val members = friendlies.filter { it.squadRuntime == runtime }
            val aliveCount = members.count { it.alive }
            val hpSum = members.sumOf { it.hp.toDouble() }.toFloat()
            val maxHpSum = members.sumOf { it.maxHp.toDouble() }.toFloat().coerceAtLeast(1f)
            val shSum = members.sumOf { it.shield.toDouble() }.toFloat()
            val maxShSum = members.sumOf { it.maxShield.toDouble() }.toFloat()
            val cdr = runtime.spec.stats.cooldownReduction
            SquadHudState(
                unitId = runtime.spec.unitId,
                label = runtime.spec.template.name,
                roleCode = runtime.spec.template.role.shortCode,
                isLeader = runtime.spec.template.category == UnitCategory.LEADER,
                aliveCount = aliveCount,
                totalCount = members.size,
                hpFraction = (hpSum / maxHpSum).coerceIn(0f, 1f),
                shieldFraction = if (maxShSum > 0f) (shSum / maxShSum).coerceIn(0f, 1f) else 0f,
                currentOrder = runtime.order,
                activeName = runtime.activeDef.name,
                activeCooldown = runtime.activeCooldown,
                activeMaxCooldown = (runtime.activeDef.cooldownSec * (1f - cdr)).coerceAtLeast(2.5f),
                ultimateName = runtime.spec.template.ultimate.name,
                ultimateCharge = runtime.ultimateCharge,
            )
        }

        val unitVisuals = buildList {
            friendlies.filter { it.alive }.forEach { t ->
                add(
                    CombatUnitVisual(
                        id = t.id,
                        squadUnitId = t.squadRuntime.spec.unitId,
                        isFriendly = true,
                        isLeader = t.squadRuntime.spec.template.category == UnitCategory.LEADER,
                        isEnemyCommander = false,
                        silhouette = t.squadRuntime.spec.template.silhouette,
                        enemyType = null,
                        role = t.squadRuntime.spec.template.role,
                        x = t.x,
                        y = t.y,
                        hpFraction = (t.hp / t.maxHp).coerceIn(0f, 1f),
                        shieldFraction = if (t.maxShield > 0f) (t.shield / t.maxShield).coerceIn(0f, 1f) else 0f,
                        facingAngle = t.facingAngle,
                        stridePhase = t.stridePhase,
                        flashTimer = t.flashTimer,
                        isFocusedTarget = false,
                    )
                )
            }
            enemies.filter { it.alive }.forEach { e ->
                add(
                    CombatUnitVisual(
                        id = e.id,
                        squadUnitId = e.id,
                        isFriendly = false,
                        isLeader = false,
                        isEnemyCommander = e.type == EnemyUnitType.COMMANDER_TACTICAL,
                        silhouette = SilhouetteStyle.PHASE1_INFANTRY,
                        enemyType = e.type,
                        role = null,
                        x = e.x,
                        y = e.y,
                        hpFraction = (e.hp / e.maxHp).coerceIn(0f, 1f),
                        shieldFraction = if (e.maxShield > 0f) (e.shield / e.maxShield).coerceIn(0f, 1f) else 0f,
                        facingAngle = e.facingAngle,
                        stridePhase = e.stridePhase,
                        flashTimer = e.flashTimer,
                        isFocusedTarget = e.id == priorityEnemyId,
                    )
                )
            }
        }

        return CombatSnapshot(
            mission = mission,
            phase = phase,
            elapsedSec = elapsedSec,
            formationOffsetX = currentFormationOffsetX,
            cameraSwayX = cameraSwayX,
            screenShake = screenShake,
            commandReserve = commandReserve,
            maxCommandReserve = maxCommandReserve,
            gunshipFlyoverProgress = gunshipFlyoverSec,
            selectedSquadId = selectedSquadId,
            enemyTactic = enemyTactic,
            enemyCommanderPersonality = commanderDef.personality,
            enemyCommanderAlive = enemies.any { it.alive && it.type == EnemyUnitType.COMMANDER_TACTICAL },
            wavesSpawned = nextWaveIdx,
            totalWaves = mission.waves.size,
            friendlyAliveCount = friendlies.count { it.alive },
            friendlyTotalCount = friendlies.size,
            enemyAliveCount = enemies.count { it.alive },
            enemyTotalCount = enemies.size,
            defensiveWallActiveSec = defensiveWallSec,
            precisionVolleyActiveSec = precisionVolleySec,
            squadHudStates = squadHuds,
            units = unitVisuals,
            projectiles = projectiles.map {
                CombatProjectileVisual(it.x, it.y, it.vx, it.vy, it.isFriendly, it.isMissile, it.isHeavy)
            },
            slashes = slashes.map {
                CombatSlashVisual(it.x, it.y, it.radius, (it.elapsed / it.duration).coerceIn(0f, 1f), it.isJedi, it.isGunship)
            },
            explosions = explosions.map {
                CombatExplosionVisual(it.x, it.y, it.radius, (it.elapsed / it.duration).coerceIn(0f, 1f), it.isEmp)
            },
            floatingTexts = floatingTexts.map {
                FloatingTextVisual(it.text, it.x, it.y, (it.elapsed / it.duration).coerceIn(0f, 1f), it.isCrit, it.isFriendlyHeal)
            },
            tacticalAlert = tacticalAlert,
            outcome = outcome,
        )
    }
}
