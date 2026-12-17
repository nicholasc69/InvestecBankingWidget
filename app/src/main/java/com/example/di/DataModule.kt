package com.example.di

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.glance.appwidget.updateAll
import com.example.BuildConfig
import com.example.data.local.BankAccountDao
import com.example.data.local.TransactionDao
import com.example.data.repository.BankRepository
import com.example.data.repository.KeyValueSettings
import com.example.data.repository.SecurePreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Singleton

typealias AndroidKeyValueSettings = com.example.data.repository.AndroidKeyValueSettings

/**
 * Hilt singleton DI module wiring encrypted settings, DataStore, and [BankRepository] for `:app`,
 * including post-sync Glance widget refreshes and Wear OS DataLayer pushes.
 */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    private val widgetUpdateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Provides the Preferences [DataStore] used for reactive sandbox mode preferences. */
    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        return PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile("investec_settings") }
        )
    }

    /** Provides AndroidKeyStore AES-256-GCM encrypted [SharedPreferences] for API credentials. */
    @Provides
    @Singleton
    fun provideEncryptedSharedPreferences(@ApplicationContext context: Context): SharedPreferences {
        return SecurePreferences.create(context, "secure_investec_prefs")
    }

    /** Provides the unified [KeyValueSettings] instance with build-configured sandbox defaults. */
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

    /** Provides the singleton [BankRepository] wired to refresh widgets and sync Wear after sync. */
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
                triggerWidgetUpdate(context)
                com.example.data.sync.WearSettingsSyncHelper.pushSettingsToWear(context, settings)
            }
        }
    }

    private fun triggerWidgetUpdate(context: Context) {
        val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(context)
        val componentName = android.content.ComponentName(context, "com.example.receiver.BankWidgetProvider")
        val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
        if (appWidgetIds.isNotEmpty()) {
            val intent = android.content.Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                component = componentName
                putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
            }
            context.sendBroadcast(intent)
        }

        widgetUpdateScope.launch {
            try {
                com.example.receiver.BankGlanceWidget().updateAll(context)
            } catch (e: Exception) {
                android.util.Log.e("DataModule", "Error updating Glance widget: ${e.message}", e)
            }
        }
    }
}
