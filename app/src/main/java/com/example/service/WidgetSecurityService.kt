package com.example.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import com.example.security.WidgetLockManager

/**
 * Lightweight task-removal monitor that immediately locks the home screen widget
 * if the user swipes the app away from Recents. Screen-off monitoring is handled
 * at the Application level in [com.example.BankingApp].
 */
class WidgetSecurityService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.d(TAG, "onTaskRemoved called - locking widget immediately")
        WidgetLockManager.lockAndRefreshWidget(applicationContext)
        stopSelf()
    }

    companion object {
        private const val TAG = "WidgetSecurityService"
    }
}
