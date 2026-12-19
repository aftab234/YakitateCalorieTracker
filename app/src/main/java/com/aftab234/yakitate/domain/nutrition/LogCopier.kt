package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodLogEntity

/** Builds the new rows for "Copy to…": one entry or a whole AI meal group, to any day, meal and time. */
object LogCopier {

    /**
     * Copies of [logs] on [dateIso] under [mealSlot] at [loggedAtEpochMs].
     *
     * Each copy keeps its source (so a copied coffee still counts toward caffeine). Copying several
     * entries keeps them together as one new group (titled [groupTitle] when given) with a fresh id,
     * so the copy and the original stay independent; a single copied entry stands alone.
     */
    fun copiesOf(
        logs: List<FoodLogEntity>,
        dateIso: String,
        mealSlot: String,
        loggedAtEpochMs: Long,
        groupTitle: String? = null,
        newGroupId: () -> String = { "grp_${java.util.UUID.randomUUID().toString().take(8)}" }
    ): List<FoodLogEntity> {
        if (logs.isEmpty()) return emptyList()
        val groupId = if (logs.size > 1) newGroupId() else null
        return logs.map { log ->
            log.copy(
                id = 0,
                dateIso = dateIso,
                mealSlot = mealSlot,
                loggedAtEpochMs = loggedAtEpochMs,
                mealGroupId = groupId,
                mealGroupTitle = if (groupId != null) (groupTitle ?: log.mealGroupTitle) else null
            )
        }
    }
}
