package com.example.wear.di

import android.content.Context
import com.example.data.local.BankAccountDao
import com.example.data.local.BankDatabase
import com.example.data.local.TransactionDao
import com.example.data.local.createDatabase
import com.example.data.local.getDatabaseBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt singleton DI module providing [BankDatabase] and its Room DAOs for the Wear OS app.
 */
@Module
@InstallIn(SingletonComponent::class)
object WearDatabaseModule {

    /** Provides the singleton Room [BankDatabase] instance on Wear OS. */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BankDatabase {
        return createDatabase(getDatabaseBuilder(context))
    }

    /** Provides the [BankAccountDao] from [database]. */
    @Provides
    fun provideBankAccountDao(database: BankDatabase): BankAccountDao {
        return database.bankAccountDao()
    }

    /** Provides the [TransactionDao] from [database]. */
    @Provides
    fun provideTransactionDao(database: BankDatabase): TransactionDao {
        return database.transactionDao()
    }
}
