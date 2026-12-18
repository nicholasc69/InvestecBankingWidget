package com.example.data.repository

/** Logs a platform-appropriate debug [message] under [tag]. */
expect fun logDebug(tag: String, message: String)

/** Logs a platform-appropriate error [message] and optional [throwable] under [tag]. */
expect fun logError(tag: String, message: String, throwable: Throwable? = null)
