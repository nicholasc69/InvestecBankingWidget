package com.example.ui.chat

import android.content.ClipData
import android.content.ClipDescription
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.ModelCatalog
import com.example.data.ai.ModelInfo
import com.example.data.model.BankAccountEntity
import com.example.ui.adaptive.HingeAwareTwoPane
import com.example.ui.adaptive.TabletopSplitLayout
import com.example.ui.adaptive.currentFoldableWindowState
import com.example.ui.dashboard.getCurrencySymbol
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormat

/**
 * Single chat transcript entry displayed in [ChatScreen].
 *
 * @property text Markdown-formatted message body.
 * @property isUser `true` for user prompts, `false` for assistant/system replies.
 * @property isSystem `true` for centered system status banners (e.g., model switched).
 */
data class Message(val text: String, val isUser: Boolean, val isSystem: Boolean = false)

/** Thematic grouping for curated quick-action prompts shown in [ChatScreen]. */
internal enum class PromptCategory(val title: String) {
    PORTFOLIO("Portfolio & Accounts"),
    CASH_FLOW("Spending & Cash Flow"),
    ACCOUNT_TYPES("Investec Account Guide")
}

/**
 * Preset user-facing banking prompt pairing a compact UI [label] with a rich [prompt] for Alex.
 *
 * @property label Short chip/button title suitable for compact and wide layouts.
 * @property prompt Full natural-language request sent to the on-device LiteRT-LM assistant.
 * @property category Grouping used in the dual-pane supporting context panel.
 */
internal data class FinancialPrompt(
    val label: String,
    val prompt: String,
    val category: PromptCategory
)

internal val QUICK_FINANCIAL_PROMPTS = listOf(
    FinancialPrompt(
        label = "Portfolio Overview",
        prompt = "Give me a clear summary of all my Investec accounts grouped by account type (Private Bank, Savings, Deposits, Foreign Currency, or Cards) with available balances.",
        category = PromptCategory.PORTFOLIO
    ),
    FinancialPrompt(
        label = "Optimize Idle Cash",
        prompt = "Review my Private Bank transactional balance versus my savings accounts (like PrimeSaver or Money Market) and suggest if I have surplus cash that could earn better interest.",
        category = PromptCategory.PORTFOLIO
    ),
    FinancialPrompt(
        label = "Refresh & Check Balances",
        prompt = "Sync my latest Investec banking data and highlight any notable balance changes across my accounts.",
        category = PromptCategory.PORTFOLIO
    ),
    FinancialPrompt(
        label = "Spending Breakdown",
        prompt = "Analyze my recent transactions across all accounts, highlight my top spending categories and largest debits, and share two practical tips to optimize cash flow.",
        category = PromptCategory.CASH_FLOW
    ),
    FinancialPrompt(
        label = "Recurring & Subscriptions",
        prompt = "Review my transaction history for recurring debit orders, subscriptions, or frequent merchants I should keep an eye on.",
        category = PromptCategory.CASH_FLOW
    ),
    FinancialPrompt(
        label = "Plan a Transfer",
        prompt = "Help me plan a transfer from my Private Bank Account to savings by checking my available balance and recent outflows.",
        category = PromptCategory.CASH_FLOW
    ),
    FinancialPrompt(
        label = "Compare Investec Accounts",
        prompt = "Explain the different types of Investec accounts available—Private Bank Account, PrimeSaver & Money Market, Notice & Fixed Deposits, Tax-Free Savings, Foreign Currency/Global Accounts, Credit Cards, Youth, and Business CCM—and when each is best used.",
        category = PromptCategory.ACCOUNT_TYPES
    ),
    FinancialPrompt(
        label = "Savings vs. Deposits",
        prompt = "Compare Investec PrimeSaver, Money Market Call, Notice Deposits, Fixed Deposits, and Tax-Free Savings (TFSA) to help me understand liquidity versus yield.",
        category = PromptCategory.ACCOUNT_TYPES
    ),
    FinancialPrompt(
        label = "Offshore & FX Accounts",
        prompt = "Explain how Investec Foreign Currency and Global Accounts (USD, GBP, EUR, AUD) work alongside a local ZAR Private Bank Account, and check if I currently hold any FX accounts.",
        category = PromptCategory.ACCOUNT_TYPES
    ),
    FinancialPrompt(
        label = "Personal vs. Business CCM",
        prompt = "What is the difference between an Investec Private Bank personal account and a Business / Corporate Cash Manager (CCM) account?",
        category = PromptCategory.ACCOUNT_TYPES
    )
)

/**
 * Stateful AI Financial Assistant ("Alex") chat screen wired to [ChatViewModel], hosting
 * [ModelManagerDialog] and [ChatWorkspaceContent].
 */
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val selectedModelId by viewModel.selectedModelId.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val activeBackendLabel by viewModel.activeBackendLabel.collectAsStateWithLifecycle()
    val backendPreference by viewModel.backendPreference.collectAsStateWithLifecycle()
    val activeModel = remember(selectedModelId) { ModelCatalog.getById(selectedModelId) }

    if (viewModel.showModelManager) {
        ModelManagerDialog(
            downloadStates = downloadStates,
            selectedModelId = selectedModelId,
            backendPreference = backendPreference,
            activeBackendLabel = activeBackendLabel,
            onDismiss = { viewModel.closeModelManager() },
            onDownloadModel = { model, customUrl -> viewModel.downloadModel(model, customUrl) },
            onCancelDownload = { modelId -> viewModel.cancelDownload(modelId) },
            onDeleteModel = { modelId -> viewModel.deleteModel(modelId) },
            onSelectModel = { modelId -> viewModel.selectAndSwitchModel(modelId) },
            onSelectBackendPreference = { pref -> viewModel.selectBackendPreference(pref) }
        )
    }

    ChatWorkspaceContent(
        messages = viewModel.messages,
        inputText = viewModel.inputText,
        isInitializing = viewModel.isInitializing,
        isGenerating = viewModel.isGenerating,
        activeModel = activeModel,
        activeBackendLabel = activeBackendLabel,
        accounts = accounts,
        onInputTextChanged = { viewModel.onInputTextChanged(it) },
        onSendMessage = { viewModel.sendMessage() },
        onStopGeneration = { viewModel.stopGeneration() },
        onResetConversation = { viewModel.resetConversation() },
        onSendQuickPrompt = { viewModel.sendQuickPrompt(it) },
        onOpenModelManager = { viewModel.openModelManager() },
        modifier = modifier
    )
}

/**
 * Stateless adaptive chat workspace rendering message stream, composer bar, and supporting
 * financial context / quick prompts across Cover, Main Unfolded dual-pane, and Tabletop postures.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatWorkspaceContent(
    messages: List<Message>,
    inputText: String,
    isInitializing: Boolean,
    activeModel: ModelInfo,
    accounts: List<BankAccountEntity>,
    onInputTextChanged: (String) -> Unit,
    onSendMessage: () -> Unit,
    onSendQuickPrompt: (String) -> Unit,
    onOpenModelManager: () -> Unit,
    modifier: Modifier = Modifier,
    isGenerating: Boolean = false,
    activeBackendLabel: String = "GPU",
    onStopGeneration: () -> Unit = {},
    onResetConversation: () -> Unit = {},
    onMessageCopied: (String) -> Unit = {}
) {
    val isBusy = isInitializing || isGenerating
    val foldableState = currentFoldableWindowState()
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val visibleMessages by remember(messages) {
        derivedStateOf { messages.filter { it.text.isNotBlank() } }
    }

    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.size - 1)
        }
    }

    val backgroundLight = remember { Color(0xFFF3F4F9) }
    val textPrimary = remember { Color(0xFF1A1C1E) }
    val accentContainer = remember { Color(0xFFD6E3FF) }
    val accentOnContainer = remember { Color(0xFF001B3E) }

    Scaffold(
        modifier = modifier.background(backgroundLight),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(if (foldableState.isCoverCompact) 32.dp else 36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(accentContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "A",
                                fontWeight = FontWeight.Bold,
                                color = accentOnContainer,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Alex",
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "AI Financial Assistant",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onResetConversation,
                        enabled = !isInitializing,
                        modifier = Modifier.testTag("chat_new_session_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "New Chat",
                            tint = accentOnContainer
                        )
                    }
                    Surface(
                        onClick = onOpenModelManager,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("open_model_manager_button"),
                        shape = RoundedCornerShape(16.dp),
                        color = accentContainer,
                        border = BorderStroke(1.dp, accentOnContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = "Model Downloader",
                                tint = accentOnContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = activeModel.parameterCount,
                                fontWeight = FontWeight.Bold,
                                color = accentOnContainer,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = backgroundLight,
                    titleContentColor = textPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundLight)
                .padding(innerPadding)
        ) {
            when {
                // 1. Samsung Flex / Tabletop Mode: Conversation on top half, Quick Prompts + Composer on bottom half
                foldableState.isTabletop -> {
                    TabletopSplitLayout(
                        state = foldableState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = foldableState.horizontalPadding, vertical = 6.dp)
                            .testTag("chat_tabletop_layout"),
                        topContent = {
                            ChatMessagesStream(
                                messages = visibleMessages,
                                listState = listState,
                                maxBubbleWidth = 520.dp,
                                onMessageCopied = onMessageCopied,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        bottomContent = {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tabletop_quick_prompts_row")
                                ) {
                                    itemsIndexed(QUICK_FINANCIAL_PROMPTS) { idx, item ->
                                        QuickPromptChip(
                                            label = item.label,
                                            enabled = !isBusy,
                                            onClick = { onSendQuickPrompt(item.prompt) },
                                            modifier = Modifier.testTag("tabletop_quick_prompt_$idx")
                                        )
                                    }
                                }
                                ChatComposerBar(
                                    inputText = inputText,
                                    isInitializing = isInitializing,
                                    isGenerating = isGenerating,
                                    onInputTextChanged = onInputTextChanged,
                                    onSend = {
                                        onSendMessage()
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                    },
                                    onStop = onStopGeneration
                                )
                            }
                        }
                    )
                }

                // 2. Galaxy Z Fold 8 Main Inner Screen & Book Mode: Two-Pane (Chat + Live Financial Context)
                foldableState.isDualPaneCapable -> {
                    HingeAwareTwoPane(
                        state = foldableState,
                        defaultStartWeight = 0.62f,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = foldableState.horizontalPadding, vertical = 8.dp),
                        startPane = {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding()
                                    .testTag("chat_primary_pane")
                            ) {
                                ChatMessagesStream(
                                    messages = visibleMessages,
                                    listState = listState,
                                    maxBubbleWidth = 520.dp,
                                    onMessageCopied = onMessageCopied,
                                    modifier = Modifier.weight(1f)
                                )
                                ChatComposerBar(
                                    inputText = inputText,
                                    isInitializing = isInitializing,
                                    isGenerating = isGenerating,
                                    onInputTextChanged = onInputTextChanged,
                                    onSend = {
                                        onSendMessage()
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                    },
                                    onStop = onStopGeneration
                                )
                            }
                        },
                        endPane = {
                            ChatContextSupportingPane(
                                accounts = accounts,
                                activeModel = activeModel,
                                activeBackendLabel = activeBackendLabel,
                                isInitializing = isBusy,
                                onSelectPrompt = onSendQuickPrompt,
                                onOpenModelManager = onOpenModelManager,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("chat_supporting_pane")
                            )
                        }
                    )
                }

                // 3. Galaxy Z Fold 8 5.5" Cover Screen: Compact Single-Pane
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = foldableState.horizontalPadding, vertical = 8.dp)
                            .imePadding()
                            .testTag("chat_cover_column")
                    ) {
                        ChatMessagesStream(
                            messages = visibleMessages,
                            listState = listState,
                            maxBubbleWidth = 310.dp,
                            onMessageCopied = onMessageCopied,
                            modifier = Modifier.weight(1f)
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .testTag("cover_quick_prompts_row")
                        ) {
                            itemsIndexed(QUICK_FINANCIAL_PROMPTS) { idx, item ->
                                QuickPromptChip(
                                    label = item.label,
                                    enabled = !isBusy,
                                    onClick = { onSendQuickPrompt(item.prompt) },
                                    modifier = Modifier.testTag("cover_quick_prompt_$idx")
                                )
                            }
                        }
                        ChatComposerBar(
                            inputText = inputText,
                            isInitializing = isInitializing,
                            isGenerating = isGenerating,
                            onInputTextChanged = onInputTextChanged,
                            onSend = {
                                onSendMessage()
                                keyboardController?.hide()
                                focusManager.clearFocus()
                            },
                            onStop = onStopGeneration
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessagesStream(
    messages: List<Message>,
    listState: LazyListState,
    maxBubbleWidth: Dp,
    onMessageCopied: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.verticalScrollbar(listState),
        state = listState
    ) {
        itemsIndexed(messages) { index, message ->
            ChatBubble(
                message = message,
                maxBubbleWidth = maxBubbleWidth,
                index = index,
                onMessageCopied = onMessageCopied
            )
        }
    }
}

@Composable
private fun ChatComposerBar(
    inputText: String,
    isInitializing: Boolean,
    isGenerating: Boolean,
    onInputTextChanged: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val textPrimary = Color(0xFF1A1C1E)
    val accentContainer = Color(0xFFD6E3FF)
    val accentOnContainer = Color(0xFF001B3E)
    val stopContainer = Color(0xFFFFDAD6)
    val stopOnContainer = Color(0xFF410002)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = inputText,
            onValueChange = onInputTextChanged,
            modifier = Modifier
                .weight(1f)
                .testTag("chat_input_field"),
            placeholder = {
                Text(
                    text = if (isGenerating) "Alex is responding..." else "Ask Alex about your accounts...",
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            enabled = !isInitializing && !isGenerating,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentOnContainer,
                unfocusedBorderColor = Color(0xFFC4C6D0),
                focusedContainerColor = Color(0xFFFDFBFF),
                unfocusedContainerColor = Color(0xFFFDFBFF),
                focusedTextColor = Color.Black
            )
        )
        if (isGenerating) {
            Button(
                onClick = onStop,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .testTag("chat_stop_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = stopContainer,
                    contentColor = stopOnContainer
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = stopOnContainer
                )
            ) {
                Text("Stop", fontWeight = FontWeight.Bold, color = stopOnContainer)
            }
        } else {
            Button(
                onClick = onSend,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .testTag("chat_send_button"),
                enabled = !isInitializing && inputText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentContainer,
                    contentColor = accentOnContainer
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = accentOnContainer
                )
            ) {
                Text("Send", fontWeight = FontWeight.Bold, color = textPrimary)
            }
        }
    }
}

@Composable
private fun ChatContextSupportingPane(
    accounts: List<BankAccountEntity>,
    activeModel: ModelInfo,
    activeBackendLabel: String,
    isInitializing: Boolean,
    onSelectPrompt: (String) -> Unit,
    onOpenModelManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val df = remember { DecimalFormat("#,##0.00") }
    val cardSurface = Color(0xFFFDFBFF)
    val cardBorder = Color(0xFFC4C6D0)
    val textPrimary = Color(0xFF1A1C1E)
    val textSecondary = Color(0xFF44474E)
    val accentContainer = Color(0xFFD6E3FF)
    val accentOnContainer = Color(0xFF001B3E)

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Quick Financial Prompts Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardSurface),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accentOnContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Quick Banking Prompts",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = textPrimary
                    )
                }

                var globalIndex = 0
                PromptCategory.entries.forEach { category ->
                    val categoryPrompts = QUICK_FINANCIAL_PROMPTS.filter { it.category == category }
                    if (categoryPrompts.isNotEmpty()) {
                        Text(
                            text = category.title,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = textSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        categoryPrompts.forEach { item ->
                            val tagIndex = globalIndex++
                            Surface(
                                onClick = { onSelectPrompt(item.prompt) },
                                enabled = !isInitializing,
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF1F3F9),
                                border = BorderStroke(1.dp, Color(0xFFE1E2E9)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_prompt_$tagIndex")
                            ) {
                                Text(
                                    text = item.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Live Accounts Snapshot Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardSurface),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = accentOnContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Active Accounts Context",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = textPrimary
                    )
                }

                if (accounts.isEmpty()) {
                    Text(
                        text = "Sync accounts on Home to view balances alongside chat.",
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                } else {
                    accounts.take(4).forEach { acc ->
                        val symbol = getCurrencySymbol(acc.currency)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF3F4F9))
                                .clickable(enabled = !isInitializing) {
                                    onSelectPrompt(
                                        "Analyze the balance, liquidity, and recent activity on my ${acc.accountName} (${acc.productName}) account."
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acc.accountName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = acc.productName,
                                    fontSize = 10.sp,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$symbol ${df.format(acc.availableBalance)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentOnContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 3. On-Device LiteRT Engine Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = accentContainer.copy(alpha = 0.45f)),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        tint = accentOnContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = activeModel.name,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentOnContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeModel.parameterCount} • $activeBackendLabel LiteRT",
                            fontSize = 10.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = onOpenModelManager,
                    shape = RoundedCornerShape(12.dp),
                    color = accentOnContainer
                ) {
                    Text(
                        text = "Models",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPromptChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFDFBFF),
        border = BorderStroke(1.dp, Color(0xFFC4C6D0))
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF001B3E),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

/**
 * Lightweight inline Markdown parser converting `**bold**`, `*italic*`, `_italic_`, and leading
 * `* ` / `- ` bullets into a styled [AnnotatedString] for chat bubbles.
 */
fun parseMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val len = text.length
        while (i < len) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end != -1) {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        append(text.substring(i + 2, end))
                        pop()
                        i = end + 2
                    } else {
                        append("**")
                        i += 2
                    }
                }
                text.startsWith("-", i) && (i == 0 || text[i - 1] == '\n') && (i + 1 < len) && text[i + 1] == ' ' -> {
                    append("•")
                    i += 1
                }
                text.startsWith("*", i) -> {
                    val isBullet = (i == 0 || text[i - 1] == '\n') && i + 1 < len && text[i + 1] == ' '
                    if (isBullet) {
                        append("•")
                        i += 1
                    } else {
                        val end = text.indexOf("*", i + 1)
                        if (end != -1) {
                            pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                            append(text.substring(i + 1, end))
                            pop()
                            i = end + 1
                        } else {
                            append("*")
                            i += 1
                        }
                    }
                }
                text.startsWith("_", i) -> {
                    val end = text.indexOf("_", i + 1)
                    if (end != -1) {
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                        append(text.substring(i + 1, end))
                        pop()
                        i = end + 1
                    } else {
                        append("_")
                        i += 1
                    }
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}

/**
 * Renders a single user, assistant, or system [Message] bubble with parsed Markdown styling.
 * Non-system bubbles support copying their plain-text content via an inline copy action or
 * long-pressing the bubble, marking clipboard entries as sensitive for financial privacy.
 */
@Composable
fun ChatBubble(
    message: Message,
    maxBubbleWidth: Dp = 480.dp,
    index: Int = 0,
    onMessageCopied: (String) -> Unit = {}
) {
    val alignment = when {
        message.isSystem -> Alignment.Center
        message.isUser -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    val color = when {
        message.isSystem -> MaterialTheme.colorScheme.surfaceVariant
        message.isUser -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }

    val textColor = when {
        message.isSystem -> MaterialTheme.colorScheme.onSurfaceVariant
        message.isUser -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val clipboard = LocalClipboard.current
    val hapticFeedback = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val formattedText = remember(message.text) { parseMarkdown(message.text) }
    var isCopied by remember(message.text) { mutableStateOf(false) }

    LaunchedEffect(isCopied) {
        if (isCopied) {
            delay(1800)
            isCopied = false
        }
    }

    val copyMessage = {
        val plainText = formattedText.text
        val clipData = ClipData.newPlainText("Investec chat message", plainText).apply {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        coroutineScope.launch {
            clipboard.setClipEntry(ClipEntry(clipData))
        }
        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        isCopied = true
        onMessageCopied(plainText)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = alignment
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = if (message.isSystem) 560.dp else maxBubbleWidth)
                .clip(MaterialTheme.shapes.medium)
                .then(
                    if (!message.isSystem) {
                        Modifier
                            .testTag("chat_bubble_$index")
                            .combinedClickable(
                                onClick = {},
                                onLongClick = copyMessage,
                                onLongClickLabel = "Copy message"
                            )
                    } else {
                        Modifier
                    }
                ),
            shape = MaterialTheme.shapes.medium,
            color = color,
            tonalElevation = if (message.isSystem) 0.dp else 2.dp
        ) {
            if (message.isSystem) {
                Text(
                    text = formattedText,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor
                )
            } else {
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = formattedText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Copy message",
                                onClick = copyMessage
                            )
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("chat_copy_button_$index"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val actionTint = if (isCopied) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            textColor.copy(alpha = 0.72f)
                        }
                        Icon(
                            imageVector = if (isCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = if (isCopied) "Copied" else "Copy message",
                            tint = actionTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isCopied) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelSmall,
                            color = actionTint
                        )
                    }
                }
            }
        }
    }
}

/** Draws a lightweight overlay vertical scrollbar indicator proportional to [LazyListState]. */
fun Modifier.verticalScrollbar(
    state: LazyListState,
    width: Dp = 5.dp
): Modifier = drawWithContent {
    drawContent()

    val layoutInfo = state.layoutInfo
    val visibleItemsInfo = layoutInfo.visibleItemsInfo
    val totalItemsCount = layoutInfo.totalItemsCount

    if (visibleItemsInfo.isNotEmpty() && totalItemsCount > visibleItemsInfo.size) {
        val firstVisibleElementIndex = visibleItemsInfo.first().index
        val visibleItemsCount = visibleItemsInfo.size

        val elementHeight = this.size.height / totalItemsCount
        val scrollbarOffsetY = firstVisibleElementIndex * elementHeight
        val scrollbarHeight = (visibleItemsCount * elementHeight).coerceAtLeast(24.dp.toPx())

        drawRoundRect(
            color = Color.Gray.copy(alpha = 0.5f),
            topLeft = Offset(this.size.width - width.toPx() - 2.dp.toPx(), scrollbarOffsetY),
            size = Size(width.toPx(), scrollbarHeight),
            cornerRadius = CornerRadius(width.toPx() / 2, width.toPx() / 2)
        )
    }
}
