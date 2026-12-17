package com.example

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.security.WidgetLockManager
import dagger.hilt.android.HiltAndroidApp

/**
 * Hilt [Application] entry point for the handheld Investec Private Banking app.
 *
 * Registers a process-scoped `ACTION_SCREEN_OFF` receiver so the home screen widget is locked
 * immediately whenever the display turns off.
 */
@HiltAndroidApp
class BankingApp : Application() {

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                Log.d(TAG, "ACTION_SCREEN_OFF received - locking widget immediately")
                WidgetLockManager.lockAndRefreshWidget(applicationContext)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    companion object {
        private const val TAG = "BankingApp"
    }
}
