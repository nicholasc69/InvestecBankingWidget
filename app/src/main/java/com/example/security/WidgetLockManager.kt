package com.example.security

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.edit
import androidx.glance.appwidget.updateAll
import com.example.MainActivity
import com.example.receiver.BankGlanceWidget
import com.example.receiver.WidgetLockReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Centralized manager for biometric widget lock state, alarm scheduling, and a single
 * cancellable fallback timeout coroutine (preventing stale timer race conditions).
 */
object WidgetLockManager {
    private const val TAG = "WidgetLockManager"
    const val PREFS_NAME = "widget_security_prefs"
    const val KEY_WIDGET_UNLOCKED = "widget_unlocked"
    const val KEY_LAST_AUTH_TIME = "last_authenticated_time"

    /** 5-minute unlock session window before automatic re-locking. */
    const val LOCK_TIMEOUT_MS = 300_000L

    private val lockScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var pendingLockJob: Job? = null

    /**
     * Returns `true` if the widget is marked unlocked and within the 5-minute [LOCK_TIMEOUT_MS] window.
     */
    fun isSessionValid(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val unlocked = prefs.getBoolean(KEY_WIDGET_UNLOCKED, false)
        val lastAuthTime = prefs.getLong(KEY_LAST_AUTH_TIME, 0L)
        return unlocked && lastAuthTime > 0L && (nowMillis - lastAuthTime) < LOCK_TIMEOUT_MS
    }

    /** Returns `true` if the persisted `widget_unlocked` flag is currently set. */
    fun isUnlocked(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_WIDGET_UNLOCKED, false)
    }

    /** Records an authenticated unlock timestamp and cancels any pending lock timers. */
    fun markUnlocked(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putBoolean(KEY_WIDGET_UNLOCKED, true)
            putLong(KEY_LAST_AUTH_TIME, nowMillis)
        }
        cancelScheduledLock(context)
    }

    /** Clears persisted unlock state and cancels all scheduled lock alarms and fallback timers. */
    fun markLocked(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putBoolean(KEY_WIDGET_UNLOCKED, false)
            putLong(KEY_LAST_AUTH_TIME, 0L)
        }
        cancelScheduledLock(context)
    }

    /** Locks the session immediately and triggers an asynchronous Glance widget redraw. */
    fun lockAndRefreshWidget(context: Context) {
        val appContext = context.applicationContext
        markLocked(appContext)
        lockScope.launch(Dispatchers.IO) {
            try {
                BankGlanceWidget().updateAll(appContext)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating Glance widget on lock: ${e.message}", e)
            }
        }
    }

    /** Triggers an asynchronous redraw of all active [BankGlanceWidget] instances. */
    fun refreshWidget(context: Context) {
        val appContext = context.applicationContext
        lockScope.launch(Dispatchers.IO) {
            try {
                BankGlanceWidget().updateAll(appContext)
            } catch (e: Exception) {
                Log.e(TAG, "Error refreshing Glance widget: ${e.message}", e)
            }
        }
    }

    /**
     * Schedules both an AlarmManager broadcast (targeted at the non-exported [WidgetLockReceiver])
     * and a single cancellable coroutine fallback that re-verifies the session timestamp before locking.
     */
    fun scheduleLock(context: Context) {
        val appContext = context.applicationContext
        if (!isUnlocked(appContext)) return

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildLockPendingIntent(appContext)
        val triggerAtMillis = SystemClock.elapsedRealtime() + LOCK_TIMEOUT_MS

        try {
            val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canScheduleExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                Log.d(TAG, "Scheduled exact widget lock alarm for 5 minutes from now")
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                Log.d(TAG, "Scheduled inexact widget lock alarm for 5 minutes from now")
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm permission unavailable; falling back to inexact alarm", e)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }

        synchronized(this) {
            pendingLockJob?.cancel()
            pendingLockJob = lockScope.launch {
                delay(LOCK_TIMEOUT_MS)
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val lastAuth = prefs.getLong(KEY_LAST_AUTH_TIME, 0L)
                val elapsed = System.currentTimeMillis() - lastAuth
                if (!MainActivity.isAppInForeground && elapsed >= LOCK_TIMEOUT_MS) {
                    markLocked(appContext)
                    try {
                        BankGlanceWidget().updateAll(appContext)
                        Log.d(TAG, "Fallback timer locked widget after 5 minutes")
                    } catch (e: Exception) {
                        Log.e(TAG, "Error updating Glance widget in fallback timer: ${e.message}", e)
                    }
                }
            }
        }
    }

    /** Cancels any pending lock alarm in [AlarmManager] and any active fallback coroutine job. */
    fun cancelScheduledLock(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildLockPendingIntent(appContext))
        synchronized(this) {
            pendingLockJob?.cancel()
            pendingLockJob = null
        }
        Log.d(TAG, "Cancelled scheduled widget lock alarm and timer")
    }

    private fun buildLockPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WidgetLockReceiver::class.java).apply {
            action = WidgetLockReceiver.ACTION_LOCK_WIDGET
        }
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
