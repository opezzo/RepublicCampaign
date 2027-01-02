package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.combat.CombatOutcomeSummary
import com.example.combat.DeployedSquadSpec
import com.example.data.CampaignRepository
import com.example.data.CommanderIntelDoc
import com.example.data.CommanderProfileDoc
import com.example.data.MissionProgressDoc
import com.example.data.UnitBattleXpAward
import com.example.data.UnitProgressionDoc
import com.example.domain.AbilityDef
import com.example.domain.AttributeBlock
import com.example.domain.CampaignCatalog
import com.example.domain.DeploymentConfig
import com.example.domain.MissionDef
import com.example.domain.ProgressionRules
import com.example.domain.StatBreakdown
import com.example.domain.UnitCatalog
import com.example.domain.UnitCategory
import com.example.domain.UnitTemplate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ResolvedUnit(
    val doc: UnitProgressionDoc,
    val template: UnitTemplate,
    val stats: StatBreakdown,
    val activeDef: AbilityDef,
    val passiveDef: AbilityDef,
)

data class CampaignHubState(
    val profile: CommanderProfileDoc,
    val units: List<ResolvedUnit>,
    val missions: Map<String, MissionProgressDoc>,
    val intel: Map<String, CommanderIntelDoc>,
) {
    val deployedSquads: List<ResolvedUnit>
        get() = units
            .filter { it.template.category == UnitCategory.SQUAD && it.doc.deployedSlot.toInt() in DeploymentConfig.SQUAD_SLOT_RANGE }
            .sortedBy { it.doc.deployedSlot }
            .take(DeploymentConfig.MAX_DEPLOYED_SQUADS)

    val deployedLeaders: List<ResolvedUnit>
        get() = units
            .filter { it.template.category == UnitCategory.LEADER && it.doc.deployedSlot.toInt() == DeploymentConfig.LEADER_SLOT }
            .sortedBy { it.doc.deployedSlot }
            .take(DeploymentConfig.MAX_DEPLOYED_LEADERS)

    val reserveGroundUnits: List<ResolvedUnit>
        get() {
            val activeIds = (deployedSquads + deployedLeaders).map { it.doc.id }.toSet()
            return units.filter { it.template.category != UnitCategory.SHIP && it.doc.id !in activeIds }
        }

    val ships: List<ResolvedUnit>
        get() = units.filter { it.template.category == UnitCategory.SHIP }

    val totalDeployedPower: Int
        get() = (deployedSquads + deployedLeaders).sumOf { it.stats.powerRating }
}

class CampaignViewModel(
    private val repository: CampaignRepository,
    private val currentUserId: String,
    private val defaultCallsign: String,
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _activeMission = MutableStateFlow<MissionDef?>(null)
    val activeMission: StateFlow<MissionDef?> = _activeMission.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureStarterData(defaultCallsign)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to initialize Republic command profile"
                }
        }
    }

    val hubState: StateFlow<UiState<CampaignHubState>> = combine(
        repository.observeProfile(currentUserId),
        repository.observeUnits(currentUserId),
        repository.observeMissions(currentUserId),
        repository.observeIntel(currentUserId),
    ) { profileDoc, unitDocs, missionDocs, intelDocs ->
        val profile = profileDoc ?: CommanderProfileDoc(
            id = currentUserId,
            userId = currentUserId,
            callsign = defaultCallsign,
        )
        val resolvedUnits = unitDocs.map { doc ->
            val template = UnitCatalog.templateById(doc.templateId)
            val weapon = UnitCatalog.equipmentById(doc.equippedWeaponId)
            val armor = UnitCatalog.equipmentById(doc.equippedArmorId)
            val chip = UnitCatalog.equipmentById(doc.equippedChipId)
            val activeDef = template.activeOptions.firstOrNull { it.id == doc.selectedActiveId }
                ?: template.activeOptions.first()
            val passiveDef = template.passiveOptions.firstOrNull { it.id == doc.selectedPassiveId }
                ?: template.passiveOptions.first()
            val stats = ProgressionRules.computeStatBreakdown(
                template = template,
                level = doc.level.toInt().coerceIn(1, ProgressionRules.MAX_LEVEL),
                trained = AttributeBlock(
                    wisdom = doc.trainedWisdom.toInt(),
                    constitution = doc.trainedConstitution.toInt(),
                    strength = doc.trainedStrength.toInt(),
                    charisma = doc.trainedCharisma.toInt(),
                ),
                weaponRank = doc.weaponRank.toInt(),
                armorRank = doc.armorRank.toInt(),
                chipRank = doc.chipRank.toInt(),
                weaponDef = weapon,
                armorDef = armor,
                chipDef = chip,
                passiveDef = passiveDef,
                passiveRank = doc.passiveRank.toInt(),
            )
            ResolvedUnit(
                doc = doc,
                template = template,
                stats = stats,
                activeDef = activeDef,
                passiveDef = passiveDef,
            )
        }.sortedBy { it.template.category.ordinal * 100 + it.doc.deployedSlot.toInt().let { s -> if (s < 0) 99 else s } }

        UiState.Success(
            CampaignHubState(
                profile = profile,
                units = resolvedUnits,
                missions = missionDocs.associateBy { it.missionId },
                intel = intelDocs.associateBy { it.commanderId },
            )
        ) as UiState<CampaignHubState>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing campaign state", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load campaign data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun startMission(mission: MissionDef) {
        val state = (hubState.value as? UiState.Success)?.data ?: return
        if (state.deployedSquads.isEmpty()) {
            _statusMessage.value = "Deploy at least one Clone Trooper squad in Formation first."
            return
        }
        _activeMission.value = mission
    }

    fun exitBattle() {
        _activeMission.value = null
    }

    fun buildDeploymentSpecs(state: CampaignHubState): List<DeployedSquadSpec> {
        val deployed = state.deployedSquads.take(DeploymentConfig.MAX_DEPLOYED_SQUADS) +
            state.deployedLeaders.take(DeploymentConfig.MAX_DEPLOYED_LEADERS)
        return deployed.map { resolved ->
            DeployedSquadSpec(
                unitId = resolved.doc.id,
                template = resolved.template,
                level = resolved.doc.level.toInt(),
                stats = resolved.stats,
                slotIndex = resolved.doc.deployedSlot.toInt(),
                activeId = resolved.activeDef.id,
                passiveId = resolved.passiveDef.id,
                activeRank = resolved.doc.activeRank.toInt(),
                passiveRank = resolved.doc.passiveRank.toInt(),
                ultimateRank = resolved.doc.ultimateRank.toInt(),
            )
        }
    }

    fun recordBattleOutcome(mission: MissionDef, outcome: CombatOutcomeSummary) {
        val state = (hubState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val awards = outcome.unitContributions.map { UnitBattleXpAward(it.unitId, it.totalXp) }
            repository.recordBattleResult(
                profile = state.profile,
                missionId = mission.id,
                existingMission = state.missions[mission.id],
                commanderId = mission.commanderId,
                existingIntel = state.intel[mission.commanderId],
                victory = outcome.victory,
                stars = outcome.stars,
                durationSec = outcome.durationSec,
                creditsEarned = outcome.creditsEarned,
                salvageEarned = outcome.salvageEarned,
                commanderDefeated = outcome.commanderDefeated,
                finalEnemyTactic = outcome.finalEnemyTactic.name,
                unitDocs = state.units.map { it.doc },
                xpAwards = awards,
                allIntelDocs = state.intel.values.toList(),
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to sync battle record"
            }
        }
    }

    fun toggleDeployment(unit: ResolvedUnit) {
        val state = (hubState.value as? UiState.Success)?.data ?: return
        if (unit.template.category == UnitCategory.SHIP) return
        viewModelScope.launch {
            val currentSlot = unit.doc.deployedSlot.toInt()
            if (currentSlot >= 0) {
                val sameCategoryCount = if (unit.template.category == UnitCategory.SQUAD) {
                    state.deployedSquads.size
                } else {
                    state.deployedLeaders.size
                }
                if (unit.template.category == UnitCategory.SQUAD && sameCategoryCount <= 1) {
                    _statusMessage.value = "At least one Clone squad must remain deployed."
                    return@launch
                }
                repository.setDeploymentSlot(unit.doc.id, -1)
            } else {
                val targetSlot = if (unit.template.category == UnitCategory.SQUAD) {
                    val used = state.deployedSquads.map { it.doc.deployedSlot.toInt() }.toSet()
                    DeploymentConfig.nextAvailableSquadSlot(used)
                } else {
                    val used = state.deployedLeaders.map { it.doc.deployedSlot.toInt() }.toSet()
                    DeploymentConfig.nextAvailableLeaderSlot(used)
                }
                if (targetSlot == null) {
                    val capMsg = if (unit.template.category == UnitCategory.SQUAD) {
                        "Maximum ${DeploymentConfig.MAX_DEPLOYED_SQUADS} Clone Squads can be deployed. Bench one first."
                    } else {
                        "Maximum ${DeploymentConfig.MAX_DEPLOYED_LEADERS} Leader can be deployed. Bench one first."
                    }
                    _statusMessage.value = capMsg
                    return@launch
                }
                repository.setDeploymentSlot(unit.doc.id, targetSlot)
            }
        }
    }

    fun allocateTraining(unit: ResolvedUnit, attributeKey: String) {
        if (unit.stats.unspentTrainingPoints <= 0) {
            _statusMessage.value = "No unspent Training Points. Level up in battle to earn more."
            return
        }
        viewModelScope.launch {
            repository.allocateTrainingPoint(unit.doc, attributeKey)
                .onFailure { _statusMessage.value = it.localizedMessage }
        }
    }

    fun respecTraining(unit: ResolvedUnit) {
        val state = (hubState.value as? UiState.Success)?.data ?: return
        if (state.profile.credits < ProgressionRules.RESPEC_COST_CREDITS) {
            _statusMessage.value = "Requires ${ProgressionRules.RESPEC_COST_CREDITS} Credits to redistribute training."
            return
        }
        viewModelScope.launch {
            repository.respecTrainingPoints(unit.doc.id, state.profile.credits)
                .onSuccess { _statusMessage.value = "Training points refunded for ${unit.template.name}." }
                .onFailure { _statusMessage.value = it.localizedMessage }
        }
    }

    fun updateLoadout(
        unit: ResolvedUnit,
        weaponId: String,
        armorId: String,
        chipId: String,
        activeId: String,
        passiveId: String,
    ) {
        viewModelScope.launch {
            repository.updateUnitLoadout(unit.doc.id, weaponId, armorId, chipId, activeId, passiveId)
                .onFailure { _statusMessage.value = it.localizedMessage }
        }
    }

    fun upgradeSlot(unit: ResolvedUnit, slotKey: String) {
        val state = (hubState.value as? UiState.Success)?.data ?: return
        val currentRank = when (slotKey) {
            "WEAPON" -> unit.doc.weaponRank
            "ARMOR" -> unit.doc.armorRank
            "CHIP" -> unit.doc.chipRank
            "ACTIVE" -> unit.doc.activeRank
            "PASSIVE" -> unit.doc.passiveRank
            else -> unit.doc.ultimateRank
        }
        val maxRank = if (slotKey in listOf("WEAPON", "ARMOR", "CHIP")) 20L else 10L
        if (currentRank >= maxRank) {
            _statusMessage.value = "Already at maximum rank."
            return
        }
        val creditCost = 65L + currentRank * 35L
        val salvageCost = 15L + currentRank * 10L
        if (state.profile.credits < creditCost || state.profile.salvage < salvageCost) {
            _statusMessage.value = "Need $creditCost Credits & $salvageCost Salvage."
            return
        }
        viewModelScope.launch {
            repository.upgradeUnitEquipment(
                unit = unit.doc,
                slotKey = slotKey,
                currentCredits = state.profile.credits,
                currentSalvage = state.profile.salvage,
                creditCost = creditCost,
                salvageCost = salvageCost,
            ).onFailure { _statusMessage.value = it.localizedMessage }
        }
    }

    fun recruitUnit(template: UnitTemplate) {
        val state = (hubState.value as? UiState.Success)?.data ?: return
        if (state.units.any { it.template.id == template.id }) return
        if (state.profile.credits < template.recruitCostCredits) {
            _statusMessage.value = "Need ${template.recruitCostCredits} Credits to commission ${template.name}."
            return
        }
        val autoSlot = when (template.category) {
            UnitCategory.SQUAD -> {
                val used = state.deployedSquads.map { it.doc.deployedSlot.toInt() }.toSet()
                DeploymentConfig.nextAvailableSquadSlot(used) ?: DeploymentConfig.UNASSIGNED_SLOT
            }
            UnitCategory.LEADER -> {
                val used = state.deployedLeaders.map { it.doc.deployedSlot.toInt() }.toSet()
                DeploymentConfig.nextAvailableLeaderSlot(used) ?: DeploymentConfig.UNASSIGNED_SLOT
            }
            UnitCategory.SHIP -> DeploymentConfig.UNASSIGNED_SLOT
        }
        viewModelScope.launch {
            repository.recruitUnit(template, state.profile.credits, autoSlot.toLong())
                .onSuccess { _statusMessage.value = "${template.name} commissioned into your forces!" }
                .onFailure { _statusMessage.value = it.localizedMessage }
        }
    }

    fun upgradeOrbitalWing() {
        val state = (hubState.value as? UiState.Success)?.data ?: return
        val rank = state.profile.orbitalWingRank
        if (rank >= 10L) return
        val cost = 150L + rank * 80L
        if (state.profile.credits < cost) {
            _statusMessage.value = "Need $cost Credits to upgrade Orbital Wing."
            return
        }
        viewModelScope.launch {
            repository.upgradeOrbitalWing(rank, state.profile.credits, cost)
                .onSuccess { _statusMessage.value = "LAAT/Venator Orbital Support upgraded to Rank ${rank + 1}!" }
                .onFailure { _statusMessage.value = it.localizedMessage }
        }
    }

    fun toggleRecon(intel: CommanderIntelDoc) {
        viewModelScope.launch {
            repository.toggleReconAssignment(intel)
                .onFailure { _statusMessage.value = it.localizedMessage }
        }
    }

    private companion object {
        const val TAG = "CampaignVM"
    }
}
