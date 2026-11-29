package com.expensetracker.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.expensetracker.data.local.ExpenseDatabase
import com.expensetracker.data.local.dao.CategoryDao
import com.expensetracker.data.local.dao.MoneySectionDao
import com.expensetracker.data.local.dao.TransactionDao
import com.expensetracker.data.security.DatabaseKeyManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideExpenseDatabase(
        @ApplicationContext context: Context,
        keyManager: DatabaseKeyManager,
        databaseProvider: Provider<ExpenseDatabase>
    ): ExpenseDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = runBlocking(Dispatchers.IO) {
            keyManager.getOrCreatePassphrase()
        }
        val factory = SupportOpenHelperFactory(passphrase)

        return Room.databaseBuilder(
            context,
            ExpenseDatabase::class.java,
            ExpenseDatabase.DATABASE_NAME
        )
            .openHelperFactory(factory)
            .addMigrations(ExpenseDatabase.MIGRATION_1_2, ExpenseDatabase.MIGRATION_2_3)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        val database = databaseProvider.get()
                        val categoryDao = database.categoryDao()
                        if (categoryDao.countCategories() == 0) {
                            categoryDao.insertAll(ExpenseDatabase.DEFAULT_CATEGORIES)
                        }
                        val sectionDao = database.moneySectionDao()
                        if (sectionDao.countSections() == 0) {
                            sectionDao.insertSections(ExpenseDatabase.DEFAULT_SECTIONS)
                        }
                    }
                }
            })
            .build()
    }

    @Provides
    fun provideTransactionDao(database: ExpenseDatabase): TransactionDao =
        database.transactionDao()

    @Provides
    fun provideCategoryDao(database: ExpenseDatabase): CategoryDao =
        database.categoryDao()

    @Provides
    fun provideMoneySectionDao(database: ExpenseDatabase): MoneySectionDao =
        database.moneySectionDao()
}
