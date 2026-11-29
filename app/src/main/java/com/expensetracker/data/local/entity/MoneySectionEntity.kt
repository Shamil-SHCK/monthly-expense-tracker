package com.expensetracker.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "money_sections")
data class MoneySectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val kind: String, // "SAVINGS", "CREDIT_TO_GET", "CREDIT_TO_GIVE", "CUSTOM"
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
