package com.example

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.api.InvestecApiClient
import com.example.receiver.BankWidgetProvider
import com.example.receiver.WidgetLockReceiver
import com.example.security.WidgetLockManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetLockTest {

    @Test
    fun testWidgetLockAlarmSchedulesAndFires() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("widget_security_prefs", Context.MODE_PRIVATE)

        // 1. Set widget as unlocked
        prefs.edit()
            .putBoolean("widget_unlocked", true)
            .putLong("last_authenticated_time", System.currentTimeMillis())
            .apply()

        assertTrue(prefs.getBoolean("widget_unlocked", false))

        // 2. Trigger receiver directly to simulate ACTION_LOCK_WIDGET
        val intent = Intent(context, BankWidgetProvider::class.java).apply {
            action = BankWidgetProvider.ACTION_LOCK_WIDGET
        }

        val receiver = BankWidgetProvider()
        receiver.onReceive(context, intent)

        // 3. Verify preferences are cleared
        assertFalse(prefs.getBoolean("widget_unlocked", false))
    }

    @Test
    fun testWidgetLockSessionTimeoutBoundary() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val start = 1_700_000_000_000L
        WidgetLockManager.markUnlocked(context, nowMillis = start)

        assertTrue(WidgetLockManager.isSessionValid(context, nowMillis = start + WidgetLockManager.LOCK_TIMEOUT_MS - 1L))
        assertFalse(WidgetLockManager.isSessionValid(context, nowMillis = start + WidgetLockManager.LOCK_TIMEOUT_MS))

        WidgetLockManager.markLocked(context)
        assertFalse(WidgetLockManager.isSessionValid(context, nowMillis = start))
    }

    @Test
    fun testInternalLockReceiverIsNotExportedAndExactAlarmPolicyClean() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val receiverInfo = pm.getReceiverInfo(ComponentName(context, WidgetLockReceiver::class.java), 0)
        assertFalse(receiverInfo.exported)

        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet() ?: emptySet()
        assertFalse(requested.contains("android.permission.USE_EXACT_ALARM"))
    }

    @Test
    fun testInvestecApiClientReusesCachedServiceInstance() {
        val s1 = InvestecApiClient.getService("https://openapisandbox.investec.com")
        val s2 = InvestecApiClient.getService("https://openapisandbox.investec.com/")
        assertSame(s1, s2)
    }
}
