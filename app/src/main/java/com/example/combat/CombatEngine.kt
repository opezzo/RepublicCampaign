package com.example.combat

import com.example.domain.AbilityEffectKind
import com.example.domain.CampaignCatalog
import com.example.domain.EnemyUnitType
import com.example.domain.MissionDef
import com.example.domain.ObjectiveType
import com.example.domain.UnitCategory
import com.example.domain.UnitRole
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Decoupled vertical five-lane tug-of-war real-time command simulation engine.
 * Preserves all existing units, leaders, attributes (WIS/CON/STR/CHA), abilities,
 * passives, equipment scaling, adaptive enemy AI, and campaign progression rewards.
 */
class CombatEngine(
    private val mission: MissionDef,
    private val deployedSquads: List<DeployedSquadSpec>,
    private val orbitalWingRank: Int,
    private val intelBonusAccuracy: Float,
    private val random: Random = Random(mission.id.hashCode() + deployedSquads.size * 37),
) {
    private val commanderDef = CampaignCatalog.commanderById(mission.commanderId)
    private val objectiveConfig = mission.objectiveConfig
    private val enemyAI = EnemyLaneAI(mission, commanderDef.personality, random)

    private val lanes = List(LANE_COUNT) { LaneRuntime(it) }
    private val squadRuntimes = mutableListOf<SquadRuntime>()
    private val troopers = mutableListOf<TrooperRuntime>()
    private val enemies = mutableListOf<EnemyRuntime>()
    private val structures = mutableListOf<StructureRuntime>()
    private val projectiles = mutableListOf<ProjectileRuntime>()
    private val slashes = mutableListOf<SlashRuntime>()
    private val explosions = mutableListOf<ExplosionRuntime>()
    private val floatingTexts = mutableListOf<FloatingTextRuntime>()

    private var phase: CombatPhase = CombatPhase.ACTIVE
    private var elapsedSec: Float = 0f
    private var holdObjectiveProgressSec: Float = 0f
    private var wavesSpawned: Int = 0
    private var nextEntitySeq: Int = 1

    // Separate, distinct regenerating battlefield resources
    private val maxDeploymentResource: Float = 100f
    private var deploymentResource: Float = 62f
    private val maxCommandReserve: Float = 100f
    private var commandReserve: Float = 60f

    private var selectedSquadId: String? = null
    private var selectedLaneIndex: Int = 2
    private var focusedTargetId: String? = null

    private var defensiveWallActiveSec: Float = 0f
    private var precisionVolleyActiveSec: Float = 0f
    private var gunshipFlyoverProgress: Float = -1f
    private var screenShake: Float = 0f
    private var tacticalAlert: String? = null
    private var alertTimer: Float = 0f
    private var outcome: CombatOutcomeSummary? = null

    private lateinit var enemyBase: StructureRuntime
    private lateinit var republicBase: StructureRuntime
    private var convoyUnit: StructureRuntime? = null

    private var enemyCommanderSpawned: Boolean = false
    private var enemyCommanderAlive: Boolean = true
    private var enemyCommanderDefeatedOnce: Boolean = false
    private var initialEnemyCount: Int = 0

    init {
        initializeSquads()
        initializeStructures()
        spawnInitialEnemyPickets()
        selectedSquadId = squadRuntimes.firstOrNull()?.spec?.unitId
        recalculateLaneMetrics(0f)
    }

    private fun initializeSquads() {
        val limited = deployedSquads
            .filter { it.template.category == UnitCategory.SQUAD }.take(6) +
            deployedSquads.filter { it.template.category == UnitCategory.LEADER }.take(2)
        for (spec in limited) {
            val activeDef = spec.template.activeOptions.firstOrNull { it.id == spec.activeId }
                ?: spec.template.activeOptions.first()
            val maxCd = (activeDef.cooldownSec * (1f - spec.stats.cooldownReduction)).coerceAtLeast(3.0f)
            squadRuntimes.add(
                SquadRuntime(
                    spec = spec,
                    order = TacticalOrder.ADVANCE,
                    status = SquadDeployStatus.READY,
                    activeMaxCooldown = maxCd,
                ),
            )
        }
    }

    private fun initializeStructures() {
        enemyBase = StructureRuntime(
            id = "struct_enemy_base",
            kind = DefensiveStructureKind.COMMAND_BASE,
            laneIndex = 2,
            isFriendly = false,
            x = 0.50f,
            y = 0.94f,
            maxHp = objectiveConfig.enemyBaseHp,
            hp = objectiveConfig.enemyBaseHp,
        )
        republicBase = StructureRuntime(
            id = "struct_republic_base",
            kind = DefensiveStructureKind.REPUBLIC_BASE,
            laneIndex = 2,
            isFriendly = true,
            x = 0.50f,
            y = 0.06f,
            maxHp = objectiveConfig.republicBaseHp,
            hp = objectiveConfig.republicBaseHp,
        )
        structures.add(enemyBase)
        structures.add(republicBase)

        // Shield Generators guarding specified lanes
        val genLanes = when (objectiveConfig.type) {
            ObjectiveType.DESTROY_GENERATORS -> objectiveConfig.generatorLanes.ifEmpty { listOf(1, 3) }
            else -> objectiveConfig.generatorLanes
        }
        for (lane in genLanes) {
            val l = lane.coerceIn(0, LANE_COUNT - 1)
            structures.add(
                StructureRuntime(
                    id = "struct_gen_l$l",
                    kind = DefensiveStructureKind.SHIELD_GENERATOR,
                    laneIndex = l,
                    isFriendly = false,
                    x = laneCenterX(l),
                    y = 0.80f,
                    maxHp = 260f + mission.orderIndex * 40f,
                    hp = 260f + mission.orderIndex * 40f,
                    maxShield = 120f,
                    shield = 120f,
                ),
            )
        }

        // Capture Relay positions
        val relayLanes = when (objectiveConfig.type) {
            ObjectiveType.CAPTURE_AND_HOLD -> objectiveConfig.relayLanes.ifEmpty { listOf(2) }
            ObjectiveType.CAPTURE_MULTIPLE_POSITIONS -> objectiveConfig.relayLanes.ifEmpty { listOf(0, 2, 4) }
            else -> objectiveConfig.relayLanes
        }
        for (lane in relayLanes) {
            val l = lane.coerceIn(0, LANE_COUNT - 1)
            structures.add(
                StructureRuntime(
                    id = "struct_relay_l$l",
                    kind = DefensiveStructureKind.CAPTURE_RELAY,
                    laneIndex = l,
                    isFriendly = false,
                    x = laneCenterX(l),
                    y = 0.52f,
                    maxHp = 400f,
                    hp = 400f,
                    captureProgress = -1f,
                ),
            )
        }

        // Defensive lane turrets to give lanes strategic character
        val turretLanes = listOf(0, 4).filter { it !in genLanes }
        for (lane in turretLanes) {
            structures.add(
                StructureRuntime(
                    id = "struct_turret_l$lane",
                    kind = DefensiveStructureKind.TURRET_NEST,
                    laneIndex = lane,
                    isFriendly = false,
                    x = laneCenterX(lane),
                    y = 0.74f,
                    maxHp = 190f + mission.orderIndex * 30f,
                    hp = 190f + mission.orderIndex * 30f,
                ),
            )
        }

        if (objectiveConfig.type == ObjectiveType.ESCORT_CONVOY) {
            val lane = objectiveConfig.escortLane.coerceIn(0, LANE_COUNT - 1)
            val convoy = StructureRuntime(
                id = "struct_escort_convoy",
                kind = DefensiveStructureKind.ESCORT_CONVOY,
                laneIndex = lane,
                isFriendly = true,
                x = laneCenterX(lane),
                y = 0.14f,
                maxHp = 520f + mission.recommendedLevel * 22f,
                hp = 520f + mission.recommendedLevel * 22f,
                maxShield = 120f,
                shield = 120f,
            )
            convoyUnit = convoy
            structures.add(convoy)
        }
    }

    private fun spawnInitialEnemyPickets() {
        var laneCursor = 0
        for ((type, count) in mission.initialEnemies) {
            repeat(count.coerceAtMost(2)) {
                val lane = laneCursor % LANE_COUNT
                spawnEnemyUnit(type, lane, yPos = 0.70f + (lane % 2) * 0.06f)
                laneCursor++
            }
        }
        initialEnemyCount = enemies.size
        // Ensure ELIMINATE_COMMANDER missions always have the commander clearly on-field quickly
        if (objectiveConfig.type == ObjectiveType.ELIMINATE_COMMANDER) {
            enemyCommanderSpawned = true
            spawnEnemyUnit(EnemyUnitType.COMMANDER_TACTICAL, 2, yPos = 0.80f)
        }
    }

    private fun spawnEnemyUnit(type: EnemyUnitType, laneIndex: Int, yPos: Float): EnemyRuntime {
        val lane = laneIndex.coerceIn(0, LANE_COUNT - 1)
        val levelScale = 1f + (mission.recommendedLevel - 1) * 0.045f
        val jitterX = (random.nextFloat() - 0.5f) * 0.055f
        val id = "enemy_${type.name}_${nextEntitySeq++}"
        val enemy = EnemyRuntime(
            id = id,
            type = type,
            laneIndex = lane,
            x = (laneCenterX(lane) + jitterX).coerceIn(0.05f, 0.95f),
            y = yPos.coerceIn(0.10f, 0.92f),
            maxHp = type.baseHp * levelScale,
            hp = type.baseHp * levelScale,
            maxShield = type.baseShield * levelScale,
            shield = type.baseShield * levelScale,
        )
        enemies.add(enemy)
        if (type == EnemyUnitType.COMMANDER_TACTICAL) {
            enemyCommanderSpawned = true
            enemyCommanderAlive = true
            setAlert("${commanderDef.name.uppercase()} ENTERED LANE ${lane + 1}!")
        }
        return enemy
    }

    // ──────────────────────── PUBLIC PLAYER COMMAND API ────────────────────────

    fun selectSquad(unitId: String) {
        if (squadRuntimes.any { it.spec.unitId == unitId }) {
            selectedSquadId = unitId
        }
    }

    fun selectLane(laneIndex: Int) {
        selectedLaneIndex = laneIndex.coerceIn(0, LANE_COUNT - 1)
    }

    /**
     * Deploys a READY squad into the chosen vertical lane (0..4), spending Deployment Resources.
     * Enforces resource limits, duplicate prevention, and squad readiness safeguards.
     */
    fun deploySquadToLane(unitId: String, laneIndex: Int): Boolean {
        if (phase != CombatPhase.ACTIVE) return false
        val lane = laneIndex.coerceIn(0, LANE_COUNT - 1)
        val runtime = squadRuntimes.firstOrNull { it.spec.unitId == unitId } ?: return false
        if (runtime.status != SquadDeployStatus.READY) {
            val statusNote = when (runtime.status) {
                SquadDeployStatus.COOLDOWN -> "REINFORCING (${runtime.redeployCooldownSec.roundToInt()}s)"
                SquadDeployStatus.TRANSFERRING -> "TRANSFERRING"
                SquadDeployStatus.DEPLOYED -> "ALREADY DEPLOYED"
                SquadDeployStatus.READY -> ""
            }
            if (statusNote.isNotEmpty()) setAlert("${runtime.spec.template.callsign.uppercase()} $statusNote")
            return false
        }
        if (deploymentResource < runtime.deployCost) {
            setAlert("NEED ${runtime.deployCost} DEPLOY RES")
            return false
        }

        deploymentResource -= runtime.deployCost
        runtime.status = SquadDeployStatus.DEPLOYED
        runtime.assignedLane = lane
        runtime.transferringFromLane = null
        runtime.transferringToLane = null
        runtime.transferElapsedSec = 0f
        runtime.activeCooldown = 0f
        selectedSquadId = unitId
        selectedLaneIndex = lane

        // Clean up any stale entries belonging to this squad before spawning fresh troopers
        troopers.removeAll { it.squadRuntime.spec.unitId == unitId }

        val count = runtime.spec.template.squadSize.coerceAtLeast(1)
        val baseX = laneCenterX(lane)
        val baseY = 0.14f
        for (i in 0 until count) {
            val (ox, oy) = squadFormationOffset(i, count)
            troopers.add(
                TrooperRuntime(
                    id = "${unitId}_m$i",
                    squadRuntime = runtime,
                    memberIndex = i,
                    laneIndex = lane,
                    x = (baseX + ox).coerceIn(0.04f, 0.96f),
                    y = (baseY + oy).coerceIn(0.08f, 0.22f),
                    maxHp = runtime.spec.stats.maxHp,
                    hp = runtime.spec.stats.maxHp,
                    maxShield = runtime.spec.stats.maxShield,
                    shield = runtime.spec.stats.maxShield,
                ),
            )
        }
        runtime.activeCount = count
        addFloatingText("DEPLOY L${lane + 1}", baseX, baseY + 0.04f, isCrit = false, isFriendlyHeal = true)
        setAlert("${runtime.spec.template.callsign.uppercase()} DEPLOYED → LANE ${lane + 1}")
        return true
    }

    /**
     * Initiates a timed tactical lane transfer for an already-deployed squad.
     * Prevents instant teleportation and exposes moving troopers to flank pressure.
     */
    fun transferSquadToLane(unitId: String, targetLane: Int): Boolean {
        if (phase != CombatPhase.ACTIVE) return false
        val lane = targetLane.coerceIn(0, LANE_COUNT - 1)
        val runtime = squadRuntimes.firstOrNull { it.spec.unitId == unitId } ?: return false
        if (runtime.status != SquadDeployStatus.DEPLOYED) return false
        val currentLane = runtime.assignedLane ?: return false
        if (currentLane == lane) return false
        val living = troopers.filter { it.alive && it.squadRuntime.spec.unitId == unitId }
        if (living.isEmpty()) return false

        val laneDist = abs(lane - currentLane).coerceAtLeast(1)
        val duration = (laneDist * 1.45f / runtime.transferSpeedFactor).coerceIn(1.5f, 4.8f)
        val avgY = living.map { it.y }.average().toFloat().coerceIn(0.14f, 0.80f)

        runtime.status = SquadDeployStatus.TRANSFERRING
        runtime.transferringFromLane = currentLane
        runtime.transferringToLane = lane
        runtime.transferStartY = avgY
        runtime.transferTargetY = avgY.coerceIn(0.16f, 0.76f)
        runtime.transferElapsedSec = 0f
        runtime.transferDurationSec = duration
        living.forEach { it.isTransferring = true }
        selectedLaneIndex = lane
        setAlert("${runtime.spec.template.callsign.uppercase()} MOVING L${currentLane + 1} → L${lane + 1}")
        return true
    }

    /**
     * Handles a direct tap on a battlefield lane:
     * - If selected squad is READY, deploys it into that lane.
     * - If selected squad is DEPLOYED in a different lane, initiates a timed lane transfer.
     */
    fun onLaneTapped(laneIndex: Int): Boolean {
        val lane = laneIndex.coerceIn(0, LANE_COUNT - 1)
        selectedLaneIndex = lane
        val selected = squadRuntimes.firstOrNull { it.spec.unitId == selectedSquadId } ?: return false
        return when (selected.status) {
            SquadDeployStatus.READY -> deploySquadToLane(selected.spec.unitId, lane)
            SquadDeployStatus.DEPLOYED -> {
                if (selected.assignedLane != lane) transferSquadToLane(selected.spec.unitId, lane) else false
            }
            else -> false
        }
    }

    fun setFocusTarget(targetId: String?) {
        focusedTargetId = targetId
        if (targetId != null) {
            setAlert("FOCUS LOCKED")
        }
    }

    /**
     * Issues one of the four Tactical Orders to the currently selected squad (or all deployed squads).
     */
    fun issueOrder(order: TacticalOrder, applyToAll: Boolean = false) {
        if (phase != CombatPhase.ACTIVE) return
        val targets = if (applyToAll) {
            squadRuntimes.filter { it.status == SquadDeployStatus.DEPLOYED || it.status == SquadDeployStatus.TRANSFERRING }
        } else {
            listOfNotNull(squadRuntimes.firstOrNull { it.spec.unitId == selectedSquadId })
        }
        for (runtime in targets) {
            runtime.order = order
            if (order == TacticalOrder.FLANK && runtime.status == SquadDeployStatus.DEPLOYED) {
                val cur = runtime.assignedLane ?: continue
                val flankLane = chooseBestFlankLane(cur)
                if (flankLane != cur) {
                    transferSquadToLane(runtime.spec.unitId, flankLane)
                }
            } else if (order == TacticalOrder.FOCUS && focusedTargetId == null) {
                val curLane = runtime.assignedLane ?: selectedLaneIndex
                val priority = enemies.filter { it.alive && it.laneIndex == curLane }
                    .maxByOrNull { it.type.threatScore }
                    ?: structures.firstOrNull { it.alive && !it.isFriendly && it.laneIndex == curLane && it.kind != DefensiveStructureKind.CAPTURE_RELAY }
                    ?: enemies.filter { it.alive }.maxByOrNull { it.type.threatScore }
                if (priority is EnemyRuntime) focusedTargetId = priority.id
                else if (priority is StructureRuntime) focusedTargetId = priority.id
            }
        }
        setAlert("ORDER: ${order.label}")
    }

    private fun chooseBestFlankLane(currentLane: Int): Int {
        val candidates = listOf(currentLane - 1, currentLane + 1, currentLane - 2, currentLane + 2)
            .filter { it in 0 until LANE_COUNT }
        return candidates.minByOrNull { l ->
            lanes[l].enemyStrength - lanes[l].frontlineY * 40f
        } ?: currentLane
    }

    fun triggerSquadActive(unitId: String): Boolean {
        if (phase != CombatPhase.ACTIVE) return false
        val runtime = squadRuntimes.firstOrNull { it.spec.unitId == unitId } ?: return false
        if (runtime.status != SquadDeployStatus.DEPLOYED && runtime.status != SquadDeployStatus.TRANSFERRING) return false
        if (runtime.activeCooldown > 0f) return false
        val activeDef = runtime.spec.template.activeOptions.firstOrNull { it.id == runtime.spec.activeId }
            ?: runtime.spec.template.activeOptions.first()
        val living = troopers.filter { it.alive && it.squadRuntime.spec.unitId == unitId }
        if (living.isEmpty()) return false

        runtime.activeCooldown = runtime.activeMaxCooldown
        runtime.ultimateCharge = (runtime.ultimateCharge + 18f).coerceAtMost(100f)
        val lane = runtime.assignedLane ?: living.first().laneIndex
        val lead = living.first()
        val rankScale = 1f + (runtime.spec.activeRank - 1) * 0.14f

        when (activeDef.effectKind) {
            AbilityEffectKind.AEGIS_SHIELD, AbilityEffectKind.COMMAND_RALLY -> {
                runtime.buffShieldSec = 6f
                living.forEach {
                    val shieldAmt = (it.maxShield.coerceAtLeast(60f) * 0.55f + 24f) * rankScale
                    it.shield = (it.shield + shieldAmt).coerceAtMost(it.maxShield.coerceAtLeast(shieldAmt))
                    runtime.damageBlocked += shieldAmt * 0.4f
                }
                addFloatingText("SHIELD UP", lead.x, lead.y + 0.04f, isCrit = false, isFriendlyHeal = true)
            }
            AbilityEffectKind.RAPID_VOLLEY, AbilityEffectKind.FLANK_SURGE -> {
                runtime.buffRapidFireSec = 6f
                addFloatingText("RAPID FIRE!", lead.x, lead.y + 0.04f, isCrit = true, isFriendlyHeal = false)
            }
            AbilityEffectKind.RECON_PING -> {
                // EMP disables Droideka shields, Shield Generators, and Turrets in this lane
                enemies.filter { it.alive && it.laneIndex == lane }.forEach {
                    it.shield = 0f
                    it.empStunSec = 2.6f
                    runtime.supportScore += 28f
                }
                structures.filter { it.alive && !it.isFriendly && it.laneIndex == lane }.forEach {
                    it.shield = 0f
                    it.disabledSec = 4.5f
                    runtime.supportScore += 34f
                }
                explosions.add(ExplosionRuntime(laneCenterX(lane), lead.y + 0.18f, 0.12f, isEmp = true))
                addFloatingText("EMP DISRUPT", laneCenterX(lane), lead.y + 0.18f, isCrit = false, isFriendlyHeal = true)
            }
            AbilityEffectKind.PRECISION_PIERCE, AbilityEffectKind.MISSILE_SALVO,
            AbilityEffectKind.CONCUSSIVE_BLAST, AbilityEffectKind.SABER_WAVE,
            AbilityEffectKind.ORBITAL_LOCK, AbilityEffectKind.PASSIVE_BUFF -> {
                val dmg = runtime.spec.stats.attackDamage * activeDef.baseMultiplier * rankScale
                val target = findPriorityEnemyInLane(lane, lead.x, lead.y)
                if (target != null) {
                    applyDamageToEnemy(target, dmg, armorPen = 0.45f, sourceSquad = runtime, isCrit = true)
                    explosions.add(ExplosionRuntime(target.x, target.y, 0.09f, isEmp = false))
                } else {
                    val structTarget = findPriorityEnemyStructureInLane(lane)
                    if (structTarget != null) {
                        applyDamageToStructure(structTarget, dmg * 1.1f, sourceSquad = runtime)
                        explosions.add(ExplosionRuntime(structTarget.x, structTarget.y, 0.10f, isEmp = false))
                    }
                }
                slashes.add(SlashRuntime(lead.x, lead.y + 0.08f, 0.10f, isJedi = runtime.spec.template.role == UnitRole.JEDI_GENERAL, isGunship = false))
            }
        }
        return true
    }

    fun triggerStrategicCommand(command: StrategicCommand, targetLane: Int = selectedLaneIndex): Boolean {
        if (phase != CombatPhase.ACTIVE) return false
        if (commandReserve < command.cost) {
            setAlert("NEED ${command.cost.toInt()} CMD RESERVE")
            return false
        }
        commandReserve -= command.cost
        val lane = targetLane.coerceIn(0, LANE_COUNT - 1)
        when (command) {
            StrategicCommand.DEFENSIVE_WALL -> {
                defensiveWallActiveSec = 7.5f
                troopers.filter { it.alive }.forEach {
                    it.shield = (it.shield + it.maxShield * 0.45f + 22f).coerceAtMost(it.maxShield.coerceAtLeast(50f))
                }
                setAlert("SHIELD WALL DEPLOYED")
            }
            StrategicCommand.PRECISION_VOLLEY -> {
                precisionVolleyActiveSec = 6.5f
                setAlert("VOLLEY SURGE ACTIVE")
            }
            StrategicCommand.GUNSHIP_STRIKE -> {
                gunshipFlyoverProgress = 0f
                val strikeDmg = 95f + orbitalWingRank * 22f
                val x = laneCenterX(lane)
                enemies.filter { it.alive && (it.laneIndex == lane || abs(it.x - x) < 0.16f) }.forEach {
                    applyDamageToEnemy(it, strikeDmg, armorPen = 0.40f, sourceSquad = null, isCrit = true)
                }
                structures.filter { it.alive && !it.isFriendly && it.laneIndex == lane && it.kind != DefensiveStructureKind.CAPTURE_RELAY }.forEach {
                    applyDamageToStructure(it, strikeDmg * 0.85f, sourceSquad = null)
                }
                explosions.add(ExplosionRuntime(x, 0.56f, 0.16f, isEmp = false))
                slashes.add(SlashRuntime(x, 0.56f, 0.18f, isJedi = false, isGunship = true))
                screenShake = 0.45f
                setAlert("LAAT/i STRIKE ON LANE ${lane + 1}!")
            }
        }
        return true
    }

    // ──────────────────────── MAIN SIMULATION STEP ────────────────────────

    fun step(rawDt: Float): CombatSnapshot {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        if (phase != CombatPhase.ACTIVE) {
            updateVisualEffects(dt)
            return buildSnapshot()
        }

        elapsedSec += dt
        if (alertTimer > 0f) {
            alertTimer = (alertTimer - dt).coerceAtLeast(0f)
            if (alertTimer == 0f) tacticalAlert = null
        }
        if (screenShake > 0f) screenShake = (screenShake - dt * 1.4f).coerceAtLeast(0f)
        if (defensiveWallActiveSec > 0f) defensiveWallActiveSec = (defensiveWallActiveSec - dt).coerceAtLeast(0f)
        if (precisionVolleyActiveSec > 0f) precisionVolleyActiveSec = (precisionVolleyActiveSec - dt).coerceAtLeast(0f)
        if (gunshipFlyoverProgress >= 0f) {
            gunshipFlyoverProgress += dt * 0.85f
            if (gunshipFlyoverProgress >= 1f) gunshipFlyoverProgress = -1f
        }

        // Regenerate DISTINCT Deployment Resources & Command Reserve (Charisma aura scales both)
        val leaderCharismaBonus = squadRuntimes
            .filter { it.spec.template.category == UnitCategory.LEADER && (it.status == SquadDeployStatus.DEPLOYED || it.status == SquadDeployStatus.TRANSFERRING) }
            .sumOf { it.spec.stats.commandAuraBonus.toDouble() }.toFloat()

        val deployRegen = 6.2f * (1f + leaderCharismaBonus * 0.45f)
        val cmdRegen = 2.6f * (1f + leaderCharismaBonus * 0.65f)
        deploymentResource = (deploymentResource + deployRegen * dt).coerceAtMost(maxDeploymentResource)
        commandReserve = (commandReserve + cmdRegen * dt).coerceAtMost(maxCommandReserve)

        updateSquadStatesAndTransfers(dt)
        updateTroopers(dt)
        updateEnemyAIAndMovement(dt)
        updateStructures(dt)
        updateProjectiles(dt)
        updateVisualEffects(dt)
        cleanupDeadEntities()
        recalculateLaneMetrics(dt)
        evaluateObjectivesAndOutcome(dt)

        return buildSnapshot()
    }

    private fun updateSquadStatesAndTransfers(dt: Float) {
        for (runtime in squadRuntimes) {
            if (runtime.activeCooldown > 0f) runtime.activeCooldown = (runtime.activeCooldown - dt).coerceAtLeast(0f)
            if (runtime.buffRapidFireSec > 0f) runtime.buffRapidFireSec = (runtime.buffRapidFireSec - dt).coerceAtLeast(0f)
            if (runtime.buffShieldSec > 0f) runtime.buffShieldSec = (runtime.buffShieldSec - dt).coerceAtLeast(0f)
            if (runtime.buffCritSec > 0f) runtime.buffCritSec = (runtime.buffCritSec - dt).coerceAtLeast(0f)

            when (runtime.status) {
                SquadDeployStatus.COOLDOWN -> {
                    runtime.redeployCooldownSec = (runtime.redeployCooldownSec - dt).coerceAtLeast(0f)
                    if (runtime.redeployCooldownSec <= 0f) {
                        runtime.status = SquadDeployStatus.READY
                        runtime.assignedLane = null
                    }
                }
                SquadDeployStatus.TRANSFERRING -> {
                    val living = troopers.filter { it.alive && it.squadRuntime.spec.unitId == runtime.spec.unitId }
                    if (living.isEmpty()) {
                        runtime.status = SquadDeployStatus.COOLDOWN
                        runtime.redeployCooldownSec = 10f
                        runtime.transferringFromLane = null
                        runtime.transferringToLane = null
                        continue
                    }
                    runtime.transferElapsedSec += dt
                    val progress = (runtime.transferElapsedSec / runtime.transferDurationSec).coerceIn(0f, 1f)
                    val fromX = laneCenterX(runtime.transferringFromLane ?: 0)
                    val toX = laneCenterX(runtime.transferringToLane ?: 0)
                    val curX = fromX + (toX - fromX) * progress
                    val curY = runtime.transferStartY + (runtime.transferTargetY - runtime.transferStartY) * progress
                    living.forEachIndexed { idx, trooper ->
                        val (ox, oy) = squadFormationOffset(idx, living.size)
                        trooper.x = (curX + ox).coerceIn(0.04f, 0.96f)
                        trooper.y = (curY + oy).coerceIn(0.10f, 0.86f)
                        trooper.laneIndex = if (progress >= 0.5f) (runtime.transferringToLane ?: trooper.laneIndex) else (runtime.transferringFromLane ?: trooper.laneIndex)
                        trooper.facingAngle = atan2(toX - fromX, runtime.transferTargetY - runtime.transferStartY) * (180f / Math.PI.toFloat())
                        trooper.stridePhase += dt * 11f
                    }
                    if (progress >= 1f) {
                        val dest = runtime.transferringToLane ?: runtime.assignedLane ?: 2
                        runtime.assignedLane = dest
                        runtime.transferringFromLane = null
                        runtime.transferringToLane = null
                        runtime.transferElapsedSec = 0f
                        runtime.status = SquadDeployStatus.DEPLOYED
                        living.forEach {
                            it.laneIndex = dest
                            it.isTransferring = false
                            it.facingAngle = 0f
                        }
                        if (runtime.order == TacticalOrder.FLANK) runtime.order = TacticalOrder.ADVANCE
                    }
                }
                else -> Unit
            }
        }
    }

    private fun updateTroopers(dt: Float) {
        val baseMoveSpeed = 0.088f
        val charismaDmgBonus = squadRuntimes
            .filter { it.spec.template.category == UnitCategory.LEADER && it.status == SquadDeployStatus.DEPLOYED }
            .sumOf { (it.spec.stats.commandAuraBonus * 0.45f).toDouble() }.toFloat()

        for (trooper in troopers) {
            if (!trooper.alive) continue
            if (trooper.flashTimer > 0f) trooper.flashTimer = (trooper.flashTimer - dt).coerceAtLeast(0f)
            if (trooper.attackCooldown > 0f) trooper.attackCooldown = (trooper.attackCooldown - dt).coerceAtLeast(0f)

            val runtime = trooper.squadRuntime
            // Shield regeneration scales with HOLD posture & Constitution/Wisdom
            if (trooper.maxShield > 0f && trooper.shield < trooper.maxShield) {
                val regenRate = trooper.maxShield * (if (runtime.order == TacticalOrder.HOLD) 0.085f else 0.045f)
                trooper.shield = (trooper.shield + regenRate * dt).coerceAtMost(trooper.maxShield)
            }

            if (trooper.isTransferring) {
                // Transferring units still fire opportunistically while exposed!
                val oppTarget = findNearestEnemy(trooper.x, trooper.y, effectiveRange(trooper))
                if (oppTarget != null && trooper.attackCooldown <= 0f) {
                    fireTrooperAttack(trooper, oppTarget, charismaDmgBonus)
                }
                continue
            }

            val lane = trooper.laneIndex
            val laneX = laneCenterX(lane)
            val (ox, oy) = squadFormationOffset(trooper.memberIndex, runtime.spec.template.squadSize)
            val desiredX = (laneX + ox).coerceIn(0.04f, 0.96f)
            val dx = desiredX - trooper.x
            trooper.x += dx * (dt * 4.5f).coerceAtMost(1f)

            val range = effectiveRange(trooper)
            val enemyTarget = findPriorityEnemyInLane(lane, trooper.x, trooper.y)
            val structTarget = if (enemyTarget == null || abs(enemyTarget.y - trooper.y) > range) {
                findPriorityEnemyStructureInLane(lane)
            } else null

            val targetY = when {
                enemyTarget != null -> enemyTarget.y
                structTarget != null -> structTarget.y
                else -> 0.90f
            }
            val distToEnemy = enemyTarget?.let { hypot(it.x - trooper.x, it.y - trooper.y) } ?: Float.POSITIVE_INFINITY
            val distToStruct = structTarget?.let { hypot(it.x - trooper.x, it.y - trooper.y) } ?: Float.POSITIVE_INFINITY
            val inRange = distToEnemy <= range || distToStruct <= range

            // Vertical lane advance obeying Tactical Order
            if (!inRange) {
                val holdCap = lanes[lane].frontlineY.coerceIn(0.18f, 0.72f)
                val shouldMoveUp = when (runtime.order) {
                    TacticalOrder.HOLD -> trooper.y < holdCap - 0.02f
                    else -> trooper.y < targetY - range * 0.65f && trooper.y < 0.88f
                }
                if (shouldMoveUp) {
                    val speedMult = when (runtime.order) {
                        TacticalOrder.ADVANCE -> 1.18f
                        TacticalOrder.HOLD -> 0.68f
                        else -> 1.0f
                    }
                    trooper.y = (trooper.y + baseMoveSpeed * speedMult * runtime.transferSpeedFactor.coerceAtMost(1.25f) * dt).coerceAtMost(0.88f)
                    trooper.stridePhase += dt * 8.5f
                }
            } else if (trooper.attackCooldown <= 0f) {
                if (enemyTarget != null && distToEnemy <= range) {
                    fireTrooperAttack(trooper, enemyTarget, charismaDmgBonus)
                } else if (structTarget != null && distToStruct <= range) {
                    fireTrooperAtStructure(trooper, structTarget, charismaDmgBonus)
                }
            }
        }
    }

    private fun effectiveRange(trooper: TrooperRuntime): Float {
        val roleBonus = when (trooper.squadRuntime.spec.template.role) {
            UnitRole.SNIPER -> 0.16f
            UnitRole.ANTI_ARMOR -> 0.08f
            UnitRole.HEAVY -> 0.04f
            UnitRole.JEDI_GENERAL -> -0.10f
            else -> 0f
        }
        val orderBonus = if (trooper.squadRuntime.order == TacticalOrder.HOLD) 0.05f else 0f
        return (trooper.squadRuntime.spec.template.attackRange * 0.56f + roleBonus + orderBonus).coerceIn(0.14f, 0.48f)
    }

    private fun fireTrooperAttack(trooper: TrooperRuntime, target: EnemyRuntime, charismaAura: Float) {
        val runtime = trooper.squadRuntime
        val rateBoost = (if (runtime.buffRapidFireSec > 0f) 1.42f else 1f) * (if (precisionVolleyActiveSec > 0f) 1.30f else 1f)
        trooper.attackCooldown = (runtime.spec.template.attackIntervalSec / rateBoost).coerceAtLeast(0.28f)

        val focusBonus = if (focusedTargetId == target.id) 1.18f else 1f
        val orderBonus = if (runtime.order == TacticalOrder.ADVANCE) 1.10f else 1f
        val specialistBonus = when {
            runtime.spec.template.role == UnitRole.ANTI_ARMOR && (target.type == EnemyUnitType.AAT_TANK || target.type == EnemyUnitType.SPIDER_WALKER_BOSS) -> 1.85f
            runtime.spec.template.role == UnitRole.HEAVY && target.type == EnemyUnitType.B1_DROID -> 1.35f
            runtime.spec.template.role == UnitRole.ARF_RECON && target.type == EnemyUnitType.DROIDEKA -> 1.65f
            runtime.spec.template.role == UnitRole.SNIPER && target.type == EnemyUnitType.COMMANDER_TACTICAL -> 1.40f
            else -> 1f
        }
        val dmg = runtime.spec.stats.attackDamage * 0.72f * (1f + charismaAura) * focusBonus * orderBonus * specialistBonus
        val hitChance = (runtime.spec.stats.accuracy + intelBonusAccuracy + if (focusedTargetId == target.id) 0.10f else 0f).coerceAtMost(0.99f)
        if (random.nextFloat() > hitChance) return

        val isCrit = random.nextFloat() < (runtime.spec.stats.critChance + if (runtime.order == TacticalOrder.FLANK) 0.12f else 0f)
        val finalDmg = if (isCrit) dmg * 1.45f else dmg

        if (runtime.spec.template.isMeleeCapable && hypot(target.x - trooper.x, target.y - trooper.y) < 0.16f) {
            applyDamageToEnemy(target, finalDmg, runtime.spec.stats.armorPenetration + 0.15f, runtime, isCrit)
            slashes.add(SlashRuntime(target.x, target.y, 0.06f, isJedi = runtime.spec.template.role == UnitRole.JEDI_GENERAL, isGunship = false))
        } else {
            val dx = target.x - trooper.x
            val dy = target.y - trooper.y
            val len = hypot(dx, dy).coerceAtLeast(0.01f)
            val spd = 0.85f
            projectiles.add(
                ProjectileRuntime(
                    x = trooper.x,
                    y = trooper.y + 0.015f,
                    vx = (dx / len) * spd,
                    vy = (dy / len) * spd,
                    targetId = target.id,
                    isFriendly = true,
                    sourceSquad = runtime,
                    damage = finalDmg,
                    armorPen = runtime.spec.stats.armorPenetration,
                    isMissile = runtime.spec.template.role == UnitRole.ANTI_ARMOR,
                    isHeavy = runtime.spec.template.role == UnitRole.HEAVY || runtime.spec.template.role == UnitRole.SNIPER,
                    isEmp = runtime.spec.template.role == UnitRole.ARF_RECON,
                ),
            )
        }
    }

    private fun fireTrooperAtStructure(trooper: TrooperRuntime, target: StructureRuntime, charismaAura: Float) {
        val runtime = trooper.squadRuntime
        trooper.attackCooldown = (runtime.spec.template.attackIntervalSec / if (precisionVolleyActiveSec > 0f) 1.3f else 1f).coerceAtLeast(0.32f)
        val roleBonus = when (runtime.spec.template.role) {
            UnitRole.ANTI_ARMOR -> 1.80f
            UnitRole.HEAVY -> 1.45f
            UnitRole.ARF_RECON -> if (target.kind == DefensiveStructureKind.SHIELD_GENERATOR) 1.90f else 1.0f
            else -> 1f
        }
        val focusBonus = if (focusedTargetId == target.id) 1.18f else 1f
        val dmg = runtime.spec.stats.attackDamage * 0.78f * (1f + charismaAura) * roleBonus * focusBonus
        val dx = target.x - trooper.x
        val dy = target.y - trooper.y
        val len = hypot(dx, dy).coerceAtLeast(0.01f)
        projectiles.add(
            ProjectileRuntime(
                x = trooper.x,
                y = trooper.y + 0.015f,
                vx = (dx / len) * 0.82f,
                vy = (dy / len) * 0.82f,
                targetId = target.id,
                isFriendly = true,
                sourceSquad = runtime,
                damage = dmg,
                armorPen = runtime.spec.stats.armorPenetration,
                isMissile = runtime.spec.template.role == UnitRole.ANTI_ARMOR,
                isHeavy = runtime.spec.template.role == UnitRole.HEAVY,
                isEmp = runtime.spec.template.role == UnitRole.ARF_RECON,
            ),
        )
    }

    private fun updateEnemyAIAndMovement(dt: Float) {
        // Trigger scripted mission waves smoothly distributed across lanes
        for (wave in mission.waves) {
            if (wavesSpawned < mission.waves.indexOf(wave) + 1 && elapsedSec >= wave.triggerTimeSec) {
                wavesSpawned = mission.waves.indexOf(wave) + 1
                var offset = 0
                for ((type, count) in wave.units) {
                    repeat(count.coerceAtMost(2)) {
                        val lane = (offset * 2 + 1) % LANE_COUNT
                        spawnEnemyUnit(type, lane, 0.89f)
                        offset++
                    }
                }
            }
        }

        enemyAI.update(
            dt = dt,
            elapsedSec = elapsedSec,
            lanes = lanes,
            troopers = troopers,
            enemies = enemies,
            structures = structures,
            squads = squadRuntimes,
            commanderAlive = enemyCommanderAlive,
            spawnUnit = { type, lane, y -> spawnEnemyUnit(type, lane, y) },
        )

        for (enemy in enemies) {
            if (!enemy.alive) continue
            if (enemy.flashTimer > 0f) enemy.flashTimer = (enemy.flashTimer - dt).coerceAtLeast(0f)
            if (enemy.attackCooldown > 0f) enemy.attackCooldown = (enemy.attackCooldown - dt).coerceAtLeast(0f)
            if (enemy.empStunSec > 0f) {
                enemy.empStunSec = (enemy.empStunSec - dt).coerceAtLeast(0f)
                continue
            }
            if (enemy.maxShield > 0f && enemy.shield < enemy.maxShield) {
                enemy.shield = (enemy.shield + enemy.maxShield * 0.035f * dt).coerceAtMost(enemy.maxShield)
            }

            val laneX = laneCenterX(enemy.laneIndex)
            enemy.x += (laneX - enemy.x) * (dt * 2.5f).coerceAtMost(1f)
            val range = (enemy.type.range * 0.48f).coerceIn(0.16f, 0.36f)
            val targetTrooper = troopers.filter { it.alive && (it.laneIndex == enemy.laneIndex || abs(it.x - enemy.x) < 0.14f) }
                .minByOrNull { hypot(it.x - enemy.x, it.y - enemy.y) }
            val convoyTarget = convoyUnit?.takeIf { it.alive && (it.laneIndex == enemy.laneIndex || abs(it.x - enemy.x) < 0.15f) }

            val distToTrooper = targetTrooper?.let { hypot(it.x - enemy.x, it.y - enemy.y) } ?: Float.POSITIVE_INFINITY
            val distToConvoy = convoyTarget?.let { hypot(it.x - enemy.x, it.y - enemy.y) } ?: Float.POSITIVE_INFINITY
            val distToBase = enemy.y - republicBase.y

            val inRange = distToTrooper <= range || distToConvoy <= range || distToBase <= range
            if (!inRange) {
                enemy.y = (enemy.y - enemy.type.speed * 0.72f * dt).coerceAtLeast(republicBase.y + 0.05f)
                enemy.stridePhase += dt * 7f
            } else if (enemy.attackCooldown <= 0f) {
                enemy.attackCooldown = enemy.type.attackInterval
                when {
                    targetTrooper != null && distToTrooper <= range -> fireEnemyProjectile(enemy, targetTrooper.x, targetTrooper.y, targetTrooper.id)
                    convoyTarget != null && distToConvoy <= range -> fireEnemyProjectile(enemy, convoyTarget.x, convoyTarget.y, convoyTarget.id)
                    else -> fireEnemyProjectile(enemy, republicBase.x, republicBase.y, republicBase.id)
                }
            }
        }
    }

    private fun fireEnemyProjectile(enemy: EnemyRuntime, tx: Float, ty: Float, targetId: String) {
        val dx = tx - enemy.x
        val dy = ty - enemy.y
        val len = hypot(dx, dy).coerceAtLeast(0.01f)
        projectiles.add(
            ProjectileRuntime(
                x = enemy.x,
                y = enemy.y - 0.015f,
                vx = (dx / len) * 0.72f,
                vy = (dy / len) * 0.72f,
                targetId = targetId,
                isFriendly = false,
                sourceSquad = null,
                damage = enemy.type.baseDamage * (1f + (mission.orderIndex - 1) * 0.06f),
                armorPen = if (enemy.type == EnemyUnitType.AAT_TANK) 0.25f else 0.05f,
                isMissile = enemy.type == EnemyUnitType.AAT_TANK || enemy.type == EnemyUnitType.SPIDER_WALKER_BOSS,
                isHeavy = enemy.type == EnemyUnitType.B2_SUPER || enemy.type == EnemyUnitType.DROIDEKA,
            ),
        )
    }

    private fun updateStructures(dt: Float) {
        for (struct in structures) {
            if (!struct.alive) continue
            if (struct.disabledSec > 0f) struct.disabledSec = (struct.disabledSec - dt).coerceAtLeast(0f)
            if (struct.attackCooldown > 0f) struct.attackCooldown = (struct.attackCooldown - dt).coerceAtLeast(0f)
            if (struct.maxShield > 0f && struct.disabledSec <= 0f && struct.shield < struct.maxShield) {
                struct.shield = (struct.shield + struct.maxShield * 0.04f * dt).coerceAtMost(struct.maxShield)
            }

            when (struct.kind) {
                DefensiveStructureKind.CAPTURE_RELAY -> {
                    val repCount = troopers.count { it.alive && it.laneIndex == struct.laneIndex && abs(it.y - struct.y) < 0.14f }
                    val eneCount = enemies.count { it.alive && it.laneIndex == struct.laneIndex && abs(it.y - struct.y) < 0.14f }
                    val delta = (repCount - eneCount).coerceIn(-4, 4) * 0.18f * dt
                    struct.captureProgress = (struct.captureProgress + delta).coerceIn(-1f, 1f)
                }
                DefensiveStructureKind.TURRET_NEST -> {
                    if (struct.disabledSec <= 0f && struct.attackCooldown <= 0f) {
                        val target = troopers.filter { it.alive && it.laneIndex == struct.laneIndex && abs(it.y - struct.y) < 0.30f }
                            .minByOrNull { abs(it.y - struct.y) }
                        if (target != null) {
                            struct.attackCooldown = 1.45f
                            val dx = target.x - struct.x
                            val dy = target.y - struct.y
                            val len = hypot(dx, dy).coerceAtLeast(0.01f)
                            projectiles.add(
                                ProjectileRuntime(
                                    x = struct.x, y = struct.y,
                                    vx = (dx / len) * 0.78f, vy = (dy / len) * 0.78f,
                                    targetId = target.id, isFriendly = false, sourceSquad = null,
                                    damage = 14f, armorPen = 0.1f, isMissile = false, isHeavy = true,
                                ),
                            )
                        }
                    }
                }
                DefensiveStructureKind.ESCORT_CONVOY -> {
                    val escortNearby = troopers.any { it.alive && it.laneIndex == struct.laneIndex && abs(it.y - struct.y) < 0.22f }
                    val enemyBlocking = enemies.any { it.alive && it.laneIndex == struct.laneIndex && abs(it.y - struct.y) < 0.18f }
                    if (escortNearby && !enemyBlocking) {
                        struct.y = (struct.y + 0.022f * dt).coerceAtMost(0.90f)
                    }
                }
                else -> Unit
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            if (p.life <= 0f || p.x < 0f || p.x > 1f || p.y < 0f || p.y > 1f) {
                it.remove()
                continue
            }

            if (p.isFriendly) {
                val hitEnemy = enemies.firstOrNull { e -> e.alive && hypot(e.x - p.x, e.y - p.y) < 0.045f }
                if (hitEnemy != null) {
                    applyDamageToEnemy(hitEnemy, p.damage, p.armorPen, p.sourceSquad, p.isMissile)
                    if (p.isEmp) {
                        hitEnemy.shield = (hitEnemy.shield - p.damage * 0.8f).coerceAtLeast(0f)
                        hitEnemy.empStunSec = hitEnemy.empStunSec.coerceAtLeast(0.75f)
                    }
                    it.remove()
                    continue
                }
                val hitStruct = structures.firstOrNull { s ->
                    s.alive && !s.isFriendly && s.kind != DefensiveStructureKind.CAPTURE_RELAY && hypot(s.x - p.x, s.y - p.y) < 0.075f
                }
                if (hitStruct != null) {
                    applyDamageToStructure(hitStruct, p.damage, p.sourceSquad)
                    if (p.isEmp && hitStruct.kind == DefensiveStructureKind.SHIELD_GENERATOR) {
                        hitStruct.shield = (hitStruct.shield - p.damage * 1.1f).coerceAtLeast(0f)
                    }
                    it.remove()
                    continue
                }
            } else {
                val hitTrooper = troopers.firstOrNull { t -> t.alive && hypot(t.x - p.x, t.y - p.y) < 0.042f }
                if (hitTrooper != null) {
                    applyDamageToTrooper(hitTrooper, p.damage)
                    it.remove()
                    continue
                }
                val hitFriendlyStruct = structures.firstOrNull { s ->
                    s.alive && s.isFriendly && hypot(s.x - p.x, s.y - p.y) < 0.08f
                }
                if (hitFriendlyStruct != null) {
                    applyDamageToStructure(hitFriendlyStruct, p.damage, sourceSquad = null)
                    it.remove()
                    continue
                }
            }
        }
    }

    private fun applyDamageToEnemy(enemy: EnemyRuntime, rawDamage: Float, armorPen: Float, sourceSquad: SquadRuntime?, isCrit: Boolean) {
        if (!enemy.alive) return
        var dmg = rawDamage
        if (enemy.shield > 0f) {
            val absorbed = min(enemy.shield, dmg)
            enemy.shield -= absorbed
            dmg -= absorbed
        }
        val effectiveDmg = dmg * (1f - (if (enemy.type == EnemyUnitType.AAT_TANK) 0.25f else 0.05f) * (1f - armorPen))
        enemy.hp -= effectiveDmg.coerceAtLeast(1f)
        enemy.flashTimer = 0.12f
        if (sourceSquad != null) {
            sourceSquad.damageDealt += rawDamage
            sourceSquad.ultimateCharge = (sourceSquad.ultimateCharge + 1.8f).coerceAtMost(100f)
        }
        if (isCrit) {
            addFloatingText("${rawDamage.roundToInt()}!", enemy.x, enemy.y + 0.03f, isCrit = true, isFriendlyHeal = false)
        }
        if (enemy.hp <= 0f) {
            enemy.alive = false
            sourceSquad?.kills = (sourceSquad?.kills ?: 0) + 1
            explosions.add(ExplosionRuntime(enemy.x, enemy.y, 0.06f, isEmp = false))
            if (enemy.type == EnemyUnitType.COMMANDER_TACTICAL) {
                enemyCommanderAlive = false
                enemyCommanderDefeatedOnce = true
                setAlert("ENEMY COMMANDER ELIMINATED!")
            }
        }
    }

    private fun applyDamageToTrooper(trooper: TrooperRuntime, rawDamage: Float) {
        if (!trooper.alive) return
        val orderMitigation = if (trooper.squadRuntime.order == TacticalOrder.HOLD) 0.78f else 1f
        val wallMitigation = if (defensiveWallActiveSec > 0f) 0.65f else 1f
        val transferExposure = if (trooper.isTransferring) 1.22f else 1f
        var dmg = rawDamage * orderMitigation * wallMitigation * transferExposure

        val blocked = rawDamage - dmg
        if (blocked > 0f) trooper.squadRuntime.damageBlocked += blocked

        if (trooper.shield > 0f) {
            val absorbed = min(trooper.shield, dmg)
            trooper.shield -= absorbed
            dmg -= absorbed
            trooper.squadRuntime.damageBlocked += absorbed
        }
        trooper.hp -= dmg
        trooper.flashTimer = 0.12f
        lanes[trooper.laneIndex].underAttackTimer = 0.8f
        if (trooper.hp <= 0f) {
            trooper.alive = false
            explosions.add(ExplosionRuntime(trooper.x, trooper.y, 0.04f, isEmp = false))
        }
    }

    private fun applyDamageToStructure(struct: StructureRuntime, rawDamage: Float, sourceSquad: SquadRuntime?) {
        if (!struct.alive) return
        // Enemy Command Base takes 55% reduced damage while any Shield Generator stands
        val shieldedBase = struct.kind == DefensiveStructureKind.COMMAND_BASE &&
            structures.any { it.alive && !it.isFriendly && it.kind == DefensiveStructureKind.SHIELD_GENERATOR }
        var dmg = if (shieldedBase) rawDamage * 0.45f else rawDamage
        if (struct.shield > 0f) {
            val absorbed = min(struct.shield, dmg)
            struct.shield -= absorbed
            dmg -= absorbed
        }
        struct.hp = (struct.hp - dmg).coerceAtLeast(0f)
        if (sourceSquad != null) sourceSquad.damageDealt += rawDamage
        if (struct.hp <= 0f) {
            struct.alive = false
            explosions.add(ExplosionRuntime(struct.x, struct.y, 0.14f, isEmp = struct.kind == DefensiveStructureKind.SHIELD_GENERATOR))
            screenShake = 0.35f
            setAlert("${struct.kind.label} DESTROYED!")
        }
    }

    private fun cleanupDeadEntities() {
        troopers.removeAll { !it.alive }
        enemies.removeAll { !it.alive }
        // Update squad live counts & transition wiped squads to reinforcement COOLDOWN
        for (runtime in squadRuntimes) {
            val alive = troopers.count { it.alive && it.squadRuntime.spec.unitId == runtime.spec.unitId }
            runtime.activeCount = alive
            if ((runtime.status == SquadDeployStatus.DEPLOYED || runtime.status == SquadDeployStatus.TRANSFERRING) && alive == 0) {
                runtime.status = SquadDeployStatus.COOLDOWN
                runtime.redeployCooldownSec = 10f + runtime.deployCost * 0.12f
                runtime.transferringFromLane = null
                runtime.transferringToLane = null
                setAlert("${runtime.spec.template.callsign.uppercase()} WIPED — REGROUPING")
            }
        }
        if (focusedTargetId != null) {
            val stillAlive = enemies.any { it.alive && it.id == focusedTargetId } ||
                structures.any { it.alive && it.id == focusedTargetId }
            if (!stillAlive) focusedTargetId = null
        }
    }

    private fun recalculateLaneMetrics(dt: Float) {
        for (lane in lanes) {
            val l = lane.laneIndex
            if (lane.underAttackTimer > 0f) lane.underAttackTimer = (lane.underAttackTimer - dt).coerceAtLeast(0f)

            val repUnits = troopers.filter { it.alive && it.laneIndex == l }
            val eneUnits = enemies.filter { it.alive && it.laneIndex == l }
            lane.republicUnitCount = repUnits.size
            lane.enemyUnitCount = eneUnits.size

            lane.republicStrength = repUnits.sumOf { (it.squadRuntime.spec.stats.powerRating * 0.12f * (0.4f + 0.6f * (it.hp / it.maxHp))).toDouble() }.toFloat()
            lane.enemyStrength = eneUnits.sumOf { (it.type.threatScore * 16f * (0.4f + 0.6f * (it.hp / it.maxHp))).toDouble() }.toFloat()
            lane.transferIncomingCount = squadRuntimes.count { it.status == SquadDeployStatus.TRANSFERRING && it.transferringToLane == l }
            lane.transferOutgoingCount = squadRuntimes.count { it.status == SquadDeployStatus.TRANSFERRING && it.transferringFromLane == l }
            lane.activeOrder = squadRuntimes.firstOrNull { it.status == SquadDeployStatus.DEPLOYED && it.assignedLane == l }?.order ?: TacticalOrder.HOLD

            // Frontline is strictly driven by REAL opposing unit positions and combat strength!
            val targetFrontline = when {
                repUnits.isNotEmpty() && eneUnits.isNotEmpty() -> {
                    val highestRep = repUnits.maxOf { it.y }
                    val lowestEne = eneUnits.minOf { it.y }
                    ((highestRep + lowestEne) * 0.5f).coerceIn(0.10f, 0.90f)
                }
                repUnits.isNotEmpty() -> (repUnits.maxOf { it.y } + 0.05f).coerceIn(0.14f, 0.92f)
                eneUnits.isNotEmpty() -> (eneUnits.minOf { it.y } - 0.05f).coerceIn(0.08f, 0.86f)
                else -> lane.frontlineY
            }
            val lerpRate = (dt * 3.5f).coerceAtMost(1f)
            lane.frontlineY += (targetFrontline - lane.frontlineY) * lerpRate

            val hasGen = structures.any { it.alive && !it.isFriendly && it.laneIndex == l && it.kind == DefensiveStructureKind.SHIELD_GENERATOR }
            val hasRelay = structures.any { it.laneIndex == l && it.kind == DefensiveStructureKind.CAPTURE_RELAY }
            lane.strategicTag = when {
                hasGen -> "SHIELD GEN"
                hasRelay -> "RELAY"
                lane.enemyStrength > lane.republicStrength + 20f -> "WEAK"
                lane.republicStrength > lane.enemyStrength + 20f -> "PUSH"
                else -> "OPEN"
            }
        }
    }

    private fun evaluateObjectivesAndOutcome(dt: Float) {
        if (!republicBase.alive) {
            finalizeOutcome(victory = false)
            return
        }
        val victory = when (objectiveConfig.type) {
            ObjectiveType.DESTROY_COMMAND_BASE -> !enemyBase.alive
            ObjectiveType.DEFEND_POSITION -> {
                holdObjectiveProgressSec = elapsedSec
                elapsedSec >= objectiveConfig.targetDurationSec
            }
            ObjectiveType.DESTROY_GENERATORS -> {
                structures.none { it.kind == DefensiveStructureKind.SHIELD_GENERATOR && it.alive }
            }
            ObjectiveType.ELIMINATE_COMMANDER -> {
                enemyCommanderSpawned && !enemyCommanderAlive
            }
            ObjectiveType.CAPTURE_AND_HOLD, ObjectiveType.CAPTURE_MULTIPLE_POSITIONS -> {
                val relays = structures.filter { it.kind == DefensiveStructureKind.CAPTURE_RELAY }
                val held = relays.count { it.captureProgress >= 0.85f }
                if (held >= objectiveConfig.requiredCaptures) {
                    holdObjectiveProgressSec += dt
                } else {
                    holdObjectiveProgressSec = (holdObjectiveProgressSec - dt * 0.5f).coerceAtLeast(0f)
                }
                holdObjectiveProgressSec >= objectiveConfig.targetDurationSec
            }
            ObjectiveType.ESCORT_CONVOY -> {
                val c = convoyUnit
                if (c != null && !c.alive) {
                    finalizeOutcome(victory = false)
                    return
                }
                c != null && c.y >= 0.86f
            }
        }
        if (victory) finalizeOutcome(victory = true)
    }

    private fun finalizeOutcome(victory: Boolean) {
        phase = if (victory) CombatPhase.VICTORY else CombatPhase.DEFEAT
        val stars = if (!victory) 0 else when {
            republicBase.hp / republicBase.maxHp >= 0.75f -> 3
            republicBase.hp / republicBase.maxHp >= 0.45f -> 2
            else -> 1
        }
        val contributions = squadRuntimes.map { runtime ->
            val partXp = if (victory) mission.baseXpReward / 2 else mission.baseXpReward / 5
            val contribXp = ((runtime.damageDealt * 0.14f + runtime.damageBlocked * 0.18f + runtime.supportScore * 0.45f + runtime.kills * 12f).roundToInt()).coerceAtLeast(10)
            UnitContributionSummary(
                unitId = runtime.spec.unitId,
                unitName = runtime.spec.template.name,
                role = runtime.spec.template.role,
                damageDealt = runtime.damageDealt.roundToInt(),
                damageBlocked = runtime.damageBlocked.roundToInt(),
                supportAndReconScore = runtime.supportScore.roundToInt(),
                kills = runtime.kills,
                participationXp = partXp,
                contributionXp = contribXp,
                totalXp = partXp + contribXp,
            )
        }
        outcome = CombatOutcomeSummary(
            victory = victory,
            stars = stars,
            durationSec = elapsedSec.roundToInt(),
            creditsEarned = if (victory) mission.rewardCredits + stars * 30 else mission.rewardCredits / 4,
            salvageEarned = if (victory) mission.rewardSalvage + stars * 8 else mission.rewardSalvage / 4,
            commanderDefeated = enemyCommanderDefeatedOnce,
            finalEnemyTactic = enemyAI.tacticMode,
            unitContributions = contributions,
        )
    }

    private fun findPriorityEnemyInLane(laneIndex: Int, x: Float, y: Float): EnemyRuntime? {
        val focused = focusedTargetId?.let { id -> enemies.firstOrNull { it.alive && it.id == id && it.laneIndex == laneIndex } }
        if (focused != null) return focused
        return enemies.filter { it.alive && it.laneIndex == laneIndex }
            .minByOrNull { hypot(it.x - x, it.y - y) }
    }

    private fun findNearestEnemy(x: Float, y: Float, maxRange: Float): EnemyRuntime? =
        enemies.filter { it.alive && hypot(it.x - x, it.y - y) <= maxRange }
            .minByOrNull { hypot(it.x - x, it.y - y) }

    private fun findPriorityEnemyStructureInLane(laneIndex: Int): StructureRuntime? {
        val focused = focusedTargetId?.let { id ->
            structures.firstOrNull { it.alive && !it.isFriendly && it.id == id && it.kind != DefensiveStructureKind.CAPTURE_RELAY }
        }
        if (focused != null && focused.laneIndex == laneIndex) return focused
        return structures.filter {
            it.alive && !it.isFriendly && it.kind != DefensiveStructureKind.CAPTURE_RELAY && (it.laneIndex == laneIndex || it.kind == DefensiveStructureKind.COMMAND_BASE)
        }.minByOrNull { it.y }
    }

    private fun updateVisualEffects(dt: Float) {
        slashes.forEach { it.age += dt }
        slashes.removeAll { it.age >= it.duration }
        explosions.forEach { it.age += dt }
        explosions.removeAll { it.age >= it.duration }
        floatingTexts.forEach {
            it.age += dt
            it.y += dt * 0.06f
        }
        floatingTexts.removeAll { it.age >= it.duration }
    }

    private fun addFloatingText(text: String, x: Float, y: Float, isCrit: Boolean, isFriendlyHeal: Boolean) {
        if (floatingTexts.size > 18) floatingTexts.removeAt(0)
        floatingTexts.add(FloatingTextRuntime(text, x, y, isCrit, isFriendlyHeal))
    }

    private fun setAlert(message: String) {
        tacticalAlert = message
        alertTimer = 2.6f
    }

    fun buildSnapshot(): CombatSnapshot {
        val leaderCharismaBonus = squadRuntimes
            .filter { it.spec.template.category == UnitCategory.LEADER && it.status == SquadDeployStatus.DEPLOYED }
            .sumOf { it.spec.stats.commandAuraBonus.toDouble() }.toFloat()
        val deployRegen = 6.2f * (1f + leaderCharismaBonus * 0.45f)

        val objProgress: Float
        val objSecondary: String
        val timeRem: Float?
        when (objectiveConfig.type) {
            ObjectiveType.DESTROY_COMMAND_BASE -> {
                objProgress = 1f - (enemyBase.hp / enemyBase.maxHp).coerceIn(0f, 1f)
                val gensLeft = structures.count { it.kind == DefensiveStructureKind.SHIELD_GENERATOR && it.alive }
                objSecondary = if (gensLeft > 0) "SHIELDED ($gensLeft GEN)" else "BASE EXPOSED"
                timeRem = null
            }
            ObjectiveType.DEFEND_POSITION -> {
                objProgress = (elapsedSec / objectiveConfig.targetDurationSec).coerceIn(0f, 1f)
                timeRem = (objectiveConfig.targetDurationSec - elapsedSec).coerceAtLeast(0f)
                objSecondary = "HOLD LINE • ${timeRem.roundToInt()}s"
            }
            ObjectiveType.DESTROY_GENERATORS -> {
                val total = structures.count { it.kind == DefensiveStructureKind.SHIELD_GENERATOR }.coerceAtLeast(1)
                val destroyed = structures.count { it.kind == DefensiveStructureKind.SHIELD_GENERATOR && !it.alive }
                objProgress = destroyed.toFloat() / total.toFloat()
                objSecondary = "$destroyed/$total GENERATORS DOWN"
                timeRem = null
            }
            ObjectiveType.ELIMINATE_COMMANDER -> {
                val cmd = enemies.firstOrNull { it.type == EnemyUnitType.COMMANDER_TACTICAL }
                objProgress = if (enemyCommanderDefeatedOnce) 1f else cmd?.let { 1f - (it.hp / it.maxHp) } ?: 0f
                objSecondary = if (enemyCommanderDefeatedOnce) "ELIMINATED" else if (cmd != null) "ENGAGED L${cmd.laneIndex + 1}" else "INBOUND"
                timeRem = null
            }
            ObjectiveType.CAPTURE_AND_HOLD, ObjectiveType.CAPTURE_MULTIPLE_POSITIONS -> {
                val relays = structures.filter { it.kind == DefensiveStructureKind.CAPTURE_RELAY }
                val held = relays.count { it.captureProgress >= 0.85f }
                objProgress = (holdObjectiveProgressSec / objectiveConfig.targetDurationSec).coerceIn(0f, 1f)
                objSecondary = "$held/${objectiveConfig.requiredCaptures} RELAYS HELD"
                timeRem = (objectiveConfig.targetDurationSec - holdObjectiveProgressSec).coerceAtLeast(0f)
            }
            ObjectiveType.ESCORT_CONVOY -> {
                val c = convoyUnit
                objProgress = c?.let { ((it.y - 0.14f) / 0.72f).coerceIn(0f, 1f) } ?: 0f
                objSecondary = c?.let { "CONVOY ${(it.hp / it.maxHp * 100).roundToInt()}%" } ?: "LOST"
                timeRem = null
            }
        }

        return CombatSnapshot(
            mission = mission,
            phase = phase,
            elapsedSec = elapsedSec,
            deploymentResource = deploymentResource,
            maxDeploymentResource = maxDeploymentResource,
            deploymentRegenPerSec = deployRegen,
            commandReserve = commandReserve,
            maxCommandReserve = maxCommandReserve,
            screenShake = screenShake,
            gunshipFlyoverProgress = gunshipFlyoverProgress,
            selectedSquadId = selectedSquadId,
            selectedLaneIndex = selectedLaneIndex,
            focusedTargetId = focusedTargetId,
            enemyTactic = enemyAI.tacticMode,
            enemyCommanderPersonality = commanderDef.personality,
            enemyCommanderAlive = enemyCommanderAlive,
            wavesSpawned = wavesSpawned,
            totalWaves = mission.waves.size,
            friendlyAliveCount = troopers.count { it.alive },
            friendlyTotalCount = squadRuntimes.sumOf { it.spec.template.squadSize },
            enemyAliveCount = enemies.count { it.alive },
            enemyTotalCount = (initialEnemyCount + enemies.size).coerceAtLeast(enemies.size),
            defensiveWallActiveSec = defensiveWallActiveSec,
            precisionVolleyActiveSec = precisionVolleyActiveSec,
            objective = ObjectiveHudState(
                type = objectiveConfig.type,
                label = objectiveConfig.label,
                progressFraction = objProgress,
                secondaryStatus = objSecondary,
                timeRemainingSec = timeRem,
                republicBaseHpFraction = (republicBase.hp / republicBase.maxHp).coerceIn(0f, 1f),
                enemyBaseHpFraction = (enemyBase.hp / enemyBase.maxHp).coerceIn(0f, 1f),
            ),
            lanes = lanes.map { l ->
                val relay = structures.firstOrNull { it.laneIndex == l.laneIndex && it.kind == DefensiveStructureKind.CAPTURE_RELAY }
                LaneSnapshot(
                    laneIndex = l.laneIndex,
                    frontlineY = l.frontlineY,
                    republicStrength = l.republicStrength,
                    enemyStrength = l.enemyStrength,
                    republicUnitCount = l.republicUnitCount,
                    enemyUnitCount = l.enemyUnitCount,
                    activeOrder = l.activeOrder,
                    isUnderAttack = l.underAttackTimer > 0f,
                    transferIncomingCount = l.transferIncomingCount,
                    transferOutgoingCount = l.transferOutgoingCount,
                    hasEnemyStructure = structures.any { it.alive && !it.isFriendly && it.laneIndex == l.laneIndex && it.kind != DefensiveStructureKind.CAPTURE_RELAY },
                    hasShieldGenerator = structures.any { it.alive && !it.isFriendly && it.laneIndex == l.laneIndex && it.kind == DefensiveStructureKind.SHIELD_GENERATOR },
                    hasRelay = relay != null,
                    relayOwner = relay?.captureProgress ?: 0f,
                    strategicTag = l.strategicTag,
                )
            },
            structures = structures.filter { it.alive || it.kind == DefensiveStructureKind.CAPTURE_RELAY }.map { s ->
                StructureVisual(
                    id = s.id,
                    kind = s.kind,
                    laneIndex = s.laneIndex,
                    isFriendly = s.isFriendly,
                    x = s.x,
                    y = s.y,
                    hpFraction = (s.hp / s.maxHp).coerceIn(0f, 1f),
                    shieldFraction = if (s.maxShield > 0f) (s.shield / s.maxShield).coerceIn(0f, 1f) else 0f,
                    isDisabled = s.disabledSec > 0f,
                    isFocusedTarget = focusedTargetId == s.id,
                    captureProgress = s.captureProgress,
                    label = s.kind.label,
                )
            },
            transfers = squadRuntimes.filter { it.status == SquadDeployStatus.TRANSFERRING }.map { r ->
                val fromL = r.transferringFromLane ?: 0
                val toL = r.transferringToLane ?: 0
                TransferIndicatorVisual(
                    squadUnitId = r.spec.unitId,
                    label = r.spec.template.role.shortCode,
                    fromLane = fromL,
                    toLane = toL,
                    fromX = laneCenterX(fromL),
                    fromY = r.transferStartY,
                    toX = laneCenterX(toL),
                    toY = r.transferTargetY,
                    progress = (r.transferElapsedSec / r.transferDurationSec).coerceIn(0f, 1f),
                )
            },
            squadHudStates = squadRuntimes.map { r ->
                val living = troopers.filter { it.alive && it.squadRuntime.spec.unitId == r.spec.unitId }
                val avgHp = if (living.isNotEmpty()) living.map { it.hp / it.maxHp }.average().toFloat() else if (r.status == SquadDeployStatus.READY) 1f else 0f
                val avgShield = if (living.isNotEmpty() && living.first().maxShield > 0f) living.map { it.shield / it.maxShield }.average().toFloat() else 0f
                val activeDef = r.spec.template.activeOptions.firstOrNull { it.id == r.spec.activeId } ?: r.spec.template.activeOptions.first()
                SquadHudState(
                    unitId = r.spec.unitId,
                    label = r.spec.template.callsign,
                    roleCode = r.spec.template.role.shortCode,
                    isLeader = r.spec.template.category == UnitCategory.LEADER,
                    deployCost = r.deployCost,
                    deployStatus = r.status,
                    assignedLane = r.assignedLane,
                    transferringToLane = r.transferringToLane,
                    transferProgress = if (r.status == SquadDeployStatus.TRANSFERRING) (r.transferElapsedSec / r.transferDurationSec).coerceIn(0f, 1f) else 0f,
                    redeployCooldownSec = r.redeployCooldownSec,
                    aliveCount = living.size,
                    totalCount = r.spec.template.squadSize,
                    hpFraction = avgHp.coerceIn(0f, 1f),
                    shieldFraction = avgShield.coerceIn(0f, 1f),
                    currentOrder = r.order,
                    activeName = activeDef.name,
                    activeCooldown = r.activeCooldown,
                    activeMaxCooldown = r.activeMaxCooldown,
                    ultimateName = r.spec.template.ultimate.name,
                    ultimateCharge = r.ultimateCharge,
                    roleSpecialty = r.roleSpecialty,
                )
            },
            units = troopers.filter { it.alive }.map { t ->
                CombatUnitVisual(
                    id = t.id,
                    squadUnitId = t.squadRuntime.spec.unitId,
                    isFriendly = true,
                    isLeader = t.squadRuntime.spec.template.category == UnitCategory.LEADER,
                    isEnemyCommander = false,
                    isTransferring = t.isTransferring,
                    laneIndex = t.laneIndex,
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
            } + enemies.filter { it.alive }.map { e ->
                CombatUnitVisual(
                    id = e.id,
                    squadUnitId = e.id,
                    isFriendly = false,
                    isLeader = false,
                    isEnemyCommander = e.type == EnemyUnitType.COMMANDER_TACTICAL,
                    isTransferring = false,
                    laneIndex = e.laneIndex,
                    silhouette = com.example.domain.SilhouetteStyle.PHASE1_INFANTRY,
                    enemyType = e.type,
                    role = null,
                    x = e.x,
                    y = e.y,
                    hpFraction = (e.hp / e.maxHp).coerceIn(0f, 1f),
                    shieldFraction = if (e.maxShield > 0f) (e.shield / e.maxShield).coerceIn(0f, 1f) else 0f,
                    facingAngle = e.facingAngle,
                    stridePhase = e.stridePhase,
                    flashTimer = e.flashTimer,
                    isFocusedTarget = focusedTargetId == e.id,
                )
            },
            projectiles = projectiles.map { CombatProjectileVisual(it.x, it.y, it.vx, it.vy, it.isFriendly, it.isMissile, it.isHeavy) },
            slashes = slashes.map { CombatSlashVisual(it.x, it.y, it.radius, (it.age / it.duration).coerceIn(0f, 1f), it.isJedi, it.isGunship) },
            explosions = explosions.map { CombatExplosionVisual(it.x, it.y, it.radius, (it.age / it.duration).coerceIn(0f, 1f), it.isEmp) },
            floatingTexts = floatingTexts.map { FloatingTextVisual(it.text, it.x, it.y, (it.age / it.duration).coerceIn(0f, 1f), it.isCrit, it.isFriendlyHeal) },
            tacticalAlert = tacticalAlert,
            outcome = outcome,
        )
    }

    // ──────────────────────── TEST SUPPORT HELPERS ────────────────────────

    internal fun spawnEnemyForTest(type: EnemyUnitType, laneIndex: Int, yPos: Float): String =
        spawnEnemyUnit(type, laneIndex, yPos).id

    internal fun setDeploymentResourceForTest(value: Float) {
        deploymentResource = value.coerceIn(0f, maxDeploymentResource)
    }

    internal fun destroyStructureForTest(structureId: String) {
        structures.firstOrNull { it.id == structureId }?.let { applyDamageToStructure(it, it.maxHp + it.maxShield + 999f, null) }
    }

    internal fun damageEnemyBaseForTest(amount: Float) {
        applyDamageToStructure(enemyBase, amount, null)
    }

    internal fun damageRepublicBaseForTest(amount: Float) {
        applyDamageToStructure(republicBase, amount, null)
    }
}
