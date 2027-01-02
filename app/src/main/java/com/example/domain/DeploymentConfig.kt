package com.example.domain

/**
 * Single source of truth for Republic Commander active battlefield deployment limits.
 * Players may own an unlimited roster of squads, leaders, and ships, but only
 * 4 active Clone squads (slots 0..3) and 1 active leader (slot 4) enter battle.
 */
object DeploymentConfig {
    const val MAX_DEPLOYED_SQUADS = 4
    const val MAX_DEPLOYED_LEADERS = 1
    const val TOTAL_ACTIVE_SLOTS = MAX_DEPLOYED_SQUADS + MAX_DEPLOYED_LEADERS
    const val UNASSIGNED_SLOT = -1
    const val LEADER_SLOT = 4
    val SQUAD_SLOT_RANGE: IntRange = 0 until MAX_DEPLOYED_SQUADS
    val VALID_SLOT_RANGE: IntRange = UNASSIGNED_SLOT..LEADER_SLOT
    const val BATTLEFIELD_LANE_COUNT = 5

    fun isSquadSlot(slot: Int): Boolean = slot in SQUAD_SLOT_RANGE

    fun isLeaderSlot(slot: Int): Boolean = slot == LEADER_SLOT

    fun nextAvailableSquadSlot(usedSlots: Set<Int>): Int? =
        SQUAD_SLOT_RANGE.firstOrNull { it !in usedSlots }

    fun nextAvailableLeaderSlot(usedSlots: Set<Int>): Int? =
        if (LEADER_SLOT !in usedSlots) LEADER_SLOT else null

    /**
     * Represents a minimal saved unit assignment record for non-destructive migration
     * from legacy 6-squad / 2-leader saves to the 4-squad / 1-leader configuration.
     */
    data class UnitSlotRecord(
        val id: String,
        val category: UnitCategory,
        val currentSlot: Int,
    )

    /**
     * Safely normalizes existing saved deployment slots to 4 squads (0..3) and 1 leader (4).
     * Never removes units or alters progression: excess deployed units are moved to reserve (-1).
     * Returns a map of unitId -> newSlot containing ONLY units whose slot must change.
     */
    fun computeSlotMigration(records: List<UnitSlotRecord>): Map<String, Int> {
        val updates = mutableMapOf<String, Int>()

        val deployedSquads = records
            .filter { it.category == UnitCategory.SQUAD && it.currentSlot >= 0 }
            .sortedWith(compareBy<UnitSlotRecord> { it.currentSlot }.thenBy { it.id })

        deployedSquads.forEachIndexed { index, record ->
            val targetSlot = if (index < MAX_DEPLOYED_SQUADS) index else UNASSIGNED_SLOT
            if (record.currentSlot != targetSlot) {
                updates[record.id] = targetSlot
            }
        }

        val deployedLeaders = records
            .filter { it.category == UnitCategory.LEADER && it.currentSlot >= 0 }
            .sortedWith(compareBy<UnitSlotRecord> { it.currentSlot }.thenBy { it.id })

        deployedLeaders.forEachIndexed { index, record ->
            val targetSlot = if (index < MAX_DEPLOYED_LEADERS) LEADER_SLOT else UNASSIGNED_SLOT
            if (record.currentSlot != targetSlot) {
                updates[record.id] = targetSlot
            }
        }

        // Ships are never deployed into the 5 ground active slots
        records.filter { it.category == UnitCategory.SHIP && it.currentSlot != UNASSIGNED_SLOT }
            .forEach { updates[it.id] = UNASSIGNED_SLOT }

        // Guard against any corrupted negative or out-of-range unassigned entries
        records.filter { it.currentSlot < UNASSIGNED_SLOT }
            .forEach { updates[it.id] = UNASSIGNED_SLOT }

        return updates
    }
}
