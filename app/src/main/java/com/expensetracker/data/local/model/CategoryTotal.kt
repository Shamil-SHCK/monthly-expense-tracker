package com.expensetracker.data.local.model

data class CategoryTotal(
    val categoryId: Long,
    val categoryName: String,
    val colorHex: String,
    val type: String,
    val totalMinor: Long
)
