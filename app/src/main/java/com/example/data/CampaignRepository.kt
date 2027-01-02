package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.domain.AttributeBlock
import com.example.domain.CampaignCatalog
import com.example.domain.DeploymentConfig
import com.example.domain.ProgressionRules
import com.example.domain.UnitCatalog
import com.example.domain.UnitCategory
import com.example.domain.UnitTemplate
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class UnitBattleXpAward(
    val unitId: String,
    val xpGained: Int,
)

class CampaignRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<CommanderProfileDoc?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snapshot ->
                    snapshot.toObject(CommanderProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeUnits(userId: String): Flow<List<UnitProgressionDoc>> = flow {
        val path = "users/$userId/units"
        emitAll(
            userDoc(userId).collection("units").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UnitProgressionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMissions(userId: String): Flow<List<MissionProgressDoc>> = flow {
        val path = "users/$userId/missions"
        emitAll(
            userDoc(userId).collection("missions").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MissionProgressDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeIntel(userId: String): Flow<List<CommanderIntelDoc>> = flow {
        val path = "users/$userId/intel"
        emitAll(
            userDoc(userId).collection("intel").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CommanderIntelDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    /**
     * Ensures a newly signed-in commander has an initial roster of Clone squads, Leaders,
     * Flagship Venator, and Republic Intel entries without overwriting existing saves.
     */
    suspend fun ensureStarterData(callsign: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val profilePath = "users/$uid"
        return try {
            val existingProfile = userDoc(uid).get().await()
            if (!existingProfile.exists()) {
                val safeCallsign = callsign.trim().take(40).ifEmpty { "Clone Commander" }
                userDoc(uid).set(
                    mapOf(
                        "userId" to uid,
                        "callsign" to safeCallsign,
                        "credits" to 450L,
                        "salvage" to 80L,
                        "totalBattles" to 0L,
                        "victories" to 0L,
                        "orbitalWingRank" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val existingUnitsSnap = userDoc(uid).collection("units").get().await()
            if (existingUnitsSnap.isEmpty) {
                val batch = db.batch()
                val starterIds = listOf(
                    "infantry_alpha" to 0L,
                    "arc_fordo" to 1L,
                    "commando_delta" to 2L,
                    "heavy_z6" to 3L,
                    "leader_clone_rex" to DeploymentConfig.LEADER_SLOT.toLong(),
                    "leader_jedi_kenobi" to DeploymentConfig.UNASSIGNED_SLOT.toLong(),
                    "ship_venator_resolute" to DeploymentConfig.UNASSIGNED_SLOT.toLong(),
                )
                for ((templateId, slot) in starterIds) {
                    val template = UnitCatalog.templateById(templateId)
                    val docRef = userDoc(uid).collection("units").document("unit_$templateId")
                    batch.set(docRef, buildNewUnitMap(template, slot))
                }
                batch.commit().await()
            } else {
                // Non-destructive migration for existing 6-squad / 2-leader saves:
                // keeps ALL owned units, XP, stats, equipment, and abilities intact.
                val records = existingUnitsSnap.documents.mapNotNull { doc ->
                    val rawCat = doc.getString("category") ?: return@mapNotNull null
                    val category = runCatching { UnitCategory.valueOf(rawCat) }.getOrNull() ?: return@mapNotNull null
                    val slot = (doc.getLong("deployedSlot") ?: DeploymentConfig.UNASSIGNED_SLOT.toLong()).toInt()
                    DeploymentConfig.UnitSlotRecord(id = doc.id, category = category, currentSlot = slot)
                }
                val migration = DeploymentConfig.computeSlotMigration(records)
                if (migration.isNotEmpty()) {
                    val batch = db.batch()
                    for ((unitId, newSlot) in migration) {
                        batch.update(
                            userDoc(uid).collection("units").document(unitId),
                            mapOf(
                                "deployedSlot" to newSlot.toLong(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                    batch.commit().await()
                }
            }

            val existingIntelSnap = userDoc(uid).collection("intel").get().await()
            if (existingIntelSnap.isEmpty) {
                val batch = db.batch()
                for (cmd in CampaignCatalog.commanders) {
                    val docRef = userDoc(uid).collection("intel").document(cmd.id)
                    batch.set(
                        docRef,
                        mapOf(
                            "commanderId" to cmd.id,
                            "encounters" to 0L,
                            "defeats" to 0L,
                            "captured" to false,
                            "intelConfidence" to 45L,
                            "intelFreshness" to 55L,
                            "lastTactic" to cmd.personality.name,
                            "assignedRecon" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    private fun buildNewUnitMap(template: UnitTemplate, deployedSlot: Long): Map<String, Any> = mapOf(
        "templateId" to template.id,
        "category" to template.category.name,
        "level" to 1L,
        "xp" to 0L,
        "trainedWisdom" to 0L,
        "trainedConstitution" to 0L,
        "trainedStrength" to 0L,
        "trainedCharisma" to 0L,
        "equippedWeaponId" to template.defaultWeaponId,
        "equippedArmorId" to template.defaultArmorId,
        "equippedChipId" to template.defaultChipId,
        "weaponRank" to 1L,
        "armorRank" to 1L,
        "chipRank" to 1L,
        "selectedActiveId" to template.activeOptions.first().id,
        "selectedPassiveId" to template.passiveOptions.first().id,
        "activeRank" to 1L,
        "passiveRank" to 1L,
        "ultimateRank" to 1L,
        "battlesFought" to 0L,
        "deployedSlot" to deployedSlot,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    suspend fun recruitUnit(template: UnitTemplate, currentCredits: Long, deployedSlot: Long): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/units/unit_${template.id}"
        return try {
            require(currentCredits >= template.recruitCostCredits) { "Insufficient Requisition Credits." }
            val batch = db.batch()
            batch.update(
                userDoc(uid),
                mapOf(
                    "credits" to (currentCredits - template.recruitCostCredits).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                userDoc(uid).collection("units").document("unit_${template.id}"),
                buildNewUnitMap(template, deployedSlot)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setDeploymentSlot(unitId: String, newSlot: Int): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/units/$unitId"
        return try {
            require(newSlot in DeploymentConfig.VALID_SLOT_RANGE) {
                "Slot must be between ${DeploymentConfig.UNASSIGNED_SLOT} and ${DeploymentConfig.LEADER_SLOT}"
            }
            userDoc(uid).collection("units").document(unitId).update(
                mapOf(
                    "deployedSlot" to newSlot.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun allocateTrainingPoint(unit: UnitProgressionDoc, attr: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/units/${unit.id}"
        return try {
            val field = when (attr) {
                "WISDOM" -> "trainedWisdom" to (unit.trainedWisdom + 1L).coerceAtMost(500L)
                "CONSTITUTION" -> "trainedConstitution" to (unit.trainedConstitution + 1L).coerceAtMost(500L)
                "STRENGTH" -> "trainedStrength" to (unit.trainedStrength + 1L).coerceAtMost(500L)
                else -> "trainedCharisma" to (unit.trainedCharisma + 1L).coerceAtMost(500L)
            }
            userDoc(uid).collection("units").document(unit.id).update(
                mapOf(
                    field.first to field.second,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun respecTrainingPoints(unitId: String, currentCredits: Long): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/units/$unitId"
        return try {
            require(currentCredits >= ProgressionRules.RESPEC_COST_CREDITS) { "Not enough credits to respec." }
            val batch = db.batch()
            batch.update(
                userDoc(uid),
                mapOf(
                    "credits" to (currentCredits - ProgressionRules.RESPEC_COST_CREDITS).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                userDoc(uid).collection("units").document(unitId),
                mapOf(
                    "trainedWisdom" to 0L,
                    "trainedConstitution" to 0L,
                    "trainedStrength" to 0L,
                    "trainedCharisma" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUnitLoadout(
        unitId: String,
        weaponId: String,
        armorId: String,
        chipId: String,
        activeId: String,
        passiveId: String,
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/units/$unitId"
        return try {
            userDoc(uid).collection("units").document(unitId).update(
                mapOf(
                    "equippedWeaponId" to weaponId,
                    "equippedArmorId" to armorId,
                    "equippedChipId" to chipId,
                    "selectedActiveId" to activeId,
                    "selectedPassiveId" to passiveId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeUnitEquipment(
        unit: UnitProgressionDoc,
        slotKey: String,
        currentCredits: Long,
        currentSalvage: Long,
        creditCost: Long,
        salvageCost: Long,
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/units/${unit.id}"
        return try {
            require(currentCredits >= creditCost && currentSalvage >= salvageCost) { "Insufficient resources." }
            val updateField = when (slotKey) {
                "WEAPON" -> "weaponRank" to (unit.weaponRank + 1L).coerceAtMost(20L)
                "ARMOR" -> "armorRank" to (unit.armorRank + 1L).coerceAtMost(20L)
                "CHIP" -> "chipRank" to (unit.chipRank + 1L).coerceAtMost(20L)
                "ACTIVE" -> "activeRank" to (unit.activeRank + 1L).coerceAtMost(10L)
                "PASSIVE" -> "passiveRank" to (unit.passiveRank + 1L).coerceAtMost(10L)
                else -> "ultimateRank" to (unit.ultimateRank + 1L).coerceAtMost(10L)
            }
            val batch = db.batch()
            batch.update(
                userDoc(uid),
                mapOf(
                    "credits" to (currentCredits - creditCost).coerceAtLeast(0L),
                    "salvage" to (currentSalvage - salvageCost).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                userDoc(uid).collection("units").document(unit.id),
                mapOf(
                    updateField.first to updateField.second,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeOrbitalWing(currentRank: Long, currentCredits: Long, creditCost: Long): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            require(currentRank < 10L && currentCredits >= creditCost) { "Cannot upgrade Orbital Wing." }
            userDoc(uid).update(
                mapOf(
                    "credits" to (currentCredits - creditCost).coerceAtLeast(0L),
                    "orbitalWingRank" to (currentRank + 1L).coerceAtMost(10L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReconAssignment(intel: CommanderIntelDoc): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/intel/${intel.commanderId}"
        return try {
            val newAssigned = !intel.assignedRecon
            val newFreshness = if (newAssigned) (intel.intelFreshness + 15L).coerceAtMost(100L) else intel.intelFreshness
            userDoc(uid).collection("intel").document(intel.commanderId).update(
                mapOf(
                    "assignedRecon" to newAssigned,
                    "intelFreshness" to newFreshness,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordBattleResult(
        profile: CommanderProfileDoc,
        missionId: String,
        existingMission: MissionProgressDoc?,
        commanderId: String,
        existingIntel: CommanderIntelDoc?,
        victory: Boolean,
        stars: Int,
        durationSec: Int,
        creditsEarned: Int,
        salvageEarned: Int,
        commanderDefeated: Boolean,
        finalEnemyTactic: String,
        unitDocs: List<UnitProgressionDoc>,
        xpAwards: List<UnitBattleXpAward>,
        allIntelDocs: List<CommanderIntelDoc>,
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            val batch = db.batch()

            // 1. Update Commander Profile
            batch.update(
                userDoc(uid),
                mapOf(
                    "credits" to (profile.credits + creditsEarned).coerceAtMost(999999999L),
                    "salvage" to (profile.salvage + salvageEarned).coerceAtMost(999999999L),
                    "totalBattles" to profile.totalBattles + 1L,
                    "victories" to profile.victories + (if (victory) 1L else 0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // 2. Update Mission Progress
            val missionRef = userDoc(uid).collection("missions").document(missionId)
            if (existingMission == null) {
                batch.set(
                    missionRef,
                    mapOf(
                        "missionId" to missionId,
                        "completed" to victory,
                        "stars" to (if (victory) stars.toLong().coerceIn(1L, 3L) else 0L),
                        "bestTimeSec" to (if (victory) durationSec.toLong().coerceIn(1L, 36000L) else 0L),
                        "clears" to (if (victory) 1L else 0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                val bestStars = maxOf(existingMission.stars, if (victory) stars.toLong() else 0L).coerceIn(0L, 3L)
                val bestTime = when {
                    !victory -> existingMission.bestTimeSec
                    existingMission.bestTimeSec == 0L -> durationSec.toLong()
                    else -> minOf(existingMission.bestTimeSec, durationSec.toLong())
                }.coerceIn(0L, 36000L)
                batch.update(
                    missionRef,
                    mapOf(
                        "completed" to (existingMission.completed || victory),
                        "stars" to bestStars,
                        "bestTimeSec" to bestTime,
                        "clears" to existingMission.clears + (if (victory) 1L else 0L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // 3. Apply Hybrid XP & Leveling to deployed units
            val awardMap = xpAwards.associateBy { it.unitId }
            for (unit in unitDocs) {
                val award = awardMap[unit.id] ?: continue
                var lv = unit.level.toInt().coerceIn(1, ProgressionRules.MAX_LEVEL)
                var xp = unit.xp.toInt() + award.xpGained
                while (lv < ProgressionRules.MAX_LEVEL && xp >= ProgressionRules.xpRequiredForLevel(lv)) {
                    xp -= ProgressionRules.xpRequiredForLevel(lv)
                    lv++
                }
                if (lv >= ProgressionRules.MAX_LEVEL) xp = 0
                batch.update(
                    userDoc(uid).collection("units").document(unit.id),
                    mapOf(
                        "level" to lv.toLong(),
                        "xp" to xp.toLong(),
                        "battlesFought" to unit.battlesFought + 1L,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // 4. Update Enemy Commander Intel & Recon freshness
            val intelRef = userDoc(uid).collection("intel").document(commanderId)
            val prevEnc = existingIntel?.encounters ?: 0L
            val prevDef = existingIntel?.defeats ?: 0L
            val prevCaptured = existingIntel?.captured ?: false
            val newConf = ((existingIntel?.intelConfidence ?: 45L) + (if (victory) 18L else 8L)).coerceIn(0L, 100L)
            val newFresh = 100L
            if (existingIntel == null) {
                batch.set(
                    intelRef,
                    mapOf(
                        "commanderId" to commanderId,
                        "encounters" to 1L,
                        "defeats" to (if (commanderDefeated) 1L else 0L),
                        "captured" to (victory && commanderDefeated),
                        "intelConfidence" to newConf,
                        "intelFreshness" to newFresh,
                        "lastTactic" to finalEnemyTactic.take(64),
                        "assignedRecon" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.update(
                    intelRef,
                    mapOf(
                        "encounters" to prevEnc + 1L,
                        "defeats" to prevDef + (if (commanderDefeated) 1L else 0L),
                        "captured" to (prevCaptured || (victory && commanderDefeated)),
                        "intelConfidence" to newConf,
                        "intelFreshness" to newFresh,
                        "lastTactic" to finalEnemyTactic.take(64),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            // Passive recon tick on other theaters
            for (other in allIntelDocs) {
                if (other.commanderId == commanderId) continue
                if (other.assignedRecon) {
                    batch.update(
                        userDoc(uid).collection("intel").document(other.commanderId),
                        mapOf(
                            "intelConfidence" to (other.intelConfidence + 12L).coerceAtMost(100L),
                            "intelFreshness" to (other.intelFreshness + 20L).coerceAtMost(100L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CampaignRepo", "Failed to record battle result", e)
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
