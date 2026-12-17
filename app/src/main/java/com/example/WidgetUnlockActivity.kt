package com.example

import android.os.Bundle
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.lifecycleScope
import com.example.receiver.BankGlanceWidget
import com.example.security.WidgetLockManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Translucent single-instance Activity launched when tapping a locked Glance home screen widget.
 *
 * Presents a `BIOMETRIC_STRONG` prompt, updates the 5-minute unlock session via [WidgetLockManager],
 * refreshes all Glance widgets, and finishes immediately without entering Recents.
 */
class WidgetUnlockActivity : FragmentActivity() {

    private companion object {
        const val TAG = "WidgetUnlockActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate called")
        showBiometricPrompt()
    }

    private fun showBiometricPrompt() {
        val executor = ContextCompat.getMainExecutor(this)
        var authFinished = false
        val biometricPrompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Log.e(TAG, "Authentication error: $errString ($errorCode)")
                    if (!authFinished) {
                        authFinished = true
                        lockWidget()
                    }
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    Log.d(TAG, "Authentication succeeded")
                    if (!authFinished) {
                        authFinished = true
                        unlockWidget()
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    Log.d(TAG, "Authentication failed (soft failure; awaiting retry)")
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Investec Security Verification")
            .setSubtitle("Authenticate using your biometric credential to unlock Private Banking Widget")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    private fun unlockWidget() {
        WidgetLockManager.markUnlocked(this)
        WidgetLockManager.scheduleLock(this)

        lifecycleScope.launch {
            try {
                BankGlanceWidget().updateAll(applicationContext)
                Log.d(TAG, "Glance widget updated on unlock successfully")
                delay(300)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating Glance widget: ${e.message}", e)
            } finally {
                finish()
            }
        }
    }

    private fun lockWidget() {
        WidgetLockManager.markLocked(this)

        lifecycleScope.launch {
            try {
                BankGlanceWidget().updateAll(applicationContext)
                Log.d(TAG, "Glance widget updated on lock successfully")
                delay(300)
            } catch (e: Exception) {
                Log.e(TAG, "Error locking Glance widget: ${e.message}", e)
            } finally {
                finish()
            }
        }
    }
}
