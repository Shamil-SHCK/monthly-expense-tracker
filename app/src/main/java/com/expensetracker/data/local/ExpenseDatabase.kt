package com.expensetracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.expensetracker.data.local.dao.CategoryDao
import com.expensetracker.data.local.dao.TransactionDao
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.TransactionEntity

@Database(
    entities = [TransactionEntity::class, CategoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        const val DATABASE_NAME = "expense_tracker_encrypted.db"

        val DEFAULT_CATEGORIES = listOf(
            // Income categories
            CategoryEntity(name = "Salary", type = "INCOME", colorHex = "#2E7D32"),
            CategoryEntity(name = "Allowance", type = "INCOME", colorHex = "#00897B"),
            CategoryEntity(name = "Freelance", type = "INCOME", colorHex = "#0288D1"),
            CategoryEntity(name = "Other", type = "INCOME", colorHex = "#546E7A"),
            // Expense categories
            CategoryEntity(name = "Food", type = "EXPENSE", colorHex = "#E65100"),
            CategoryEntity(name = "Travel", type = "EXPENSE", colorHex = "#1565C0"),
            CategoryEntity(name = "Bills", type = "EXPENSE", colorHex = "#6A1B9A"),
            CategoryEntity(name = "Shopping", type = "EXPENSE", colorHex = "#C2185B"),
            CategoryEntity(name = "Health", type = "EXPENSE", colorHex = "#C62828"),
            CategoryEntity(name = "Other", type = "EXPENSE", colorHex = "#5D4037")
        )
    }
}
