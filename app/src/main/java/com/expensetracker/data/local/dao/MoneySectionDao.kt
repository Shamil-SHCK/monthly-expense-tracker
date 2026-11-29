package com.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.expensetracker.data.local.entity.MoneySectionEntity
import com.expensetracker.data.local.entity.MoneySectionEntryEntity
import com.expensetracker.data.local.model.MoneySectionWithEntries
import kotlinx.coroutines.flow.Flow

@Dao
interface MoneySectionDao {

    @Transaction
    @Query("SELECT * FROM money_sections ORDER BY isDefault DESC, id ASC")
    fun getAllSectionsWithEntries(): Flow<List<MoneySectionWithEntries>>

    @Query("SELECT COUNT(*) FROM money_sections")
    suspend fun countSections(): Int

    @Query("SELECT * FROM money_sections ORDER BY id ASC")
    suspend fun getAllSectionsOnce(): List<MoneySectionEntity>

    @Query("SELECT * FROM money_section_entries ORDER BY timestamp DESC, id DESC")
    suspend fun getAllEntriesOnce(): List<MoneySectionEntryEntity>

    @Query("SELECT * FROM money_sections WHERE kind = :kind ORDER BY id ASC LIMIT 1")
    suspend fun getSectionByKind(kind: String): MoneySectionEntity?

    @Query("SELECT * FROM money_section_entries WHERE sectionId = :sectionId AND LOWER(TRIM(title)) = LOWER(TRIM(:title)) AND isSettled = 0 LIMIT 1")
    suspend fun findUnsettledEntryByTitle(sectionId: Long, title: String): MoneySectionEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSection(section: MoneySectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSections(sections: List<MoneySectionEntity>)

    @Update
    suspend fun updateSection(section: MoneySectionEntity)

    @Delete
    suspend fun deleteSection(section: MoneySectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: MoneySectionEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<MoneySectionEntryEntity>)

    @Update
    suspend fun updateEntry(entry: MoneySectionEntryEntity)

    @Delete
    suspend fun deleteEntry(entry: MoneySectionEntryEntity)

    @Query("DELETE FROM money_section_entries WHERE linkedTransactionId = :transactionId")
    suspend fun deleteEntryByLinkedTransactionId(transactionId: Long)

    @Query("DELETE FROM money_section_entries")
    suspend fun deleteAllEntries()

    @Query("DELETE FROM money_sections")
    suspend fun deleteAllSections()
}
