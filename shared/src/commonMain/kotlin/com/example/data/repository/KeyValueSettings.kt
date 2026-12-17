package com.example.data.repository

import kotlinx.coroutines.flow.Flow

/**
 * Multiplatform abstraction over persistent encrypted key-value settings and reactive preference flows.
 */
interface KeyValueSettings {
    /** Reads the string stored under [key], returning [defaultValue] if absent or blank. */
    fun getString(key: String, defaultValue: String): String

    /** Persists string [value] under [key]. */
    fun setString(key: String, value: String)

    /** Reads the boolean stored under [key], returning [defaultValue] if absent. */
    fun getBoolean(key: String, defaultValue: Boolean): Boolean

    /** Persists boolean [value] under [key]. */
    fun setBoolean(key: String, value: Boolean)

    /** Returns a reactive [Flow] emitting updates to the boolean stored under [key]. */
    fun getBooleanFlow(key: String, defaultValue: Boolean): Flow<Boolean>

    /** Returns a reactive [Flow] emitting updates to the string stored under [key]. */
    fun getStringFlow(key: String, defaultValue: String): Flow<String>
}
