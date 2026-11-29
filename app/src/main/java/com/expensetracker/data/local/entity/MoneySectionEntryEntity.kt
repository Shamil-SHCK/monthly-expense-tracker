package com.expensetracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "money_section_entries",
    foreignKeys = [
        ForeignKey(
            entity = MoneySectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sectionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sectionId"])]
)
data class MoneySectionEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sectionId: Long,
    val title: String, // Person name or savings/account label
    val amountMinor: Long,
    val note: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isSettled: Boolean = false,
    val linkedTransactionId: Long? = null
)
