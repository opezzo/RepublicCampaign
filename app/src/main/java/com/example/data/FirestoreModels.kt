package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CommanderProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "Commander",
    val credits: Long = 500L,
    val salvage: Long = 80L,
    val totalBattles: Long = 0L,
    val victories: Long = 0L,
    val orbitalWingRank: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UnitProgressionDoc(
    @DocumentId val id: String = "",
    val templateId: String = "",
    val category: String = "SQUAD",
    val level: Long = 1L,
    val xp: Long = 0L,
    val trainedWisdom: Long = 0L,
    val trainedConstitution: Long = 0L,
    val trainedStrength: Long = 0L,
    val trainedCharisma: Long = 0L,
    val equippedWeaponId: String = "",
    val equippedArmorId: String = "",
    val equippedChipId: String = "",
    val weaponRank: Long = 1L,
    val armorRank: Long = 1L,
    val chipRank: Long = 1L,
    val selectedActiveId: String = "",
    val selectedPassiveId: String = "",
    val activeRank: Long = 1L,
    val passiveRank: Long = 1L,
    val ultimateRank: Long = 1L,
    val battlesFought: Long = 0L,
    val deployedSlot: Long = -1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MissionProgressDoc(
    @DocumentId val id: String = "",
    val missionId: String = "",
    val completed: Boolean = false,
    val stars: Long = 0L,
    val bestTimeSec: Long = 0L,
    val clears: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommanderIntelDoc(
    @DocumentId val id: String = "",
    val commanderId: String = "",
    val encounters: Long = 0L,
    val defeats: Long = 0L,
    val captured: Boolean = false,
    val intelConfidence: Long = 35L,
    val intelFreshness: Long = 40L,
    val lastTactic: String = "BALANCED_LINE",
    val assignedRecon: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
