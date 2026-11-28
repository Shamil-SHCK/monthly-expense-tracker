package com.expensetracker.data.local.model

data class MonthlyTotal(
    val yearMonth: String, // e.g. "2026-11"
    val incomeMinor: Long,
    val expenseMinor: Long
)
