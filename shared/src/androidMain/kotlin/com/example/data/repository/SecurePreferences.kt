package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.concurrent.CopyOnWriteArraySet
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AndroidKeyStore AES-256-GCM backed [SharedPreferences] wrapper that replaces the deprecated
 * `androidx.security.crypto.EncryptedSharedPreferences` library.
 */
class SecurePreferences private constructor(
    private val delegate: SharedPreferences,
    private val keyAlias: String
) : SharedPreferences {

    private val listeners = CopyOnWriteArraySet<SharedPreferences.OnSharedPreferenceChangeListener>()

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingKey = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existingKey != null) {
            return existingKey.secretKey
        }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        return ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String?): String? {
        if (stored == null) return null
        if (!stored.startsWith(ENC_PREFIX)) return stored
        return try {
            val combined = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return null
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val cipherBytes = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            Log.w(TAG, "Unable to decrypt preference entry; resetting unreadable value", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Malformed encrypted preference entry", e)
            null
        }
    }

    override fun getAll(): MutableMap<String, *> {
        val result = mutableMapOf<String, Any?>()
        delegate.all.forEach { (key, value) ->
            result[key] = if (value is String) decrypt(value) else value
        }
        return result
    }

    override fun getString(key: String?, defValue: String?): String? {
        if (key == null || !delegate.contains(key)) return defValue
        val raw = delegate.getString(key, null) ?: return defValue
        return decrypt(raw) ?: defValue
    }

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
        if (key == null || !delegate.contains(key)) return defValues
        val encrypted = delegate.getStringSet(key, null) ?: return defValues
        return encrypted.mapNotNull { decrypt(it) }.toMutableSet()
    }

    override fun getInt(key: String?, defValue: Int): Int {
        return getString(key, null)?.toIntOrNull() ?: defValue
    }

    override fun getLong(key: String?, defValue: Long): Long {
        return getString(key, null)?.toLongOrNull() ?: defValue
    }

    override fun getFloat(key: String?, defValue: Float): Float {
        return getString(key, null)?.toFloatOrNull() ?: defValue
    }

    override fun getBoolean(key: String?, defValue: Boolean): Boolean {
        if (key == null || !delegate.contains(key)) return defValue
        val raw = delegate.all[key]
        return when (raw) {
            is Boolean -> raw
            is String -> decrypt(raw)?.toBooleanStrictOrNull() ?: defValue
            else -> defValue
        }
    }

    override fun contains(key: String?): Boolean = key != null && delegate.contains(key)

    override fun edit(): SharedPreferences.Editor = SecureEditor(delegate.edit())

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
        if (listener != null) {
            listeners.add(listener)
        }
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
        if (listener != null) {
            listeners.remove(listener)
        }
    }

    private fun notifyListeners(keys: Set<String>) {
        keys.forEach { key ->
            listeners.forEach { listener ->
                listener.onSharedPreferenceChanged(this, key)
            }
        }
    }

    private inner class SecureEditor(
        private val editor: SharedPreferences.Editor
    ) : SharedPreferences.Editor {
        private val modifiedKeys = mutableSetOf<String>()

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            if (key != null) {
                if (value == null) editor.remove(key) else editor.putString(key, encrypt(value))
                modifiedKeys.add(key)
            }
            return this
        }

        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
            if (key != null) {
                if (values == null) {
                    editor.remove(key)
                } else {
                    editor.putStringSet(key, values.map { encrypt(it) }.toMutableSet())
                }
                modifiedKeys.add(key)
            }
            return this
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
            return putString(key, value.toString())
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
            return putString(key, value.toString())
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
            return putString(key, value.toString())
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
            return putString(key, value.toString())
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            if (key != null) {
                editor.remove(key)
                modifiedKeys.add(key)
            }
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            modifiedKeys.addAll(delegate.all.keys)
            editor.clear()
            return this
        }

        override fun commit(): Boolean {
            val committed = editor.commit()
            if (committed) {
                notifyListeners(modifiedKeys.toSet())
            }
            return committed
        }

        override fun apply() {
            editor.apply()
            notifyListeners(modifiedKeys.toSet())
        }
    }

    companion object {
        private const val TAG = "SecurePreferences"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        private const val ENC_PREFIX = "enc_v1:"

        /**
         * Creates or opens an AndroidKeyStore-encrypted [SharedPreferences] instance backed by [fileName].
         *
         * @param context Application or component context used to open private preferences.
         * @param fileName Underlying XML preferences filename.
         * @param keyAlias AndroidKeyStore AES-256-GCM master key alias.
         */
        fun create(
            context: Context,
            fileName: String,
            keyAlias: String = "${fileName}_aes256_gcm_key"
        ): SharedPreferences {
            val prefs = context.getSharedPreferences(fileName, Context.MODE_PRIVATE)
            return SecurePreferences(prefs, keyAlias)
        }
    }
}
