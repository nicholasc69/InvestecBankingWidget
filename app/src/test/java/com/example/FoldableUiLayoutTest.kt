package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.ModelCatalog
import com.example.data.local.BankDatabase
import com.example.data.model.BankAccountEntity
import com.example.data.model.TransactionEntity
import com.example.data.repository.BankRepository
import com.example.di.AndroidKeyValueSettings
import com.example.ui.adaptive.LocalFoldableWindowState
import com.example.ui.adaptive.computeFoldableWindowState
import com.example.ui.analytics.AnalyticsScreen
import com.example.ui.analytics.AnalyticsViewModel
import com.example.ui.chat.ChatWorkspaceContent
import com.example.ui.chat.Message
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.theme.MyApplicationTheme
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class FoldableUiLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: BankDatabase
    private lateinit var repository: BankRepository
    private lateinit var settings: AndroidKeyValueSettings
    private lateinit var tempDataStoreFile: File

    private val coverState = computeFoldableWindowState(widthDp = 450f, heightDp = 710f)
    private val mainUnfoldedState = computeFoldableWindowState(widthDp = 704f, heightDp = 932f)
    private val tabletopState = computeFoldableWindowState(
        widthDp = 932f,
        heightDp = 704f,
        isTabletop = true,
        horizontalHingeHeightDp = 20f
    )

    private val sampleAccounts = listOf(
        BankAccountEntity(
            accountId = "acc-private-1",
            accountNumber = "10012345678",
            accountName = "Investec PrivateCheque",
            referenceName = "Personal Primary",
            productName = "Private Bank Account",
            kycCompliant = true,
            profileId = "prof-1",
            profileName = "Private Client",
            currentBalance = 128500.0,
            availableBalance = 125400.0,
            currency = "ZAR",
            lastUpdated = 1_760_000_000_000L
        ),
        BankAccountEntity(
            accountId = "acc-saver-2",
            accountNumber = "10098765432",
            accountName = "Prime Money Market",
            referenceName = "High Yield Reserve",
            productName = "Private Saver",
            kycCompliant = true,
            profileId = "prof-1",
            profileName = "Private Client",
            currentBalance = 450000.0,
            availableBalance = 450000.0,
            currency = "ZAR",
            lastUpdated = 1_760_000_000_000L
        )
    )

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BankDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        tempDataStoreFile = File(
            context.filesDir,
            "datastore/fold_ui_test_${UUID.randomUUID()}.preferences_pb"
        )
        val dataStore = PreferenceDataStoreFactory.create { tempDataStoreFile }
        val encryptedPrefs = context.getSharedPreferences("fold_ui_test_prefs", Context.MODE_PRIVATE)
        settings = AndroidKeyValueSettings(dataStore, encryptedPrefs)
        repository = BankRepository(
            accountDao = db.bankAccountDao(),
            transactionDao = db.transactionDao(),
            settings = settings
        )

        db.bankAccountDao().insertAccounts(sampleAccounts)
        db.transactionDao().insertTransactions(
            listOf(
                TransactionEntity(
                    uuid = "tx-1",
                    accountId = "acc-private-1",
                    type = "DEBIT",
                    transactionType = "CardPurchase",
                    status = "POSTED",
                    description = "WOOLWORTHS SANDTON",
                    postingDate = "2026-11-28",
                    transactionDate = "2026-11-28",
                    amount = 1450.0,
                    runningBalance = 125400.0
                )
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
        if (tempDataStoreFile.exists()) {
            tempDataStoreFile.delete()
        }
    }

    @Test
    fun manifest_declaresFoldContinuityConfigChangesForActivities() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val mainInfo = pm.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
        val unlockInfo = pm.getActivityInfo(ComponentName(context, WidgetUnlockActivity::class.java), 0)

        val requiredFlags = ActivityInfo.CONFIG_ORIENTATION or
            ActivityInfo.CONFIG_SCREEN_SIZE or
            ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
            ActivityInfo.CONFIG_SCREEN_LAYOUT or
            ActivityInfo.CONFIG_DENSITY

        assertEquals(requiredFlags, mainInfo.configChanges and requiredFlags)
        assertEquals(requiredFlags, unlockInfo.configChanges and requiredFlags)
    }

    @Test
    fun lockedSplashScreen_adaptsLiveBetweenCoverUnfoldedAndTabletop() {
        var currentState by mutableStateOf(coverState)
        composeTestRule.setContent {
            MyApplicationTheme {
                LockedSplashScreen(
                    foldableState = currentState,
                    onUnlockClick = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("locked_cover_layout").assertIsDisplayed()

        currentState = mainUnfoldedState
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("locked_unfolded_card").assertIsDisplayed()

        currentState = tabletopState
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("locked_tabletop_layout").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w704dp-h932dp-xxhdpi")
    fun dashboardScreen_rendersMasterDetailOnFold8MainScreenAndSwitchesAccount() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = DashboardViewModel(repository, settings, context)

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides mainUnfoldedState) {
                    DashboardScreen(viewModel = viewModel)
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_master_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_detail_pane").assertIsDisplayed()

        composeTestRule.onNodeWithTag("account_card_acc-saver-2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ref: High Yield Reserve").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w450dp-h710dp-xxhdpi")
    fun dashboardScreen_rendersSingleColumnOnFold8CoverScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = DashboardViewModel(repository, settings, context)

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides coverState) {
                    DashboardScreen(viewModel = viewModel)
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_cover_column").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_master_pane").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w704dp-h932dp-xxhdpi")
    fun analyticsScreen_rendersTwoColumnBentoOnFold8MainScreen() {
        val viewModel = AnalyticsViewModel(repository)

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides mainUnfoldedState) {
                    AnalyticsScreen(viewModel = viewModel)
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_bento_grid").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w704dp-h932dp-xxhdpi")
    fun chatWorkspace_rendersSupportingContextPaneOnFold8MainScreen() {
        var dispatchedPrompt: String? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides mainUnfoldedState) {
                    ChatWorkspaceContent(
                        messages = listOf(Message("Welcome to Investec AI", isUser = false)),
                        inputText = "",
                        isInitializing = false,
                        activeModel = ModelCatalog.GEMMA_4_E2B,
                        accounts = sampleAccounts,
                        onInputTextChanged = {},
                        onSendMessage = {},
                        onSendQuickPrompt = { dispatchedPrompt = it },
                        onOpenModelManager = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("chat_primary_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_supporting_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_prompt_0").performClick()

        assertTrue(!dispatchedPrompt.isNullOrBlank())
    }
}
