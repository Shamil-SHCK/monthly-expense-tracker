package com.expensetracker.data.repository

import androidx.room.withTransaction
import com.expensetracker.data.local.ExpenseDatabase
import com.expensetracker.data.local.dao.CategoryDao
import com.expensetracker.data.local.dao.TransactionDao
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.TransactionEntity
import com.expensetracker.data.local.model.CategoryTotal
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
    private val categoryDao: CategoryDao
) {
    private val seedMutex = Mutex()

    suspend fun ensureDefaultCategories() = seedMutex.withLock {
        if (categoryDao.countCategories() == 0) {
            categoryDao.insertAll(ExpenseDatabase.DEFAULT_CATEGORIES)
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

    suspend fun replaceAllData(
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>
    ) {
        database.withTransaction {
            transactionDao.deleteAll()
            categoryDao.deleteAll()
            categoryDao.insertAll(categories)
            transactionDao.insertAll(transactions)
        }
    }
}
