package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.example.security.WidgetLockManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Non-exported internal receiver for AlarmManager lock expirations and internal widget refresh intents.
 */
class WidgetLockReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "WidgetLockReceiver"
        const val ACTION_LOCK_WIDGET = "com.example.receiver.ACTION_LOCK_WIDGET"
        const val ACTION_UNLOCK_WIDGET = "com.example.receiver.ACTION_UNLOCK_WIDGET"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "Internal lock receiver triggered: $action")
        val appContext = context.applicationContext

        when (action) {
            ACTION_LOCK_WIDGET -> {
                WidgetLockManager.markLocked(appContext)
                refreshGlanceAsync(appContext)
            }

            ACTION_UNLOCK_WIDGET -> {
                refreshGlanceAsync(appContext)
            }
        }
    }

    private fun refreshGlanceAsync(appContext: Context) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BankGlanceWidget().updateAll(appContext)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating Glance widget: ${e.message}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
