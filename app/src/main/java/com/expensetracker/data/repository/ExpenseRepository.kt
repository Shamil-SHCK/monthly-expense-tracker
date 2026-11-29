package com.expensetracker.data.repository

import androidx.room.withTransaction
import com.expensetracker.data.local.ExpenseDatabase
import com.expensetracker.data.local.dao.CategoryDao
import com.expensetracker.data.local.dao.MoneySectionDao
import com.expensetracker.data.local.dao.TransactionDao
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.MoneySectionEntity
import com.expensetracker.data.local.entity.MoneySectionEntryEntity
import com.expensetracker.data.local.entity.TransactionEntity
import com.expensetracker.data.local.model.CategoryTotal
import com.expensetracker.data.local.model.MoneySectionWithEntries
import com.expensetracker.data.local.model.TransactionWithCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExpenseRepository @Inject constructor(
    private val database: ExpenseDatabase,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val moneySectionDao: MoneySectionDao
) {
    private val seedMutex = Mutex()
    private val sectionSeedMutex = Mutex()

    suspend fun ensureDefaultCategories() = seedMutex.withLock {
        if (categoryDao.countCategories() == 0) {
            categoryDao.insertAll(ExpenseDatabase.DEFAULT_CATEGORIES)
        }
    }

    suspend fun ensureDefaultSections() = sectionSeedMutex.withLock {
        if (moneySectionDao.countSections() == 0) {
            moneySectionDao.insertSections(ExpenseDatabase.DEFAULT_SECTIONS)
        }
    }

    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    fun getCategoriesByType(type: String): Flow<List<CategoryEntity>> =
        categoryDao.getCategoriesByType(type)

    fun getTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<TransactionWithCategory>> =
        transactionDao.getTransactionsInRange(startMillis, endMillis)

    suspend fun getTransactionsInRangeOnce(startMillis: Long, endMillis: Long): List<TransactionWithCategory> =
        transactionDao.getTransactionsInRangeOnce(startMillis, endMillis)

    fun getAllTransactions(): Flow<List<TransactionWithCategory>> =
        transactionDao.getAllTransactions()

    fun getTotalByTypeInRange(type: String, startMillis: Long, endMillis: Long): Flow<Long> =
        transactionDao.getTotalByTypeInRange(type, startMillis, endMillis)

    fun getNetBalanceBefore(beforeMillis: Long): Flow<Long> =
        transactionDao.getNetBalanceBefore(beforeMillis)

    suspend fun getNetBalanceBeforeOnce(beforeMillis: Long): Long =
        transactionDao.getNetBalanceBeforeOnce(beforeMillis)

    fun getCategoryTotalsInRange(
        type: String,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<CategoryTotal>> = transactionDao.getCategoryTotalsInRange(type, startMillis, endMillis)

    suspend fun insertTransaction(transaction: TransactionEntity): Long =
        transactionDao.insert(transaction)

    suspend fun updateTransaction(transaction: TransactionEntity) =
        transactionDao.update(transaction)

    suspend fun deleteTransaction(transaction: TransactionEntity) =
        transactionDao.delete(transaction)

    suspend fun deleteTransactionById(id: Long) =
        transactionDao.deleteById(id)

    suspend fun getAllCategoriesOnce(): List<CategoryEntity> =
        categoryDao.getAllCategoriesOnce()

    suspend fun getAllTransactionsOnce(): List<TransactionEntity> =
        transactionDao.getAllTransactionsOnce()

    // Money Sections
    fun getAllSectionsWithEntries(): Flow<List<MoneySectionWithEntries>> =
        moneySectionDao.getAllSectionsWithEntries()

    suspend fun getAllSectionsOnce(): List<MoneySectionEntity> =
        moneySectionDao.getAllSectionsOnce()

    suspend fun getAllSectionEntriesOnce(): List<MoneySectionEntryEntity> =
        moneySectionDao.getAllEntriesOnce()

    suspend fun insertSection(section: MoneySectionEntity): Long =
        moneySectionDao.insertSection(section)

    suspend fun updateSection(section: MoneySectionEntity) =
        moneySectionDao.updateSection(section)

    suspend fun deleteSection(section: MoneySectionEntity) =
        moneySectionDao.deleteSection(section)

    suspend fun insertSectionEntry(entry: MoneySectionEntryEntity): Long =
        moneySectionDao.insertEntry(entry)

    suspend fun saveTransactionWithSavingsSync(
        transaction: TransactionEntity,
        isEdit: Boolean,
        savingsEntryTitle: String
    ) {
        ensureDefaultSections()
        database.withTransaction {
            val txId = if (isEdit) {
                transactionDao.update(transaction)
                moneySectionDao.deleteEntryByLinkedTransactionId(transaction.id)
                transaction.id
            } else {
                transactionDao.insert(transaction)
            }

            if (transaction.type == "EXPENSE" && transaction.paymentMode == "Savings") {
                val savingsSection = moneySectionDao.getSectionByKind("SAVINGS")
                if (savingsSection != null) {
                    moneySectionDao.insertEntry(
                        MoneySectionEntryEntity(
                            sectionId = savingsSection.id,
                            title = savingsEntryTitle,
                            amountMinor = -transaction.amountMinor,
                            note = transaction.note,
                            timestamp = transaction.timestamp,
                            isSettled = false,
                            linkedTransactionId = txId
                        )
                    )
                }
            }
        }
    }

    suspend fun deleteTransactionWithSavingsSync(transaction: TransactionEntity) {
        database.withTransaction {
            moneySectionDao.deleteEntryByLinkedTransactionId(transaction.id)
            transactionDao.delete(transaction)
        }
    }

    suspend fun spendFromSection(
        section: MoneySectionEntity,
        title: String,
        amountMinor: Long,
        categoryId: Long,
        note: String?,
        timestamp: Long
    ) {
        val cleanTitle = title.trim()
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val modeLabel = if (section.kind == "SAVINGS") "Savings" else "Section: ${section.name}"
        database.withTransaction {
            val txId = transactionDao.insert(
                TransactionEntity(
                    type = "EXPENSE",
                    amountMinor = amountMinor,
                    categoryId = categoryId,
                    timestamp = timestamp,
                    paymentMode = modeLabel,
                    note = cleanNote ?: cleanTitle
                )
            )
            moneySectionDao.insertEntry(
                MoneySectionEntryEntity(
                    sectionId = section.id,
                    title = cleanTitle,
                    amountMinor = -amountMinor,
                    note = cleanNote,
                    timestamp = timestamp,
                    isSettled = false,
                    linkedTransactionId = txId
                )
            )
        }
    }

    suspend fun findUnsettledCreditEntry(sectionId: Long, personName: String): MoneySectionEntryEntity? =
        moneySectionDao.findUnsettledEntryByTitle(sectionId, personName)

    suspend fun addAmountToCreditEntry(
        entry: MoneySectionEntryEntity,
        addedAmountMinor: Long,
        additionalNote: String?,
        timestamp: Long
    ) {
        val mergedNote = when {
            additionalNote.isNullOrBlank() -> entry.note
            entry.note.isNullOrBlank() -> additionalNote.trim()
            else -> "${entry.note}; ${additionalNote.trim()}"
        }
        moneySectionDao.updateEntry(
            entry.copy(
                amountMinor = entry.amountMinor + addedAmountMinor,
                note = mergedNote,
                timestamp = timestamp
            )
        )
    }

    suspend fun reduceCreditEntry(
        entry: MoneySectionEntryEntity,
        reducedAmountMinor: Long,
        additionalNote: String?,
        timestamp: Long
    ) {
        val remaining = (entry.amountMinor - reducedAmountMinor).coerceAtLeast(0L)
        val mergedNote = when {
            additionalNote.isNullOrBlank() -> entry.note
            entry.note.isNullOrBlank() -> additionalNote.trim()
            else -> "${entry.note}; ${additionalNote.trim()}"
        }
        moneySectionDao.updateEntry(
            entry.copy(
                amountMinor = remaining,
                isSettled = remaining == 0L,
                note = mergedNote,
                timestamp = timestamp
            )
        )
    }

    suspend fun updateSectionEntry(entry: MoneySectionEntryEntity) =
        moneySectionDao.updateEntry(entry)

    suspend fun deleteSectionEntry(entry: MoneySectionEntryEntity) =
        moneySectionDao.deleteEntry(entry)

    suspend fun replaceAllData(
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        sections: List<MoneySectionEntity> = emptyList(),
        sectionEntries: List<MoneySectionEntryEntity> = emptyList()
    ) {
        database.withTransaction {
            transactionDao.deleteAll()
            categoryDao.deleteAll()
            moneySectionDao.deleteAllEntries()
            moneySectionDao.deleteAllSections()

            categoryDao.insertAll(categories)
            transactionDao.insertAll(transactions)
            if (sections.isNotEmpty()) {
                moneySectionDao.insertSections(sections)
                moneySectionDao.insertEntries(sectionEntries)
            } else {
                moneySectionDao.insertSections(ExpenseDatabase.DEFAULT_SECTIONS)
            }
        }
    }
}
