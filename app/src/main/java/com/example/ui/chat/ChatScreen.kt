package com.example.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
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
import java.text.DecimalFormat

/**
 * Single chat transcript entry displayed in [ChatScreen].
 *
 * @property text Markdown-formatted message body.
 * @property isUser `true` for user prompts, `false` for assistant/system replies.
 * @property isSystem `true` for centered system status banners (e.g., model switched).
 */
data class Message(val text: String, val isUser: Boolean, val isSystem: Boolean = false)

private val QUICK_FINANCIAL_PROMPTS = listOf(
    "Summarize all my account balances",
    "Break down my recent spending",
    "Show my largest recent expenses",
    "Check my overall savings health"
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
    val activeModel = remember(selectedModelId) { ModelCatalog.getById(selectedModelId) }

    if (viewModel.showModelManager) {
        ModelManagerDialog(
            downloadStates = downloadStates,
            selectedModelId = selectedModelId,
            onDismiss = { viewModel.closeModelManager() },
            onDownloadModel = { model, customUrl -> viewModel.downloadModel(model, customUrl) },
            onCancelDownload = { modelId -> viewModel.cancelDownload(modelId) },
            onDeleteModel = { modelId -> viewModel.deleteModel(modelId) },
            onSelectModel = { modelId -> viewModel.selectAndSwitchModel(modelId) }
        )
    }

    ChatWorkspaceContent(
        messages = viewModel.messages,
        inputText = viewModel.inputText,
        isInitializing = viewModel.isInitializing,
        isGenerating = viewModel.isGenerating,
        activeModel = activeModel,
        accounts = accounts,
        onInputTextChanged = { viewModel.onInputTextChanged(it) },
        onSendMessage = { viewModel.sendMessage() },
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
    isGenerating: Boolean = false
) {
    val isBusy = isInitializing || isGenerating
    val foldableState = currentFoldableWindowState()
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val visibleMessages = remember(messages, messages.size) {
        messages.filter { it.text.isNotBlank() }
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
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(QUICK_FINANCIAL_PROMPTS) { prompt ->
                                        QuickPromptChip(
                                            prompt = prompt,
                                            enabled = !isBusy,
                                            onClick = { onSendQuickPrompt(prompt) }
                                        )
                                    }
                                }
                                ChatComposerBar(
                                    inputText = inputText,
                                    isInitializing = isBusy,
                                    onInputTextChanged = onInputTextChanged,
                                    onSend = {
                                        onSendMessage()
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                    }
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
                                    modifier = Modifier.weight(1f)
                                )
                                ChatComposerBar(
                                    inputText = inputText,
                                    isInitializing = isBusy,
                                    onInputTextChanged = onInputTextChanged,
                                    onSend = {
                                        onSendMessage()
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                    }
                                )
                            }
                        },
                        endPane = {
                            ChatContextSupportingPane(
                                accounts = accounts,
                                activeModel = activeModel,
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
                            modifier = Modifier.weight(1f)
                        )
                        ChatComposerBar(
                            inputText = inputText,
                            isInitializing = isBusy,
                            onInputTextChanged = onInputTextChanged,
                            onSend = {
                                onSendMessage()
                                keyboardController?.hide()
                                focusManager.clearFocus()
                            }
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
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.verticalScrollbar(listState),
        state = listState
    ) {
        items(messages) { message ->
            ChatBubble(
                message = message,
                maxBubbleWidth = maxBubbleWidth
            )
        }
    }
}

@Composable
private fun ChatComposerBar(
    inputText: String,
    isInitializing: Boolean,
    onInputTextChanged: (String) -> Unit,
    onSend: () -> Unit
) {
    val textPrimary = Color(0xFF1A1C1E)
    val accentContainer = Color(0xFFD6E3FF)
    val accentOnContainer = Color(0xFF001B3E)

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
                    text = "Ask Alex about your accounts...",
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            enabled = !isInitializing,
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

@Composable
private fun ChatContextSupportingPane(
    accounts: List<BankAccountEntity>,
    activeModel: ModelInfo,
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

                QUICK_FINANCIAL_PROMPTS.forEachIndexed { idx, prompt ->
                    Surface(
                        onClick = { onSelectPrompt(prompt) },
                        enabled = !isInitializing,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF1F3F9),
                        border = BorderStroke(1.dp, Color(0xFFE1E2E9)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_prompt_$idx")
                    ) {
                        Text(
                            text = prompt,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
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
                                        "Analyze recent activity and balance on my ${acc.accountName} account."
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
                            text = "${activeModel.parameterCount} • On-device LiteRT",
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
    prompt: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFDFBFF),
        border = BorderStroke(1.dp, Color(0xFFC4C6D0))
    ) {
        Text(
            text = prompt,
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
 * `* ` bullets into a styled [AnnotatedString] for chat bubbles.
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

/** Renders a single user, assistant, or system [Message] bubble with parsed Markdown styling. */
@Composable
fun ChatBubble(
    message: Message,
    maxBubbleWidth: Dp = 480.dp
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = alignment
    ) {
        Surface(
            modifier = Modifier.widthIn(max = if (message.isSystem) 560.dp else maxBubbleWidth),
            shape = MaterialTheme.shapes.medium,
            color = color,
            tonalElevation = if (message.isSystem) 0.dp else 2.dp
        ) {
            Text(
                text = parseMarkdown(message.text),
                modifier = Modifier.padding(12.dp),
                style = if (message.isSystem) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
                color = textColor
            )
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
