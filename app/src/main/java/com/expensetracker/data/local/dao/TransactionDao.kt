package com.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.expensetracker.data.local.entity.TransactionEntity
import com.expensetracker.data.local.model.CategoryTotal
import com.expensetracker.data.local.model.TransactionWithCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Transaction
    @Query("SELECT * FROM transactions WHERE timestamp >= :startMillis AND timestamp < :endMillis ORDER BY timestamp DESC, id DESC")
    fun getTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<TransactionWithCategory>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE timestamp >= :startMillis AND timestamp < :endMillis ORDER BY timestamp ASC, id ASC")
    suspend fun getTransactionsInRangeOnce(startMillis: Long, endMillis: Long): List<TransactionWithCategory>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun getAllTransactions(): Flow<List<TransactionWithCategory>>

    @Query("SELECT * FROM transactions ORDER BY timestamp ASC, id ASC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions WHERE type = :type AND paymentMode != 'Savings' AND paymentMode NOT LIKE 'Section:%' AND timestamp >= :startMillis AND timestamp < :endMillis")
    fun getTotalByTypeInRange(type: String, startMillis: Long, endMillis: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountMinor WHEN paymentMode = 'Savings' OR paymentMode LIKE 'Section:%' THEN 0 ELSE -amountMinor END), 0) FROM transactions WHERE timestamp < :beforeMillis")
    fun getNetBalanceBefore(beforeMillis: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountMinor WHEN paymentMode = 'Savings' OR paymentMode LIKE 'Section:%' THEN 0 ELSE -amountMinor END), 0) FROM transactions WHERE timestamp < :beforeMillis")
    suspend fun getNetBalanceBeforeOnce(beforeMillis: Long): Long

    @Query(
        """
        SELECT c.id AS categoryId, c.name AS categoryName, c.colorHex AS colorHex, c.type AS type,
               COALESCE(SUM(t.amountMinor), 0) AS totalMinor
        FROM transactions t
        INNER JOIN categories c ON t.categoryId = c.id
        WHERE t.type = :type AND t.timestamp >= :startMillis AND t.timestamp < :endMillis
        GROUP BY c.id, c.name, c.colorHex, c.type
        ORDER BY totalMinor DESC
        """
    )
    fun getCategoryTotalsInRange(type: String, startMillis: Long, endMillis: Long): Flow<List<CategoryTotal>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
