package com.example

import android.os.Bundle
import android.content.Intent
import android.util.Log
import android.app.AlarmManager
import android.app.PendingIntent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import com.example.ui.adaptive.FoldableWindowState
import com.example.ui.adaptive.LocalFoldableWindowState
import com.example.ui.adaptive.TabletopSplitLayout
import com.example.ui.adaptive.currentFoldableWindowState
import com.example.ui.adaptive.rememberFoldableWindowState
import com.example.ui.analytics.AnalyticsScreen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.ui.chat.ChatScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.theme.MyApplicationTheme
import com.example.data.ai.LiteRtEngineManager
import javax.inject.Inject
import dagger.hilt.android.AndroidEntryPoint
import androidx.core.content.edit

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    companion object {
        var isAppInForeground = false
    }

    @Inject
    lateinit var engineManager: LiteRtEngineManager

    private val isAppAuthenticated = mutableStateOf(false)
    private val authTrigger = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Start the background security service to monitor task removal and screen off
        startService(Intent(this, com.example.service.WidgetSecurityService::class.java))
        if (intent.getBooleanExtra("JUST_AUTHENTICATE", false)) {
            authTrigger.value += 1
        }
        setContent {
            MyApplicationTheme {
                val foldableState = rememberFoldableWindowState()
                CompositionLocalProvider(LocalFoldableWindowState provides foldableState) {
                    val authenticated by isAppAuthenticated

                    LaunchedEffect(authenticated, authTrigger.value) {
                        if (!authenticated) {
                            val prefs = getSharedPreferences("widget_security_prefs", MODE_PRIVATE)
                            val widgetUnlocked = prefs.getBoolean("widget_unlocked", false)
                            val lastAuthTime = prefs.getLong("last_authenticated_time", 0)
                            val isRecent = (System.currentTimeMillis() - lastAuthTime) < 300_000L
                            val forceAuth = intent.getBooleanExtra("JUST_AUTHENTICATE", false)

                            if (widgetUnlocked && isRecent && !forceAuth) {
                                isAppAuthenticated.value = true
                            } else {
                                showBiometricPrompt {
                                    isAppAuthenticated.value = true
                                    unlockApplicationAndWidget()
                                }
                            }
                        }
                    }

                    if (authenticated) {
                        val viewModel: DashboardViewModel = hiltViewModel()
                        var currentDestination by rememberSaveable() { mutableStateOf(ChatNavDestination.HOME) }

                        val backgroundLight = Color(0xFFF3F4F9)
                        val textPrimary = Color(0xFF1A1C1E)
                        val textSecondary = Color(0xFF44474E)
                        val accentContainer = Color(0xFFD6E3FF)
                        val accentOnContainer = Color(0xFF001B3E)

                        val customItemColors = androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults.itemColors(
                            navigationBarItemColors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                selectedIconColor = accentOnContainer,
                                selectedTextColor = accentOnContainer,
                                indicatorColor = accentContainer,
                                unselectedIconColor = textSecondary,
                                unselectedTextColor = textSecondary
                            ),
                            navigationRailItemColors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                                selectedIconColor = accentOnContainer,
                                selectedTextColor = accentOnContainer,
                                indicatorColor = accentContainer,
                                unselectedIconColor = textSecondary,
                                unselectedTextColor = textSecondary
                            )
                        )

                        val navLayoutType = if (foldableState.shouldUseNavigationRail) {
                            NavigationSuiteType.NavigationRail
                        } else {
                            NavigationSuiteType.NavigationBar
                        }

                        NavigationSuiteScaffold(
                            modifier = Modifier.fillMaxSize(),
                            layoutType = navLayoutType,
                            navigationSuiteColors = androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults.colors(
                                navigationBarContainerColor = backgroundLight,
                                navigationBarContentColor = textPrimary,
                                navigationRailContainerColor = backgroundLight,
                                navigationRailContentColor = textPrimary
                            ),
                            containerColor = backgroundLight,
                            contentColor = textPrimary,
                            navigationSuiteItems = {
                                ChatNavDestination.entries.forEach { destination ->
                                    item(
                                        icon = {
                                            val painter = if (destination.iconRes != null) {
                                                painterResource(destination.iconRes)
                                            } else {
                                                androidx.compose.ui.graphics.vector.rememberVectorPainter(destination.iconVector!!)
                                            }
                                            Icon(
                                                painter = painter,
                                                contentDescription = destination.label
                                            )
                                        },
                                        label = { Text(destination.label) },
                                        selected = destination == currentDestination,
                                        onClick = { currentDestination = destination },
                                        colors = customItemColors
                                    )
                                }
                            }
                        ) {
                            when (currentDestination) {
                                ChatNavDestination.HOME -> DashboardScreen(
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )

                                ChatNavDestination.ANALYTICS -> AnalyticsScreen(
                                    modifier = Modifier.fillMaxSize()
                                )

                                ChatNavDestination.CHAT -> ChatScreen(
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    } else {
                        LockedSplashScreen(
                            foldableState = foldableState,
                            onUnlockClick = {
                                showBiometricPrompt {
                                    isAppAuthenticated.value = true
                                    unlockApplicationAndWidget()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("JUST_AUTHENTICATE", false)) {
            isAppAuthenticated.value = false
            authTrigger.value += 1
        }
    }

    override fun onStart() {
        super.onStart()
        isAppInForeground = true
        cancelWidgetLockAlarm()
    }

    override fun onStop() {
        super.onStop()
        isAppInForeground = false
        isAppAuthenticated.value = false
        
        // Refresh the authentication timestamp upon leaving the app to give a full 5 seconds of visibility
        val prefs = getSharedPreferences("widget_security_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("widget_unlocked", false)) {
            prefs.edit(commit = true) {putLong("last_authenticated_time", System.currentTimeMillis())}
            scheduleWidgetLockAlarm()
            
            // Background Coroutine timer as a robust fallback for lock enforcement after 5 minutes
            CoroutineScope(Dispatchers.Default).launch {
                delay(300_000L)
                if (!isAppInForeground) {
                    val currentPrefs = getSharedPreferences("widget_security_prefs", MODE_PRIVATE)
                    currentPrefs.edit(commit = true) {
                        putBoolean("widget_unlocked", false)
                        putLong("last_authenticated_time", 0L)
                    }
                    try {
                        com.example.receiver.BankGlanceWidget().updateAll(applicationContext)
                        Log.d("MainActivity", "Coroutine locked widget successfully after 5 minutes background delay")
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Error updating Glance widget in background coroutine: ${e.message}", e)
                    }
                }
            }
        }
    }


    private fun showBiometricPrompt(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        var authSucceeded = false
        val biometricPrompt = BiometricPrompt(this, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Log.e("MainActivity", "Authentication error: $errString ($errorCode)")
                    if (!authSucceeded) {
                        lockApplicationAndWidget()
                    }
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    authSucceeded = true
                    onSuccess()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    Log.d("MainActivity", "Authentication failed")
                    if (!authSucceeded) {
                        lockApplicationAndWidget()
                    }
                }
            })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Investec Security Verification")
            .setSubtitle("Authenticate using your biometric credential to unlock Private Banking")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    private fun unlockApplicationAndWidget() {
        val prefs = getSharedPreferences("widget_security_prefs", MODE_PRIVATE)
        prefs.edit(commit = true) {
            putBoolean("widget_unlocked", true)
            .putLong("last_authenticated_time", System.currentTimeMillis())
        }
        triggerWidgetUpdate()
    }

    private fun lockApplicationAndWidget() {
        val prefs = getSharedPreferences("widget_security_prefs", MODE_PRIVATE)
        prefs.edit(commit = true) {
            putBoolean("widget_unlocked", false)
            .putLong("last_authenticated_time", 0L)
        }
        cancelWidgetLockAlarm()
        triggerWidgetUpdate()
    }

    private fun scheduleWidgetLockAlarm() {
        val prefs = getSharedPreferences("widget_security_prefs", MODE_PRIVATE)
        val isUnlocked = prefs.getBoolean("widget_unlocked", false)
        if (isUnlocked) {
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            val intent = Intent(this, com.example.receiver.BankWidgetProvider::class.java).apply {
                action = "com.example.receiver.ACTION_LOCK_WIDGET"
            }
            val pendingIntent = PendingIntent.getBroadcast(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerTime = android.os.SystemClock.elapsedRealtime() + 300_000L // 5 minutes

            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerTime, pendingIntent)
                    Log.d("MainActivity", "Scheduled exact widget lock alarm for 5 minutes from now")
                } else {
                    alarmManager.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerTime, pendingIntent)
                    Log.d("MainActivity", "Scheduled exact widget lock alarm for 5 minutes from now")
                }
            } catch (e: SecurityException) {
                Log.w("MainActivity", "SecurityException scheduling exact alarm, falling back", e)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerTime, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerTime, pendingIntent)
                }
            }
        }
    }

    private fun cancelWidgetLockAlarm() {
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, com.example.receiver.BankWidgetProvider::class.java).apply {
            action = "com.example.receiver.ACTION_LOCK_WIDGET"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        Log.d("MainActivity", "Cancelled widget lock alarm")
    }

    private fun triggerWidgetUpdate() {
        val intent = Intent(this, com.example.receiver.BankWidgetProvider::class.java).apply {
            action = com.example.receiver.BankWidgetProvider.ACTION_UNLOCK_WIDGET
        }
        sendBroadcast(intent)
    }
}

@Composable
fun LockedSplashScreen(
    foldableState: FoldableWindowState = currentFoldableWindowState(),
    onUnlockClick: () -> Unit
) {
    val emblemSize = if (foldableState.isCoverCompact) 80.dp else 96.dp
    val iconSize = if (foldableState.isCoverCompact) 52.dp else 64.dp
    val titleFontSize = if (foldableState.isCoverCompact) 20.sp else 22.sp

    @Composable
    fun BrandHeader() {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(emblemSize)
                    .clip(RoundedCornerShape(emblemSize / 2))
                    .background(Color(0xFFD6E3FF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_zebra_head),
                    contentDescription = null,
                    tint = Color(0xFF001B3E),
                    modifier = Modifier.size(iconSize)
                )
            }

            Spacer(modifier = Modifier.height(if (foldableState.isCoverCompact) 18.dp else 24.dp))

            Text(
                text = "Investec Private Banking",
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1A1C1E),
                fontSize = titleFontSize,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Security Verification Required",
                color = Color(0xFF74777F),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    }

    @Composable
    fun UnlockButton() {
        Button(
            onClick = onUnlockClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF001B3E),
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("biometric_unlock_button")
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_lock),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Unlock with Biometrics")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF3F4F9))
            .padding(horizontal = foldableState.horizontalPadding),
        contentAlignment = Alignment.Center
    ) {
        when {
            foldableState.isTabletop -> {
                TabletopSplitLayout(
                    state = foldableState,
                    modifier = Modifier.testTag("locked_tabletop_layout"),
                    topContent = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            BrandHeader()
                        }
                    },
                    bottomContent = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            UnlockButton()
                        }
                    }
                )
            }

            foldableState.isDualPaneCapable -> {
                Card(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .testTag("locked_unfolded_card"),
                    shape = RoundedCornerShape(32.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFBFF)),
                    border = BorderStroke(1.dp, Color(0xFFC4C6D0)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 40.dp, vertical = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        BrandHeader()
                        Spacer(modifier = Modifier.height(36.dp))
                        UnlockButton()
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("locked_cover_layout"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    BrandHeader()
                    Spacer(modifier = Modifier.height(32.dp))
                    UnlockButton()
                }
            }
        }
    }
}

enum class ChatNavDestination(
    val label: String,
    val iconRes: Int? = null,
    val iconVector: ImageVector? = null,
) {
    HOME("Home", iconVector = Icons.Filled.Home),
    ANALYTICS("Analytics", iconVector = Icons.Filled.PieChart),
    CHAT("Chat", iconVector = Icons.AutoMirrored.Filled.Chat)
}