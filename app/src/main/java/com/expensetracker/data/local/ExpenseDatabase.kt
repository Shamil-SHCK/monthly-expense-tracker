package com.expensetracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.expensetracker.data.local.dao.CategoryDao
import com.expensetracker.data.local.dao.MoneySectionDao
import com.expensetracker.data.local.dao.TransactionDao
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.MoneySectionEntity
import com.expensetracker.data.local.entity.MoneySectionEntryEntity
import com.expensetracker.data.local.entity.TransactionEntity

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        MoneySectionEntity::class,
        MoneySectionEntryEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun moneySectionDao(): MoneySectionDao

    companion object {
        const val DATABASE_NAME = "expense_tracker_encrypted.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `money_sections` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `money_section_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sectionId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `note` TEXT,
                        `timestamp` INTEGER NOT NULL,
                        `isSettled` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`sectionId`) REFERENCES `money_sections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_money_section_entries_sectionId` ON `money_section_entries` (`sectionId`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `money_section_entries` ADD COLUMN `linkedTransactionId` INTEGER DEFAULT NULL"
                )
            }
        }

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

        val DEFAULT_SECTIONS = listOf(
            MoneySectionEntity(name = "Savings", kind = "SAVINGS", isDefault = true),
            MoneySectionEntity(name = "Credit to Get", kind = "CREDIT_TO_GET", isDefault = true),
            MoneySectionEntity(name = "Credit to Give", kind = "CREDIT_TO_GIVE", isDefault = true)
        )
    }
}
