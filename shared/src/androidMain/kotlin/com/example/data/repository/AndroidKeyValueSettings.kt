package com.example.data.repository

import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Unified Android/Wear OS [KeyValueSettings] implementation backed by encrypted [SharedPreferences]
 * and non-blocking state flows (eliminating main-thread `runBlocking` and synchronous `.commit()`).
 */
class AndroidKeyValueSettings(
    private val dataStore: DataStore<Preferences>,
    private val encryptedPrefs: SharedPreferences,
    private val defaultSandboxClientId: String = "",
    private val defaultSandboxClientSecret: String = "",
    private val defaultSandboxApiKey: String = ""
) : KeyValueSettings {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val useSandboxKey = booleanPreferencesKey("use_sandbox")
    private val useSandboxState = MutableStateFlow(getBoolean("use_sandbox", true))

    init {
        ioScope.launch {
            val stored = try {
                dataStore.data.first()[useSandboxKey]
            } catch (_: Exception) {
                null
            }
            if (stored != null && !encryptedPrefs.contains("use_sandbox")) {
                encryptedPrefs.edit().putBoolean("use_sandbox", stored).apply()
                useSandboxState.value = stored
            }
        }
    }

    override fun getString(key: String, defaultValue: String): String {
        val persisted = encryptedPrefs.getString(key, null)
        if (!persisted.isNullOrBlank()) return persisted

        return when (key) {
            BankRepository.PREF_SANDBOX_CLIENT_ID -> defaultSandboxClientId.ifBlank { defaultValue }
            BankRepository.PREF_SANDBOX_CREDENTIAL -> defaultSandboxClientSecret.ifBlank { defaultValue }
            BankRepository.PREF_SANDBOX_HEADER -> defaultSandboxApiKey.ifBlank { defaultValue }
            else -> defaultValue
        }
    }

    override fun setString(key: String, value: String) {
        encryptedPrefs.edit().putString(key, value).apply()
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        if (!encryptedPrefs.contains(key)) return defaultValue
        return encryptedPrefs.getBoolean(key, defaultValue)
    }

    override fun setBoolean(key: String, value: Boolean) {
        encryptedPrefs.edit().putBoolean(key, value).apply()
        if (key == "use_sandbox") {
            useSandboxState.value = value
            ioScope.launch {
                try {
                    dataStore.edit { it[useSandboxKey] = value }
                } catch (_: Exception) {
                    // EncryptedSharedPreferences already holds the authoritative value
                }
            }
        }
    }

    override fun getBooleanFlow(key: String, defaultValue: Boolean): Flow<Boolean> {
        if (key == "use_sandbox") {
            return useSandboxState.asStateFlow()
        }
        return callbackFlow {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
                if (changedKey == key) {
                    trySend(getBoolean(key, defaultValue))
                }
            }
            encryptedPrefs.registerOnSharedPreferenceChangeListener(listener)
            trySend(getBoolean(key, defaultValue))
            awaitClose { encryptedPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
    }

    override fun getStringFlow(key: String, defaultValue: String): Flow<String> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == key) {
                trySend(getString(key, defaultValue))
            }
        }
        encryptedPrefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(getString(key, defaultValue))
        awaitClose { encryptedPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}
