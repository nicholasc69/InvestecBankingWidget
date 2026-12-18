package com.example.data.repository

import android.util.Log

/** Android implementation of [logDebug] delegating to [Log.d]. */
actual fun logDebug(tag: String, message: String) {
    Log.d(tag, message)
}

/** Android implementation of [logError] delegating to [Log.e]. */
actual fun logError(tag: String, message: String, throwable: Throwable?) {
    Log.e(tag, message, throwable)
}
