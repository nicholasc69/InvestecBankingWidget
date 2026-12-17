package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.ConstructedBy
import androidx.room.RoomDatabaseConstructor
import com.example.data.model.BankAccountEntity
import com.example.data.model.TransactionEntity
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for cached Investec bank accounts, ordered with Private Bank accounts prioritized first.
 */
@Dao
interface BankAccountDao {
    /** Observes all cached accounts reactively. */
    @Query("SELECT * FROM bank_accounts ORDER BY CASE WHEN productName LIKE '%Private%' OR accountName LIKE '%Private%' THEN 0 ELSE 1 END ASC, productName ASC, accountName ASC")
    fun getAccountsFlow(): Flow<List<BankAccountEntity>>

    /** Returns a one-shot snapshot of all cached accounts. */
    @Query("SELECT * FROM bank_accounts ORDER BY CASE WHEN productName LIKE '%Private%' OR accountName LIKE '%Private%' THEN 0 ELSE 1 END ASC, productName ASC, accountName ASC")
    suspend fun getAccounts(): List<BankAccountEntity>

    /** Returns the cached account matching [accountId], or `null` if absent. */
    @Query("SELECT * FROM bank_accounts WHERE accountId = :accountId")
    suspend fun getAccountById(accountId: String): BankAccountEntity?

    /** Observes the cached account matching [accountId]. */
    @Query("SELECT * FROM bank_accounts WHERE accountId = :accountId")
    fun getAccountByIdFlow(accountId: String): Flow<BankAccountEntity?>

    /** Inserts or replaces [accounts] in the local cache. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<BankAccountEntity>)

    /** Deletes all cached accounts. */
    @Query("DELETE FROM bank_accounts")
    suspend fun clearAccounts()

    /** Atomically replaces the entire cached account set with [accounts]. */
    @Transaction
    suspend fun replaceAccounts(accounts: List<BankAccountEntity>) {
        clearAccounts()
        insertAccounts(accounts)
    }
}

/**
 * Room DAO for cached account transactions ordered newest-first by posting date and row ID.
 */
@Dao
interface TransactionDao {
    /** Observes the 5 most recent transactions for [accountId]. */
    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY postingDate DESC, id DESC LIMIT 5")
    fun getLastFiveTransactionsFlow(accountId: String): Flow<List<TransactionEntity>>

    /** Returns the 5 most recent transactions for [accountId]. */
    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY postingDate DESC, id DESC LIMIT 5")
    suspend fun getLastFiveTransactions(accountId: String): List<TransactionEntity>

    /** Returns the 5 most recent transactions across all [accountIds]. */
    @Query("SELECT * FROM transactions WHERE accountId IN (:accountIds) ORDER BY postingDate DESC, id DESC LIMIT 5")
    suspend fun getLastFiveTransactionsForAccounts(accountIds: List<String>): List<TransactionEntity>

    /** Returns all cached transactions for [accountId], ordered newest-first. */
    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY postingDate DESC, id DESC")
    suspend fun getAllTransactions(accountId: String): List<TransactionEntity>

    /** Returns all cached transactions across [accountIds], ordered newest-first. */
    @Query("SELECT * FROM transactions WHERE accountId IN (:accountIds) ORDER BY postingDate DESC, id DESC")
    suspend fun getAllTransactionsForAccounts(accountIds: List<String>): List<TransactionEntity>

    /** Inserts or replaces [transactions] in the local cache. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    /** Removes all cached transactions belonging to [accountId]. */
    @Query("DELETE FROM transactions WHERE accountId = :accountId")
    suspend fun deleteTransactionsForAccount(accountId: String)

    /** Atomically replaces all cached transactions for [accountId] with [transactions]. */
    @Transaction
    suspend fun replaceTransactionsForAccount(
        accountId: String,
        transactions: List<TransactionEntity>
    ) {
        deleteTransactionsForAccount(accountId)
        insertTransactions(transactions)
    }
}

/**
 * Multiplatform Room database persisting offline-first Investec accounts and transactions.
 */
@Database(
    entities = [BankAccountEntity::class, TransactionEntity::class],
    version = 2,
    exportSchema = false
)
@ConstructedBy(BankDatabaseConstructor::class)
abstract class BankDatabase : RoomDatabase() {
    /** Returns the [BankAccountDao] for account queries and updates. */
    abstract fun bankAccountDao(): BankAccountDao

    /** Returns the [TransactionDao] for transaction queries and updates. */
    abstract fun transactionDao(): TransactionDao
}

/** Room KMP compiler-generated constructor hook for [BankDatabase]. */
@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object BankDatabaseConstructor : RoomDatabaseConstructor<BankDatabase> {
    override fun initialize(): BankDatabase
}

/**
 * Creates a platform-specific [RoomDatabase.Builder] for [BankDatabase].
 *
 * @param context Platform context (Android `Context` on Android targets).
 */
expect fun getDatabaseBuilder(context: Any? = null): RoomDatabase.Builder<BankDatabase>

/**
 * Builds a [BankDatabase] instance from [builder] with destructive migration fallback enabled.
 */
fun createDatabase(builder: RoomDatabase.Builder<BankDatabase>): BankDatabase {
    return builder
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
}
