package com.example

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.data.ai.InferenceBackendPreference
import com.example.data.ai.ModelCatalog
import com.example.data.model.BankAccountEntity
import com.example.ui.adaptive.LocalFoldableWindowState
import com.example.ui.adaptive.computeFoldableWindowState
import com.example.ui.chat.ChatWorkspaceContent
import com.example.ui.chat.Message
import com.example.ui.chat.ModelManagerDialog
import com.example.ui.chat.PromptCategory
import com.example.ui.chat.QUICK_FINANCIAL_PROMPTS
import com.example.ui.chat.parseMarkdown
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ChatPromptsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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
        )
    )

    @Test
    fun quickFinancialPrompts_coverAllCategoriesAndInvestecAccountTypes() {
        val categories = QUICK_FINANCIAL_PROMPTS.map { it.category }.toSet()
        assertEquals(PromptCategory.entries.toSet(), categories)

        val combinedPrompts = QUICK_FINANCIAL_PROMPTS.joinToString(" ") { it.prompt }
        assertTrue(combinedPrompts.contains("Private Bank Account"))
        assertTrue(combinedPrompts.contains("PrimeSaver"))
        assertTrue(combinedPrompts.contains("Money Market"))
        assertTrue(combinedPrompts.contains("Notice"))
        assertTrue(combinedPrompts.contains("Fixed Deposit"))
        assertTrue(combinedPrompts.contains("Tax-Free"))
        assertTrue(combinedPrompts.contains("Foreign Currency"))
        assertTrue(combinedPrompts.contains("Credit Cards"))
        assertTrue(combinedPrompts.contains("CCM"))
    }

    @Test
    fun parseMarkdown_rendersAsteriskAndHyphenBulletsWithBoldAndItalic() {
        val parsed = parseMarkdown("**Investec Accounts**\n* Private Bank\n- *PrimeSaver*\n- _Money Market_")
        assertEquals("Investec Accounts\n• Private Bank\n• PrimeSaver\n• Money Market", parsed.text)
        assertTrue(parsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        assertTrue(parsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
    }

    @Test
    @Config(qualifiers = "w450dp-h710dp-xxhdpi")
    fun chatWorkspace_displaysQuickPromptsOnCoverScreenAndDispatchesFullPrompt() {
        var dispatchedPrompt: String? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides coverState) {
                    ChatWorkspaceContent(
                        messages = listOf(Message("Welcome! I'm **Alex**.", isUser = false)),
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

        composeTestRule.onNodeWithTag("chat_cover_column").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cover_quick_prompts_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cover_quick_prompt_0").performClick()

        assertEquals(QUICK_FINANCIAL_PROMPTS[0].prompt, dispatchedPrompt)
    }

    @Test
    @Config(qualifiers = "w704dp-h932dp-xxhdpi")
    fun chatWorkspace_rendersCategorizedPromptsAndAccountProductPromptOnUnfoldedScreen() {
        var dispatchedPrompt: String? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides mainUnfoldedState) {
                    ChatWorkspaceContent(
                        messages = listOf(Message("Welcome! I'm **Alex**.", isUser = false)),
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

        composeTestRule.onNodeWithText("Investec Account Guide").performScrollTo().assertIsDisplayed()
        val compareIdx = QUICK_FINANCIAL_PROMPTS.indexOfFirst { it.label == "Compare Investec Accounts" }
        composeTestRule.onNodeWithTag("quick_prompt_$compareIdx").performScrollTo().performClick()
        assertEquals(QUICK_FINANCIAL_PROMPTS[compareIdx].prompt, dispatchedPrompt)

        composeTestRule.onNodeWithText("Investec PrivateCheque").performScrollTo().performClick()
        assertTrue(dispatchedPrompt.orEmpty().contains("Private Bank Account"))
    }

    @Test
    @Config(qualifiers = "w932dp-h704dp-xxhdpi")
    fun chatWorkspace_displaysQuickPromptsInTabletopMode() {
        var dispatchedPrompt: String? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides tabletopState) {
                    ChatWorkspaceContent(
                        messages = listOf(Message("Welcome! I'm **Alex**.", isUser = false)),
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

        composeTestRule.onNodeWithTag("chat_tabletop_layout").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tabletop_quick_prompts_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tabletop_quick_prompt_0").performClick()

        assertEquals(QUICK_FINANCIAL_PROMPTS[0].prompt, dispatchedPrompt)
    }

    @Test
    @Config(qualifiers = "w704dp-h932dp-xxhdpi")
    fun chatWorkspace_displaysStopButtonNewChatAndActiveBackendBadge() {
        var stopped = false
        var reset = false

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides mainUnfoldedState) {
                    ChatWorkspaceContent(
                        messages = listOf(Message("Streaming reply...", isUser = false)),
                        inputText = "",
                        isInitializing = false,
                        isGenerating = true,
                        activeModel = ModelCatalog.GEMMA_4_E2B,
                        activeBackendLabel = "GPU",
                        accounts = sampleAccounts,
                        onInputTextChanged = {},
                        onSendMessage = {},
                        onStopGeneration = { stopped = true },
                        onResetConversation = { reset = true },
                        onSendQuickPrompt = {},
                        onOpenModelManager = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("chat_stop_button").assertIsDisplayed().performClick()
        assertTrue(stopped)

        composeTestRule.onNodeWithTag("chat_new_session_button").assertIsDisplayed().performClick()
        assertTrue(reset)

        composeTestRule.onNodeWithText("2B • GPU LiteRT").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w704dp-h932dp-xxhdpi")
    fun modelManagerDialog_allowsSwitchingHardwareAccelerationBackend() {
        var selectedPref: InferenceBackendPreference? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides mainUnfoldedState) {
                    ModelManagerDialog(
                        downloadStates = emptyMap(),
                        selectedModelId = ModelCatalog.GEMMA_4_E2B.id,
                        backendPreference = InferenceBackendPreference.GPU_AUTO,
                        activeBackendLabel = "GPU",
                        onDismiss = {},
                        onDownloadModel = { _, _ -> },
                        onCancelDownload = {},
                        onDeleteModel = {},
                        onSelectModel = {},
                        onSelectBackendPreference = { selectedPref = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("backend_toggle_cpu_only").assertIsDisplayed().performClick()
        assertEquals(InferenceBackendPreference.CPU_ONLY, selectedPref)
    }

    @Test
    @Config(qualifiers = "w704dp-h932dp-xxhdpi")
    fun chatWorkspace_updatesDisplayedReplyWhenSnapshotStateListMutatesInPlace() {
        val liveMessages = mutableStateListOf(
            Message("Welcome! I'm **Alex**.", isUser = false),
            Message("Summarize my accounts", isUser = true),
            Message("", isUser = false)
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides mainUnfoldedState) {
                    ChatWorkspaceContent(
                        messages = liveMessages,
                        inputText = "",
                        isInitializing = false,
                        activeModel = ModelCatalog.GEMMA_4_E2B,
                        accounts = sampleAccounts,
                        onInputTextChanged = {},
                        onSendMessage = {},
                        onSendQuickPrompt = {},
                        onOpenModelManager = {}
                    )
                }
            }
        }

        // Simulate streaming token update mutating the placeholder index in place (size unchanged)
        composeTestRule.runOnUiThread {
            liveMessages[2] = Message("Your Private Bank balance is **R 125,400.00**.", isUser = false)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Your Private Bank balance is R 125,400.00.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w450dp-h710dp-xxhdpi")
    fun chatBubble_copyButtonCopiesPlainTextWithSensitiveFlagAndExcludesSystemBanners() {
        val copiedMessages = mutableListOf<String>()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides coverState) {
                    ChatWorkspaceContent(
                        messages = listOf(
                            Message("Switched model to Gemma 4", isUser = false, isSystem = true),
                            Message("Check my **Private Bank** balance", isUser = true),
                            Message("Balance: **R 125,400.00**\n- Available today", isUser = false)
                        ),
                        inputText = "",
                        isInitializing = false,
                        activeModel = ModelCatalog.GEMMA_4_E2B,
                        accounts = sampleAccounts,
                        onInputTextChanged = {},
                        onSendMessage = {},
                        onSendQuickPrompt = {},
                        onOpenModelManager = {},
                        onMessageCopied = { copiedMessages += it }
                    )
                }
            }
        }

        // System banner (index 0) does not render a copy action
        composeTestRule.onNodeWithTag("chat_copy_button_0").assertDoesNotExist()

        // Tap copy button on assistant bubble (index 2)
        composeTestRule.onNodeWithTag("chat_copy_button_2").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        val expectedAssistantPlain = "Balance: R 125,400.00\n• Available today"
        assertEquals(expectedAssistantPlain, copiedMessages.last())
        val clip = clipboardManager.primaryClip
        assertEquals(expectedAssistantPlain, clip?.getItemAt(0)?.text?.toString())
        assertTrue(clip?.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true)
        composeTestRule.onNodeWithText("Copied").assertIsDisplayed()

        // Tap copy button on user bubble (index 1)
        composeTestRule.onNodeWithTag("chat_copy_button_1").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        val expectedUserPlain = "Check my Private Bank balance"
        assertEquals(expectedUserPlain, copiedMessages.last())
        assertEquals(expectedUserPlain, clipboardManager.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    @Config(qualifiers = "w450dp-h710dp-xxhdpi")
    fun chatBubble_longPressCopiesPlainTextToClipboard() {
        var copiedText: String? = null
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalFoldableWindowState provides coverState) {
                    ChatWorkspaceContent(
                        messages = listOf(
                            Message("Your *PrimeSaver* yield is **8.25%**.", isUser = false)
                        ),
                        inputText = "",
                        isInitializing = false,
                        activeModel = ModelCatalog.GEMMA_4_E2B,
                        accounts = sampleAccounts,
                        onInputTextChanged = {},
                        onSendMessage = {},
                        onSendQuickPrompt = {},
                        onOpenModelManager = {},
                        onMessageCopied = { copiedText = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("chat_bubble_0").performTouchInput { longClick() }
        composeTestRule.waitForIdle()

        val expected = "Your PrimeSaver yield is 8.25%."
        assertEquals(expected, copiedText)
        assertEquals(expected, clipboardManager.primaryClip?.getItemAt(0)?.text?.toString())
    }
}
