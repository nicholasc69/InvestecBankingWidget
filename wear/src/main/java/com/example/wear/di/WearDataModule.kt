package com.example.wear.di

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.data.local.BankAccountDao
import com.example.data.local.TransactionDao
import com.example.data.repository.AndroidKeyValueSettings
import com.example.data.repository.BankRepository
import com.example.data.repository.KeyValueSettings
import com.example.data.repository.SecurePreferences
import com.example.wear.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt singleton DI module providing encrypted settings, DataStore, and [BankRepository] for Wear OS,
 * automatically refreshing [com.example.wear.widget.BankWearWidget] whenever a sync completes.
 */
@Module
@InstallIn(SingletonComponent::class)
object WearDataModule {

    /** Provides the Preferences [DataStore] for Wear OS settings. */
    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        return PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile("wear_investec_settings") }
        )
    }

    /** Provides AndroidKeyStore AES-256-GCM encrypted [SharedPreferences] for Wear OS credentials. */
    @Provides
    @Singleton
    fun provideEncryptedSharedPreferences(@ApplicationContext context: Context): SharedPreferences {
        return SecurePreferences.create(context, "wear_secure_investec_prefs")
    }

    /** Provides the shared [KeyValueSettings] instance with build-configured sandbox defaults. */
    @Provides
    @Singleton
    fun provideKeyValueSettings(
        dataStore: DataStore<Preferences>,
        encryptedPrefs: SharedPreferences
    ): KeyValueSettings {
        return AndroidKeyValueSettings(
            dataStore = dataStore,
            encryptedPrefs = encryptedPrefs,
            defaultSandboxClientId = BuildConfig.SANDBOX_CLIENT_ID,
            defaultSandboxClientSecret = BuildConfig.SANDBOX_CLIENT_SECRET,
            defaultSandboxApiKey = BuildConfig.SANDBOX_API_KEY
        )
    }

    /** Provides the singleton [BankRepository] wired to refresh the Glance Wear widget after sync. */
    @Provides
    @Singleton
    fun provideBankRepository(
        @ApplicationContext context: Context,
        accountDao: BankAccountDao,
        transactionDao: TransactionDao,
        settings: KeyValueSettings
    ): BankRepository {
        return BankRepository(accountDao, transactionDao, settings).apply {
            onSyncCompleted = {
                try {
                    com.example.wear.widget.BankWearWidget.requestUpdateAsync(context)
                } catch (e: Exception) {
                    android.util.Log.e("WearDataModule", "Error updating Wear widget: ${e.message}")
                }
            }
        }
    }
}
