package com.expensetracker.data.local.model

import androidx.room.Embedded
import androidx.room.Relation
import com.expensetracker.data.local.entity.MoneySectionEntity
import com.expensetracker.data.local.entity.MoneySectionEntryEntity

data class MoneySectionWithEntries(
    @Embedded val section: MoneySectionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sectionId"
    )
    val entries: List<MoneySectionEntryEntity>
)
